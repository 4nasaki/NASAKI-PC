package com.nasaki.pc

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

data class LinuxRuntimeStatus(
    val available: Boolean,
    val prootExecutable: File,
    val rootfs: File,
    val detail: String
)

data class LinuxCommandResult(
    val started: Boolean,
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val detail: String
)

/**
 * Unprivileged Linux userspace process boundary.
 *
 * This is a PRoot userspace sharing Android's kernel, not a VM or a new kernel.
 * It becomes available only after both independently verified installers pass.
 */
object LinuxRuntimeEngine {
    private const val ROOTFS_MARKER = ".nasaki-rootfs-ready"
    private const val PROOT_MARKER = ".nasaki-proot-ready"

    fun inspect(context: Context): LinuxRuntimeStatus {
        val workspace = RuntimeEnvironment.workspaceRoot(context)
        val runtimeRoot = File(workspace, "runtime/proot")
        val proot = File(runtimeRoot, "bin/proot")
        val libDir = File(runtimeRoot, "lib")
        val rootfs = File(workspace, "linux/rootfs")
        val rootfsMarker = File(rootfs, ROOTFS_MARKER)
        val prootMarker = File(runtimeRoot, PROOT_MARKER)
        val loader = File(context.applicationInfo.nativeLibraryDir, "libproot-loader.so")

        val shmem = File(libDir, "libandroid-shmem.so")
        val talloc = File(libDir, "libtalloc.so.2")
        val prootReady = proot.isFile && proot.canExecute() &&
            RuntimeArtifactVerifier.verifySha256(proot, ProotRuntimeManifest.PROOT_SHA256, 2L * 1024L * 1024L).valid &&
            shmem.isFile && RuntimeArtifactVerifier.verifySha256(shmem, ProotRuntimeManifest.SHMEM_SHA256, 1024L * 1024L).valid &&
            talloc.isFile && RuntimeArtifactVerifier.verifySha256(talloc, ProotRuntimeManifest.TALLOC_SHA256, 1024L * 1024L).valid &&
            prootMarker.isFile && runCatching {
                val markerText = prootMarker.readText()
                markerText.contains("version=${ProotRuntimeManifest.VERSION}") &&
                    markerText.contains(ProotRuntimeManifest.PROOT_SHA256) &&
                    markerText.contains(ProotRuntimeManifest.LOADER_SHA256)
            }.getOrDefault(false) &&
            loader.isFile && loader.canExecute() &&
            RuntimeArtifactVerifier.verifySha256(loader, ProotRuntimeManifest.LOADER_SHA256, 256L * 1024L).valid
        val rootfsReady = rootfs.isDirectory && rootfsMarker.isFile && runCatching {
            val markerText = rootfsMarker.readText()
            markerText.contains("distribution=alpine") &&
                markerText.contains("version=${AlpineRootfsManifest.VERSION}") &&
                markerText.contains("architecture=${AlpineRootfsManifest.ARCHITECTURE}") &&
                markerText.contains(AlpineRootfsManifest.PINNED_SHA256)
        }.getOrDefault(false)

        val detail = when {
            !prootReady && !rootfsReady ->
                "Verified PRoot runtime and ARM64 Linux root filesystem are not installed."
            !prootReady ->
                "Alpine rootfs is installed, but PRoot, its shared libraries, or its Android loader are missing."
            !rootfsReady ->
                "PRoot is installed, but the ARM64 root filesystem has not passed installation validation."
            else ->
                "Linux userspace prerequisites detected. Run the ARM64 smoke test on this device before enabling the terminal."
        }

        return LinuxRuntimeStatus(
            available = prootReady && rootfsReady,
            prootExecutable = proot,
            rootfs = rootfs,
            detail = detail
        )
    }

    fun runArchitectureSmokeTest(context: Context): LinuxCommandResult {
        val appContext = context.applicationContext
        val status = inspect(appContext)
        if (!status.available) {
            return LinuxCommandResult(false, null, "", "", status.detail)
        }

        val runtimeRoot = File(RuntimeEnvironment.workspaceRoot(appContext), "runtime/proot")
        val libraryDirectory = File(runtimeRoot, "lib")
        val loader = File(appContext.applicationInfo.nativeLibraryDir, "libproot-loader.so")
        val tempDirectory = File(appContext.cacheDir, "proot-tmp")
        if (!tempDirectory.exists() && !tempDirectory.mkdirs()) {
            return LinuxCommandResult(false, null, "", "", "Could not create PRoot temporary directory.")
        }

        return try {
            val builder = ProcessBuilder(
                status.prootExecutable.absolutePath,
                "-r", status.rootfs.absolutePath,
                "-w", "/",
                "/usr/bin/uname", "-m"
            ).directory(RuntimeEnvironment.workspaceRoot(appContext))

            builder.environment().apply {
                this[LinuxRuntimeManifest.LIBRARY_PATH_ENV] = libraryDirectory.absolutePath
                this[LinuxRuntimeManifest.LOADER_OVERRIDE_ENV] = loader.absolutePath
                this["PROOT_TMP_DIR"] = tempDirectory.absolutePath
                remove("LD_PRELOAD")
            }

            val process = builder.start()
            val stdout = StringBuilder()
            val stderr = StringBuilder()
            val stdoutReader = drain(process.inputStream, stdout)
            val stderrReader = drain(process.errorStream, stderr)

            val finished = process.waitFor(12, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly()
                stdoutReader.join(500)
                stderrReader.join(500)
                return LinuxCommandResult(
                    true, null, stdout.toString(), stderr.toString(),
                    "Linux architecture smoke test timed out."
                )
            }

            stdoutReader.join(1000)
            stderrReader.join(1000)
            val exit = process.exitValue()
            val out = stdout.toString()
            val err = stderr.toString()
            val valid = exit == 0 && out.trim() in setOf("aarch64", "arm64")

            LinuxCommandResult(
                true,
                exit,
                out,
                err,
                if (valid) "ARM64 Linux userspace smoke test passed."
                else "PRoot started, but the Linux architecture check did not pass."
            )
        } catch (error: Exception) {
            LinuxCommandResult(
                false, null, "", "",
                "Could not start Linux smoke test: ${error.javaClass.simpleName}: ${error.message.orEmpty()}"
            )
        }
    }

    private fun drain(stream: java.io.InputStream, destination: StringBuilder): Thread =
        Thread {
            stream.bufferedReader().use { reader ->
                val buffer = CharArray(1024)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    synchronized(destination) {
                        val remaining = MAX_CAPTURE_CHARS - destination.length
                        if (remaining > 0) destination.append(buffer, 0, minOf(count, remaining))
                    }
                }
            }
        }.apply { isDaemon = true; start() }

    private const val MAX_CAPTURE_CHARS = 4096
}
