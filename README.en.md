<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# StarCore Engine

![Release](https://img.shields.io/badge/release-v0.80.1%20stable-blue) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange)

> **Version and release status**: current stable release **0.80.1**, published as [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1). It consolidates the 0.80.0 ten rounds, r11/r12 hotfixes, Vulkan B combat-performance A/B diagnostics/switches and self-developed Vulkan B attribution. The previous stable v0.70.1 is historical.
> Free and open source (MIT); not affiliated with Fractal Softworks; does not bundle Starsector, Java or third-party components/Mesa Zink payloads.

StarCore Engine is a visual performance and compatibility console for **Starsector 0.98a-RC8 (Windows)**: install/update, Java 17+ selection, launch argument construction, JAR/runtime optimizations, compatibility fixes, mod management, game settings, backup/rollback, optional component workshop, and the self-developed Vulkan B (Mesa Zink) render mode.

## Highlights in 0.80.1

- **Vulkan B opaque fix kept**: `OpaqueSwapGuard` is registered only for Zink launches and forces the default framebuffer alpha to 1.0 before `ContextGL.swapBuffers()` while preserving RGB/GL state; this fixes semi-transparent launcher/game UI.
- **Vulkan B combat A/B result (D, real game)**: A (opaque guard off) was similar; B (genirBatch off) was similar/slightly smoother (not proven); C (FR removed temporarily) was clearly worse → keep FR, the guard and default optimizations. Vulkan B remains experimental; the remaining slight combat stutter is most likely Zink GL→Vulkan translation overhead.
- **New switches**: `opaquePresent=true` and `genirBatch=true` in `mods/galaxy-kernel/config/galaxy-kernel.properties` (79 keys). Keep defaults on; turning `opaquePresent` off makes Vulkan B UI transparent again (diagnostics only).
- **Self-developed Vulkan B attribution**: source headers in `ZinkDriver`/`ZinkPreload`/`ZinkProbe`/`RenderBackendState`/`BattleRenderMode`/`BattleRenderGuidance`/`OpaqueSwapGuard` and [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) credit StarCore Engine / ARFCON. **If you borrow, copy, adapt or redistribute this module, keep the attribution and source link** (https://github.com/ARFCON/StarCore-Engine ).
- **0.80.0 rounds & hotfixes**: collapsible ball without TopMost and startup geometry fix; in-game Vulkan B recommendation dialog with 5 steps; six aggressive parallel switches enabled with partition locks/session fallback; player-ship participation fix; external `DesktopModeDialog`.

## Local verification (0.80.1)

- `build.ps1` EXIT=0: `TESTS passed=309 failed=0`, `TEST_COMPILE_OK sources=100`, `CORE_EXE_OK bytes=440832`.
- C# core fixtures **17/17, 263 passed / 0 failed**; `Test-GalaxyEnv` **497/0**; installer/launcher **15/15**; UI **35/35**; `Run-FastVerify -Full -Shards 6` **ps51 500/0 + pwsh7 500/0**.
- Real-game Vulkan B opacity/combat feel verified by the user; full game flow, GPU frame-time baseline and quantified combat A/B are unverified (see [docs/LIMITATIONS.md](docs/LIMITATIONS.md) and [docs/TESTING.md](docs/TESTING.md)).

## Install / launch

1. Download `StarCore-Engine-v0.80.1-final.zip` (or `-mod.zip`) from [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1) and extract to a separate directory; bring your own Java 17+.
2. Run `GalaxyKernelCore.exe`, select the game root containing `starsector-core`, click One-click install/update, then Launch game (or run `GalaxyKernelLauncher.exe`).
3. Vulkan B is experimental: after choosing it, save, fully exit and restart through the StarCore launcher. If combat stutters, compare GL mode or adjust `genirBatch` (see [docs/FLAGS.md](docs/FLAGS.md)).
4. Components (FR / Hypernova / VramOptimizer) are optional and never force-installed; upgrades preserve user configuration.

## Docs & license

- Single source index: [INDEX.en.md](INDEX.en.md) | Docs: [docs/README.en.md](docs/README.en.md)
- Changelog: [docs/CHANGELOG.md](docs/CHANGELOG.md) | Limitations: [docs/LIMITATIONS.md](docs/LIMITATIONS.md) | Testing: [docs/TESTING.md](docs/TESTING.md) | Flags: [docs/FLAGS.md](docs/FLAGS.md)
- Compliance: [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md) | Vulkan B attribution: [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- Own code MIT, Copyright (c) 2026 StarCore Engine Contributors (ARFCON/StarCore-Engine). **Attribution is required if you borrow/copy/adapt the self-developed Vulkan B module (keep "StarCore Engine / ARFCON" and the source link).**
- Mesa 3D / Zink 26.3.3 is a third-party MIT local payload not bundled here; FR / Hypernova / VramOptimizer are optional third-party components under their own licenses.

