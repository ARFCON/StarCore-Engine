<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# StarCore Engine

![Release](https://img.shields.io/badge/release-v0.80.3%20stable-blue) ![Main](https://img.shields.io/badge/main-0.80.3-blue) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange) ![License](https://img.shields.io/badge/license-MIT-green) ![Docs](https://img.shields.io/badge/docs-%E4%B8%AD%20%2F%20EN-blue)

> **Version and release status**: This page covers **StarCore Engine 0.80.3** (released 2026-12-26, [GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3)). It includes all cumulative fixes since 0.80.2 (Vulkan B second root cause + repatch iron rule, motion D62-23, self+inheritance-chain script-parallel preclassification + niko_MPC CME fix, EntityLookup concurrency; niko base + 5 concrete subclasses 6/6 back on main thread; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending)) while retaining the 0.80.2 Vulkan B fallback/transparency fixes, component workshop and Vulkan B attribution. **User real-machine short-run test on 2026-12-26 21:37-21:39 confirmed Vulkan `applied/mesa-zink-verified`, `ZINK_GL_CAPTURE`, no `configure failed`; full 0.80.3 release-package re-verification, long runs and multi-monitor motion remain unproven** — see [docs/LIMITATIONS.md](docs/LIMITATIONS.md).
> **0.80.3 local verification**: build exit 0, `MAIN_COMPILE_OK sources=239`, `TESTS passed=320 failed=0`, agent 888939 B, combined 1843266 B; C# fixtures 18/18, 334/0, `compileWarnings=0` (`UiMotionTests` 71/0); real D-class probes: niko base + 5 concrete subclasses 6/6=true, `qolp_clock=true`, `BUtil_CampaignEFS=true`, `No101_VoyagerDerelictFleetManager=false`, `No101_DerelictFleetManager=true`; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending); FastVerify passed (PS5.1 500/0 + pwsh7 500/0, 66.36s), packaging and final asset sizes/SHA per the Release and release notes; see [docs/TESTING.md](docs/TESTING.md) section 2.
> Free and open source (MIT). Not an official Fractal Softworks project. Does not include Starsector game files or any Java runtime.

StarCore Engine is a visual performance and compatibility console for **Starsector 0.98a-RC8 on Windows**. It brings installation/updates, Java 17+ selection, launcher argument construction, JAR and runtime optimization, compatibility fixes, mod management, game settings, backup/rollback, an optional component workshop and experimental **Vulkan B (Mesa Zink)** renderer switching into one window.

## Features

