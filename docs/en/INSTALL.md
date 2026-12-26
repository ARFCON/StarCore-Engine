<p align="right"><a href="../INSTALL.md">简体中文</a> | <a href="INSTALL.md">English</a></p>

# Install, Upgrade and Uninstall (0.80.4 fix release docs)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: **0.80.4 fix release (current, 2026-12-26)**: fixes the 0.80.3 Refit-panel crash (parallel script preclassification adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; actual policy coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending). 0.80.4 local verification: build exit 0, `TESTS passed=321 failed=0`, C# fixtures 18/18 at 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`), FastVerify 65.32s (PS5.1 500/0 + pwsh7 500/0); see [TESTING.md](../TESTING.md) section 2. **0.80.4 release/assets/SHA/tag/Release link are authoritative on GitHub Release `v0.80.4` and `SHA256SUMS.txt` (backfilled after release); D/A live is still 0.80.3; user real-machine verification of the full 0.80.4 package is pending; 0.80.3 is the previous release (published and deployed to D/A; historical); 0.80.2 is earlier history.** Vulkan B remains experimental; full game flow/GPU frame-time baselines/full 92-mod old-save regression are not fully verified (see [LIMITATIONS.md](LIMITATIONS.md)).

## 1. Requirements
- 64-bit Windows; Starsector 0.98a-RC8; game root containing `starsector-core`.
- A user-provided Java 17+ runtime (JRE/JDK, any vendor). StarCore does not download, install or bundle Java; below 17 blocks launch.
- Close the game and official launcher before install/update; ensure write permission on the game root (use administrator launch if needed).

## 2. Where things go
- **Console/launcher program**: extract `StarCore-Engine-v0.80.4-final.zip` to any separate directory (for example outside the game folder). This is the package root (`PackageRoot`); keep it for software updates.
- **Mod zip**: `StarCore-Engine-v0.80.4-mod.zip` can be extracted separately into the game `mods/galaxy-kernel/` for manual installation or a mod manager.
- **Game root**: the folder containing `starsector-core`; the console writes the StarCore mod, launcher copies and config there with backups first.

## 3. Upgrading from older versions (0.62/0.70.x -> current)
- Back up the whole game folder and `mods/galaxy-kernel/config` first; keep old backups such as `Miko_Rouge.bat.bak-galaxykernel-*`.
- Download the official package from the GitHub Release `v0.80.4` (link/assets/SHA per the published Release and `SHA256SUMS.txt`) (sizes/SHA256 are authoritative on the GitHub Release asset page and repository `SHA256SUMS.txt`), extract the new program package, run `GalaxyKernelCore.exe`, select the game root and run "One-click install/update".
- 0.70.1 removed the bundled component archive and Java distribution; existing components (FR/Hypernova/VramOptimizer) are not auto-deleted and can be manually installed/updated in the component workshop; VramOptimizer selects a compatible official release for the current game version.
- The first upgrade from legacy properties to the JSON JAR status in 0.70.1 could hit a `patch-jar` failure and automatic rollback (a second install after rollback succeeded); back up first, retry after rollback, and keep logs if it fails.
- Upgrades do not delete `saves`, user config or installed components; StarCore-rewritten `Miko_Rouge.bat` keeps a backup; other legacy launch files are not read or rewritten.
- 0.80.2 added Vulkan B (Mesa Zink, experimental; retained in 0.80.4) selection and an in-game 5-step guide: after selecting it, save progress, fully exit and restart with the StarCore launcher; the local Mesa Zink payload is not distributed in the package.
- 0.80.2 introduced 79 config keys (retained in 0.80.4): `opaquePresent=true` (Vulkan B transparency guard; `false` restores translucency, diagnostics only) and `genirBatch=true` (FR command batching) in `mods/galaxy-kernel/config/galaxy-kernel.properties`; restart the game after changes.
- FR remains an optional component with config preserved (0.80.2 through 0.80.4): A/B showed temporary removal of `fr.jar` is noticeably worse, so deleting it is not recommended; the component workshop supports manual downloads from official GitHub Releases or local zip import; existing components are not auto-removed by install/repair.
- Self-developed Vulkan B attribution/borrowing requirement: see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md); StarCore is not an official project and includes no game files.

