# Runtime integration decision

## Goal

Run selected, legally obtained Windows x86_64 games locally on ARM64 Android. NASAKI PC is the Android manager and device-specific integration layer; it is not a new implementation of Wine, a CPU translator, or a graphics driver.

## Upstream baseline

The practical reference architecture is the Android Winlator ecosystem, which combines Wine, Box64/Box86, a Linux userspace/root filesystem, and graphics translation components. Its source and licenses must be reviewed component by component before reuse. See:

- Winlator source: https://github.com/brunodev85/winlator
- Winlator WB64 source/readme: https://github.com/winebox64/winlator
- Box64 source and build notes: https://github.com/ptitSeb/box64
- Box64 compile guide: https://github.com/ptitSeb/box64/blob/main/docs/COMPILE.md

Box64's own compile notes distinguish ARM64 Linux/PRoot builds from native Termux builds, and explicitly describe native Termux as experimental and not suitable for running Linux binaries. Therefore, NASAKI PC must not download a random standalone Box64 binary and assume it can execute it directly under Android.

## Device-specific graphics constraint

The initial target is a Mali GPU, not Adreno. Do not bundle Turnip as the default driver: it is associated with Adreno. Winlator WB64 describes Vortek as experimental for processors incompatible with Turnip, but its published minimum requirements list Adreno 610 or newer. That is not proof that this exact Mali device is supported. Vulkan device/driver capabilities must be inspected and tested on the phone before choosing a graphics stack.

## Integration sequence

1. Record upstream source URL, exact release/commit, license, ABI, SHA-256, and required companion libraries for every runtime artifact.
2. Select a compatible Android runtime packaging approach. Prefer adapting a maintained Android integration (including its userspace/rootfs and process setup) over using Termux-native Box64 in isolation.
3. Build or obtain ARM64-compatible components in a reproducible pipeline. Do not place unverified binaries in the app.
4. Install into app-private storage using a manifest, checksum verification, temporary staging directory, and atomic activation.
5. Validate the runtime with a harmless executable and a small open-source Windows test application before adding game launching.
6. Validate Vulkan and graphics translation independently on the target Mali driver.
7. Add per-game launch profiles only after the runtime smoke tests pass.

## Current code boundary

RuntimeEngine.kt defines the interface between the Android UI and a future real runtime. UnavailableRuntimeEngine is intentionally the only provider until the actual runtime is integrated and verified. It never launches a process. This is an honest boundary, not a working emulator.

## Not in scope for the first runtime milestone

- Bypassing anti-cheat, DRM, or platform security controls.
- Promising compatibility for Valorant, Apex Legends, Overwatch, or Marvel Rivals.
- Automatic conversion of arbitrary closed-source Windows games into native Android games.
- Downloading executable runtime files without pinned versions, hashes, source, and license review.