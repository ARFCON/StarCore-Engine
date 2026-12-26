<p align="right"><a href="../FAQ.md">简体中文</a> | <a href="FAQ.md">English</a></p>

# Frequently Asked Questions (FAQ - 0.80.4 fix release docs)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: **0.80.4 fix release (current, 2026-12-26)**: fixes the 0.80.3 Refit-panel crash (parallel script preclassification adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; actual policy coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending). 0.80.4 local verification: build exit 0, `TESTS passed=321 failed=0`, C# fixtures 18/18 at 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`), FastVerify 65.32s (PS5.1 500/0 + pwsh7 500/0); see [TESTING.md](../TESTING.md) section 2. **0.80.4 is published on GitHub Release `v0.80.4` (id 498519634) and deployed to D/A; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); user real-machine verification of the full 0.80.4 package is pending; 0.80.3 is the previous release (published and deployed to D/A; historical); 0.80.2 is earlier history.** Vulkan B remains experimental; full game flow/GPU frame-time baselines/full 92-mod old-save regression are not fully verified (see [LIMITATIONS.md](LIMITATIONS.md)).

## Basics
**Q1: Which version can I download now? Is 0.80.4 released?**
- The latest fix release is **v0.80.4** (2026-12-26, fixing the 0.80.3 Refit-panel crash); download per GitHub Release `v0.80.4` and `SHA256SUMS.txt` (Release link/assets/SHA are  by the maintainer); 0.80.3 is the previous release (historical); 0.80.0/0.71 are historical development names with no separate downloads; do not download old development packages from unofficial sources.

**Q2: Is StarCore paid?**
- No. It is completely free and original code is MIT; no paid tier or feature lock. Donations are optional and never affect functionality (see [README.en.md](../../README.en.md) support section).

**Q3: Do I need to install Java myself?**
- Yes. 0.70.1 does not bundle, download or install Java; provide your own **Java 17+** (JRE/JDK, any vendor). 0.80.2 (retained in 0.80.4) provides the local Java auto-discovery/switching UI, still without downloading or installing Java.

**Q4: Does StarCore modify saves or delete my config?**
- Install/update/repair/compatibility fixes back up first and roll back on failure; `saves` and user config are not deleted. Uninstall keeps user config, `saves` and `starcore-data` backups by default; only explicit `-PurgeUserConfig` clears user config.

## Features introduced since 0.80.2 (retained in 0.80.4; 0.80.2 published historical; local offline/scenario acceptance and user A/B passed)
**Q5: How does 0.80.2 Java auto-discovery/switching work?**
- Implemented: scans `JAVA_HOME`, `PATH`, game `jre`, registry (JavaSoft/Adoptium/Microsoft/Zulu/BellSoft/Corretto, etc.), common install directories and user toolchain/`.jdks` in the background, caches and deduplicates results, and lists candidate version/vendor/path; below 17 gets a low-version hint and is marked unavailable.
- Home shows the active Java; "Change Java" saves `javaPath`, restores automatic mode, rescans and browses for `java.exe`/a JDK directory; an invalid selection prompts and falls back to automatic order. 0.80.2 (retained in 0.80.4) provides auto-discovery/switching UI; resolution order is still `--java` -> `javaPath` -> game `jre` -> `JAVA_HOME` -> `PATH`. C# fixtures 17/17, 263/0 cover JavaDiscovery/JavaPreferences; real-machine/user-environment/real multi-Java setups are not fully verified.

**Q6: Will the 0.80.2 home page change?**
- Implemented: overview has 3 primary actions (one-click install/update, launch game, select/identify directory) + 3 status cards (GAME directory, JAVA environment, COMPONENTS) + 6 common tiles (Java manager, component workshop, mod manager, game configuration, features and optimization, backup and rollback); administrator launch, priority launch, update software, uninstall and aggressive parallelism move under More/Advanced; left navigation is grouped. Verified layout: no scrolling at 1280x920, scrollable at 1000x680, no overlap, UI 35/35 (`-SkipScreenshots`; TopMost/page-text checks and layout dumps at both resolutions); real-machine/full manual clicking is not fully verified.

