package com.nasaki.pc

/**
 * Audited source metadata for the first PRoot build candidate.
 * These values describe source code, not an installable binary.
 */
object LinuxRuntimeManifest {
    const val PROOT_VERSION = "5.1.107.102"
    const val SOURCE_URL = "https://github.com/termux/proot/archive/v5.1.107.102.zip"
    const val SOURCE_SHA256 = "30d12a6e2cc4147123756ff58edea262d3083bbc238c12d0ab9b39e3d1c40852"
    const val LICENSE = "GPL-2.0"
    const val REQUIRED_DEPENDENCIES = "libandroid-shmem, libtalloc"
    const val BUILD_FLAG = "PROOT_WITH_LIBANDROID_SHMEM=true"

    fun isValid(): Boolean =
        PROOT_VERSION.isNotBlank() &&
            SOURCE_URL.startsWith("https://") &&
            SOURCE_SHA256.length == 64 &&
            SOURCE_SHA256.all { it in "0123456789abcdef" } &&
            LICENSE == "GPL-2.0"
}
