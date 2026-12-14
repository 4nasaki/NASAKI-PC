# NASAKI OS Input Support

## Goal

NASAKI OS is an Android-hosted desktop environment. It should support touch, physical keyboards, mice, and standard Android game controllers without requiring root access.

## Current desktop-shell foundation

- The desktop requests keyboard focus when opened.
- Keyboard shortcuts:
  - Ctrl + Space: open/close the NASAKI launcher.
  - Escape: close the launcher.
  - Ctrl + Q: leave desktop mode and return to the NASAKI app home.
- Physical keyboard, mouse, and gamepad/joystick devices are detected through Android InputDevice sources and shown in the desktop status area.
- Standard Android gamepad key events:
  - Start: toggle launcher.
  - A / D-pad center: open the launcher or select the Runtime Center entry.
  - B: close launcher or current PC Games panel.
  - X: open Files.
  - Y: open Diagnostics.
- Mouse input uses Android's standard pointer and click dispatch for Compose clickable surfaces.

## Controller compatibility strategy

Prefer Android's native input stack. This lets supported USB and Bluetooth controllers work through Android's device drivers and key/axis mapping, including many PlayStation and Xbox controllers. Do not hard-code a controller brand as guaranteed: button layouts, connection methods, firmware, and Android mappings vary.

Next implementation stages:
1. Enumerate controller name, vendor/product IDs, key layout and motion ranges.
2. Read analog stick and trigger axes with Android generic motion events.
3. Add a controller test/calibration screen with dead-zone and sensitivity settings.
4. Add remappable per-profile controls and saved game layouts.
5. Add game-specific input mapping only where technically and legally supported.
6. Add a couch/TV Big Picture interface with full controller navigation.

## Current limitations

This is an initial input foundation, not a complete controller manager. Hot-plug refresh, analog axes, vibration/rumble, custom mapping, and game-specific touch-to-controller mapping are not implemented yet. Actual support must be verified with physical DualShock/DualSense and Xbox controllers. Android remains the host OS; NASAKI OS does not replace Android or bypass game anti-cheat systems.
