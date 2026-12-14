package com.nasaki.pc

import android.content.Context
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import javax.net.ssl.HttpsURLConnection

/**
 * Downloads, verifies, stages and atomically activates the pinned Alpine ARM64
 * minirootfs inside NASAKI's app-private workspace.
 *
 * Run from a worker thread. This installer does not install PRoot or start Linux.
 */
object AlpineRootfsInstaller {
    data class Result(
        val success: Boolean,
        val detail: String,
        val installedRoot: File? = null
    )

    fun install(context: Context, onProgress: (String) -> Unit = {}): Result {
        val appContext = context.applicationContext
        if (!AlpineRootfsManifest.artifactTrustIsValid()) {
            return Result(false, "Alpine archive integrity metadata is not trusted.")
        }

        val workspace = RuntimeEnvironment.workspaceRoot(appContext).canonicalFile
        if (!RuntimeEnvironment.prepareWorkspace(appContext)) {
            return Result(false, "Could not prepare NASAKI's private workspace.")
        }

        val linux = File(workspace, "linux")
        val staging = File(linux, "staging")
        val backups = File(linux, "backups")
        val rootfs = File(linux, "rootfs")
        val archive = File(staging, AlpineRootfsManifest.ARCHIVE_NAME)
        val partial = File(staging, AlpineRootfsManifest.ARCHIVE_NAME + ".part")
        val stagedRoot = File(staging, "alpine-rootfs-next")
        val backupRoot = File(backups, "rootfs.previous")

        if (!isSafeChild(workspace, linux) ||
            !isSafeChild(workspace, staging) ||
            !isSafeChild(workspace, backups) ||
            !isSafeChild(workspace, rootfs) ||
            !isSafeChild(workspace, archive) ||
            !isSafeChild(workspace, partial) ||
            !isSafeChild(workspace, stagedRoot) ||
            !isSafeChild(workspace, backupRoot)) {
            return Result(false, "A runtime path is outside the private workspace or is a symbolic link.")
        }

        var previousRootMoved = false
        var newRootActivated = false
        return try {
            if (!staging.exists() && !staging.mkdirs()) {
                return Result(false, "Could not create the Linux staging directory.")
            }
            if (!backups.exists() && !backups.mkdirs()) {
                return Result(false, "Could not create the Linux backup directory.")
            }
            partial.delete()
            archive.delete()

            onProgress("Downloading Alpine Linux ${AlpineRootfsManifest.VERSION}…")
            downloadArchive(archive, partial, onProgress)

            onProgress("Verifying the authenticated SHA-256…")
            val verification = RuntimeArtifactVerifier.verifySha256(
                archive,
                AlpineRootfsManifest.PINNED_SHA256,
                AlpineRootfsManifest.MAX_ARCHIVE_BYTES
            )
            if (!verification.valid) {
                archive.delete()
                return Result(false, verification.detail)
            }

            if (stagedRoot.exists() && !stagedRoot.deleteRecursively()) {
                return Result(false, "Could not clear the previous staging directory.")
            }
            onProgress("Extracting the ARM64 root filesystem safely…")
            val extraction = SafeTarGzExtractor.extract(archive, stagedRoot)
            if (!extraction.success) {
                archive.delete()
                return Result(false, extraction.detail)
            }

            onProgress("Validating Alpine files and ARM64 executables…")
            val validation = validateRootfs(stagedRoot)
            if (validation != null) {
                stagedRoot.deleteRecursively()
                archive.delete()
                return Result(false, validation)
            }

            val marker = File(stagedRoot, ".nasaki-rootfs-ready")
            FileOutputStream(marker).use { output ->
                output.write(
                    ("distribution=alpine\nversion=${AlpineRootfsManifest.VERSION}\n" +
                        "architecture=${AlpineRootfsManifest.ARCHITECTURE}\n" +
                        "sha256=${AlpineRootfsManifest.PINNED_SHA256}\n")
                        .toByteArray(Charsets.UTF_8)
                )
                output.fd.sync()
            }

            onProgress("Activating Linux rootfs with rollback protection…")
            val hadPreviousRoot = rootfs.exists()
            val previousMarker = File(rootfs, ".nasaki-rootfs-ready")
            val previousRootWasVerified = previousMarker.isFile && runCatching {
                val markerText = previousMarker.readText()
                markerText.contains("distribution=alpine") &&
                    markerText.contains("version=") &&
                    markerText.contains("architecture=aarch64") &&
                    markerText.contains("sha256=")
            }.getOrDefault(false)

            if (hadPreviousRoot && previousRootWasVerified) {
                if (backupRoot.exists() && !backupRoot.deleteRecursively()) {
                    stagedRoot.deleteRecursively()
                    return Result(false, "Could not rotate the previous Linux backup.")
                }
                if (!rootfs.renameTo(backupRoot)) {
                    stagedRoot.deleteRecursively()
                    return Result(false, "Could not preserve the current verified Linux rootfs.")
                }
                previousRootMoved = true
            } else if (hadPreviousRoot) {
                if (rootfs.list()?.isNotEmpty() == true) {
                    stagedRoot.deleteRecursively()
                    return Result(false, "An unverified rootfs already contains data; refusing to overwrite it.")
                }
                if (!rootfs.delete()) {
                    stagedRoot.deleteRecursively()
                    return Result(false, "Could not clear the empty rootfs workspace.")
                }
            }

            if (!stagedRoot.renameTo(rootfs)) {
                if (previousRootMoved && backupRoot.renameTo(rootfs)) previousRootMoved = false
                else if (!previousRootWasVerified) rootfs.mkdirs()
                stagedRoot.deleteRecursively()
                return Result(false, "Could not activate the new rootfs; the previous version was restored when available.")
            }

            newRootActivated = true
            val activeMarker = File(rootfs, ".nasaki-rootfs-ready")
            if (!activeMarker.isFile || !activeMarker.readText().contains(AlpineRootfsManifest.PINNED_SHA256)) {
                rootfs.deleteRecursively()
                newRootActivated = false
                if (previousRootMoved && backupRoot.renameTo(rootfs)) previousRootMoved = false
                else if (!previousRootWasVerified) rootfs.mkdirs()
                return Result(false, "Post-activation verification failed; rollback was attempted.")
            }

            archive.delete()
            partial.delete()
            onProgress("Alpine Linux rootfs installed and verified.")
            Result(true, "Alpine Linux ${AlpineRootfsManifest.VERSION} ARM64 rootfs installed. PRoot is still required to start Linux.", rootfs)
        } catch (error: Exception) {
            if (newRootActivated && rootfs.exists()) rootfs.deleteRecursively()
            if (previousRootMoved && backupRoot.exists() && !rootfs.exists()) {
                backupRoot.renameTo(rootfs)
            }
            stagedRoot.deleteRecursively()
            archive.delete()
            partial.delete()
            Result(false, error.message ?: error.javaClass.simpleName)
        }
    }