**Q7: What is FleetCounts? What did 0.80.2 fix?**
- StarCore provides runtime caches for fleet sensor profile/strength. In 0.70.1, a null `member.getStats()` (and similar cases) in that cache can throw an NPE and crash.
- **Implemented since 0.80.2 (retained in 0.80.4)**: when cache computation cannot be trusted (null members, null `stats`, empty member list, expected data exceptions), it fails open (marks unavailable/signature-unavailable and falls back to vanilla `CampaignFleet.updateCounts()`); never reuses stale base values after invalidation; `fleetCacheMetrics` (default `false`) controls observation counters and rate-limited failure logging (`fleet-cache-metrics.log`, max 64 lines per process and 1 line per 5 seconds); sibling caches (FleetStrength, TacticalModuleStrength, advance hooks, etc.) are hardened; TestMain passes 313/0; real-machine/user environments not fully verified; 0.70.1 does not include this fix, included since 0.80.2.

**Q8: What is VramOptimizer (VO) version matching?**
- In the component workshop, selecting VramOptimizer reads the current game version and selects a compatible `win-x64-sc.zip` release from official GitHub Releases (drafts/prereleases filtered; matched by target game version in `mod_info.json`); no compatible release gives a clear error instead of silently installing the wrong version.
- The 0.80.2 release (retained in 0.80.4) implemented this and passed real-network Resolve **3/3**: `0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error` (GitHub API rate limit remaining 36 at that run); C# fixtures 17/17, 263/0 include VramVersionSelection; real-machine/other game versions/network conditions not fully verified; VramOptimizer DDS conversion still requires manually running its `DDSCreator.exe`.

