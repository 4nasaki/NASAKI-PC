package com.nasaki.pc

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files

/**
 * Runs against the authenticated Alpine release archive in the dedicated
 * GitHub Actions verification workflow. Ordinary app CI skips without the env var.
 */
class AlpineRootfsArchiveIntegrationTest {
    @Test
    fun extractsAndValidatesTheAuthenticatedAlpineArm64Archive() {
        val archivePath = System.getenv("ALPINE_ROOTFS_ARCHIVE")
        assumeNotNull("Set ALPINE_ROOTFS_ARCHIVE to run the real-rootfs integration test.", archivePath)
        val archive = File(archivePath!!)
        assertTrue("Authenticated Alpine archive is missing.", archive.isFile)

        val staging = Files.createTempDirectory("nasaki-alpine-integration").toFile()
        staging.delete()
        try {
            val result = SafeTarGzExtractor.extract(archive, staging)
            assertTrue(result.detail, result.success)
            assertTrue("Unexpected TAR entry count: ${result.entries}", result.entries in 500..600)

            assertTrue(File(staging, "etc/alpine-release").readText().trim() == "3.25.0")
            assertTrue(File(staging, "etc/os-release").readText().contains("ID=alpine"))
            assertTrue(File(staging, "bin/sh").isFile)
            assertTrue(isAarch64Elf(File(staging, "bin/busybox").canonicalFile))
            assertTrue(isAarch64Elf(File(staging, "bin/sh").canonicalFile))
            assertTrue(isAarch64Elf(File(staging, "lib/ld-musl-aarch64.so.1").canonicalFile))
        } finally {
            staging.deleteRecursively()
        }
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
}
