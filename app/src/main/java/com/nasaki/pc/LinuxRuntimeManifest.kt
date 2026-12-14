package com.nasaki.pc

/**
 * Audited source metadata for the first PRoot build candidate.
 * These values describe source code, not an installable binary.
 */
object LinuxRuntimeManifest {
    const val PROOT_VERSION = "5.1.107.105"
    const val SOURCE_URL = "https://github.com/termux/proot/archive/v5.1.107.102.zip"
    const val SOURCE_SHA256 = "d41ccba799f2998b19f13b89cf1bcc756cdd1f264f8d74f41fbf6bcf77990971"
    const val LICENSE = "GPL-2.0"
    const val REQUIRED_DEPENDENCIES = "libandroid-shmem, libtalloc"
    const val BUILD_FLAG = "PROOT_WITH_LIBANDROID_SHMEM=true"
    const val LOADER_OVERRIDE_ENV = "PROOT_LOADER"
    const val LIBRARY_PATH_ENV = "LD_LIBRARY_PATH"
    const val BUILDER_IMAGE_DIGEST = "sha256:670ab362bcc1d35872370544e2df3d413fb227c9ac15bbb28caa88eb65938dd8"

    fun isValid(): Boolean =
        PROOT_VERSION.isNotBlank() &&
            SOURCE_URL.startsWith("https://") &&
            SOURCE_SHA256.length == 64 &&
            SOURCE_SHA256.all { it in "0123456789abcdef" } &&
            LICENSE == "GPL-2.0"
}