    private fun downloadArchive(destination: File, partial: File, onProgress: (String) -> Unit) {
        val connection = URL(AlpineRootfsManifest.ARCHIVE_URL).openConnection() as? HttpsURLConnection
            ?: throw IllegalStateException("Alpine download must use HTTPS.")
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.connect()

            val finalUrl = connection.url
            val finalHost = finalUrl.host.lowercase()
            if (finalUrl.protocol != "https" ||
                !(finalHost == "alpinelinux.org" || finalHost.endsWith(".alpinelinux.org"))) {
                throw IllegalStateException("Alpine download redirected to an untrusted host.")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("Alpine download failed with HTTP ${connection.responseCode}.")
            }
            val declaredLength = connection.contentLengthLong
            if (declaredLength > AlpineRootfsManifest.MAX_ARCHIVE_BYTES) {
                throw IllegalStateException("Alpine archive exceeds the download size limit.")
            }

            var received = 0L
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        received += count
                        if (received > AlpineRootfsManifest.MAX_ARCHIVE_BYTES) {
                            throw IllegalStateException("Alpine archive exceeded the download size limit.")
                        }
                        output.write(buffer, 0, count)
                        onProgress("Downloading Alpine rootfs… ${received / 1024} KB")
                    }
                    output.fd.sync()
                }
            }
            if (received <= 0L || (declaredLength >= 0L && received != declaredLength)) {
                throw IllegalStateException("Alpine archive download was incomplete.")
            }
            if (destination.exists() && !destination.delete()) {
                throw IllegalStateException("Could not replace the previous archive.")
            }
            if (!partial.renameTo(destination)) {
                throw IllegalStateException("Could not finalize the downloaded archive.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun validateRootfs(root: File): String? {
        if (!root.isDirectory || Files.isSymbolicLink(root.toPath())) {
            return "Extracted rootfs is not a safe directory."
        }
        val alpineRelease = resolveInside(root, "etc/alpine-release")
            ?: return "Alpine release marker is missing."
        if (!alpineRelease.isFile || alpineRelease.readText().trim() != AlpineRootfsManifest.VERSION) {
            return "Extracted distribution version does not match the pinned Alpine release."
        }

        val osRelease = resolveInside(root, "etc/os-release")
            ?: return "Alpine os-release file is missing."
        if (!osRelease.isFile || !osRelease.readText().contains("ID=alpine")) {
            return "Extracted rootfs does not identify itself as Alpine Linux."
        }

        val shell = resolveInside(root, "bin/sh")
            ?: return "Alpine shell is missing or resolves outside the rootfs."
        if (!shell.isFile) return "Alpine shell target is missing."

        val busybox = resolveInside(root, "bin/busybox")
            ?: return "Alpine BusyBox is missing or resolves outside the rootfs."
        if (!isAarch64Elf(busybox)) return "Alpine BusyBox is not a valid AArch64 ELF executable."

        val loader = resolveInside(root, "lib/ld-musl-aarch64.so.1")
            ?: return "The ARM64 musl dynamic loader is missing."
        if (!isAarch64Elf(loader)) return "The musl loader is not a valid AArch64 ELF executable."
        return null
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
                    header[6] == 1.toByte() &&
                    (header[18].toInt() and 0xff) == 183 &&
                    header[19].toInt() == 0
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveInside(root: File, relativePath: String): File? {
        if (relativePath.startsWith("/") || relativePath.contains('\\')) return null
        return try {
            val canonicalRoot = root.canonicalFile
            val candidate = File(canonicalRoot, relativePath).canonicalFile
            val prefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
            if (candidate.path.startsWith(prefix)) candidate else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isSafeChild(root: File, child: File): Boolean {
        return try {
            if (Files.isSymbolicLink(child.toPath())) return false
            val canonicalRoot = root.canonicalFile
            val canonicalChild = child.canonicalFile
            val prefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
            canonicalChild.path.startsWith(prefix)
        } catch (_: Exception) {
            false
        }
    }

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
}