| Status | Capability | Notes |
|---|---|---|
| Released in 0.80.3 | Vulkan B second root cause and repatch iron rule | `ZinkProbe.captureRenderThreadGl()` caches an immutable GL snapshot taken on the render thread by `OpaqueSwapGuard.forceOpaque()`; logs `ZINK_GL_CAPTURE`/`OPAQUE_PRESENT glcapture=...`; user real-machine 2026-12-26 21:37-21:39 confirmed `applied/mesa-zink-verified`, `ZINK_GL_CAPTURE thread=Thread-2-FR-Render`, no `configure failed`. Old perf classes in `starfarer_obf.jar` shadow the new agent, so **any perf helper change must repatch `starfarer_obf.jar` and verify; replacing the agent jar alone is not enough**. |
| Released in 0.80.3 | Self+inheritance-chain script-parallel preclassification + niko_MPC CME fix + EntityLookup concurrency | `ScriptThreadPolicy` scans `MainThreadScript`, GL/render/graphics/UI/Swing references, and script-list mutators (`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`) in the class itself, its superclass chain and interfaces; niko base + 5 concrete subclasses 6/6 back on the main thread, no longer triggering the `CampaignEngine.removeScript` CME on workers; single-script failure isolates the class without `FALLBACK`; `EntityLookup`/Map/Patch concurrency hardened; real D-class probes: niko 6/6=true, `qolp_clock=true`, `BUtil_CampaignEFS=true`, `No101_VoyagerDerelictFleetManager=false`, `No101_DerelictFleetManager=true`; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending). |
| Released in 0.80.3 | Motion policy D62-23 | Every 400ms only a `GetForegroundWindow()` foreground snapshot, no `EnumWindows`; pauses only for other apps fullscreen/overscan/maximized covering the work area; `UiMotionTests` 71/0; real multi-monitor/DPI/foreground switching unverified. |
| Retained from 0.70.1 / 0.80.2 | User-provided Java 17+ | No bundled, downloaded or installed Java; resolves `--java` -> `javaPath` -> game `jre` -> `JAVA_HOME` -> `PATH`; blocks launch below Java 17. |
| Retained from 0.70.1 / 0.80.2 | Self-built launch arguments | Builds classpath, main class, `--add-opens`, agents, safe mode and memory arguments; keeps verification-disable flags and `useLegacyMergeSort`; does not read/generate legacy Miko or `vmparams` launch arguments. |
| Retained from 0.70.1 / 0.80.2 | Compatibility fixes and rollback | Automatic LunaLib `frfix` class injection and stale font DDS cache cleanup with backup and rollback; backed-up rewrite of legacy `Miko_Rouge.bat`; VIC compatibility fix. |
| Released in 0.80.2, retained in 0.80.3 | Optional component workshop | FR, Hypernova and VramOptimizer are optional, unchecked by default and never force-installed; download from official GitHub Releases or import a local zip; component binaries are not bundled. |
| Released in 0.80.2, retained in 0.80.3 | Java auto-discovery and switching | Scans local Java in the background and caches results (with low-version hints), showing version/vendor/path; home shows the active Java and allows switching/rescanning/browsing for `java.exe`; invalid selection falls back automatically; no Java download or installation. |
| Released in 0.80.2, retained in 0.80.3 | Home, menu and fold ball | 3 primary actions + 3 status cards + 6 common tiles; the fold ball only loses window topmost status (`TopMost=false`/Owner), is kept and its startup collapsed geometry is fixed; external topmost Swing render-mode dialog (r11) and in-game `InteractionDialog` recommendation. |
| Released in 0.80.2, retained in 0.80.3 | FleetCounts safe fallback | Fail-open: null members/null stats/expected exceptions invalidate and fall back to vanilla logic without crashing or reusing stale cache; `fleetCacheMetrics` (default false) controls observation counters and rate-limited failure logging; sibling caches hardened. |
| Released in 0.80.2, retained in 0.80.3 | VO version matching | Selects a compatible official VramOptimizer release for the current game version; clear error when none; real network Resolve 3/3 (rate limit remaining 36); DDS conversion still requires manual `DDSCreator.exe`; other versions/networks not fully verified. |
| Released in 0.80.2, retained in 0.80.3 | Moci RenderGuard | Only guards `SparkRenderer` `render`/`cleanup`/`deleteGpu`: after first exception it disables the renderer and logs once; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; does not fix rendering root cause or edit the mod. |
| Released in 0.80.2, retained in 0.80.3 (Vulkan B remains experimental) | Vulkan B (Mesa Zink) and transparency fix | Launcher/in-game Vulkan B recommendation and 5-step guide; `OpaqueSwapGuard` fixes launcher/game UI translucency under Zink; `opaquePresent=true` and `genirBatch=true` can be switched for A/B; A/B showed keeping FR, the guard and default optimizations. |
| Released in 0.80.2, retained in 0.80.3 | Aggressive parallelism defaults with fallback | Six aggressive parallel switches default on; `ParallelLocks` partitions by dependency owner, session-level fallback and archived legacy fallback logs; anomalies can still fall back to vanilla paths. |
| Released in 0.80.2, retained in 0.80.3 | Player-ship battle fix and HUD | Player ship `crewComposition` retention fix allows participation; HUD shows `FPS + AllCore Idle`; `RENDER_FABRIC` is off by default when FR exists or Vulkan B is active. |
| Released in 0.80.2, retained in 0.80.3 | Self-developed Vulkan B attribution requirement | Attribution added to 14 self-developed Vulkan B Java file headers; new [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md): borrowing/reusing/copying/rewriting/redistributing requires retaining StarCore Engine / ARFCON credit and the source link under MIT. |

