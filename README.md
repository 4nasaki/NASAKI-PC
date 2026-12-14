# NASAKI PC

NASAKI PC is evolving into NASAKI OS: a local-first Android-hosted desktop environment that lets a phone act like a compact PC while keeping Android underneath. The project also explores on-device execution of selected desktop PC games, not cloud streaming.

## Project status

Early development. The app has a Compose UI, an early NASAKI desktop shell preview, device diagnostics, a local maps/mods inbox, a runtime center, and a native Vulkan hardware probe. It is **not yet a working Windows-game emulator**. No Windows game has been demonstrated running in NASAKI PC.

## Target device profile

Initial target: ARM64 Android phone with a Mali-G720-class GPU and 8 GB RAM. Actual support depends on Android version, graphics drivers, available memory, thermal limits, and each game's requirements.

## Planned architecture

- **Android app:** Kotlin and Jetpack Compose.
- **Compatibility:** investigate Wine for Windows API compatibility.
- **CPU translation:** investigate Box64 and related projects for x86_64-to-ARM64 translation, subject to Android integration and licensing.
- **Graphics:** native Vulkan probe now queries the Android Vulkan loader and physical device. Evaluate Mali Vulkan implementations and translation layers such as DXVK only after inspecting real device capabilities. Do not assume Adreno-only drivers such as Turnip work on Mali.
- **Game conversion:** investigate native ports/recompilation only where source code, engine tooling, and licenses permit it. A universal automatic conversion of arbitrary closed-source games is not realistic.
- **Maps & mods:** local content inbox now; future game-specific adapters, safe package inspection, install previews, backups, rollback, and trusted catalogs.

## Current app features

- NASAKI OS desktop shell preview with a desktop-style home workspace, app tiles, Start panel, and taskbar-like bottom bar. This is an app-level desktop environment, not a replacement Android OS or system-wide desktop mode yet.\n- Android device diagnostics (ABI, CPU cores, RAM, and Android-reported graphics feature flags).
- Native Vulkan probe (physical device name/vendor/device IDs, driver-reported Vulkan API version, raw driver version, extensions, queue families, and device-local memory heaps).
- Local Maps & Mods inbox: imports ZIP, PAK, PK3, WAD, BSP, MAP, and 7Z files into app-private storage.
- Runtime center: checks ARM64 support, reports RAM and available app-storage volume, prepares private workspace folders, checks expected runtime files, and displays audited component targets and their current verification state.
- Runtime engine boundary: a safe unavailable-engine implementation prevents false launch claims until verified binaries and Android process integration exist.
- Runtime checks are preliminary file-presence checks, not proof that a runtime binary is compatible or can launch a game.
- Imported mod files are stored only. Automatic extraction and game installation are not implemented yet.

See [Maps & Mods architecture](docs/MAPS_AND_MODS_DESIGN.md), [Native conversion architecture](docs/NATIVE_CONVERSION_ARCHITECTURE.md), [Runtime integration plan](docs/RUNTIME_INTEGRATION.md), [Runtime component audit](docs/RUNTIME_COMPONENT_AUDIT.md), and [NASAKI Graphics Bridge plan](docs/NASAKI_GRAPHICS_BRIDGE.md).

## Development principles

1. Run locally on the phone; no cloud game streaming.
2. Prefer established open-source projects over writing compatibility layers from scratch.
3. Verify upstream support, Android/ARM64 compatibility, and licenses before integrating dependencies.
4. Test with small, legally obtained games and demos before attempting demanding commercial titles.
5. Never silently modify game files; use per-game adapters, backups, and rollback.
6. Clearly report unsupported games, crashes, driver limitations, and performance constraints.

## Roadmap

- [x] Create the Android application skeleton.\n- [x] Add the first NASAKI OS desktop shell preview inside the Android app.\n- [ ] Add resizable multi-window app surfaces and keyboard/mouse navigation.\n- [ ] Add a desktop launcher and app shortcuts using supported Android APIs.\n- [ ] Evaluate external-display and Android desktop-mode integration on supported devices.
- [x] Add basic device diagnostics.
- [x] Add a local maps/mods file inbox.
- [x] Document safe game-specific mod installation architecture.
- [x] Add local runtime workspace preparation and preliminary component checks.
- [x] Define a safe runtime-engine interface and document the Android integration decision.
- [x] Add an audited runtime component catalog; keep unverified binaries non-installable.
- [x] Define the NASAKI Graphics Bridge architecture and Mali validation milestones.
- [x] Implement a native Vulkan physical-device probe.
- [ ] Run the probe on the target POCO phone and inspect the actual driver report.
- [ ] Check PanVK compatibility against the phone's exact kernel and vendor driver stack.
- [ ] Integrate a maintained Android Wine/Box64 userspace and process setup.
- [ ] Validate graphics translation on the target Mali GPU.
- [ ] Add a game registry and per-game launch profiles.
- [ ] Add safe ZIP inspection and package manifests.
- [ ] Implement a first game-specific map/mod adapter for a compatible open-source game.
- [ ] Establish a compatibility test suite.

## Important limitations

The Vulkan probe reports what the device exposes; it does not prove DXVK, Wine, Box64, or any Windows game will work. Not every Windows game can run on Android. Anti-cheat, DRM, unsupported CPU instructions, graphics APIs, drivers, memory use, and thermal throttling can prevent a game from launching or running acceptably. Map/mod support does not make an otherwise unsupported game compatible.
