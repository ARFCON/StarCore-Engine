<p align="right"><a href="../QUICKSTART.md">简体中文</a> | <a href="QUICKSTART.md">English</a></p>

# Quick Start (0.71 development docs)

> Stale: 2026-12-25 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: `main` development build **0.71.0 (placeholder)**; **the 0.71 development build is implemented and has passed local offline/scenario acceptance**; Release unpublished, latest stable release remains **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**; real-machine, user-environment and real-network verification is not fully proven; no automatic publishing.

## Prerequisites
- Windows 10/11 (64-bit).
- Starsector **0.98a-RC8** game root (containing the `starsector-core` folder).
- A **Java 17+** runtime (JRE or JDK) from any vendor. StarCore does not download, install or bundle Java.
- For optional components (FR / Hypernova / VramOptimizer), access to GitHub is required.

## Three steps
1. **Get the program**: download `StarCore-Engine-v0.70.1-final.zip` and/or `mod.zip` from [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1), verify SHA256, and extract to any directory (not inside the game `starsector-core`). The 0.71 development build Release is unpublished; no 0.71 package or download link exists.
2. **Select the game directory and install**: run `GalaxyKernelCore.exe`, use "Select / identify directory" to locate the game root containing `starsector-core`, confirm Java 17+ is available, then click "One-click install / update". Backups are made before install/repair and failures roll back.
3. **Launch the game**: click "Launch game" (or "Priority launch" under advanced). The launcher builds arguments itself, keeping the four verification-disable flags and `useLegacyMergeSort`; pre-launch read-only compatibility checks log `COMPAT_OK`/`COMPAT_WARN` and warn without blocking.

## 0.71 development build experience changes (implemented; Release unpublished)
- **Java auto-discovery and switching**: scans local Java in the background and caches results; runtimes below 17 get a low-version hint/marked unavailable; the home page shows the active Java; a dialog lists candidates (version/vendor/path), allowing selection and saving `javaPath`, restoring automatic mode, rescanning or browsing for `java.exe`; an invalid selection falls back to automatic order; no Java download or installation.
- **Homepage integration**: overview with 3 primary actions (one-click install/update, launch game, select/identify directory) + 3 status cards (game directory/Java/components) + 6 common tiles (Java manager/component workshop/mod manager/game configuration/features and optimization/backup and rollback); no scrolling at 1280x920, scrollable at 1000x680, no overlap; low-frequency/dangerous actions move under More/Advanced.
- The 0.71 development build is implemented and has passed local offline/scenario acceptance; Release unpublished, latest stable v0.70.1; real-machine/user-environment/real-network verification is not fully proven. See root [README.en.md](../../README.en.md) and [LIMITATIONS.md](LIMITATIONS.md) for implemented content and unverified boundaries.

## Components (optional)
- FR / Hypernova / VramOptimizer are not installed by default and never forced; do not install them just to launch the game.
- Select them manually in the component workshop if needed; StarCore downloads from official GitHub Releases. VramOptimizer selects a compatible release for the current game version (0.71 development build real network Resolve 3/3, rate limit remaining 36; other versions/networks not fully verified), and its DDS conversion still requires manually running its bundled `DDSCreator.exe`.

## Backup and rollback
- Install/update/repair/compatibility fixes back up first; failures roll back automatically; `saves` and user config are not deleted.
- StarCore config lives in `mods/galaxy-kernel/config/`; back it up before editing. Do not treat legacy `Miko_Simple.txt`/`vmparams` as StarCore 0.70.1+ launch arguments.

## FAQ
- Missing Java / below 17, launch failures, the Moci crash note and more: see [FAQ.md](FAQ.md) and [TROUBLESHOOTING.md](TROUBLESHOOTING.md).
- Install/uninstall details: [INSTALL.md](INSTALL.md); licenses and limits: [COMPLIANCE.md](COMPLIANCE.md), [LIMITATIONS.md](LIMITATIONS.md).

