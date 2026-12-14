package com.nasaki.pc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class SafeTarGzExtractorTest {
    @Test
    fun extractsRegularFilesAndDirectoriesIntoFreshStaging() {
        val archive = createTarGz(listOf(
            Entry("./", '5'),
            Entry("etc/", '5'),
            Entry("etc/os-release", '0', "NAME=Alpine\n".toByteArray()),
            Entry("usr/bin/nasaki-test", '0', byteArrayOf(1, 2, 3), mode = 493)
        ))
        val staging = Files.createTempDirectory("nasaki-rootfs").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertTrue(result.detail, result.success)
            assertEquals("NAME=Alpine\n", File(staging, "etc/os-release").readText())
            assertTrue(File(staging, "etc").isDirectory)
            assertTrue(File(staging, "usr/bin/nasaki-test").canExecute())
            assertEquals(4, result.entries)
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    @Test
    fun rewritesAbsoluteLinuxSymlinkWithoutLeavingStagingRoot() {
        val archive = createTarGz(listOf(
            Entry("bin/", '5'),
            Entry("bin/busybox", '0', byteArrayOf(1, 2, 3)),
            Entry("usr/", '5'),
            Entry("usr/bin/", '5'),
            Entry("usr/bin/yes", '2', link = "/bin/busybox")
        ))
        val staging = Files.createTempDirectory("nasaki-rootfs-absolute-link").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertTrue(result.detail, result.success)
            val storedTarget = Files.readSymbolicLink(File(staging, "usr/bin/yes").toPath()).toString()
            assertEquals("../../bin/busybox", storedTarget)
            assertEquals(File(staging, "bin/busybox").canonicalFile, File(staging, "usr/bin/yes").canonicalFile)
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    @Test
    fun rejectsTraversalAndRemovesPartialStaging() {
        val archive = createTarGz(listOf(Entry("../escape", '0', byteArrayOf(1))))
        val staging = Files.createTempDirectory("nasaki-rootfs-bad").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertFalse(result.success)
            assertFalse(staging.exists())
            assertFalse(File(staging.parentFile, "escape").exists())
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    @Test
    fun rejectsHardLinksAndUnsupportedTarTypes() {
        val archive = createTarGz(listOf(Entry("etc/passwd-link", '1', link = "etc/passwd")))
        val staging = Files.createTempDirectory("nasaki-rootfs-link").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertFalse(result.success)
            assertFalse(staging.exists())
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    @Test
    fun rejectsArchiveWithoutBothTarEndMarkers() {
        val archive = createTarGz(listOf(Entry("etc/os-release", '0', "NAME=Alpine".toByteArray())), includeEndMarkers = false)
        val staging = Files.createTempDirectory("nasaki-rootfs-no-end").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertFalse(result.success)
            assertFalse(staging.exists())
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    @Test
    fun enforcesExpandedSizeLimit() {
        val archive = createTarGz(listOf(Entry("large.bin", '0', ByteArray(1024))))
        val staging = Files.createTempDirectory("nasaki-rootfs-limit").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(
                archive,
                staging,
                SafeTarGzExtractor.Limits(maxExpandedBytes = 100L)
            )
            assertFalse(result.success)
            assertFalse(staging.exists())
        } finally {
            archive.delete()
            staging.deleteRecursively()
        }
    }

    private data class Entry(
        val name: String,
        val type: Char,
        val payload: ByteArray = byteArrayOf(),
        val link: String = "",
        val mode: Int = if (type == '5') 493 else 420
    )

    private fun createTarGz(entries: List<Entry>, includeEndMarkers: Boolean = true): File {
        val tar = ByteArrayOutputStream()
        entries.forEach { entry ->
            val header = ByteArray(512)
            putString(header, 0, 100, entry.name)
            putOctal(header, 100, 8, entry.mode.toLong())
            putOctal(header, 108, 8, 0)
            putOctal(header, 116, 8, 0)
            putOctal(header, 124, 12, entry.payload.size.toLong())
            putOctal(header, 136, 12, 0)
            for (i in 148 until 156) header[i] = 32
            header[156] = entry.type.code.toByte()
            putString(header, 157, 100, entry.link)
            putString(header, 257, 6, "ustar")
            header[262] = 0
            putString(header, 263, 2, "00")
            val checksum = header.sumOf { it.toInt() and 0xff }
            putOctal(header, 148, 8, checksum.toLong())
            tar.write(header)
            tar.write(entry.payload)
            val padding = (512 - entry.payload.size % 512) % 512
            if (padding > 0) tar.write(ByteArray(padding))
        }
        if (includeEndMarkers) tar.write(ByteArray(1024))
        val file = File.createTempFile("nasaki-test", ".tar.gz")
        GZIPOutputStream(file.outputStream()).use { it.write(tar.toByteArray()) }
        return file
    }

    private fun putString(target: ByteArray, offset: Int, length: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size <= length)
        System.arraycopy(bytes, 0, target, offset, bytes.size)
    }

    private fun putOctal(target: ByteArray, offset: Int, length: Int, value: Long) {
        val text = value.toString(8).padStart(length - 1, '0') + "\u0000"
        putString(target, offset, length, text)
    }
}
