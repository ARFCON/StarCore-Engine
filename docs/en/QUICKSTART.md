# Quick Start (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Entry: [README.en.md](../../README.en.md) | Index: [INDEX.en.md](../../INDEX.en.md)

## Three steps
1. Download `StarCore-Engine-v0.80.1-final.zip` (or `-mod.zip`) from [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1), extract to a separate folder, and bring your own Java 17+.
2. Run `GalaxyKernelCore.exe`, select the game root containing `starsector-core`, and click One-click install/update.
3. Click Launch game or run `GalaxyKernelLauncher.exe`; choose Java path/memory in Settings if needed.

## What is new in 0.80.1
- The collapsible ball is kept but not topmost; startup-collapsed geometry fixed; render-mode picker is an external topmost Swing dialog (r11).
- In-game `InteractionDialog` recommends Vulkan B (experimental) with 5 steps; normal encounters save the fixed temp slot `save_StarCoreBattleTemp` first.
- Six aggressive parallel switches default on with partition locks/session fallback; player ships can participate; HUD shows `FPS + AllCore Idle`.
- Vulkan B `OpaqueSwapGuard` fixes semi-transparent UI; `opaquePresent`/`genirBatch` default `true` (79-key config).
- **Vulkan B combat A/B result**: guard off similar; FR batching off similar/slightly smoother (not proven); **removing FR was clearly worse** → keep FR; Vulkan B is experimental and remaining slight stutter is most likely Zink translation overhead.
- If you borrow/copy the self-developed Vulkan B module, keep the attribution and source link; see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).

## Components & limits
- FR / Hypernova / VramOptimizer are optional, unchecked by default and never force-installed; install only through the component workshop or local zip import.
- No bundled/downloaded/installed Java; no game binaries; see [LIMITATIONS.md](LIMITATIONS.md).
