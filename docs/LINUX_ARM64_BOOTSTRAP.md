# NASAKI Linux ARM64 bootstrap plan

Status: Alpine rootfs installer and PRoot ARM64 package pipeline implemented; device installation and execution tests are still pending.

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

The app creates these directories and reports whether they exist. The Alpine installer can populate the rootfs after the user runs it in the app; directory presence alone does not mean Linux is installed.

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

`RuntimeEnvironment` prepares and inspects the private directory layout. `AlpineRootfsInstaller` downloads the authenticated archive, verifies its SHA-256, extracts into isolated staging, validates Alpine and ARM64 ELF files, then activates the rootfs with rollback protection. Runtime Center exposes a user-initiated install control. `ProotRuntimeInstaller` similarly installs the audited PRoot executable and libraries from APK assets, verifies each pinned SHA-256, and keeps the special loader in Android's read-only native library directory. The Linux process engine remains disabled until both installs complete and the on-device smoke test succeeds.


## PRoot source and binary audit

The Termux package recipe currently identifies the upstream PRoot source as:

- Upstream project: https://github.com/termux/proot
- Built version: `5.1.107.105`
- Source archive: `https://github.com/termux/proot/archive/v5.1.107.105.zip`
- Source SHA-256: `d41ccba799f2998b19f13b89cf1bcc756cdd1f264f8d74f41fbf6bcf77990971`
- License: GPL-2.0
- Termux package dependencies: `libandroid-shmem` and `libtalloc`
- Termux build option: `PROOT_WITH_LIBANDROID_SHMEM=true`

The pinned Termux recipe was built successfully for aarch64. The official builder image is pinned to `ghcr.io/termux/package-builder@sha256:670ab362bcc1d35872370544e2df3d413fb227c9ac15bbb28caa88eb65938dd8`. The resulting packages were reviewed: PRoot is ELF64 AArch64 for Android API 24, with dependencies on `libtalloc.so.2` and `libandroid-shmem.so`; both dependencies are included in the runtime payload. The separate PRoot loader is also ELF64 AArch64 and statically linked.

Reference recipe: https://github.com/termux/termux-packages/blob/master/packages/proot/build.sh

## Artifact safety primitives

`RuntimeArtifactVerifier` now provides:
- streaming SHA-256 verification with an explicit maximum file size;
- safe archive-entry resolution beneath a staging directory;
- safe archive-entry resolution beneath a staging directory, including harmless leading `./` components;
- symlink target containment checks, with absolute Linux symlink targets rewritten as relative links inside the staged rootfs.

`SafeTarGzExtractor` streams TAR.GZ entries, validates TAR header checksums and both end markers, drains the gzip stream to validate its trailer/CRC, enforces entry/per-file/expanded-size limits, rejects traversal and unsupported entry types (including hard links and device nodes), and preserves ordinary executable permissions. Unit tests cover normal extraction, executable bits, traversal, hard-link rejection, expanded-size limits, malformed end markers, and absolute-symlink rewriting.

The authenticated Alpine archive was also audited in GitHub Actions against the extractor's supported TAR subset: 520 entries (97 directories, 83 regular files, 340 symlinks), 8,652,431 expanded regular-file bytes, with no unsupported TAR entry types or escaping paths. The workflow additionally resolved and validated `etc/alpine-release`, `etc/os-release`, `bin/busybox`, `bin/sh`, and `lib/ld-musl-aarch64.so.1`; the required executables were verified as ELF64 little-endian AArch64.


## Alpine ARM64 rootfs candidate and installer

The initial distribution candidate is the official Alpine Linux 3.25.0
aarch64 minirootfs archive:

- Archive: `alpine-minirootfs-3.25.0-aarch64.tar.gz`
- Version-pinned release directory: `https://dl-cdn.alpinelinux.org/alpine/v3.25/releases/aarch64/`
- SHA-256 sidecar: the same archive URL with `.sha256` appended
- Detached signature: the same archive URL with `.asc` appended
- Published archive size: approximately 4 MB (the installer cap is 32 MiB).

The release directory lists the ARM64 minirootfs, checksum sidecar, and detached
signature. The manifest now uses the version-specific v3.25 release URL and pins
the signer fingerprint published on Alpine's official downloads page:
`0482D84022F52DF1C4E7CD43293ACD0907D9495A`. The public key source is pinned
to the `alpinelinux/alpine-netboot` repository commit
`2682f6a7441fe2b549f19d5453e9f8c785305bc2`; the verification workflow checks
that the key file's actual fingerprint matches Alpine's published fingerprint
before verifying the detached archive signature.

The verification workflow completed successfully: GPG reported a good signature
from Natanael Copa, and the signer fingerprint matched Alpine's published
fingerprint. The authenticated archive SHA-256 is
`d5b86450b26f7c28fd3a9384615e5b7054d1fb16addcabd8444478598dfb7672`; it is now
pinned in `AlpineRootfsManifest`. The Android app can therefore verify the
download against this authenticated digest. `AlpineRootfsInstaller` now
implements the HTTPS download, size cap, SHA-256 verification, safe staging
extraction, Alpine release-marker checks, ELF64/AArch64 checks for BusyBox and
the musl loader, ready-marker creation, and rollback-protected activation.
The Alpine installer is exposed through a user-initiated Runtime Center control after the CI suite passes. The first install, interruption handling, insufficient-storage behavior, and rollback still require on-device validation on the POCO X8 Pro.

The manual/push-triggered workflow `.github/workflows/verify-alpine-rootfs.yml`
downloads the exact versioned archive, checks the signing-key fingerprint,
verifies the detached GPG signature, audits the TAR layout and required ARM64
executables, and emits the authenticated SHA-256 as an artifact.

Remaining gates before enabling the Linux terminal:

1. Complete the latest Android CI suite and ensure the PRoot payload is bundled
   in the APK produced by the workflow-run packaging step.
2. Test Alpine and PRoot installation on the POCO X8 Pro, including interrupted
   downloads, insufficient storage, activation failure, and rollback.
3. Run `/usr/bin/uname -m` through PRoot on the actual phone and confirm the
   output is `aarch64`; only then enable the terminal session.

Alpine under PRoot is a Linux userspace sharing Android's kernel; it is not a VM
and does not boot a separate Linux kernel.


## PRoot ARM64 package build workflow

The push/manual GitHub Actions workflow, `.github/workflows/build-proot-arm64.yml`,
builds `libandroid-shmem`, `libtalloc`, and `proot` for Termux
`aarch64` using the upstream Termux package build system. The Termux recipe
repository is checked out at commit
`d9f0edd5ac1fd77d9f4c22317ce4bf7d8d4e61fa`; the builder image is pinned by
immutable digest. The workflow uploads the original Debian packages for audit
and a second NASAKI-ready payload containing the PRoot executable, shared
libraries, separate loader, license texts, provenance, and SHA-256 sums.

After a successful PRoot build, `.github/workflows/android-build.yml` downloads
that exact run's payload, verifies all checksums, packages the loader under
`jniLibs/arm64-v8a`, and builds an APK containing the runtime assets. The app
copies the executable and libraries into its private workspace and sets
`LD_LIBRARY_PATH` and `PROOT_LOADER` at launch so Termux-specific paths are
not required. This APK packaging path is CI-validated; the first install and
execution still need to be tested on the actual POCO X8 Pro.
