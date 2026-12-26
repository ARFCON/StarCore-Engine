<p align="right"><a href="../TROUBLESHOOTING.md">简体中文</a> | <a href="TROUBLESHOOTING.md">English</a></p>

# Troubleshooting (0.80.4 fix release docs)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: **0.80.4 fix release (current, 2026-12-26)**: fixes the 0.80.3 Refit-panel crash (parallel script preclassification adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; actual policy coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending). 0.80.4 local verification: build exit 0, `TESTS passed=321 failed=0`, C# fixtures 18/18 at 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`), FastVerify 65.32s (PS5.1 500/0 + pwsh7 500/0); see [TESTING.md](../TESTING.md) section 2. **0.80.4 is published on GitHub Release `v0.80.4` (id 498519634) and deployed to D/A; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); user real-machine verification of the full 0.80.4 package is pending; 0.80.3 is the previous release (published and deployed to D/A; historical); 0.80.2 is earlier history.** Vulkan B remains experimental; full game flow/GPU frame-time baselines/full 92-mod old-save regression are not fully verified (see [LIMITATIONS.md](LIMITATIONS.md)).

## 0. Do these four things first
1. Confirm the game root is correct (contains `starsector-core`) and close the game and official launcher.
2. Confirm Java 17+ is installed; record its path/version (`java -version`).
3. Back up `mods/galaxy-kernel/config`, `saves` and `starcore-data` if present.
4. Keep logs and errors: `starsector.log`, launcher/console logs, and the latest `starcore-data/backups` directory; do not send screenshots without logs.

## 1. Java
**Symptom: Java not found, or version below 17.**
- 0.70.1 resolves `--java` -> `javaPath` -> game `jre` -> `JAVA_HOME` -> `PATH`; below 17 blocks launch. Install any vendor JRE/JDK 17+, or set `javaPath` in settings (leave blank for auto).
- `jcmd.exe` is enabled only when present beside the selected Java; otherwise the log records a skip with no effect on launch.
- **Implemented since 0.80.2 (retained in 0.80.4)**: home shows the active Java and discovery count; "Change Java" scans in the background and caches local candidates (below 17 gets a low-version hint/marked unavailable), saves `javaPath`, restores auto, rescans and browses for `java.exe`; an invalid selection prompts and falls back to automatic order; C# fixtures 17/17, 263/0 cover related tests; real-machine/user-environment/real multi-Java setups are not fully verified.

## 2. Launch failures (ClassFormatError / DisplayManager)
- 0.70.1 restores launch flags: `-noverify`, `-XX:+UnlockDiagnosticVMOptions`, `-XX:-BytecodeVerificationLocal`, `-XX:-BytecodeVerificationRemote` and `-Djava.util.Arrays.useLegacyMergeSort=true`.
- If you see `ClassFormatError: Illegal method name "new.super"` or `Comparison method violates its general contract!`, confirm you use v0.80.4 and not an old launcher or old `Miko_Rouge.bat`; keep `Miko_Rouge.bat.bak-galaxykernel-*` backups.
- The original `starsector.exe` `vmparams` is not read by StarCore; if an old tool damaged it, back it up and restore the original single-line content.

## 3. LunaLib frfix / font DDS cache
- On install/repair/update, 0.70.1 backs up the core JAR and state before injecting `frfix/CsvFix.class` when LunaLib references it and the class is missing; stale/missing font entries in `mods/DDSCache` are backed up and cleaned so the game rebuilds them.
- `COMPAT_WARN` before launch is a read-only reminder; it neither blocks launch nor modifies files. If auto-repair fails or rolls back, keep `starcore-data/backups` and logs and report.