## Architecture

```mermaid
flowchart LR
  U[User] --> C[GalaxyKernelCore Console]
  C --> E[Configure-GalaxyEnv: install/repair/uninstall]
  C --> J[JavaDiscovery / JavaRuntime]
  J --> L[GalaxyKernelLauncher]
  L --> R[Render mode: GL / experimental Vulkan B]
  E --> D[Game root / mods / config / backup and rollback]
  L --> G[Starsector 0.98a-RC8]
  L --> A[Galaxy Agent: ASM / Compat / caches and parallelism]
  A --> G
  A -. fallback to vanilla when cache cannot compute .-> G
  R -. Vulkan B: local Mesa Zink payload + OpaqueSwapGuard .-> G
  C -. optional, manual .-> W[Component workshop: FR / Hypernova / VramOptimizer]
  W -. official GitHub Releases or local zip .-> G
```

## New in the 0.80.3 release (cumulative fixes since 0.80.2; inherits 0.80.2/0.80.1 features)

- **Vulkan B second root cause**: the Genir render thread holds the GL context; `OpaqueSwapGuard.forceOpaque()` calls `ZinkProbe.captureRenderThreadGl()` on the render thread to cache an immutable GL snapshot, used when the current thread cannot read GL; Zink always registers the capture hook at startup; new logs `ZINK_GL_CAPTURE`, `OPAQUE_PRESENT glcapture=REGISTERED|SKIPPED`. User real-machine short-run test on 2026-12-26 21:37-21:39: `OPAQUE_PRESENT switch=true glcapture=REGISTERED`, `ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok` (Mesa zink Vulkan 1.4 / Mesa 26.3.3), `render-backend` `applied/reason=mesa-zink-verified`, battle-mode `applied=vulkan`, no `configure failed`/new `NoSuchMethodError`. **Long runs and multi-monitor motion remain unproven**.
- **Repatch root cause / iron rule**: when only the agent jar is updated, old perf classes inside the user's `starfarer_obf.jar` shadow the new agent (old `OpaqueSwapGuard`/`ZinkProbe`/`AggressiveScriptBatch`); you must back up and repatch `starfarer_obf.jar` (restore original baseline -> patch -> inject `frfix`) and verify the state jar digest/sourceFingerprint, new jar classes and independent class-loading probes. **Any perf helper change must repatch, never replace only the agent jar.**
- **Self+inheritance-chain script-parallel preclassification + niko_MPC CME fix + EntityLookup concurrency**: preclassify main-thread scripts, GL/render/graphics/UI/Swing references, and recursively scan script-list mutators (`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`) in the class itself, its superclass chain and interfaces; niko base + 5 concrete subclasses 6/6 back on the main thread, no longer calling `CampaignEngine.removeScript` on workers (CME fix); single-script failure isolates the class (`aggressive-script-isolated`, no `FALLBACK`, SCRIPT does not trip, other scripts continue in parallel); `EntityLookup`/Map/Patch concurrency hardened. Real D-class probes: niko 6/6=true, `qolp_clock=true`, `BUtil_CampaignEFS=true`, `No101_VoyagerDerelictFleetManager=false`, `No101_DerelictFleetManager=true`; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending); in the 2026-12-26 21:37-21:39 real-machine run (pre-fix sequence) the new run had only 1 `aggressive-script-isolated` (niko_MPC CME) and no `FALLBACK`. **Long-term behavior of other scripts/indirect references is unproven**.
- **Motion policy D62-23**: every 400ms only a `GetForegroundWindow()` foreground snapshot, no window enumeration; pauses only for other apps fullscreen/overscan or maximized covering the work area; in-progress scrolling under ReducedMotion completes immediately and stops the timer; display refresh rate and game FPS are unchanged; real multi-monitor/DPI/foreground switching is unverified.
- **Version unification and verification**: 0.80.3 is unified across config/mod/engine/installer/acceptance files; local build exit 0, `MAIN_COMPILE_OK sources=239`, `TESTS passed=320 failed=0`, agent 888939 B, combined 1843266 B; C# 18 fixtures 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`). FastVerify passed (PS5.1 500/0 + pwsh7 500/0, 66.36s); packaging and final asset sizes/SHA are completed by the maintainer before release, per the Release and release notes.

