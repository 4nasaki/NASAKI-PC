# NASAKI Linux ARM64 bootstrap plan

Status: workspace layout prepared; no Linux distribution or runtime executable is installed yet.

## Goal

Provide a local ARM64 Linux userspace inside NASAKI PC while Android remains the host operating system. The first milestone is a terminal session that can run basic Linux commands offline after the root filesystem has been installed.

## Private directory layout

All paths are relative to the app-private `filesDir/nasaki-pc` directory:

- `linux/rootfs`: extracted Linux ARM64 root filesystem.
- `linux/home`: persistent user home, separate from the distribution image.
- `linux/tmp`: temporary runtime files.
- `linux/staging`: incomplete downloads and extraction staging only.
- `linux/manifests`: pinned source, version, license, ABI and SHA-256 metadata.
- `linux/backups`: last known-good root filesystem for rollback.

The app currently creates these directories and reports whether they exist. Directory presence does not mean Linux is installed.

## Runtime approach

1. Keep Android as the host; do not replace Android, request root, or flash device partitions.
2. Evaluate an ARM64 Linux userspace with PRoot as the initial unprivileged route.
3. Evaluate Android Virtualization Framework only as an optional path if the target firmware exposes a usable supported interface. Ordinary third-party apps must not assume AVF access.
4. Build or obtain the PRoot launcher for Android arm64-v8a and verify its license, exact source revision, dependencies and SHA-256 before packaging.
5. Select a minimal ARM64 root filesystem whose dynamic loader and libc match the launcher/runtime strategy.
6. Install only into staging, reject unsafe archive paths and links, verify checksums, then activate atomically with rollback.
7. Start with a non-interactive smoke test (for example, `/bin/uname -m`, `/bin/sh -c 'echo NASAKI-LINUX-OK'`) before building a terminal UI.
8. Test process exit codes, stdout/stderr, signals, working directory, environment variables, storage limits, and stop/restart behavior on the actual POCO X8 Pro.

## Acceptance gates

- The root filesystem is ARM64 and its loader and shared libraries resolve.
- The launcher runs as an app child process without root.
- The shell smoke test reports `aarch64` and exits successfully.
- No files are written outside NASAKI's private workspace unless the user explicitly exports them.
- Interrupted install leaves the previous root filesystem untouched.
- Uninstall/rollback does not touch Android system files or user data outside NASAKI.

## Explicit non-goals for this milestone

- No full virtual machine or new kernel is claimed.
- No Windows compatibility, Wine, Box64 or PC game support is implied by a working Linux shell.
- No cloud execution or remote desktop.
- No root requirement and no replacement of stock GPU drivers.

## Current implementation boundary

`RuntimeEnvironment` prepares and inspects the private directory layout. The Linux root filesystem status is considered installed only when a future verified installer writes `.nasaki-rootfs-ready` after completing validation. No current code writes that marker, downloads a distribution, extracts archives, or launches Linux processes.


## PRoot source audit (pinned candidate; not yet packaged)

The Termux package recipe currently identifies the upstream PRoot source as:

- Upstream project: https://github.com/termux/proot
- Candidate version: `5.1.107.102`
- Source archive: `https://github.com/termux/proot/archive/v5.1.107.102.zip`
- Source SHA-256: `30d12a6e2cc4147123756ff58edea262d3083bbc238c12d0ab9b39e3d1c40852`
- License: GPL-2.0
- Termux package dependencies: `libandroid-shmem` and `libtalloc`
- Termux build option: `PROOT_WITH_LIBANDROID_SHMEM=true`

This is a reproducible source reference, not a ready-to-run Android executable. NASAKI must build and package PRoot plus its required libraries for arm64-v8a, or otherwise supply compatible audited binaries. Do not copy an arbitrary PRoot binary and assume its ABI or dependencies match.

Reference recipe: https://github.com/termux/termux-packages/blob/master/packages/proot/build.sh

## Artifact safety primitives

`RuntimeArtifactVerifier` now provides:
- streaming SHA-256 verification with an explicit maximum file size;
- safe archive-entry resolution beneath a staging directory;
- symlink target containment checks.

These are validation primitives only. No network download, archive extraction, activation, or rootfs-ready marker is implemented yet. A future installer must call these checks before extracting and must activate the staged rootfs atomically only after full validation.