## 4. Moci no-OpenGL-context crash (confirmed facts only)
**Symptom/confirmed**: a user reported that the Moci Hi-V lightsaber hitting the risk miner Yuhui nanovirus swarm shield triggered a `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception, ending with `CombatMain` exit code 1.
- Public source `erenamochizuki/Moci-ShipPack` -> `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java`: `SparkRenderer.render` calls LWJGL directly; `initGpu` catches exceptions, but the `finally` block in `render` still calls `ARBVertexArrayObject.glBindVertexArray(oldVao)` (user log stack line 757), so without a context the exception escapes and terminates the game.
- Whether the FR render thread triggers it is **still under investigation**; no conclusion yet.
- **Implemented since 0.80.2 (retained in 0.80.4; local offline verification; no claim of fixing the rendering root cause)**: Moci RenderGuard only guards `Moci_MeleeHitEffects$SparkRenderer` methods `render`/`cleanup`/`deleteGpu` with a fail-open fallback — after the first `Throwable` it disables the renderer and logs once (`MOCI_RENDER_GUARD disabled=true ...`), and later `render` returns immediately; it does not edit user mods, other classes/methods, or fix the rendering root cause; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; offline TestMain 313/0 includes 2 new tests. Whether the FR render thread triggers it remains unconfirmed; no FR version/load detection or safe fallback promise is made.
- **The user environment has not been verified on a real machine.** No guarantee is made for all user environments. Interim workarounds: update Moci and FR to the latest official versions; avoid the triggering combination; if the crash shows this stack, back up first and start in safe mode or temporarily disable the relevant mod/component, then report to the corresponding mod/component authors (do not delete user saves; do not modify game JARs casually).

## 5. FleetCounts / runtime cache crashes
- In 0.70.1, the `FleetCounts` cache can throw an NPE when `member.getStats()` is null and in similar cases.
- **Implemented since 0.80.2 (retained in 0.80.4)**: when safe computation is impossible, it fails open and falls back to vanilla `CampaignFleet.updateCounts()`, never reusing stale base values; sibling caches (FleetStrength, TacticalModuleStrength, advance hooks, etc.) are hardened; TestMain 313/0 includes regression cases (null member, null stats, exceptions, recovery); `fleetCacheMetrics` (default `false`) enables observation counters and rate-limited failure logging (`fleet-cache-metrics.log`, max 64 lines per process and 1 line per 5 seconds). 0.70.1 does not include this fix, included since 0.80.2; real-machine/user environments are not fully verified; keep pre-crash logs and save backups and report.

## 6. Components / VramOptimizer
- FR / Hypernova / VramOptimizer are optional and not installed by default; when manually selected in the component workshop they are downloaded from official GitHub Releases. Network failures/rate limits preserve an existing usable version and do not block launching the installed StarCore.
- VramOptimizer selects a compatible `win-x64-sc.zip` for the current game version; the 0.80.2 release (retained in 0.80.4) implemented this and passed real-network Resolve **3/3** (`0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error`; GitHub API rate limit remaining 36 at that run); C# fixtures 17/17, 263/0 include VramVersionSelection tests; real-machine/other versions/network conditions are not fully verified. No compatible release or download failure reports a clear error; DDS conversion requires manually running `DDSCreator.exe`.

## 7. Install / upgrade / uninstall issues
- Close the game and launcher before install/update; if an in-use prompt appears, StarCore own programs and converter Java are not misidentified as game processes (fixed in 0.70.1); real concurrent scenarios are not verified.
- The first 0.70.1 upgrade from legacy properties status could hit a `patch-jar` failure with automatic rollback; keep `starcore-data/backups`, retry, and save logs.
- Uninstall fixes (S10, implemented since 0.80.2, retained in 0.80.4, and passed local offline/scenario acceptance): `-RemoveFr` removes the 9 active FR files (backups and `fr-resource-cache` kept); `-RemoveModFolder` removes only the mod folder and enabled id; `-RemoveEngine` performs full cleanup and restores the newest `Miko_Rouge.bat` backup when the StarCore rewrite signature and a backup exist (transactional with rollback); UI restore-JAR linkage and wording updated. `Test-GalaxyEnv -SkipPwsh` 497/0, FastVerify 500/0 x2, UI verify 35/35 passed; real end-to-end not fully verified. If leftovers occur, keep logs/backups and use the uninstall switches in [INSTALL.md](INSTALL.md) (`-DryRun` for a dry run).

## 8. Vulkan B (Mesa Zink) / fold ball / parallel safe fallback
- **Translucent UI**: confirm 0.80.4, `render-backend` mode=vulkan/backend=vulkan and `opaquePresent=true` in `mods/galaxy-kernel/config/galaxy-kernel.properties`; save progress, fully exit and restart with the StarCore launcher. 0.80.2 `OpaqueSwapGuard` clears default-framebuffer alpha to 1.0 under Zink (RGB unchanged); probe and RGBA checks passed. If still translucent, switch back to GL and attach logs/config. Do not use an old launcher or run `starsector.exe` directly.
- **Minor battle stutter/CPU rise**: Vulkan B remains experimental; remaining stutter is more likely Zink GL->Vulkan translation/pipeline overhead. A/B showed `opaquePresent=false` had no difference, `genirBatch=false` was about the same/slightly smoother subjectively (not proven), and temporarily removing `fr.jar` was **noticeably worse** -> **keep FR, the transparency guard and default optimizations**; do not delete `fr.jar`. You may A/B `genirBatch=false` yourself (restart required), but there is no GPU frame-time baseline and no performance guarantee.
- **Fold ball/topmost anomalies**: confirm 0.80.4; the fold ball only loses `TopMost` (expected `TopMost=false`/Owner), is kept and its startup-collapsed geometry is fixed; render-mode dialogs are external topmost Swing (r11). If still abnormal, capture `uplink-no-topmost`/UI logs and report.
- **Parallel safe fallback**: six aggressive parallel switches default on; `ParallelLocks` partitions by dependency owner, session-level fallback archives legacy fallback logs; keep logs and save backups if anomalies/fallbacks occur. Ordinary encounters use the fixed temporary save `save_StarCoreBattleTemp`; campaign missions/direct battles/simulator skip it, so user progress saves are not overwritten.
- **Attribution**: see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md) for self-developed Vulkan B credit and borrowing requirements.

## 9. Reporting issues
- Provide: game version, StarCore version (0.80.4, with build/log version if relevant), reproduction steps, relevant `starsector.log` stack, StarCore log/backup directory listing, installed mods and optional component versions.
- Do not upload private data or full game files; avoid full paths containing your local username in public issues (replace them with placeholders).
- More Q&A in [FAQ.md](FAQ.md); version boundaries in [LIMITATIONS.md](LIMITATIONS.md).

