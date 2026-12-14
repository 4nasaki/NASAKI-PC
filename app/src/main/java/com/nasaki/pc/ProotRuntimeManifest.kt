package com.nasaki.pc

/**
 * SHA-256 pins for the audited Termux-built PRoot ARM64 runtime payload.
 * The loader is shipped in jniLibs so Android extracts it to nativeLibraryDir.
 */
object ProotRuntimeManifest {
    const val VERSION = "5.1.107.105"
    const val ARCHITECTURE = "aarch64"
    const val RECIPE_COMMIT = "d9f0edd5ac1fd77d9f4c22317ce4bf7d8d4e61fa"
    const val BUILDER_IMAGE_DIGEST = "sha256:670ab362bcc1d35872370544e2df3d413fb227c9ac15bbb28caa88eb65938dd8"

    const val PROOT_SHA256 = "cc40ca2e090178eee6a5a2fa59105cf394e8c83230315abc8aa2aacc56136826"
    const val LOADER_SHA256 = "1da54355333cca3fb6ee10e3b82a24df24fb230c99241ce83809bf9e240609b5"
    const val SHMEM_SHA256 = "a7622b6fccf3305e597c3b83b3fea2f96efc4d16d6ceb7f00717e240517acbbf"
    const val TALLOC_SHA256 = "742b438c4d09e276985a61d44164c9de207b6d8cc268f3018cb3001961bcb309"

    fun isValid(): Boolean =
        VERSION == "5.1.107.105" &&
            ARCHITECTURE == "aarch64" &&
            listOf(PROOT_SHA256, LOADER_SHA256, SHMEM_SHA256, TALLOC_SHA256).all { hash ->
                hash.length == 64 && hash.all { it in "0123456789abcdef" }
            }
}
