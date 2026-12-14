# Maps, Mods, and User Content

## Product goal

NASAKI PC should let users manage game add-ons locally: custom maps, map packs, skins, patches, and mods. Content is always associated with a specific installed game and (where known) an exact game version.

## Important distinction

Importing a file is not the same as installing it. NASAKI must never guess where arbitrary content belongs. The first implementation provides a private local inbox. A later game-specific adapter validates and installs supported content.

## Current implementation (0.3.0)

- Android Storage Access Framework file picker.
- Imports supported package/file extensions: ZIP, PAK, PK3, WAD, BSP, MAP, and 7Z.
- Copies selected files into app-private `files/content-inbox` storage.
- Displays imported file names and sizes.
- Enforces a 1 GiB per-file import ceiling.
- Does not extract archives, execute scripts, patch binaries, or install content into a game.

The current inbox is a foundation, not a universal mod installer. 7Z is stored only; extraction support is not implemented.

## Planned architecture

### 1. Game registry

Each game entry should include:
- stable internal game ID and display name;
- executable / launch profile when a runtime exists;
- detected game version and architecture;
- content adapter ID and supported content formats;
- game directory / prefix mapping with explicit user permission.

### 2. Content manifest

A package manifest should declare:
- package ID, version, author, description, and license;
- target game ID and supported game-version range;
- content type (map, map pack, texture, script, plugin, total conversion);
- source URL and checksum when downloaded from a catalog;
- install plan consisting only of relative paths under an approved game directory;
- conflicts and dependencies.

Never trust paths supplied by an archive. Reject absolute paths, parent traversal (`..`), symlinks, duplicate normalized paths, oversized expanded content, and suspicious compression ratios.

### 3. Game-specific adapters

Adapters define exact rules for a particular game and version:
- supported archive formats;
- required folder layout;
- allowed file extensions;
- install / update / disable / uninstall behavior;
- conflict detection and backup / rollback;
- whether the game supports custom maps or mods at all.

Do not offer a generic one-click install when no verified adapter exists. Some games use Workshop-like systems, proprietary packages, signed content, or server-side map distribution; those need their own integration.

### 4. Map & Mod Hub

A future catalog can support:
- search, tags, screenshots, ratings, and game/version filters;
- direct downloads from trusted project pages or approved mirrors;
- checksum verification and package-signature verification where available;
- author/license attribution and report controls;
- user-added sources and manual import.

The catalog must not re-host copyrighted game files or distribute paid game assets. Users provide game files and must have the rights to use add-ons.

### 5. Safe install pipeline

1. Resolve the target game and version.
2. Validate the package manifest and checksum.
3. Preview files, permissions, size, and conflicts.
4. Verify every destination remains inside the selected game's allowed content directory.
5. Back up files that will be replaced.
6. Install transactionally; if any step fails, roll back.
7. Record an install receipt so the user can disable or uninstall the package.
8. Keep logs local and provide a recovery option.

Never run arbitrary installer executables or scripts automatically.

## Development roadmap

- [x] Local content inbox and file import.
- [ ] Persist content metadata in Room.
- [ ] Add delete / rename / duplicate detection.
- [ ] Implement safe ZIP inspection with traversal and decompression-bomb protections.
- [ ] Define a signed/verified package manifest format.
- [ ] Add game registry and adapter interface.
- [ ] Implement the first adapter for a permissively licensed open-source game with documented custom-map support.
- [ ] Add opt-in catalog sources, checksums, and download progress.
- [ ] Add install preview, backup, rollback, disable, and uninstall.
- [ ] Add compatibility reports per game version.

## Performance and storage

- Keep large archives on disk; do not load them fully into memory.
- Show required free space before extraction.
- Support pause/resume for downloads in a later stage.
- Keep user data in app-private storage by default; provide an explicit export option.
- Never imply that map/mod support improves base game compatibility or makes unsupported PC games run on Android.
