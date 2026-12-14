package com.nasaki.pc

/**
 * Pinned metadata for the Alpine ARM64 minirootfs candidate.
 *
 * The checksum is intentionally not embedded until it can be independently
 * verified and pinned. Therefore this manifest is informational and cannot
 * authorize installation by itself.
 */
object AlpineRootfsManifest {
    const val DISTRIBUTION = "Alpine Linux"
    const val VERSION = "3.25.0"
    const val ARCHITECTURE = "aarch64"
    const val ARCHIVE_NAME = "alpine-minirootfs-3.25.0-aarch64.tar.gz"
    const val BASE_URL = "https://dl-cdn.alpinelinux.org/alpine/latest-stable/releases/aarch64/"
    const val ARCHIVE_URL = BASE_URL + ARCHIVE_NAME
    const val SHA256_URL = ARCHIVE_URL + ".sha256"
    const val SIGNATURE_URL = ARCHIVE_URL + ".asc"
    const val MAX_ARCHIVE_BYTES = 32L * 1024L * 1024L

    // Empty until the official digest and signing key are independently pinned.
    const val PINNED_SHA256 = ""

    fun metadataIsValid(): Boolean =
        VERSION.isNotBlank() &&
            ARCHITECTURE == "aarch64" &&
            ARCHIVE_URL.startsWith("https://") &&
            SHA256_URL == ARCHIVE_URL + ".sha256" &&
            SIGNATURE_URL == ARCHIVE_URL + ".asc" &&
            MAX_ARCHIVE_BYTES >= 4L * 1024L * 1024L &&
            MAX_ARCHIVE_BYTES <= 64L * 1024L * 1024L

    fun isInstallable(): Boolean =
        metadataIsValid() &&
            PINNED_SHA256.length == 64 &&
            PINNED_SHA256.all { it in "0123456789abcdef" }
}
