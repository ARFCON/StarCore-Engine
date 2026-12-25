<p align="right"><a href="../FAQ.md">简体中文</a> | <a href="FAQ.md">English</a></p>

# Frequently Asked Questions (FAQ - 0.71 development docs)

> Stale: 2026-12-25 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md)
> Version note: `main` development build **0.71.0 (placeholder)**; **the 0.71 development build is implemented and has passed local offline/scenario acceptance**; Release unpublished, latest stable release remains **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**; real-machine, user-environment and real-network verification is not fully proven; no automatic publishing.

## Basics
**Q1: Which version can I download now? Is 0.71 released?**
- The latest stable release is **v0.70.1**; download only `final.zip` / `mod.zip` from [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1). 0.71 is a `main` development build (version placeholder 0.71.0), implemented and passed local offline/scenario acceptance: **no Release has been published and no download link exists**; releases are not created or deployed automatically.

**Q2: Is StarCore paid?**
- No. It is completely free and original code is MIT; no paid tier or feature lock. Donations are optional and never affect functionality (see [README.en.md](../../README.en.md) support section).

**Q3: Do I need to install Java myself?**
- Yes. 0.70.1 does not bundle, download or install Java; provide your own **Java 17+** (JRE/JDK, any vendor). The 0.71 development build implements the local Java auto-discovery/switching UI, still without downloading or installing Java.

**Q4: Does StarCore modify saves or delete my config?**
- Install/update/repair/compatibility fixes back up first and roll back on failure; `saves` and user config are not deleted. Uninstall keeps user config, `saves` and `starcore-data` backups by default; only explicit `-PurgeUserConfig` clears user config.

## Implemented 0.71 development features (local offline/scenario acceptance passed; Release unpublished)
**Q5: How does 0.71 Java auto-discovery/switching work?**
- Implemented: scans `JAVA_HOME`, `PATH`, game `jre`, registry (JavaSoft/Adoptium/Microsoft/Zulu/BellSoft/Corretto, etc.), common install directories and user toolchain/`.jdks` in the background, caches and deduplicates results, and lists candidate version/vendor/path; below 17 gets a low-version hint and is marked unavailable.
- Home shows the active Java; "Change Java" saves `javaPath`, restores automatic mode, rescans and browses for `java.exe`/a JDK directory; an invalid selection prompts and falls back to automatic order. 0.70.1 only accepts a path and resolves `--java` -> `javaPath` -> game `jre` -> `JAVA_HOME` -> `PATH`. C# fixtures 8/74/0 cover JavaDiscovery/JavaPreferences; real-machine/user-environment/real multi-Java setups are not fully verified.

**Q6: Will the 0.71 home page change?**
- Implemented: overview has 3 primary actions (one-click install/update, launch game, select/identify directory) + 3 status cards (GAME directory, JAVA environment, COMPONENTS) + 6 common tiles (Java manager, component workshop, mod manager, game configuration, features and optimization, backup and rollback); administrator launch, priority launch, update software, uninstall and aggressive parallelism move under More/Advanced; left navigation is grouped. Verified layout: no scrolling at 1280x920, scrollable at 1000x680, no overlap, UI verify 15/15 (smoke-pages/uninstall/java, dumps and screenshots at both resolutions); real-machine/full manual clicking is not fully verified.

**Q7: What is FleetCounts? What will 0.71 fix?**
- StarCore provides runtime caches for fleet sensor profile/strength. In 0.70.1, a null `member.getStats()` (and similar cases) in that cache can throw an NPE and crash.
- **Implemented in the 0.71 development build**: when cache computation cannot be trusted (null members, null `stats`, empty member list, expected data exceptions), it fails open (marks unavailable/signature-unavailable and falls back to vanilla `CampaignFleet.updateCounts()`); never reuses stale base values after invalidation; `fleetCacheMetrics` (default `false`) controls observation counters and rate-limited failure logging (`fleet-cache-metrics.log`, max 64 lines per process and 1 line per 5 seconds); sibling caches (FleetStrength, TacticalModuleStrength, advance hooks, etc.) are hardened; TestMain passes 218/0; real-machine/user environments not fully verified; 0.70.1 does not include this fix.