**0.80.3 is released** (2026-12-26); GitHub Release [v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3) provides `final.zip` and `-mod.zip`; final sizes/SHA256 are authoritative on the Release assets and repository `SHA256SUMS.txt`. 0.80.2 is the previous release. Full 0.80.3 release-package re-verification, long runs and multi-monitor motion remain unproven — see [docs/TESTING.md](docs/TESTING.md) section 2 and [docs/LIMITATIONS.md](docs/LIMITATIONS.md).

### 1. Java auto-discovery and switching
- Discovery sources: `JAVA_HOME`, `PATH`, the game root `jre`, the Windows registry (JavaSoft / Adoptium / Microsoft / Zulu / BellSoft / Corretto, etc.), common install directories and user toolchain/`.jdks` directories.
- Scans in the background and caches results; lists candidate Java runtimes with version, vendor and path, deduplicated; runtimes below 17 get a low-version hint and are marked unavailable; **no Java is downloaded or installed**.
- Home shows the current Java (version/source/path/count) and a "Change Java" entry; the dialog supports selecting and saving `javaPath`, restoring automatic mode, rescanning, and browsing for `java.exe`/a JDK directory.
- If the selected runtime becomes invalid, it prompts and falls back to the automatic order; C# fixtures 18/18, 334/0 cover JavaDiscovery/JavaPreferences tests; real multi-Java and user environments are not fully verified.

### 2. Home, menu and fold ball
- 3 primary actions: **one-click install/update, launch game, select/identify directory**; 3 status cards: **GAME directory, JAVA launch environment, COMPONENTS**; 6 common tiles: **Java manager, component workshop, mod manager, game configuration, features and optimization, backup and rollback**.
- Administrator launch, priority launch, update software, uninstall and aggressive parallelism move under More/Advanced; left navigation is grouped into Start/Game/Tools/Advanced while keeping all entries; three-step onboarding: choose directory -> install -> launch.
- **Fold ball topmost removal**: only the window topmost flag is removed (`TopMost=false`/Owner); the fold ball is kept and the startup-collapsed geometry bug is fixed; the `uplink-no-topmost` UI check validates `TopMost=false`/no `TopMost=true`.
- Verified layout: no scrolling at 1280x920, scrolling at 1000x680, no overlap; UI 35/35 (`-SkipScreenshots`, verifying `TopMost` and page text); real-machine/full manual clicking is not fully verified.

### 3. FleetCounts safe fallback
- When cache computation hits null members, null `stats`, an empty member list or expected data exceptions, it fails open (marks unavailable/signature unavailable and falls back to vanilla `CampaignFleet.updateCounts()`), without crashing or reusing old base values.
- `fleetCacheMetrics` (default `false`) controls observation counters and rate-limited failure logging (`fleet-cache-metrics.log`, at most 64 lines per process and 1 line per 5 seconds); observation never breaks fail-open paths.
- Sibling runtime caches (FleetStrength, TacticalModuleStrength, advance hooks, etc.) are hardened as well; Java tests 320/0 pass; real-machine/user environments are not fully verified.

### 4. VO (VramOptimizer) version matching
- Reads the current game version and selects a compatible `win-x64-sc.zip` release from official GitHub Releases; draft/prerelease entries are filtered and the target game version is matched.
- Real network Resolve **3/3 passed**: `0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error`; GitHub API rate limit remaining 36 at that run.
- No compatible release or a network failure produces a clear error and preserves an existing usable component; it never silently installs the wrong version; VramOptimizer DDS/BC7 conversion still requires manually running its external `DDSCreator.exe`; real-machine/other game versions/network conditions are not fully verified.

