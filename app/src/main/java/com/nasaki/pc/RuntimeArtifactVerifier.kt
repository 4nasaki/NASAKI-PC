package com.nasaki.pc

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Integrity and path-safety primitives for future offline runtime installers.
 * This class does not download, extract, or execute an artifact.
 */
object RuntimeArtifactVerifier {
    data class Verification(
        val valid: Boolean,
        val actualSha256: String?,
        val detail: String
    )

    fun verifySha256(file: File, expectedSha256: String, maxBytes: Long): Verification {
        if (!file.isFile) return Verification(false, null, "Artifact file does not exist.")
        if (expectedSha256.length != 64 || expectedSha256.any { it !in "0123456789abcdefABCDEF" }) {
            return Verification(false, null, "Expected SHA-256 must contain exactly 64 hexadecimal characters.")
        }
        if (maxBytes <= 0L || file.length() > maxBytes) {
            return Verification(false, null, "Artifact exceeds the allowed size.")
        }

        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) {
                        return Verification(false, null, "Artifact exceeded the allowed size while reading.")
                    }
                    digest.update(buffer, 0, count)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            val valid = MessageDigest.isEqual(
                actual.toByteArray(Charsets.US_ASCII),
                expectedSha256.lowercase().toByteArray(Charsets.US_ASCII)
            )
            Verification(
                valid,
                actual,
                if (valid) "SHA-256 verified." else "SHA-256 mismatch; artifact must not be installed."
            )
        } catch (error: Exception) {
            Verification(false, null, "Could not verify artifact: ${error.javaClass.simpleName}.")
        }
    }

    /**
     * Resolve an archive entry under a staging root. Reject absolute paths,
     * parent traversal, empty paths, and platform separator ambiguity.
     */
    fun resolveSafeEntry(stagingRoot: File, entryName: String): File? {
        if (entryName.isBlank() || entryName.startsWith("/") || entryName.startsWith("\\")) return null
        if (entryName.contains('\\')) return null

        var normalized = entryName.removeSuffix("/")
        // TAR archives commonly prefix every path with "./"; remove only leading occurrences.
        while (normalized.startsWith("./")) normalized = normalized.removePrefix("./")
        if (normalized.isBlank()) return null
        val segments = normalized.split('/')
        if (segments.any { it.isEmpty() || it == "." || it == ".." }) return null

        return try {
            val root = stagingRoot.canonicalFile
            val target = File(root, normalized).canonicalFile
            val rootPrefix = root.path.trimEnd(File.separatorChar) + File.separator
            if (target.path.startsWith(rootPrefix)) target else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolve a TAR symlink target as a path inside the staged rootfs.
     * Absolute Linux paths are rewritten to relative links so they cannot point
     * at the Android host filesystem when created outside a chroot.
     */
    fun resolveSafeSymlinkTarget(stagingRoot: File, entryPath: String, linkTarget: String): java.nio.file.Path? {
        if (entryPath.isBlank() || linkTarget.isBlank() || linkTarget.contains('\\\\')) return null
        return try {
            val root = stagingRoot.canonicalFile
            val safeEntry = resolveSafeEntry(root, entryPath) ?: return null
            val parent = safeEntry.parentFile ?: return null
            val resolved = if (linkTarget.startsWith("/")) {
                if (linkTarget.startsWith("//")) return null
                File(root, linkTarget.removePrefix("/")).canonicalFile
            } else {
                if (linkTarget.split('/').any { it.isEmpty() || it == "." }) return null
                File(parent, linkTarget).canonicalFile
            }
            val prefix = root.path.trimEnd(File.separatorChar) + File.separator
            if (resolved.path != root.path && !resolved.path.startsWith(prefix)) return null
            if (linkTarget.startsWith("/")) {
                parent.toPath().relativize(resolved.toPath())
            } else {
                java.nio.file.Paths.get(linkTarget)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Reject symlink targets that could escape the staging directory. */
    fun isSafeSymlinkTarget(stagingRoot: File, entryPath: String, linkTarget: String): Boolean =
        resolveSafeSymlinkTarget(stagingRoot, entryPath, linkTarget) != null
}}
