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
            "RESEARCH REQUIRED",
            "Root filesystem, loader, libraries and process setup must match."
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
            "https://github.com/GunaCharanTeja/WinlatorMali",
            "EXPERIMENTAL / UNVERIFIED",
            "A community fork is a research lead, not proof of support for this exact phone."
        )
    )
}