**Q8: What is VramOptimizer (VO) version matching?**
- In the component workshop, selecting VramOptimizer reads the current game version and selects a compatible `win-x64-sc.zip` release from official GitHub Releases (drafts/prereleases filtered; matched by target game version in `mod_info.json`); no compatible release gives a clear error instead of silently installing the wrong version.
- The 0.71 development build implemented this and passed real-network Resolve **3/3**: `0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error` (GitHub API rate limit remaining 36 at that run); C# fixtures 8/74/0 include VramVersionSelection; real-machine/other game versions/network conditions not fully verified; VramOptimizer DDS conversion still requires manually running its `DDSCreator.exe`.

**Q9: What happened with the Moci crash? Has StarCore fixed it?**
- **Confirmed fact**: a user reported that Moci Hi-V lightsaber hitting the risk miner Yuhui nanovirus swarm shield triggered a `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception, ending with `CombatMain` exit code 1. In the public `erenamochizuki/Moci-ShipPack` repository, `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` has `SparkRenderer.render` calling LWJGL directly; `initGpu` catches exceptions, but `render` finally still calls `ARBVertexArrayObject.glBindVertexArray(oldVao)` (user log stack line 757); without a context the exception escapes and terminates the game. Whether the FR render thread triggers it is still under investigation.
- **Implemented in the 0.71 development build (local offline verification; no claim of fixing the rendering root cause)**: Moci RenderGuard only guards `Moci_MeleeHitEffects$SparkRenderer` methods `render`/`cleanup`/`deleteGpu` with a fail-open fallback — after the first `Throwable` it disables the renderer and logs once (`MOCI_RENDER_GUARD disabled=true ...`), and later `render` returns immediately; does not edit user mods, other classes/methods, or fix the rendering root cause; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; offline TestMain 218/0 includes 2 new tests. Whether the FR render thread triggers it remains unconfirmed.
- **The user environment has not been verified on a real machine**; no guarantee for all user environments and this fallback is not a claim that the rendering issue is fixed. See the Moci section in [TROUBLESHOOTING.md](TROUBLESHOOTING.md) for interim workarounds.

## Usage and components
**Q10: Why are FR/Hypernova/VramOptimizer missing after launch?**
- Since 0.70.1 all components are optional, unchecked by default and never force-installed; StarCore no longer ships a `bundled/` component archive. Select them manually in the component workshop to download from official Releases. Missing optional components do not block basic launch; runtime compatibility is not verified on real machines.

**Q11: I used Miko/JDK25 before; what about legacy launch files?**
- The 0.70.1 launcher builds arguments itself and does not read/generate `Miko_Simple.txt`, `Miko_Lite.txt`, `Miko_Info.txt`, `vmparams`, `fr.vmparams` or argfiles; only legacy `Miko_Rouge.bat` is backed up as `.bak-galaxykernel-*` and rewritten to call `GalaxyKernelLauncher.exe`; old JDK directories are not auto-deleted. In the 0.71 development build, uninstalling with the engine option (`-RemoveEngine`) restores the newest backup when the current file is the StarCore-rewritten bat; `-RemoveModFolder` alone does not restore it (see [BAKING.md](../BAKING.md)).

**Q12: How do I verify downloads?**
- Compare against the Release asset page or repository `SHA256SUMS.txt`; in PowerShell run `Get-FileHash .\StarCore-Engine-v0.70.1-final.zip -Algorithm SHA256`. Do not download 0.71 packages from unofficial sources.

## License and support
- StarCore original code is MIT; third-party notices (Combat Turbo 0.9.5, ASM, etc.) are in [COMPLIANCE.md](COMPLIANCE.md); not an official Fractal Softworks project and no game files are included.
- Donations are optional and never affect functionality: see Alipay/WeChat QR codes in [README.en.md](../../README.en.md#support-and-donations).

