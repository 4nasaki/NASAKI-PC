package com.nasaki.pc

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.PosixFilePermission
import java.util.zip.GZIPInputStream

/**
 * Defensive TAR.GZ extractor for a fresh private staging directory.
 *
 * It deliberately supports only regular files, directories and safe relative
 * symbolic links. Hard links, devices, FIFOs, sparse files and extension
 * headers are rejected. Call only after the archive digest/signature is trusted.
 */
object SafeTarGzExtractor {
    data class Limits(
        val maxEntries: Int = 20_000,
        val maxExpandedBytes: Long = 512L * 1024L * 1024L,
        val maxSingleFileBytes: Long = 128L * 1024L * 1024L
    )

    data class Result(
        val success: Boolean,
        val entries: Int,
        val expandedBytes: Long,
        val detail: String
    )

    fun extract(archive: File, stagingRoot: File, limits: Limits = Limits()): Result {
        if (!archive.isFile) return failure("Archive does not exist.")
        if (limits.maxEntries <= 0 || limits.maxExpandedBytes <= 0L ||
            limits.maxSingleFileBytes <= 0L) return failure("Invalid extraction limits.")
        if (archive.length() <= 0L) return failure("Archive is empty.")

        return try {
            if (!stagingRoot.exists() && !stagingRoot.mkdirs()) {
                return failure("Could not create staging directory.")
            }
            if (!stagingRoot.isDirectory || Files.isSymbolicLink(stagingRoot.toPath())) {
                return failure("Staging path is not a safe directory.")
            }
            if (stagingRoot.list()?.isNotEmpty() == true) {
                return failure("Staging directory must be empty.")
            }

            val root = stagingRoot.canonicalFile
            var entries = 0
            var expanded = 0L
            val directoryModes = mutableListOf<Pair<File, Int>>()
            var sawEndMarker = false
            BufferedInputStream(GZIPInputStream(FileInputStream(archive))).use { input ->
                val header = ByteArray(BLOCK_SIZE)
                while (readBlock(input, header)) {
                    if (header.all { it.toInt() == 0 }) {
                        val secondEndBlock = ByteArray(BLOCK_SIZE)
                        if (!readBlock(input, secondEndBlock) || secondEndBlock.any { it.toInt() != 0 }) {
                            throw UnsafeArchive("TAR archive is missing its second end marker.")
                        }
                        val trailing = ByteArray(8192)
                        var trailingBytes = 0L
                        while (true) {
                            val count = input.read(trailing)
                            if (count < 0) break // Forces GZIPInputStream to validate its trailer/CRC.
                            trailingBytes += count
                            if (trailingBytes > 1024L * 1024L ||
                                trailing.take(count).any { it.toInt() != 0 }) {
                                throw UnsafeArchive("Unexpected data after TAR end markers.")
                            }
                        }
                        sawEndMarker = true
                        break
                    }
                    entries++
                    if (entries > limits.maxEntries) throw UnsafeArchive("Archive has too many entries.")

                    verifyHeaderChecksum(header)
                    val name = tarString(header, 0, 100)
                    val prefix = tarString(header, 345, 155)
                    val entryName = if (prefix.isBlank()) name else "$prefix/$name"
                    val type = header[156].toInt().toChar()
                    val mode = parseOctal(header, 100, 8).toInt()
                    val size = parseOctal(header, 124, 12)
                    val linkName = tarString(header, 157, 100)
                    if (size < 0L || size > limits.maxSingleFileBytes) {
                        throw UnsafeArchive("Entry size exceeds the allowed limit.")
                    }

                    // Common tar producers include the archive root as "./"; it maps to our fresh staging root.
                    if (entryName == "." || entryName == "./") {
                        if (type != '5' || size != 0L) throw UnsafeArchive("Invalid archive-root entry.")
                        continue
                    }
                    val target = RuntimeArtifactVerifier.resolveSafeEntry(root, entryName)
                        ?: throw UnsafeArchive("Unsafe archive path: $entryName")
                    ensureParentsAreSafe(root, target.parentFile)

                    when (type) {
                        '\u0000', '0' -> {
                            if (size > limits.maxExpandedBytes - expanded) {
                                throw UnsafeArchive("Expanded archive exceeds the allowed limit.")
                            }
                            if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                                throw UnsafeArchive("Archive entry would overwrite an existing path.")
                            }
                            target.parentFile?.let {
                                if (!it.exists() && !it.mkdirs()) throw UnsafeArchive("Could not create parent directory.")
                            }
                            FileOutputStreamCompat.create(target, input, size)
                            applyMode(target, mode)
                            expanded += size
                        }
                        '5' -> {
                            if (size != 0L) throw UnsafeArchive("Directory entry has a payload.")
                            if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                                !target.isDirectory) throw UnsafeArchive("Directory conflicts with an existing path.")
                            if (!target.exists() && !target.mkdirs()) throw UnsafeArchive("Could not create directory.")
                            directoryModes += target to mode
                        }
                        '2' -> {
                            if (size != 0L) throw UnsafeArchive("Symbolic link has an unexpected payload.")
                            val safeLinkTarget = RuntimeArtifactVerifier.resolveSafeSymlinkTarget(root, entryName, linkName)
                                ?: throw UnsafeArchive("Symbolic link target escapes the rootfs.")
                            if (Files.exists(target.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                                throw UnsafeArchive("Symbolic link would overwrite an existing path.")
                            }
                            Files.createSymbolicLink(target.toPath(), safeLinkTarget)
                        }
                        else -> throw UnsafeArchive("Unsupported TAR entry type: ${type.code}.")
                    }

                    val padding = (BLOCK_SIZE - (size % BLOCK_SIZE)).rem(BLOCK_SIZE)
                    // Regular file payload was consumed while writing; other accepted entries have no payload.
                    if (padding > 0L) skipFully(input, padding)
                }
            }
            if (!sawEndMarker) throw UnsafeArchive("TAR archive has no valid end markers.")
            // Apply directory modes last so read-only directories cannot block later entries.
            directoryModes.asReversed().forEach { (directory, mode) -> applyMode(directory, mode) }
            Result(true, entries, expanded, "Archive extracted into isolated staging.")
        } catch (error: Exception) {
            stagingRoot.deleteRecursively()
            failure(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun failure(detail: String) = Result(false, 0, 0L, detail)

    private fun readBlock(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val count = input.read(buffer, offset, buffer.size - offset)
            if (count < 0) {
                if (offset == 0) return false
                throw UnsafeArchive("Truncated TAR header.")
            }
            offset += count
        }
        return true
    }

    private fun verifyHeaderChecksum(header: ByteArray) {
        val expected = parseOctal(header, 148, 8)
        var actual = 0L
        header.forEachIndexed { index, byte ->
            actual += if (index in 148..155) 32L else (byte.toInt() and 0xff).toLong()
        }
        if (expected != actual) throw UnsafeArchive("TAR header checksum mismatch.")
    }

    private fun parseOctal(bytes: ByteArray, offset: Int, length: Int): Long {
        var result = 0L
        var found = false
        for (index in offset until offset + length) {
            val value = bytes[index].toInt() and 0xff
            if (value == 0 || value == 32) {
                if (found) break
                continue
            }
            if (value !in 48..55) throw UnsafeArchive("Unsupported TAR numeric encoding.")
            found = true
            result = Math.addExact(Math.multiplyExact(result, 8L), (value - 48).toLong())
        }
        return if (found) result else 0L
    }

    private fun tarString(bytes: ByteArray, offset: Int, length: Int): String {
        var end = offset
        while (end < offset + length && bytes[end].toInt() != 0) end++
        return String(bytes, offset, end - offset, Charsets.UTF_8)
    }

    private fun applyMode(file: File, mode: Int) {
        // Preserve the TAR's ordinary POSIX permission bits; ignore setuid/setgid/sticky.
        val permissions = mutableSetOf<PosixFilePermission>()
        if (mode and 0x100 != 0) permissions += PosixFilePermission.OWNER_READ
        if (mode and 0x80 != 0) permissions += PosixFilePermission.OWNER_WRITE
        if (mode and 0x40 != 0) permissions += PosixFilePermission.OWNER_EXECUTE
        if (mode and 0x20 != 0) permissions += PosixFilePermission.GROUP_READ
        if (mode and 0x10 != 0) permissions += PosixFilePermission.GROUP_WRITE
        if (mode and 0x08 != 0) permissions += PosixFilePermission.GROUP_EXECUTE
        if (mode and 0x04 != 0) permissions += PosixFilePermission.OTHERS_READ
        if (mode and 0x02 != 0) permissions += PosixFilePermission.OTHERS_WRITE
        if (mode and 0x01 != 0) permissions += PosixFilePermission.OTHERS_EXECUTE
        Files.setPosixFilePermissions(file.toPath(), permissions)
    }

    private fun ensureParentsAreSafe(root: File, parent: File?) {
        if (parent == null) throw UnsafeArchive("Archive entry has no parent.")
        val canonicalRoot = root.canonicalFile
        val canonicalParent = parent.canonicalFile
        val prefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separator
        if (canonicalParent.path != canonicalRoot.path && !canonicalParent.path.startsWith(prefix)) {
            throw UnsafeArchive("Archive parent escapes staging.")
        }
        var current: File? = parent
        while (current != null && current != root) {
            if (Files.isSymbolicLink(current.toPath())) {
                val resolved = current.canonicalFile
                if (resolved.path != canonicalRoot.path && !resolved.path.startsWith(prefix)) {
                    throw UnsafeArchive("Archive parent traverses an escaping symbolic link.")
                }
            }
            current = current.parentFile
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var remaining = count
        val buffer = ByteArray(8192)
        while (remaining > 0L) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) throw UnsafeArchive("Truncated TAR padding.")
            remaining -= read.toLong()
        }
    }

    private class UnsafeArchive(message: String) : Exception(message)

    private const val BLOCK_SIZE = 512
}

/** Streams exactly the declared file payload without buffering the archive in memory. */
private object FileOutputStreamCompat {
    fun create(destination: File, input: InputStream, size: Long) {
        java.io.FileOutputStream(destination).use { output ->
            val buffer = ByteArray(8192)
            var remaining = size
            while (remaining > 0L) {
                val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                if (count < 0) throw IllegalStateException("Truncated TAR file payload.")
                output.write(buffer, 0, count)
                remaining -= count.toLong()
            }
            output.fd.sync()
        }
    }
}
