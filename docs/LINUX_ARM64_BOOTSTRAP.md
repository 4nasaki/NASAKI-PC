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

These are validation primitives only. A separate `SafeTarGzExtractor` has now been added for a fresh private staging directory. It streams TAR.GZ entries, validates TAR header checksums and both end markers, drains the gzip stream to validate its trailer/CRC, enforces entry/per-file/expanded-size limits, rejects traversal and unsupported entry types (including hard links and device nodes), permits only contained relative symlinks, and preserves ordinary executable permissions. Unit tests cover normal extraction, executable bits, traversal, hard-link rejection, expanded-size limits and malformed/missing end markers.

The extractor is not connected to a downloader or installer. It does not verify Alpine signatures, activate a rootfs, or write the ready marker. The archive must first pass authenticated signature and pinned SHA-256 verification; only then may a future installer call the extractor and validate the resulting ARM64 rootfs.


## Alpine ARM64 rootfs candidate (metadata only)

The initial distribution candidate is the official Alpine Linux 3.25.0
aarch64 minirootfs archive:

- Archive: `alpine-minirootfs-3.25.0-aarch64.tar.gz`
- Official release directory: `https://dl-cdn.alpinelinux.org/alpine/latest-stable/releases/aarch64/`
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
download against this authenticated digest. The install gate nevertheless remains
locked because the downloader, extraction orchestration, rootfs validation, and
atomic activation/rollback installer are not integrated yet.

The manual/push-triggered workflow `.github/workflows/verify-alpine-rootfs.yml`
downloads the exact versioned archive, checks the signing-key fingerprint,
verifies the detached GPG signature, and emits the authenticated SHA-256 as an
artifact. No archive is downloaded or extracted by the Android app yet. Before
enabling installation, implement all of the following:

1. Pin the official SHA-256 digest and authenticated release-key fingerprint.
2. Verify the detached signature and the archive digest before extraction.
3. Extract only into a fresh staging directory using canonical path containment.
4. Reject absolute paths, traversal, hard links, device nodes, and unsafe symlinks.
5. Enforce per-file, total-uncompressed-size, and entry-count limits.
6. Validate required ARM64 ELF binaries and libraries before writing the ready marker.
7. Atomically activate the new rootfs; preserve the previous one for rollback.
8. Run `/usr/bin/uname -m` through the verified PRoot binary on the actual phone.

Alpine under PRoot is a Linux userspace sharing Android's kernel; it is not a VM
and does not boot a separate Linux kernel.


## PRoot ARM64 package build workflow

A manual GitHub Actions workflow, `.github/workflows/build-proot-arm64.yml`,
now builds `libandroid-shmem`, `libtalloc`, and `proot` for Termux
`aarch64` using the upstream Termux package build system. The Termux recipe
repository is checked out at commit
`d9f0edd5ac1fd77d9f4c22317ce4bf7d8d4e61fa`, and the package build system
performs source checksum validation according to its recipes.

The workflow is manual-only and uploads the resulting Debian packages plus
SHA-256 sums and provenance for review. It does not put the packages into the
APK, install them on a phone, or enable the Linux runtime. The builder image
currently uses the upstream `latest` tag, so this is source-pinned but not yet
fully toolchain-reproducible; pin the container image digest before treating
the build as a release-grade reproducible build.

After a successful run, review package contents, dependency metadata, licenses,
ELF architecture, dynamic dependencies, and runtime loader paths. Do not
automatically trust or install uploaded artifacts merely because CI produced
them.
