package com.nasaki.pc

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files

/**
 * Installs the audited PRoot executable and its Android shared libraries from
 * APK assets. The special PRoot ELF loader is packaged in jniLibs and executed
 * from Android's read-only nativeLibraryDir to respect Android W^X rules.
 */
object ProotRuntimeInstaller {
    data class Result(val success: Boolean, val detail: String, val runtimeRoot: File? = null)

    fun payloadAvailable(context: Context): Boolean {
        if (!ProotRuntimeManifest.isValid()) return false
        val loader = File(context.applicationInfo.nativeLibraryDir, "libproot-loader.so")
        if (!loader.isFile || !loader.canExecute()) return false
        val loaderCheck = RuntimeArtifactVerifier.verifySha256(
            loader, ProotRuntimeManifest.LOADER_SHA256, MAX_LOADER_BYTES
        )
        if (!loaderCheck.valid) return false
        return try {
            listOf(
                ASSET_PROOT,
                ASSET_SHMEM,
                ASSET_TALLOC
            ).all { asset ->
                context.assets.open(asset).use { it.read() >= 0 }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun install(context: Context): Result {
        val appContext = context.applicationContext
        if (!ProotRuntimeManifest.isValid()) {
            return Result(false, "PRoot runtime manifest is invalid.")
        }
        if (!RuntimeEnvironment.prepareWorkspace(appContext)) {
            return Result(false, "Could not prepare NASAKI's private runtime workspace.")
        }
        if (!payloadAvailable(appContext)) {
            return Result(false, "The verified PRoot runtime payload or native loader is not bundled in this APK.")
        }

        val workspace = RuntimeEnvironment.workspaceRoot(appContext).canonicalFile
        val runtime = File(workspace, "runtime")
        val active = File(runtime, "proot")
        val staging = File(runtime, "proot-next")
        val backup = File(runtime, "proot-previous")
        if (!listOf(runtime, active, staging, backup).all { isSafeChild(workspace, it) }) {
            return Result(false, "A PRoot runtime path is outside the private workspace or is a symbolic link.")
        }

        var previousMoved = false
        var newActivated = false
        return try {
            if (staging.exists() && !staging.deleteRecursively()) {
                return Result(false, "Could not clear previous PRoot staging files.")
            }
            val bin = File(staging, "bin")
            val lib = File(staging, "lib")
            if (!bin.mkdirs() || !lib.mkdirs()) {
                return Result(false, "Could not create PRoot staging folders.")
            }

            val proot = File(bin, "proot")
            val shmem = File(lib, "libandroid-shmem.so")
            val talloc = File(lib, "libtalloc.so.2")

            copyAsset(appContext, ASSET_PROOT, proot, MAX_PROOT_BYTES)
            copyAsset(appContext, ASSET_SHMEM, shmem, MAX_LIBRARY_BYTES)
            copyAsset(appContext, ASSET_TALLOC, talloc, MAX_LIBRARY_BYTES)

            val checks = listOf(
                proot to ProotRuntimeManifest.PROOT_SHA256,
                shmem to ProotRuntimeManifest.SHMEM_SHA256,
                talloc to ProotRuntimeManifest.TALLOC_SHA256
            )
            for ((file, hash) in checks) {
                val result = RuntimeArtifactVerifier.verifySha256(file, hash, MAX_PROOT_BYTES)
                if (!result.valid) {
                    staging.deleteRecursively()
                    return Result(false, "PRoot runtime integrity check failed: ${file.name}.")
                }
            }
            if (!isAarch64Elf(proot)) {
                staging.deleteRecursively()
                return Result(false, "PRoot executable is not a valid ARM64 ELF binary.")
            }

            if (!proot.setReadable(true, true) || !proot.setExecutable(true, true) ||
                !shmem.setReadable(true, true) || !talloc.setReadable(true, true)) {
                staging.deleteRecursively()
                return Result(false, "Could not set required private runtime file permissions.")
            }

            val marker = File(staging, ".nasaki-proot-ready")
            FileOutputStream(marker).use { output ->
                output.write(
                    ("version=${ProotRuntimeManifest.VERSION}\narchitecture=${ProotRuntimeManifest.ARCHITECTURE}\n" +
                        "proot_sha256=${ProotRuntimeManifest.PROOT_SHA256}\n" +
                        "loader_sha256=${ProotRuntimeManifest.LOADER_SHA256}\n" +
                        "shmem_sha256=${ProotRuntimeManifest.SHMEM_SHA256}\n" +
                        "talloc_sha256=${ProotRuntimeManifest.TALLOC_SHA256}\n")
                        .toByteArray(Charsets.UTF_8)
                )
                output.fd.sync()
            }

            val loader = File(appContext.applicationInfo.nativeLibraryDir, "libproot-loader.so")
            val loaderCheck = RuntimeArtifactVerifier.verifySha256(
                loader, ProotRuntimeManifest.LOADER_SHA256, MAX_LOADER_BYTES
            )
            if (!loaderCheck.valid || !loader.canExecute()) {
                staging.deleteRecursively()
                return Result(false, "PRoot's read-only Android loader failed integrity or execute-permission checks.")
            }

            val previousMarker = File(active, ".nasaki-proot-ready")
            val previousVerified = previousMarker.isFile && runCatching {
                val text = previousMarker.readText()
                text.contains("version=${ProotRuntimeManifest.VERSION}") &&
                    text.contains("architecture=aarch64") &&
                    text.contains("proot_sha256=") &&
                    text.contains("loader_sha256=")
            }.getOrDefault(false)

            if (active.exists() && previousVerified) {
                if (backup.exists() && !backup.deleteRecursively()) {
                    staging.deleteRecursively()
                    return Result(false, "Could not rotate the previous PRoot backup.")
                }
                if (!active.renameTo(backup)) {
                    staging.deleteRecursively()
                    return Result(false, "Could not preserve the previous verified PRoot runtime.")
                }
                previousMoved = true
            } else if (active.exists()) {
                if (active.list()?.isNotEmpty() == true) {
                    staging.deleteRecursively()
                    return Result(false, "An unverified PRoot directory contains data; refusing to overwrite it.")
                }
                if (!active.delete()) {
                    staging.deleteRecursively()
                    return Result(false, "Could not clear the empty PRoot workspace.")
                }
            }

            if (!staging.renameTo(active)) {
                if (previousMoved && backup.renameTo(active)) previousMoved = false
                return Result(false, "Could not activate the PRoot runtime; rollback was attempted.")
            }
            newActivated = true

            val activeMarker = File(active, ".nasaki-proot-ready")
            if (!activeMarker.isFile ||
                !activeMarker.readText().contains(ProotRuntimeManifest.PROOT_SHA256)) {
                active.deleteRecursively()
                newActivated = false
                if (previousMoved && backup.renameTo(active)) previousMoved = false
                return Result(false, "Post-activation PRoot verification failed; rollback was attempted.")
            }

            Result(true, "PRoot ${ProotRuntimeManifest.VERSION} ARM64 runtime installed and verified.", active)
        } catch (error: Exception) {
            if (newActivated && active.exists()) active.deleteRecursively()
            if (previousMoved && backup.exists() && !active.exists()) backup.renameTo(active)
            staging.deleteRecursively()
            Result(false, error.message ?: error.javaClass.simpleName)
        }
    }

    private fun copyAsset(context: Context, assetPath: String, destination: File, maxBytes: Long) {
        var copied = 0L
        context.assets.open(assetPath).use { input ->
            FileOutputStream(destination).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    copied += count
                    if (copied > maxBytes) throw IllegalStateException("Bundled PRoot file exceeds its size limit.")
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        if (copied <= 0L) throw IllegalStateException("Bundled PRoot file is empty.")
    }

    private fun isAarch64Elf(file: File): Boolean {
        if (!file.isFile) return false
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(20)
                var offset = 0
                while (offset < header.size) {
                    val count = input.read(header, offset, header.size - offset)
                    if (count < 0) return false
                    offset += count
                }
                header[0] == 0x7f.toByte() &&
                    header[1] == 'E'.code.toByte() &&
                    header[2] == 'L'.code.toByte() &&
                    header[3] == 'F'.code.toByte() &&
                    header[4] == 2.toByte() &&
                    header[5] == 1.toByte() &&
                    (header[18].toInt() and 0xff) == 183 &&
                    header[19].toInt() == 0
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isSafeChild(root: File, child: File): Boolean {
        return try {
            if (Files.isSymbolicLink(child.toPath())) {
                false
            } else {
                val canonicalRoot = root.canonicalFile
                val canonicalChild = child.canonicalFile
                val prefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
                canonicalChild.path.startsWith(prefix)
            }
        } catch (_: Exception) {
            false
        }
    }

    private const val ASSET_PROOT = "nasaki-runtime/proot/bin/proot"
    private const val ASSET_SHMEM = "nasaki-runtime/proot/lib/libandroid-shmem.so"
    private const val ASSET_TALLOC = "nasaki-runtime/proot/lib/libtalloc.so.2"
    private const val MAX_PROOT_BYTES = 2L * 1024L * 1024L
    private const val MAX_LIBRARY_BYTES = 1L * 1024L * 1024L
    private const val MAX_LOADER_BYTES = 256L * 1024L
}