**Q9: What happened with the Moci crash? Has StarCore fixed it?**
- **Confirmed fact**: a user reported that Moci Hi-V lightsaber hitting the risk miner Yuhui nanovirus swarm shield triggered a `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception, ending with `CombatMain` exit code 1. In the public `erenamochizuki/Moci-ShipPack` repository, `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` has `SparkRenderer.render` calling LWJGL directly; `initGpu` catches exceptions, but `render` finally still calls `ARBVertexArrayObject.glBindVertexArray(oldVao)` (user log stack line 757); without a context the exception escapes and terminates the game. Whether the FR render thread triggers it is still under investigation.
- **Implemented since 0.80.2 (retained in 0.80.4; local offline verification; no claim of fixing the rendering root cause)**: Moci RenderGuard only guards `Moci_MeleeHitEffects$SparkRenderer` methods `render`/`cleanup`/`deleteGpu` with a fail-open fallback — after the first `Throwable` it disables the renderer and logs once (`MOCI_RENDER_GUARD disabled=true ...`), and later `render` returns immediately; does not edit user mods, other classes/methods, or fix the rendering root cause; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; offline TestMain 313/0 includes 2 new tests. Whether the FR render thread triggers it remains unconfirmed.
- **The user environment has not been verified on a real machine**; no guarantee for all user environments and this fallback is not a claim that the rendering issue is fixed. See the Moci section in [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for interim workarounds.

## Usage and components
**Q10: Why are FR/Hypernova/VramOptimizer missing after launch?**
- Since 0.70.1 all components are optional, unchecked by default and never force-installed; StarCore no longer ships a `bundled/` component archive. Select them manually in the component workshop to download from official Releases, or import a local zip. Missing optional components do not block basic launch; runtime compatibility is not verified on real machines. 0.80.2 A/B showed temporarily removing `fr.jar` is noticeably worse — **keeping FR is recommended**; do not delete it.

**Q11: I used Miko/JDK25 before; what about legacy launch files?**
- The 0.70.1 launcher builds arguments itself and does not read/generate `Miko_Simple.txt`, `Miko_Lite.txt`, `Miko_Info.txt`, `vmparams`, `fr.vmparams` or argfiles; only legacy `Miko_Rouge.bat` is backed up as `.bak-galaxykernel-*` and rewritten to call `GalaxyKernelLauncher.exe`; old JDK directories are not auto-deleted. In the 0.80.2 release (retained in 0.80.4), uninstalling with the engine option (`-RemoveEngine`) restores the newest backup when the current file is the StarCore-rewritten bat; `-RemoveModFolder` alone does not restore it (see [BAKING.md](../BAKING.md)).

**Q12: How do I verify downloads?**
- Compare against the Release asset page or repository `SHA256SUMS.txt`; in PowerShell run `Get-FileHash .\StarCore-Engine-v0.80.4-final.zip -Algorithm SHA256`. Do not download 0.80.4 or historical development packages from unofficial sources.

**Q13: What is Vulkan B (Mesa Zink)? Why is the UI translucent / combat slightly stuttering?**
- Vulkan B is an **experimental** renderer backend introduced in 0.80.2 (retained in 0.80.4): a local Mesa Zink payload (Mesa 26.3.3, not distributed in the repo/package) translates GL calls to Vulkan; after first selecting it, save progress, fully exit and restart with the StarCore launcher; the in-game `InteractionDialog` gives a 5-step guide.
- **UI transparency fix**: `OpaqueSwapGuard` registers only under Zink and clears default-framebuffer alpha to 1.0 before `ContextGL.swapBuffers()` (RGB unchanged, restores scissor/color mask/FBO); probe measured about 3-6 us/frame, RGBA correctness passed, ordinary GL is unaffected. If still translucent, confirm 0.80.2, `render-backend` mode=vulkan, `opaquePresent=true`, save/exit/restart; otherwise switch back to GL and keep logs.
- **Battle stutter A/B (user real machine)**: `opaquePresent=false` was about the same (transparent UI expected); `genirBatch=false` was about the same/slightly smoother subjectively (not proven); temporarily removing `fr.jar` was **noticeably worse** -> **keep FR, the guard and default optimizations (`opaquePresent=true`, `genirBatch=true`)**; remaining minor stutter/CPU rise is more likely Zink translation/pipeline overhead, with no GPU frame-time baseline yet.
- There are 79 config keys in `mods/galaxy-kernel/config/galaxy-kernel.properties`; restart after changes. Vulkan B remains experimental and cannot make the same performance/compatibility promises as the standard GL path.

**Q14: What changed in 0.80.2 for the fold ball, parallelism, player ship and attribution?**
- **Fold ball** only removes window topmost (`TopMost=false`/Owner), keeping the ball and fixing startup-collapsed geometry; external topmost Swing `DesktopModeDialog` (r11) and in-game dialogs provide mode selection.
- **Six aggressive parallel switches default on** (campaign/market/manager/entity/script/mergeMarketPhases), with `ParallelLocks` dependency-owner partitions, session-level fallback and archived legacy fallback logs; anomalies can fall back to vanilla, but full flow/92-mod regression is untested.
- **Player ship** `crewComposition` retention fix allows participation; HUD shows `FPS + AllCore Idle`; `RENDER_FABRIC` is off by default when FR exists or Vulkan B is active.
- **Self-developed Vulkan B attribution/borrowing requirement**: headers of 14 related self-developed files credit `StarCore Engine / ARFCON` (Copyright (c) 2026 StarCore Engine Contributors, source https://github.com/ARFCON/StarCore-Engine, MIT); **borrowing, referencing, copying, modifying or redistributing requires retaining this credit and source link under MIT**; see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).

## License and support
- StarCore original code is MIT; third-party notices (Combat Turbo 0.9.5, ASM, etc.) are in [COMPLIANCE.md](COMPLIANCE.md); not an official Fractal Softworks project and no game files are included.
- **Self-developed Vulkan B attribution/borrowing requirement**: credit `StarCore Engine / ARFCON`, source https://github.com/ARFCON/StarCore-Engine; borrowing/copying/modifying/redistributing requires retaining the credit and source link under MIT; see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md). Mesa Zink is a third-party MIT local payload not distributed in the package.
- Donations are optional and never affect functionality: see Alipay/WeChat QR codes in [README.en.md](../../README.en.md#support-and-donations); images are in `docs/assets/donate-alipay.jpg` and `docs/assets/donate-wechat.png`.

