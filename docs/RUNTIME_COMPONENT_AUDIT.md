# Runtime component audit — December 2026

This is an audit list, not a download manifest. NASAKI PC must not download or execute a component merely because a URL exists.

## Integration targets

| Component | Role | Candidate source | Current decision |
|---|---|---|---|
| Wine | Windows API compatibility | https://www.winehq.org/ | Select an Android-compatible build and review its exact license/source |
| Box64 | x86_64-to-ARM64 translation | https://github.com/ptitSeb/box64 | Do not use a generic Linux/Termux binary as an Android runtime |
| PRoot + Alpine ARM64 userspace | Filesystem/process environment | https://proot-me.github.io/ and https://alpinelinux.org/ | ARM64 binaries, dependencies, hashes and Alpine archive signature verified in CI; on-device execution pending |
| DXVK | Direct3D 9/10/11 over Vulkan | https://github.com/doitsujin/dxvk | Only after host Vulkan validation |
| Mali graphics research | Alternative Android graphics path | https://github.com/GunaCharanTeja/WinlatorMali | Experimental community reference; not verified on this device |

## Device-specific decision

The target phone has a Mali GPU, not an Adreno GPU. Do not bundle Turnip as the default graphics driver. The WineBox64 project documents Adreno 610+ as its minimum GPU requirement, so its published baseline does not establish Mali compatibility. Its Vortek option is described as experimental.

A separate WinlatorMali community fork documents a Mali configuration path. This is a research lead only: it does not establish compatibility with this exact phone, Android build, GPU driver, or game.

## Required acceptance checks before any component becomes installable

1. Pin an exact upstream repository and release/commit.
2. Confirm redistribution and modification terms for the component and every bundled dependency.
3. Confirm Android ABI, libc/loader, minimum Android version, and required shared libraries.
4. Record the exact asset URL, byte size, and independently verified SHA-256.
5. Download to a staging directory; never execute an unverified partial file.
6. Verify the hash before extraction; reject path traversal, symlinks escaping the destination, duplicate paths, and oversized archives.
7. Activate atomically only after validation; retain rollback to the previous component.
8. Run a native smoke test, then a Wine/Box64 process test, then graphics tests on the actual phone.
9. Keep the launch engine disabled until every required test passes.

## Not approved yet

- Wine and Box64 binaries are not yet selected, packaged, or approved for installation.
- No Mali/Vulkan graphics backend has passed a device test.
- No Windows executable has been launched by NASAKI PC.
- PRoot and Alpine have passed CI artifact/extractor checks, but have not yet been installed and executed on the POCO X8 Pro.

## References

- Winlator WB64 project and its published GPU baseline: https://github.com/winebox64/winlator
- WinlatorMali community fork: https://github.com/GunaCharanTeja/WinlatorMali
- Box64 project: https://github.com/ptitSeb/box64
- DXVK project: https://github.com/doitsujin/dxvk
- PRoot project: https://proot-me.github.io/

These references describe upstream/community projects; they are not compatibility guarantees for NASAKI PC.
