# NASAKI Core Architecture

## Purpose

NASAKI Core is the local session layer hosted by Android. Android remains responsible for the phone's kernel, drivers, radio, Bluetooth, power management, and hardware permissions. NASAKI owns its desktop session, user workspace, app registry, and (when validated) a Linux guest or userspace.

This is not a replacement boot OS, and it must not be described as a full PC emulator until a real guest and real applications have been demonstrated.

## Session layers

1. Android host app: lifecycle, permissions, storage, input devices, display routing, and foreground execution.
2. NASAKI session manager: start/stop state, private workspace, logs, user preferences, and recovery after interruption.
3. Linux environment: separate root filesystem and process tree. First candidate is a maintained ARM64 Linux userspace; a VM is preferred only if the target device exposes a usable virtualization path.
4. Desktop shell: window manager, app launcher, taskbar, file manager, terminal, browser, and display scaling.
5. Compatibility runtime: Wine + Box64 + graphics translation, each independently validated before enabling game launch.

## Display strategy

### POCO X8 Pro

The official POCO FAQ says this device supports Chromecast and Miracast wireless display, but does not support DisplayPort Alt Mode. Therefore a passive USB-C-to-HDMI cable or ordinary DP Alt Mode adapter cannot provide wired video output on this device.

### Wireless casting

There are two distinct modes and they must not be conflated:

- System screen mirroring: Android/Google Cast mirrors the phone display. NASAKI can remain visible because it is the foreground app, but Android's system Cast UI controls the route.
- App-specific remote presentation: Android's media-routing stack may expose a presentation display for a selected live-video route. NASAKI can render a dedicated desktop surface only when the OS actually exposes such a display. The Android Presentation API documents this route-dependent behavior.

A Chromecast receiver does not automatically become a general-purpose low-latency virtual HDMI monitor. Support, latency, input return path, resolution, and independent-display behavior must be tested on the actual receiver and ROM.

### Wired displays on other devices

Keep the display abstraction transport-neutral. A future phone with DisplayPort Alt Mode or a supported USB display adapter may expose a secondary Android display. NASAKI should use Android display discovery and render a presentation only when the platform reports a usable display. Do not claim the POCO X8 Pro supports wired video.

## Input strategy

Android receives Bluetooth HID keyboard, mouse, and controller events. NASAKI maps them to desktop input events. The Linux guest must receive translated input through a controlled bridge; detecting a connected controller in Android is not proof that a game inside Linux receives it.

## Screen-off and power

Keeping a guest alive while the phone panel is off requires a foreground execution strategy, appropriate wake locks, and OEM power-management compatibility. It may increase heat and battery use. Do not promise screen-off external operation until tested on the target firmware.

## Security and filesystem boundaries

- Keep the guest root filesystem and home directory in app-private storage.
- Do not request root access or overwrite Android drivers.
- Do not run imported game/mod archives automatically.
- Use explicit per-game profiles, file backups, and rollback.
- Keep unverified runtime binaries disabled.

## Acceptance milestones

1. Android app builds and opens reliably.
2. NASAKI session manager creates and cleans its private workspace.
3. Display monitor correctly detects Android presentation displays.
4. A desktop presentation renders on a real secondary display, if the selected Cast route exposes one.
5. Keyboard, mouse, and controller events are delivered to a test app.
6. A maintained ARM64 Linux environment starts locally without cloud streaming.
7. Wine/Box64 and graphics translation are tested separately.
8. Only then enable individual game profiles.

## Current implementation status

The existing Compose desktop is still a shell preview. The embedded browser is Android WebView, not desktop Chrome. The current runtime engine intentionally reports unavailable. No Linux guest, independent kernel, Windows compatibility runtime, or PC game launch has yet been validated.