### 5. Moci RenderGuard (fallback only; no claim of fixing the rendering root cause)
- **Confirmed fact**: a user reported that the Moci Hi-V lightsaber hitting the risk miner Yuhui nanovirus swarm shield triggered a `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception, ending with `CombatMain` exit code 1. In the public `erenamochizuki/Moci-ShipPack` repository, `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` has `SparkRenderer.render` calling LWJGL directly; `initGpu` catches exceptions, but the `finally` block in `render` still calls `ARBVertexArrayObject.glBindVertexArray(oldVao)` (user log stack line 757), so without a context the exception escapes and terminates the game. Whether the FR render thread triggers this is still under investigation and is not concluded.
- **Included in 0.80.2**: Moci RenderGuard only guards `Moci_MeleeHitEffects$SparkRenderer` methods `render`/`cleanup`/`deleteGpu` with a fail-open fallback; after the first `Throwable` it disables that renderer and logs once (`MOCI_RENDER_GUARD disabled=true ...`), and later `render` calls return immediately; it does not modify user mods, does not modify other classes/methods, and **does not fix the rendering root cause**; it can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; local tests 320/0 include related new tests.
- **The user environment has not been fully verified on a real machine**; no guarantee is made for all user environments and this fallback is not a claim that the rendering issue is fixed.

### 6. Uninstall fixes (S10)
- `-RemoveFr` removes the 9 active FR files (`fr.jar`, `fr-resource-cache-agent.jar`, `fr.version.txt`, `fr.exe`, `fr.bat`, `fr.noterminal.bat`, `fr.readme.txt`, `fr.vmparams`, `FR_SS.ico`; backups and `fr-resource-cache` are kept, only `-PurgeUserConfig` clears the cache).
- `-RemoveModFolder` removes only `mods/galaxy-kernel` and the enabled id; `-RemoveEngine` performs full cleanup and restores the newest `Miko_Rouge.bat` backup when the current file has the StarCore rewrite signature and a backup exists (action `restore-miko-bat`, rule `UNINSTALL-MIKO-BAT`, transactional with rollback); no backup/mismatched signature/`-RemoveModFolder` alone leave the bat untouched.
- The UI uninstall dialog links "restore original game JAR backup" with the engine checkbox (when unchecked, keeps the StarCore JAR patch with a warning); local `Test-GalaxyEnv -SkipPwsh` 497/0 (0.80.2 baseline), FastVerify passed (0.80.3: PS5.1 500/0 + pwsh7 500/0, 66.36s; 0.80.2 baseline 72.44s), UI 35/35 passed; real-machine end-to-end not fully verified.

### 7. Vulkan B (Mesa Zink, experimental), transparency fix and battle-performance A/B
- **Vulkan B is an experimental renderer backend**: when selected in the console/launcher it translates GL calls to Vulkan via a local Mesa Zink payload (Mesa 26.3.3, not distributed in the repo/release package); after first selecting, save progress and fully exit, then restart with the StarCore launcher.
- **Transparency fix (`OpaqueSwapGuard`, retained)**: registered only when launched under Zink; before `ContextGL.swapBuffers()` it only clears default framebuffer alpha to 1.0 (RGB unchanged, restores scissor/color mask/FBO), fixing translucent launcher and game UI; ordinary GL launches do not register it and are unaffected. Independent probe measured about **3-6 us/frame**, whole-frame difference from baseline within noise; RGBA correctness `64,127,191,127 -> 64,127,191,255` (RGB unchanged).
- **New config keys (79 keys)**: `opaquePresent=true` (Vulkan B transparency guard; setting `false` restores translucency, diagnostics only) and `genirBatch=true` (FR command batching) in `mods/galaxy-kernel/config/galaxy-kernel.properties`; restart the game after changing.
- **Battle performance A/B (2026-12-26, user real-machine)**: A with `opaquePresent` off was roughly the same as before (transparent UI expected); B with `genirBatch` off was also roughly the same/slightly smoother subjectively (not proven); C with `fr.jar` temporarily removed was **noticeably worse** -> **keep FR, the transparency guard and default optimizations (`opaquePresent=true`, `genirBatch=true`)**; do not remove components. Remaining minor stutter/CPU increase is more likely Zink GL->Vulkan translation/pipeline overhead; Vulkan B remains experimental with no real-game GPU frame-time/CPU quantitative baseline yet.
- **In-game recommendation and temporary-save strategy**: `InteractionDialog` recommends Vulkan B with a 5-step guide; ordinary encounters use the fixed temporary save `save_StarCoreBattleTemp`; campaign missions/direct battles/simulator skip it; user progress saves are not overwritten.
- **Self-developed Vulkan B attribution**: see section 11 below and [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md).

### 8. Aggressive parallelism defaults and fallback
- Six aggressive parallel switches default on: campaign / market / manager / entity / script / mergeMarketPhases; `ParallelLocks` partitions by dependency owner, session-level fallback and archived legacy fallback logs; anomalies can still fall back to vanilla paths; unverified gains are not promised.
- Parallel/cache changes keep vanilla fallbacks and diagnostic logs; full real-machine flow and full 92-mod regression are not tested.

### 9. Player-ship participation, HUD and render orchestration
- Player-ship `crewComposition` retention fix lets the player ship participate; related null-member/data-exception paths do not break vanilla fallback.
- HUD shows `FPS + AllCore Idle`; `RENDER_FABRIC` is off by default when FR exists or Vulkan B is active; external topmost Swing `DesktopModeDialog` (r11) and in-game `RenderModeSelectDialog`/`BattleModePromptPlugin` provide renderer selection and guidance.

### 10. Component workshop and retained compatibility fixes
- FR / Hypernova / VramOptimizer are optional, unchecked by default, never forced and not distributed with the package; download manually from official Releases in the component workshop or import a local zip; component runtime compatibility is not verified on real machines.
- VIC compatibility fix, LunaLib `frfix` auto-fix, font DDS cache cleanup and legacy `Miko_Rouge.bat` rewrite are retained (see the 0.70.1 baseline).

### 11. Self-developed Vulkan B attribution and borrowing requirement
- Attribution/copyright headers were added to self-developed Vulkan B files (`StarCore Engine / ARFCON`, Copyright (c) 2026 StarCore Engine Contributors, source `https://github.com/ARFCON/StarCore-Engine`, MIT): `src/perf/galaxy/render/{ZinkDriver,ZinkDriverCli,ZinkPreload,ZinkProbe,RenderBackendState,BattleRenderMode,BattleRenderGuidance,RenderModePanel,ModeDialogSurface,OpaqueSwapGuard}.java`, `src/perf/galaxy/agent/OpaquePresentTransformer.java`, `src/perf/galaxy/mod/{DesktopModeDialog,RenderModeSelectDialog,BattleModePromptPlugin}.java`.
- **If you borrow, reference, copy, modify or redistribute StarCore self-developed Vulkan B modules, retain the "StarCore Engine / ARFCON" credit and link https://github.com/ARFCON/StarCore-Engine and comply with MIT**; full statement in [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md).
- Third-party boundaries: Mesa 3D / Zink is a third-party MIT local payload, not distributed in the repo/release package; FR / FR Resource Cache (Unlicense), Hypernova (Apache-2.0) and VramOptimizer (MIT) are optional third-party components not embedded; Starsector game files/assets are not included.

