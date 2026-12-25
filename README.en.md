<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# StarCore Engine

![Release](https://img.shields.io/badge/release-v0.70.1%20stable-blue) ![Main](https://img.shields.io/badge/main-0.71.0--dev-orange) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange) ![License](https://img.shields.io/badge/license-MIT-green) ![Docs](https://img.shields.io/badge/docs-%E4%B8%AD%20%2F%20EN-blue)

> **Version and release status**: This page corresponds to the `main` development build **0.71.0 (version placeholder)**. **The 0.71 development build is implemented and has passed local offline/scenario acceptance; no GitHub Release has been published for 0.71, the latest stable release remains [v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1); real-machine, user-environment and real-network verification is not fully proven**, so no promise beyond the verified scope is made; **this project does not auto-publish Releases or auto-deploy**.
> **Latest local verification of the 0.71 development build**: final full build (JDK17) exit 0, `MAIN sources=170` / `API=17` / `test sources=77`, `TESTS 218/0`, `AGENT`/`CORE`/`LAUNCHER` OK, `AGENT_*SMOKE_OK`, `PATCH_DUMP_OK`; C# fixtures 8/74/0; `Test-GalaxyEnv -SkipPwsh 431/0`; `FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`; UI verify 19/19; VO Resolve 3/3 (real network, rate limit remaining 36); Moci guard offline TestMain 218/0 with 2 new tests. See [docs/TESTING.md](docs/TESTING.md) §1.
> Free and open source (MIT). Not an official Fractal Softworks project. Does not include Starsector game files or any Java runtime.

StarCore Engine is a visual performance and compatibility console for **Starsector 0.98a-RC8 on Windows**. It brings installation/updates, Java 17+ selection, launcher argument construction, JAR and runtime optimization, compatibility fixes, mod management, game settings, backup/rollback and an optional component workshop into one window.

## Features

| Status | Capability | Notes |
|---|---|---|
| Released in 0.70.1 | User-provided Java 17+ | No bundled, downloaded or installed Java; resolves `--java` -> `javaPath` -> game `jre` -> `JAVA_HOME` -> `PATH`; blocks launch below Java 17. |
| Released in 0.70.1 | Self-built launch arguments | Builds classpath, main class, `--add-opens`, agents, safe mode and memory arguments; keeps verification-disable flags and `useLegacyMergeSort`; does not read/generate legacy Miko or `vmparams` launch arguments. |
| Released in 0.70.1 | Compatibility fixes and rollback | Automatic LunaLib `frfix` class injection and stale font DDS cache cleanup with backup and rollback; backed-up rewrite of legacy `Miko_Rouge.bat`; VIC compatibility fix. |
| Released in 0.70.1 | Optional component workshop | FR, Hypernova and VramOptimizer are optional, unchecked by default and never force-installed; downloaded from official Releases only after you manually select them. |
| Implemented in 0.71 development build (Release unpublished) | Java auto-discovery and switching | Scans local Java in the background and caches results (with low-version hints), showing version/vendor/path; home shows the active Java and allows switching/rescanning/browsing for `java.exe`; invalid selection falls back automatically; no Java download or installation; C# fixtures 8/74/0 cover related tests. |
| Implemented in 0.71 development build (Release unpublished) | Homepage and menu integration | 3 primary actions (one-click install/update, launch game, select/identify directory) + 3 status cards (game directory/Java/components) + 6 common tiles; no scrolling at 1280x920, scrollable at 1000x680, no overlap; UI verify 19/19; low-frequency/dangerous actions move under More/Advanced. |
| Implemented in 0.71 development build (Release unpublished) | FleetCounts safe fallback | Fail-open: null members/null stats/expected exceptions invalidate and fall back to vanilla logic without crashing or reusing stale cache; `fleetCacheMetrics` (default false) controls observation counters and rate-limited failure logging; sibling caches hardened. |
| Implemented in 0.71 development build (Release unpublished) | VO version matching | Selects a compatible official VramOptimizer release for the current game version; clear error when none; real network Resolve 3/3 (rate limit remaining 36); DDS conversion still requires manual `DDSCreator.exe`; other versions/networks not fully verified. |
| Implemented in 0.71 development build (Release unpublished) | Moci RenderGuard | Only guards `SparkRenderer` `render`/`cleanup`/`deleteGpu`: after first exception it disables the renderer and logs once; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; does not fix rendering root cause or edit the mod; user environment not verified on a real machine; offline TestMain includes 2 new tests. |

## Architecture

```mermaid
flowchart LR
  U[User] --> C[GalaxyKernelCore Console]
  C --> E[Configure-GalaxyEnv: install/repair/uninstall]
  C --> J[JavaDiscovery / JavaRuntime]
  J --> L[GalaxyKernelLauncher]
  E --> R[Game root / mods / config / backup and rollback]
  L --> G[Starsector 0.98a-RC8]
  L --> A[Galaxy Agent: ASM / Compat / caches and parallelism]
  A --> G
  A -. fallback to vanilla when cache cannot compute .-> G
  C -. optional, manual .-> W[Component workshop: FR / Hypernova / VramOptimizer]
  W -. official GitHub Releases download .-> G
```

## Implemented in the 0.71 development build (local offline/scenario acceptance passed; Release unpublished)

**The 0.71 development build is implemented and has passed local offline/scenario acceptance**; no GitHub Release has been published for 0.71 and the latest stable release remains **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**; real-machine, user-environment and real-network verification is not fully proven, so no promise beyond the verified scope is made. Latest local verification: final full build (JDK17) exit 0, `MAIN sources=170`/`API=17`/`test sources=77`, `TESTS 218/0`, `AGENT`/`CORE`/`LAUNCHER` OK, `AGENT_*SMOKE_OK`, `PATCH_DUMP_OK`, C# fixtures 8/74/0, `Test-GalaxyEnv -SkipPwsh 431/0`, `FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`, UI verify 19/19, VO Resolve 3/3 (real network, rate limit remaining 36), Moci guard offline TestMain 218/0 with 2 new tests; see [docs/TESTING.md](docs/TESTING.md) §1.

### 1. Java auto-discovery and switching
- Implemented: discovery sources `JAVA_HOME`, `PATH`, the game root `jre`, the Windows registry (JavaSoft / Adoptium / Microsoft / Zulu / BellSoft / Corretto, etc.), common install directories and user toolchain/`.jdks` directories.
- Scans in the background and caches results; lists candidate Java runtimes with version, vendor and path, deduplicated; runtimes below 17 get a low-version hint and are marked unavailable; **no Java is downloaded or installed**.
- Home shows the current Java (version/source/path/count) and a "Change Java" entry; the dialog supports selecting and saving `javaPath`, restoring automatic mode, rescanning, and browsing for `java.exe`/a JDK directory.
- If the selected runtime becomes invalid, it prompts and falls back to the automatic order; C# fixtures 8/74/0 cover JavaDiscovery/JavaPreferences tests; real multi-Java and user environments are not fully verified.

### 2. Homepage and menu integration
- Implemented: overview has 3 primary actions: **one-click install/update, launch game, select/identify directory**.
- 3 status cards: **GAME directory, JAVA launch environment, COMPONENTS**; 6 common tiles: **Java manager, component workshop, mod manager, game configuration, features and optimization, backup and rollback**.
- Administrator launch, priority launch, update software, uninstall and aggressive parallelism move under More/Advanced; left navigation is grouped into Start/Game/Tools/Advanced while keeping all entries; three-step onboarding: choose directory -> install -> launch.
- Verified layout: no scrolling at 1280x920, scrolling at 1000x680, no overlap; UI verify 19/19 (smoke-pages/uninstall/java, dumps and screenshots at both resolutions); real-machine/full manual clicking is not fully verified.

### 3. FleetCounts safe fallback
- Implemented: when cache computation hits null members, null `stats`, an empty member list or expected data exceptions, it fails open (marks unavailable/signature unavailable and falls back to vanilla `CampaignFleet.updateCounts()`), without crashing or reusing old base values.
- `fleetCacheMetrics` (default `false`) controls observation counters and rate-limited failure logging (`fleet-cache-metrics.log`, at most 64 lines per process and 1 line per 5 seconds); observation never breaks fail-open paths.
- Sibling runtime caches (FleetStrength, TacticalModuleStrength, advance hooks, etc.) are hardened as well; TestMain passes 218/0; 0.70.1 does not include this fix; real-machine/user environments are not fully verified.

### 4. VO (VramOptimizer) version matching
- Implemented: reads the current game version and selects a compatible `win-x64-sc.zip` release from official GitHub Releases; draft/prerelease entries are filtered and the target game version is matched.
- Real network Resolve **3/3 passed**: `0.98a-RC8 -> v1.0.48 (0.98a-RC5)`, `0.98.5a-RC3 -> v1.0.51 (0.98.5a-RC3)`, `0.99a -> no compatible release error`; GitHub API rate limit remaining 36 at that run.
- No compatible release or a network failure produces a clear error and preserves an existing usable component; it never silently installs the wrong version; VramOptimizer DDS/BC7 conversion still requires manually running its external `DDSCreator.exe`; C# fixtures 8/74/0 cover VramVersionSelection; real-machine/other game versions/network conditions are not fully verified.

### 5. Moci RenderGuard (fallback only; no claim of fixing the rendering root cause)
- **Confirmed fact**: a user reported that the Moci Hi-V lightsaber hitting the risk miner Yuhui nanovirus swarm shield triggered a `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception, ending with `CombatMain` exit code 1. In the public `erenamochizuki/Moci-ShipPack` repository, `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` has `SparkRenderer.render` calling LWJGL directly; `initGpu` catches exceptions, but the `finally` block in `render` still calls `ARBVertexArrayObject.glBindVertexArray(oldVao)` (user log stack line 757), so without a context the exception escapes and terminates the game.
- Whether the FR render thread triggers this is still under investigation and is not concluded.
- **Implemented in the 0.71 development build (local offline verification)**: Moci RenderGuard only guards `Moci_MeleeHitEffects$SparkRenderer` methods `render`/`cleanup`/`deleteGpu` with a fail-open fallback; after the first `Throwable` it disables that renderer and logs once (`MOCI_RENDER_GUARD disabled=true ...`), and later `render` calls return immediately; it does not modify user mods, does not modify other classes/methods, and **does not fix the rendering root cause**; it can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; offline TestMain 218/0 includes 2 new tests.
- **The user environment has not been verified on a real machine**; no guarantee is made for all user environments and this fallback is not a claim that the rendering issue is fixed.

### 6. Uninstall fixes (S10)
- Implemented and passed local offline/scenario acceptance: `-RemoveFr` removes the 9 active FR files (`fr.jar`, `fr-resource-cache-agent.jar`, `fr.version.txt`, `fr.exe`, `fr.bat`, `fr.noterminal.bat`, `fr.readme.txt`, `fr.vmparams`, `FR_SS.ico`; backups and `fr-resource-cache` are kept, only `-PurgeUserConfig` clears the cache).
- `-RemoveModFolder` removes only `mods/galaxy-kernel` and the enabled id; `-RemoveEngine` performs full cleanup and restores the newest `Miko_Rouge.bat` backup when the current file has the StarCore rewrite signature and a backup exists (action `restore-miko-bat`, rule `UNINSTALL-MIKO-BAT`, transactional with rollback); no backup/mismatched signature/`-RemoveModFolder` alone leave the bat untouched.
- The UI uninstall dialog links "restore original game JAR backup" with the engine checkbox (when unchecked, keeps the StarCore JAR patch with a warning); local `Test-GalaxyEnv -SkipPwsh` 431/0, FastVerify 434/0 x2, UI verify 19/19 passed; real-machine end-to-end not fully verified and Release unpublished.

## Stable 0.70.1 highlights
- **User-provided Java 17+**: no Java is packaged, downloaded or installed; any vendor JRE/JDK 17+ works (user-supplied runtimes remain under their own licenses).
- **Verification-disable flags and legacy sort preserved**: `-noverify`, `-XX:+UnlockDiagnosticVMOptions`, `-XX:-BytecodeVerificationLocal`, `-XX:-BytecodeVerificationRemote` and `-Djava.util.Arrays.useLegacyMergeSort=true` for compatibility with `StarfarerLauncher` and `DisplayManager` on 0.98a-RC8.
- **No bundled components**: FR, Hypernova and VramOptimizer are optional, unchecked by default and never force-installed; obtained manually from official Releases only.
- **Compatibility fixes**: LunaLib `frfix` injection and stale font DDS cache cleanup (backup, idempotent, rollback); VIC compatibility fix; backed-up rewrite of legacy `Miko_Rouge.bat`.
- **Released verification (0.70.1)**: `TESTS passed=226 failed=0`, `TEST_COMPILE_OK sources=77`, Test-GalaxyEnv `374/0`, FastVerify `ps51 374/0 + pwsh7 374/0` (total `748/0`), installer/launcher/uninstall scenarios `15/15`. Full game flow, real uninstall/self-update end-to-end runs and component network downloads remain unverified boundaries; see [docs/TESTING.md](docs/TESTING.md) and [docs/UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md).

## Download and verification
- **Latest stable**: [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1) (assets: `final.zip` and `mod.zip`; no Java or component bundle included).
- **0.71 development build**: **Release unpublished; no download link exists**. Do not download 0.71 packages from unofficial sources.
- Verification: use the Release asset page / `SHA256SUMS.txt` in the repository and compare the SHA256 after download; for example in PowerShell: `Get-FileHash .\StarCore-Engine-v0.70.1-final.zip -Algorithm SHA256`.
- Requirements: Windows, Starsector 0.98a-RC8, user-provided Java 17+; optional components require access to GitHub.

## Quick start
1. Extract the stable `StarCore-Engine-v0.70.1-final.zip` to any directory (the mod zip can be extracted separately into `mods/`).
2. Run `GalaxyKernelCore.exe` and select or auto-detect the game root containing `starsector-core`.
3. Make sure Java 17+ is available, click "One-click install/update", then launch with "Launch game"; see [Quick Start](docs/en/QUICKSTART.md) and [Install](docs/en/INSTALL.md) for details.

## Compatibility and fallback guarantees
- **Configuration and saves first**: install/update/repair backs up first; never deletes `saves` or user config; failures roll back; only `-PurgeUserConfig` clears user config (see docs for uninstall options).
- **Cache fallback (implemented in the 0.71 development build)**: when a runtime cache cannot be computed safely, it fails open to vanilla logic; never trades stability for swallowed exceptions or reuses invalidated cache values; `fleetCacheMetrics` (default false) controls observation counters and rate-limited logs.
- **Reversible launching**: keeps `--java` and `javaPath` resolution; pre-launch read-only compatibility checks write `COMPAT_OK`/`COMPAT_WARN` and warn without blocking; legacy launch files are backed up and rewritten only when explicitly matched.
- **Honest boundaries**: the 0.71 development build is implemented and has passed local offline/scenario acceptance; Release unpublished, latest stable v0.70.1; real-machine/user-environment/real-network verification is not fully proven; full game/load/combat, real mod combinations, performance A/B and user environments still need user-side verification; see [LIMITATIONS](docs/en/LIMITATIONS.md) and [TROUBLESHOOTING](docs/en/TROUBLESHOOTING.md).

## Component workshop
- FR / Fast Rendering, Hypernova Infinite Engine and VramOptimizer are **optional**, not installed by default and never forced; StarCore does not bundle component archives.
- Components are downloaded from official GitHub Releases only after you manually select them in the component workshop; VramOptimizer matches a compatible release to the current game version (implemented in the 0.71 development build with real network Resolve 3/3, rate limit remaining 36; other versions/networks not fully verified) and its DDS conversion requires manually running its `DDSCreator.exe`.
- Component copyrights belong to their authors under their respective licenses; see [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md).

## Documentation map
- Status/navigation: [INDEX.md](INDEX.md) | [INDEX.en.md](INDEX.en.md)
- Documentation index: [docs/README.md](docs/README.md) | [docs/README.en.md](docs/README.en.md)
- User docs: [Quick Start](docs/en/QUICKSTART.md) | [Install](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [Troubleshooting](docs/en/TROUBLESHOOTING.md) | 中文: [快速开始](docs/QUICKSTART.md), [安装](docs/INSTALL.md), [FAQ](docs/FAQ.md), [故障排查](docs/TROUBLESHOOTING.md)
- Compliance and limits: [COMPLIANCE](docs/en/COMPLIANCE.md) | [LIMITATIONS](docs/en/LIMITATIONS.md) | Changelog: [CHANGELOG-HUMAN](docs/CHANGELOG-HUMAN.md) / [CHANGELOG](docs/CHANGELOG.md) | Flags: [FLAGS](docs/FLAGS.md)

## Support and donations

<p align="center"><strong>StarCore Engine is completely free. Donations are optional and never affect functionality.</strong></p>
<p align="center">
  <img src="docs/assets/donate-alipay.jpg" width="240" alt="Alipay donation QR code">
  &nbsp;&nbsp;
  <img src="docs/assets/donate-wechat.png" width="240" alt="WeChat donation QR code">
</p>
<p align="center"><sub>Alipay / WeChat donation QR codes. Thank you for your support!</sub></p>

## License and notices
- StarCore original code is licensed under **MIT**; third-party notices for Combat Turbo 0.9.5 (MIT) and embedded ASM (BSD-3-Clause) shipped with the mod are in [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md) and the license files in the mod directory.
- **Not an official Fractal Softworks project** and not affiliated with Starsector or third-party component authors; does not include or redistribute the game itself or commercial assets.
- Java runtimes and optional components are prepared by the user or obtained from official channels under their respective licenses.

