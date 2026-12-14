package com.nasaki.pc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class RuntimeArtifactVerifierTest {
    @Test
    fun resolvesOnlyEntriesInsideStagingRoot() {
        val root = Files.createTempDirectory("nasaki-stage").toFile()
        try {
            assertNotNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "usr/bin/sh"))
            assertNotNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "./usr/bin/sh"))
            assertNotNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "./tmp/"))
            assertNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "../outside"))
            assertNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "/etc/passwd"))
            assertNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "usr\\bin\\sh"))
            assertNull(RuntimeArtifactVerifier.resolveSafeEntry(root, "usr//bin"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsSymlinkTargetsThatEscapeStagingRoot() {
        val root = Files.createTempDirectory("nasaki-links").toFile()
        try {
            assertTrue(RuntimeArtifactVerifier.isSafeSymlinkTarget(root, "usr/bin/sh", "../lib/sh"))
            val absoluteLinuxTarget = RuntimeArtifactVerifier.resolveSafeSymlinkTarget(root, "usr/bin/yes", "/bin/busybox")
            assertEquals("../../bin/busybox", absoluteLinuxTarget.toString())
            assertNull(RuntimeArtifactVerifier.resolveSafeSymlinkTarget(root, "usr/bin/escape", "/../../outside"))
            assertFalse(RuntimeArtifactVerifier.isSafeSymlinkTarget(root, "usr/bin/sh", "../../../../outside"))
            assertTrue(RuntimeArtifactVerifier.isSafeSymlinkTarget(root, "usr/bin/sh", "/etc/passwd"))
            assertFalse(RuntimeArtifactVerifier.isSafeSymlinkTarget(root, "usr/bin/sh", "..\\..\\outside"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun verifiesSha256AndEnforcesSizeLimit() {
        val file = File.createTempFile("nasaki-check", ".bin")
        try {
            file.writeText("abc")
            val valid = RuntimeArtifactVerifier.verifySha256(
                file,
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                3L
            )
            assertTrue(valid.valid)
            assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", valid.actualSha256)

            val oversized = RuntimeArtifactVerifier.verifySha256(file, valid.actualSha256!!, 2L)
            assertFalse(oversized.valid)
        } finally {
            file.delete()
        }
    }
    @Test
    fun prootArm64RuntimeHashesArePinned() {
        assertTrue(ProotRuntimeManifest.isValid())
        assertEquals("5.1.107.105", ProotRuntimeManifest.VERSION)
        assertEquals("aarch64", ProotRuntimeManifest.ARCHITECTURE)
        assertEquals(64, ProotRuntimeManifest.PROOT_SHA256.length)
        assertEquals(64, ProotRuntimeManifest.LOADER_SHA256.length)
        assertEquals(64, ProotRuntimeManifest.SHMEM_SHA256.length)
        assertEquals(64, ProotRuntimeManifest.TALLOC_SHA256.length)
    }

    @Test
    fun alpineRootfsDigestIsAuthenticatedAndInstallerIsAvailable() {
        assertTrue(AlpineRootfsManifest.metadataIsValid())
        assertTrue(AlpineRootfsManifest.artifactTrustIsValid())
        assertEquals("3.25.0", AlpineRootfsManifest.VERSION)
        assertEquals("aarch64", AlpineRootfsManifest.ARCHITECTURE)
        assertEquals("d5b86450b26f7c28fd3a9384615e5b7054d1fb16addcabd8444478598dfb7672", AlpineRootfsManifest.PINNED_SHA256)
        assertTrue(AlpineRootfsManifest.isInstallable())
    }

}