## Stable 0.70.1 baseline (retained in 0.80.3)
- **User-provided Java 17+**: no Java is packaged, downloaded or installed; any vendor JRE/JDK 17+ works (user-supplied runtimes remain under their own licenses).
- **Verification-disable flags and legacy sort preserved**: `-noverify`, `-XX:+UnlockDiagnosticVMOptions`, `-XX:-BytecodeVerificationLocal`, `-XX:-BytecodeVerificationRemote` and `-Djava.util.Arrays.useLegacyMergeSort=true` for compatibility with `StarfarerLauncher` and `DisplayManager` on 0.98a-RC8.
- **No bundled components**: FR, Hypernova and VramOptimizer are optional, unchecked by default and never force-installed; obtained manually from official Releases or via local zip import.
- **Compatibility fixes**: LunaLib `frfix` injection and stale font DDS cache cleanup (backup, idempotent, rollback); VIC compatibility fix; backed-up rewrite of legacy `Miko_Rouge.bat`.
- **Historical 0.70.1 verification (baseline)**: `TESTS passed=226 failed=0`, `TEST_COMPILE_OK sources=77`, Test-GalaxyEnv `374/0`, FastVerify `ps51 374/0 + pwsh7 374/0` (total `748/0`), installer/launcher/uninstall scenarios `15/15`. Full game flow, real uninstall/self-update end-to-end runs and component network downloads remain unverified boundaries; see [docs/TESTING.md](docs/TESTING.md) and [docs/UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md).

