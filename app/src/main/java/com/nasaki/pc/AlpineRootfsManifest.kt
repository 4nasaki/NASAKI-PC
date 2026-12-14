package com.nasaki.pc

/**
 * Pinned metadata for the Alpine ARM64 minirootfs candidate.
 *
 * The archive digest is authenticated by Alpine's pinned release signing key.
 * Installation is enabled only after the safe extractor and Android installer
 * are included in the app build; device-level validation is still required.
 */
object AlpineRootfsManifest {
    const val DISTRIBUTION = "Alpine Linux"
    const val VERSION = "3.25.0"
    const val ARCHITECTURE = "aarch64"
    const val ARCHIVE_NAME = "alpine-minirootfs-3.25.0-aarch64.tar.gz"
    const val BASE_URL = "https://dl-cdn.alpinelinux.org/alpine/v3.25/releases/aarch64/"
    const val ARCHIVE_URL = BASE_URL + ARCHIVE_NAME
    const val SHA256_URL = ARCHIVE_URL + ".sha256"
    const val SIGNATURE_URL = ARCHIVE_URL + ".asc"
    const val MAX_ARCHIVE_BYTES = 32L * 1024L * 1024L

    // Published by Alpine's official downloads page; the verification workflow checks this exact fingerprint.
    const val SIGNING_KEY_FINGERPRINT = "0482D84022F52DF1C4E7CD43293ACD0907D9495A"
    const val SIGNING_KEY_SOURCE_COMMIT = "2682f6a7441fe2b549f19d5453e9f8c785305bc2"

    // Authenticated in GitHub Actions against the pinned Alpine release signing key.
    const val PINNED_SHA256 = "d5b86450b26f7c28fd3a9384615e5b7054d1fb16addcabd8444478598dfb7672"
    const val INSTALLER_READY = true

    fun metadataIsValid(): Boolean =
        VERSION.isNotBlank() &&
            ARCHITECTURE == "aarch64" &&
            ARCHIVE_URL.startsWith("https://") &&
            SHA256_URL == ARCHIVE_URL + ".sha256" &&
            SIGNATURE_URL == ARCHIVE_URL + ".asc" &&
            SIGNING_KEY_FINGERPRINT.length == 40 &&
            SIGNING_KEY_FINGERPRINT.all { it in "0123456789ABCDEF" } &&
            MAX_ARCHIVE_BYTES >= 4L * 1024L * 1024L &&
            MAX_ARCHIVE_BYTES <= 64L * 1024L * 1024L

    fun artifactTrustIsValid(): Boolean =
        metadataIsValid() &&
            PINNED_SHA256.length == 64 &&
            PINNED_SHA256.all { it in "0123456789abcdef" }

    fun isInstallable(): Boolean = artifactTrustIsValid() && INSTALLER_READY
}
