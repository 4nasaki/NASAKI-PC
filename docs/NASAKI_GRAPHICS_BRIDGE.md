# NASAKI Graphics Bridge — engineering plan

## Goal

Build a NASAKI-owned Android graphics integration and validation layer for local Windows-game execution. The first target is the phone's Mali-G720 MC8 GPU. The project must distinguish a launcher/integration layer from an actual GPU driver.

## Important distinction

We should not claim to write a complete GPU driver from scratch as the first milestone. A Vulkan driver must implement a large API surface, shader compilation, memory management, synchronization, formats, and kernel-driver communication. Replacing the vendor kernel driver is outside the initial scope.

The practical approach is:

1. Build NASAKI's own graphics capability probe and backend-selection layer.
2. Integrate a compatible open-source Mali Vulkan implementation where licensing and device validation permit.
3. Add DXVK/Wine compatibility profiles based on measured Vulkan capabilities.
4. If needed, contribute fixes or maintain a NASAKI fork/patch set of the open-source driver. Keep upstream attribution and license notices.
5. Only consider a new driver implementation if the existing Mesa/PanVK route proves technically unsuitable and there is a clearly scoped API subset.

## Target hardware

Initial target profile: ARM64 Android, MediaTek Dimensity 8500-Ultra, Mali-G720 MC8, 8 GB RAM. The exact device model, Android build, Mali kernel driver version, Vulkan ICD, and Vulkan extension list must be collected from the actual phone before selecting a binary.

A community PanVK-on-kbase project reports testing on Mali-G720 devices, including devices using a MediaTek Dimensity 9300+ platform. This is encouraging evidence for the GPU family, not proof for this phone or its different SoC/kernel build.

## Candidate upstream technology

- Mesa PanVK / Panfrost: open-source Vulkan implementation for supported Mali generations.
- PanVK kbase Android ports: adapt PanVK to communicate with the proprietary Mali kbase kernel interface on stock Android.
- DXVK: Direct3D 9/10/11 translation to Vulkan; it requires the Vulkan features and extensions needed by the chosen DXVK version.
- Wine: Windows API compatibility. It is not a graphics driver.

References:
- Mesa Panfrost/PanVK docs: https://docs.mesa3d.org/drivers/panfrost.html
- Mesa Android build notes: https://docs.mesa3d.org/android.html
- PanVK kbase port and device matrix: https://github.com/JimVulkan/mali-panvk
- DXVK project: https://github.com/doitsujin/dxvk

## Implementation milestones

### G0 — Read-only device probe
Collect from Android/native Vulkan APIs:
- GPU deviceName, vendorID, deviceID, driverName, driverInfo, API version.
- Vulkan instance/device extensions and feature structs.
- Queue families, memory heaps/types, limits, formats and required BCn texture support.
- Android build fingerprint, ABI, kernel release, and accessible Mali device-node information where permitted.
- Preserve the system driver as the default and do not request root.

### G1 — Backend capability model
Define a typed capability report and a compatibility matrix. A backend is eligible only if all required extensions/features are present. "Vulkan available" alone must never mean "DXVK compatible".

### G2 — Driver package handling
Support only explicitly selected Android driver packages. Verify manifest, ABI, architecture profile, source commit, license notices, file size, and SHA-256. Install to app-private staging, validate, and allow rollback. Never overwrite system driver files.

### G3 — Graphics smoke tests
Run native Vulkan tests first: instance/device creation, shader compilation, buffer/image allocation, synchronization, render-to-texture, BCn formats, and device-loss recovery. Save local logs and test results.

### G4 — DXVK compatibility tests
Select DXVK version only after matching its documented Vulkan requirements. Test small legal Direct3D 9/10/11 samples before a complete game. D3D12/VKD3D is a separate later milestone.

### G5 — NASAKI maintained fork (if justified)
If testing finds reproducible Mali-G720-specific defects, create a narrowly scoped patch series on top of the selected Mesa/PanVK upstream. Add regression tests and keep a clean upstream rebase path. Do not fork the entire driver without a concrete technical need.

## Safety and support policy

- No root requirement in the initial design.
- No modification of the phone's system partitions or vendor driver.
- Never label a backend "supported" until a test run on this exact device succeeds.
- Keep the stock Vulkan driver as a fallback.
- Driver crashes, device loss, overheating, and memory pressure must be logged and surfaced.
- Anti-cheat/DRM and game compatibility are independent of graphics support.

## Current status

Planning only. NASAKI has not yet queried Vulkan physical-device properties on the phone, packaged a custom driver, run a Vulkan conformance suite, or launched a Direct3D application. The PanVK kbase route is a promising candidate, not an approved device build.