## Download and verification
- **Latest stable**: [GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3) (assets: `StarCore-Engine-v0.80.3-final.zip` and `StarCore-Engine-v0.80.3-mod.zip`; no Java or component bundle included).
- Final assets: `StarCore-Engine-v0.80.3-final.zip` (main program + complete public docs, including `docs/VULKAN-ATTRIBUTION.md` and donation images) and `StarCore-Engine-v0.80.3-mod.zip` (top-level `galaxy-kernel/`); sizes/SHA256 are authoritative on the GitHub Release asset page and repository `SHA256SUMS.txt` (verify the SHA256 after download).
- Verification: use the Release asset page / `SHA256SUMS.txt` in the repository and compare SHA256 after download; for example in PowerShell: `Get-FileHash .\StarCore-Engine-v0.80.3-final.zip -Algorithm SHA256`.
- 0.80.0/0.71 are only historical development names before 0.80.2 and have **no separate downloads**; do not download old development packages from unofficial sources.
- Requirements: Windows 10/11 64-bit, Starsector 0.98a-RC8, user-provided Java 17+; optional components require access to GitHub.

## Quick start
1. Extract `StarCore-Engine-v0.80.3-final.zip` to any separate directory (do not extract into the game `starsector-core`); download `-mod.zip` separately only if you need the mod (can be extracted into `mods/galaxy-kernel/`).
2. Run `GalaxyKernelCore.exe` and select or auto-detect the game root containing `starsector-core`; make sure Java 17+ is available, click "One-click install/update", then launch with "Launch game".
3. To use Vulkan B, select it in the launcher/console and follow its 5-step guide; save progress, fully exit and restart; restart is also required after changing `opaquePresent`/`genirBatch`. See [Quick Start](docs/en/QUICKSTART.md) and [Install](docs/en/INSTALL.md).

## Compatibility and fallback guarantees
- **Configuration and saves first**: install/update/repair backs up first; never deletes `saves` or user config; failures roll back; only `-PurgeUserConfig` clears user config (see docs for uninstall options).
- **Cache fallback**: when a runtime cache cannot be computed safely, it fails open to vanilla logic; never trades stability for swallowed exceptions or reuses invalidated cache values; `fleetCacheMetrics` (default false) controls observation counters and rate-limited logs.
- **Reversible launching**: keeps `--java` and `javaPath` resolution; pre-launch read-only compatibility checks write `COMPAT_OK`/`COMPAT_WARN` and warn without blocking; legacy launch files are backed up and rewritten only when explicitly matched; `-RemoveEngine` restores the Miko bat by signature + backup.
- **Parallel and render fallback**: six aggressive parallel switches have owner-partitioned locks and session-level fallback; Vulkan B can A/B by switching back to GL or toggling `opaquePresent`/`genirBatch`; **do not delete FR** (0.80.2 A/B showed it is worse when removed).
- **Honest boundaries**: 0.80.3 passed local build/offline tests and user real-machine short-run verification (Vulkan `applied/mesa-zink-verified`, parallel isolation path; pre-fix run had only 1 isolated CME and no FALLBACK); the niko_MPC CME fix in 0.80.3 (self+inheritance-chain scan, niko 6/6 back on main thread) is confirmed by Java 320/0, real D-class probes and independent review (parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending)); **full 0.80.3 release-package real-machine re-verification, long runs/multi-monitor motion, full game flow/load/combat, real mod combinations, GPU frame-time baselines and full old-save regression still need user-side verification** — see [LIMITATIONS](docs/en/LIMITATIONS.md) and [TROUBLESHOOTING](docs/en/TROUBLESHOOTING.md).

