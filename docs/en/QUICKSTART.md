<p align="right"><a href="../QUICKSTART.md">简体中文</a> | <a href="QUICKSTART.md">English</a></p>

# Quick Start (0.80.4 fix release docs)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: **0.80.4 fix release (current, 2026-12-26)**: fixes the 0.80.3 Refit-panel crash (parallel script preclassification adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; actual policy coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending). 0.80.4 local verification: build exit 0, `TESTS passed=321 failed=0`, C# fixtures 18/18 at 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`), FastVerify 65.32s (PS5.1 500/0 + pwsh7 500/0); see [TESTING.md](../TESTING.md) section 2. **0.80.4 is published on GitHub Release `v0.80.4` (id 498519634) and deployed to D/A; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); user real-machine verification of the full 0.80.4 package is pending; 0.80.3 is the previous release (published and deployed to D/A; historical); 0.80.2 is earlier history.** Vulkan B remains experimental; full game flow/GPU frame-time baselines/full 92-mod old-save regression are not fully verified (see [LIMITATIONS.md](LIMITATIONS.md)).

## Prerequisites
- Windows 10/11 (64-bit).
- Starsector **0.98a-RC8** game root (containing the `starsector-core` folder).
- A **Java 17+** runtime (JRE or JDK) from any vendor. StarCore does not download, install or bundle Java.
- For optional components (FR / Hypernova / VramOptimizer), access to GitHub is required.

## Three steps
1. **Get the program**: download `StarCore-Engine-v0.80.4-final.zip` and/or `mod.zip` from GitHub Release `v0.80.4` (SHA256 in GitHub Release assets and `SHA256SUMS.txt`), verify SHA256, and extract to any directory (not inside the game `starsector-core`). 0.80.0/0.71 are historical development names with no separate package or download link.
2. **Select the game directory and install**: run `GalaxyKernelCore.exe`, use "Select / identify directory" to locate the game root containing `starsector-core`, confirm Java 17+ is available, then click "One-click install / update". Backups are made before install/repair and failures roll back.
3. **Launch the game**: click "Launch game" (or "Priority launch" under advanced). The launcher builds arguments itself, keeping the four verification-disable flags and `useLegacyMergeSort`; pre-launch read-only compatibility checks log `COMPAT_OK`/`COMPAT_WARN` and warn without blocking.

## Experience changes retained since 0.80.2 (0.80.4 current; 0.80.2 published historical)
- **0.80.4 fix**: Refit-panel crash fixed (`ScriptThreadPolicy` adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending); 0.80.4 is published and deployed to D/A; user real-machine verification of the full 0.80.4 package is pending; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681).
- **Java auto-discovery and switching**: scans local Java in the background and caches results; runtimes below 17 get a low-version hint/marked unavailable; the home page shows the active Java; a dialog lists candidates (version/vendor/path), allowing selection and saving `javaPath`, restoring automatic mode, rescanning or browsing for `java.exe`; an invalid selection falls back to automatic order; no Java download or installation.
- **Homepage integration**: overview with 3 primary actions (one-click install/update, launch game, select/identify directory) + 3 status cards (game directory/Java/components) + 6 common tiles (Java manager/component workshop/mod manager/game configuration/features and optimization/backup and rollback); no scrolling at 1280x920, scrollable at 1000x680, no overlap; low-frequency/dangerous actions move under More/Advanced.
- 0.80.2 was released on 2026-12-26 (historical; local offline/scenario acceptance and user real-machine A/B passed); 0.80.3 is the previous release (historical, published and deployed to D/A); 0.80.4 fixes the Refit crash, passed local build/tests, and is published and deployed to D/A; user real-machine verification is pending. Full game flow/GPU frame-time baselines/full old-save regression remain unverified; see the root [README](../README.md) and [LIMITATIONS.md](LIMITATIONS.md).
- **Fold ball and windows**: only window topmost is removed (`TopMost=false`/Owner); the fold ball is kept and the startup-collapsed geometry is fixed; the external topmost Swing render-mode dialog (r11) and in-game `InteractionDialog` provide mode selection/recommendation.
- **Vulkan B (Mesa Zink, experimental)**: select it in the launcher/console, save progress, fully exit and restart with the StarCore launcher; the in-game `InteractionDialog` gives a 5-step guide. `opaquePresent=true` and `genirBatch=true` (79 keys) can be A/B tested in `mods/galaxy-kernel/config/galaxy-kernel.properties`; restart after changes.
- **Keep FR and default optimizations**: A/B showed temporarily removing `fr.jar` is noticeably worse -> keep FR, the transparency guard and default optimizations; Vulkan B remains experimental, minor stutter is more likely Zink translation/pipeline overhead, and no GPU frame-time baseline was measured. Do not delete FR.
- **Parallelism and battle**: six aggressive parallel switches default on (owner-partitioned locks/session-level fallback); player-ship `crewComposition` retention fix allows participation; HUD shows `FPS + AllCore Idle`; `RENDER_FABRIC` is off by default when FR exists or Vulkan B is active.
- **Attribution**: self-developed Vulkan B modules credit `StarCore Engine / ARFCON`; borrowing/copying/modifying/redistributing requires retaining the credit and source link under MIT; see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).

## Components (optional)
- FR / Hypernova / VramOptimizer are not installed by default and never forced; do not install them just to launch the game.
- Select them manually in the component workshop if needed; StarCore downloads from official GitHub Releases or imports a local zip. VramOptimizer selects a compatible release for the current game version (real network Resolve 3/3, rate limit remaining 36; other versions/networks not fully verified), and its DDS conversion still requires manually running its bundled `DDSCreator.exe`. A/B showed removing `fr.jar` is noticeably worse; keeping FR is recommended.

## Backup and rollback
- Install/update/repair/compatibility fixes back up first; failures roll back automatically; `saves` and user config are not deleted.
- StarCore config lives in `mods/galaxy-kernel/config/`; back it up before editing. Do not treat legacy `Miko_Simple.txt`/`vmparams` as StarCore 0.70.1+ launch arguments.

## FAQ
- Missing Java / below 17, launch failures, the Moci crash note and more: see [FAQ.md](FAQ.md) and [TROUBLESHOOTING.md](TROUBLESHOOTING.md).
- Install/uninstall details: [INSTALL.md](INSTALL.md); licenses and limits: [COMPLIANCE.md](COMPLIANCE.md), [LIMITATIONS.md](LIMITATIONS.md).

