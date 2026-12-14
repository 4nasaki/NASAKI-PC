package com.nasaki.pc

/**
 * Audited integration targets. "Research required" is deliberate:
 * no binary is trusted until its exact release, ABI, license and hash are verified.
 */
data class RuntimeComponent(
    val name: String,
    val purpose: String,
    val source: String,
    val state: String,
    val deviceNote: String
)

object RuntimeComponentCatalog {
    val components = listOf(
        RuntimeComponent(
            "Wine",
            "Windows API compatibility",
            "https://www.winehq.org/",
            "RESEARCH REQUIRED",
            "Must be packaged with the selected Android runtime and matching userspace."
        ),
        RuntimeComponent(
            "Box64",
            "x86_64 userspace translation on ARM64",
            "https://github.com/ptitSeb/box64",
            "RESEARCH REQUIRED",
            "A generic Linux build is not automatically an Android-ready runtime."
        ),
        RuntimeComponent(
            "Linux userspace + PRoot",
            "Runtime filesystem and process environment",
            "https://proot-me.github.io/",
            "ARM64 BUILD VERIFIED / DEVICE TEST PENDING",
            "Alpine rootfs and PRoot packages are built and hash-pinned. The APK payload and actual POCO X8 Pro execution still need validation."
        ),
        RuntimeComponent(
            "Graphics translation",
            "Windows Direct3D to supported host graphics APIs",
            "https://github.com/doitsujin/dxvk",
            "DEVICE VALIDATION REQUIRED",
            "This phone uses Mali; Adreno-only Turnip packages must not be selected."
        ),
        RuntimeComponent(
            "Mali graphics path",
            "Vulkan/OpenGL bridge for Mali devices",
            "https://github.com/JimVulkan/mali-panvk",
            "PROMISING CANDIDATE / DEVICE UNVERIFIED",
            "PanVK kbase reports Mali-G720 testing on other devices; exact phone/kernel compatibility still requires validation."
        )
    )
}
