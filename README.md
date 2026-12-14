# NASAKI PC

NASAKI PC is an experimental, local-first Android application project exploring compatibility layers for running selected desktop PC games on Android devices.

## Project status

Early development. The repository contains an Android UI skeleton and a basic device diagnostics screen. It is **not yet a working Windows-game emulator**, and game compatibility has not been demonstrated.

## Target device profile

Initial development target: Android phone with an ARM64 CPU, Mali-class GPU, and 8 GB RAM. Actual support depends on Android version, graphics-driver capabilities, available memory, thermal limits, and each game's requirements.

## Planned architecture

- **Android app:** Kotlin and Jetpack Compose for the interface, library, settings, and runtime controls.
- **Compatibility layer:** investigate Wine for Windows API compatibility.
- **CPU translation:** investigate Box64/related components for x86_64-to-ARM64 translation, subject to licensing and Android integration feasibility.
- **Graphics:** evaluate Vulkan support and compatible translation layers such as DXVK. Do not assume Adreno-only drivers such as Turnip work on Mali.
- **Runtime management:** per-game profiles, configurable containers/prefixes, logs, and safe storage management.

## Development principles

1. Run locally on the phone; no cloud game streaming is part of the design.
2. Prefer established open-source projects over writing compatibility layers from scratch.
3. Verify licenses and upstream Android/ARM64 support before integrating dependencies.
4. Test with small, legally obtained games and demos before attempting demanding commercial titles.
5. Clearly report unsupported games, crashes, driver limitations, and performance constraints.

## Roadmap

- [x] Create the initial Android application skeleton.
- [x] Add an on-device diagnostics screen for Android version, ABI, CPU cores, RAM, and Android-reported Vulkan feature flags.
- [ ] Read actual Vulkan device/driver properties and validate graphics API support on target hardware.
- [ ] Research and prototype Wine/Box64 integration on Android.
- [ ] Validate Vulkan graphics translation on the target Mali GPU.
- [ ] Add per-game configuration and launch management.
- [ ] Establish a compatibility test suite.

## Important limitations

Not every Windows game can run on Android. Anti-cheat, DRM, unsupported CPU instructions, graphics APIs, drivers, memory use, and thermal throttling can prevent a game from launching or running acceptably.