## Component workshop
- FR / Fast Rendering, Hypernova Infinite Engine and VramOptimizer are **optional**, not installed by default and never forced; StarCore does not bundle component archives.
- Download from official GitHub Releases only after manually selecting in the component workshop, or import a local zip; VramOptimizer matches a compatible release to the current game version (real network Resolve 3/3, rate limit remaining 36; other versions/networks not fully verified) and its DDS conversion requires manually running its `DDSCreator.exe`.
- **Why FR is retained**: 0.80.2 Vulkan B A/B showed the game becomes noticeably worse when `fr.jar` is temporarily removed, so FR stays as an optional component and removing it is not recommended; users may still manually disable/remove components (existing components are not auto-removed by default).
- Component copyrights belong to their authors under their respective licenses; see [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md).

## Documentation map
- Status/navigation: [INDEX.md](INDEX.md) | [INDEX.en.md](INDEX.en.md)
- Documentation index: [docs/README.md](docs/README.md) | [docs/README.en.md](docs/README.en.md)
- User docs: [Quick Start](docs/en/QUICKSTART.md) | [Install](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [Troubleshooting](docs/en/TROUBLESHOOTING.md) | 中文: [快速开始](docs/QUICKSTART.md), [安装](docs/INSTALL.md), [FAQ](docs/FAQ.md), [故障排查](docs/TROUBLESHOOTING.md)
- Compliance and limits: [COMPLIANCE](docs/en/COMPLIANCE.md) | [LIMITATIONS](docs/en/LIMITATIONS.md) | **Vulkan B attribution/borrowing requirement: [VULKAN-ATTRIBUTION](docs/VULKAN-ATTRIBUTION.md)** | Testing: [TESTING](docs/TESTING.md) | Changelog: [CHANGELOG-HUMAN](docs/CHANGELOG-HUMAN.md) / [CHANGELOG](docs/CHANGELOG.md) | Flags: [FLAGS](docs/FLAGS.md)

## Support and donations

<p align="center"><strong>StarCore Engine is completely free. Donations are optional and never affect functionality.</strong></p>
<p align="center">
  <img src="docs/assets/donate-alipay.jpg" width="240" alt="Alipay donation QR code">
  &nbsp;&nbsp;
  <img src="docs/assets/donate-wechat.png" width="240" alt="WeChat donation QR code">
</p>
<p align="center"><sub>Alipay / WeChat donation QR codes. Thank you for your support!</sub></p>

## License and notices
- StarCore original code is licensed under **MIT** (copyright and attribution in [LICENSE](LICENSE) and [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)); third-party notices for Combat Turbo 0.9.5 (MIT) and embedded ASM (BSD-3-Clause) shipped with the mod are in [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md) and the license files in the mod directory.
- **Self-developed Vulkan B attribution and borrowing requirement**: StarCore self-developed Vulkan B code is credited to `StarCore Engine / ARFCON` (ARFCON/StarCore-Engine, Copyright (c) 2026 StarCore Engine Contributors, source [github.com/ARFCON/StarCore-Engine](https://github.com/ARFCON/StarCore-Engine), MIT). **If you borrow, reference, copy, modify or redistribute it, retain this credit and source link and comply with MIT**; see [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md). Mesa 3D / Zink is a third-party MIT local payload and is not distributed in the repo/release package.
- **Not an official Fractal Softworks project** and not affiliated with Starsector or third-party component authors; does not include or redistribute the game itself or commercial assets.
- Java runtimes and optional components are prepared by the user or obtained from official channels under their respective licenses.
