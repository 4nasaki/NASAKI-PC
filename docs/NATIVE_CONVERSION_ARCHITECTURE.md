# NASAKI PC — Native Conversion Engine

## Goal
Build an Android-first platform that can run compatible Windows PC games locally and, where legally and technically possible, create native Android ports. This is not a promise that every PC game can be converted or that heavy games will run at full PC quality.

## Two execution paths

### Path A: Compatibility runtime
Use the original game files with an ARM64 Windows compatibility stack:
- Wine/Proton for Windows APIs.
- Box64 or FEX for x86-64 to ARM64 translation.
- DXVK for supported Direct3D 9/10/11 paths to Vulkan.
- VKD3D-Proton for supported Direct3D 12 paths, only after Vulkan capability validation.
- Per-game profiles for renderer, resolution, memory limits, controller mapping and environment.

This path does not convert the game into an Android APK. It runs the original game through compatibility layers.

### Path B: Native port / recompilation
For games with available source code, a permissive/open license, or a documented engine porting route:
- Identify engine, platform APIs, CPU architecture and graphics backend.
- Build or adapt the engine for Android ARM64 using Android NDK and CMake.
- Replace platform-specific APIs and input/audio/window handling.
- Port shaders and rendering paths to a GPU API supported by the target device.
- Package the native engine with the user's legally obtained game data where required by the game's license.

For suitable decompilation/recompilation projects, integrate their build output only when their licenses and project requirements allow it. This is per-game engineering, not universal automatic conversion.

## Conversion pipeline
1. Inspect game metadata and executable format without modifying original files.
2. Detect architecture, engine clues, imported libraries, graphics API and DRM/anti-cheat dependencies.
3. Produce a compatibility report and select Path A, Path B, or unsupported.
4. Create an isolated per-game workspace and preserve original files.
5. Generate a proposed profile or native-port scaffold.
6. Build and run automated smoke tests.
7. Measure frame time, memory, thermal throttling, crashes and graphics correctness.
8. Export an Android package only for a genuine native port; otherwise create a launcher profile for the compatibility runtime.

## Device constraints
Initial target: POCO X8 Pro, ARM64, MediaTek Dimensity 8500-Ultra, Mali-G720 MC8, 8 GB RAM.
Do not assume Qualcomm Turnip drivers work on Mali. Detect Vulkan instance/device extensions and actual physical-device properties at runtime. Select only a renderer/driver path verified for the device. Android feature flags alone are not proof that DXVK or VKD3D works.

## Non-goals and limits
- No guarantee that arbitrary AAA games can be converted.
- No bypassing DRM, license checks, anti-cheat, or online service protections.
- No redistribution of proprietary game binaries or assets.
- Native ports may require source code, engine-specific work, and publisher permission.
- Performance is bounded by the phone's CPU, GPU, memory bandwidth, cooling and battery.

## Milestones
1. Finish Android shell and device diagnostics.
2. Build a real Vulkan capability probe (instance, physical device, extensions, limits).
3. Establish a native ARM64 runtime packaging and process-launch strategy that complies with Android execution restrictions.
4. Integrate one upstream compatibility component at a time and validate on-device.
5. Add game inspection and compatibility-report UI.
6. Prove the pipeline with one small, legally distributable open-source PC game before attempting larger titles.
7. Add per-game native-port adapters only for engines/projects with a viable source or recompilation route.

## Definition of done for a game
A game is not marked supported merely because its executable starts. It must pass a repeatable launch test, reach interactive gameplay, render correctly, accept input, save/load where applicable, and sustain a documented performance/thermal test on the target phone.