## 4. Java runtime
- 0.70.1 resolution order: `--java` -> StarCore config `javaPath` -> game `jre\bin\java(w).exe` -> `JAVA_HOME` -> `PATH`.
- **Implemented since 0.80.2 (retained in 0.80.4; local offline/scenario acceptance passed)**: automatic local Java discovery and switching — scans `JAVA_HOME`, `PATH`, game `jre`, registry, common install directories, user toolchain and `.jdks`, etc. in the background and caches results, showing version/vendor/path with deduplication; runtimes below 17 get a low-version hint/marked unavailable; home shows the active Java, saves `javaPath`, restores automatic mode, rescans and browses for `java.exe`; invalid selections fall back to automatic order; no download or installation of Java; C# fixtures 17/17, 263/0 cover related tests; real-machine/user-environment/real multi-Java setups are not fully verified.

## 5. Optional components (not in the package)
- FR / Fast Rendering, Hypernova Infinite Engine and VramOptimizer are optional, unchecked by default and never force-installed; StarCore does not ship a `bundled/` archive.
- Only after you manually select them in the component workshop are they downloaded from official GitHub Releases; failure does not block the game install flow; runtime compatibility is not verified on a real game.
- The 0.80.2 release (retained in 0.80.4) implements VramOptimizer version matching (draft/prerelease filtered; clear error when no compatible release exists) and passed real-network Resolve **3/3** (`0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error`; GitHub API rate limit remaining 36 at that run); C# fixtures 17/17, 263/0 include VramVersionSelection tests; real-machine/other versions/network conditions are not fully verified.

## 6. Uninstall
- Use the uninstall entry in the game root or the console uninstall UI; supports `-DryRun` and per-item selection (engine, components, mod folder, restore JAR, purge user config, etc.).
- By default user config, `saves` and `starcore-data` backups are kept; only explicit `-PurgeUserConfig` clears user config. The package root (for example a separately extracted `GalaxyKernel` directory) is kept by default and can be removed manually after confirmation.
- Uninstall fixes S10 are included in the 0.80.2 release (retained in 0.80.4) and passed local offline/scenario acceptance: `-RemoveFr` removes the 9 active FR files (`fr.jar`, `fr-resource-cache-agent.jar`, `fr.version.txt`, `fr.exe`, `fr.bat`, `fr.noterminal.bat`, `fr.readme.txt`, `fr.vmparams`, `FR_SS.ico`; backups and `fr-resource-cache` are kept, only `-PurgeUserConfig` clears the cache); `-RemoveModFolder` removes only `mods/galaxy-kernel` and the enabled id; `-RemoveEngine` performs full engine/launcher/log cleanup and restores the newest backed-up `Miko_Rouge.bat` when the current file has the StarCore rewrite signature (action `restore-miko-bat`, rule `UNINSTALL-MIKO-BAT`, transactional with rollback); no backup/mismatched signature/`-RemoveModFolder` alone leave the bat untouched; UI restore-JAR linkage and wording were updated. `Test-GalaxyEnv -SkipPwsh` 497/0, `FastVerify` 500/0 x2, UI verify 35/35 passed; real end-to-end is not fully verified.
- Close the game and launcher before uninstalling; whether a modified original game JAR is restored still depends on the uninstall options (the 0.80.2 UI, retained in 0.80.4, links the restore-JAR checkbox with the engine option and shows wording; UI 35/35 (`-SkipScreenshots`; `TopMost`/text checks and layout dumps passed); full manual clicking on a real machine is not fully verified).

- 0.80.2 historical verification: build exit 0 / `TESTS passed=313 failed=0`, C# fixtures 17/17 and 263/0, `Test-GalaxyEnv -SkipPwsh` 497/0, installer/launcher/uninstall 15/15, UI 35/35, `FastVerify ps51 500/0 + pwsh7 500/0` (72.44s), package validation passed (historical). 0.80.4 current verification: build exit 0 / `TESTS passed=321 failed=0`, `TEST_COMPILE 100`, C# fixtures 18/18 and 334/0 (`UiMotionTests` 71/0, warnings=0), `FastVerify ps51 500/0 + pwsh7 500/0` (65.32s); see [TESTING.md](../TESTING.md) section 2; 0.80.4 release/deployment and user real-machine verification are pending.

## 7. Verification and troubleshooting
- After download, verify SHA256 against the Release asset page / SHA256SUMS; do not download from unofficial channels.
- On install/launch failure, keep `starcore-data` backups and logs and follow [TROUBLESHOOTING.md](TROUBLESHOOTING.md); for missing or too-old Java see [FAQ.md](FAQ.md).

