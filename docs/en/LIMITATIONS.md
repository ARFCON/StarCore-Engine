# Known Limitations and Verification Gaps (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Single source: [INDEX.en.md](../../INDEX.en.md) | Verification: [TESTING.md](../TESTING.md) | Flags: [FLAGS.md](../FLAGS.md)

## Vulkan B (Mesa Zink)
- **Experimental**: Vulkan B is marked experimental in both the launcher and in-game dialog; RenderFabric is off by default when FR is present or Vulkan B is active; compatibility is not guaranteed for every mod/scenario.
- **Opaque fix kept**: `OpaqueSwapGuard` is registered only for Zink launches and forces default-framebuffer alpha to 1.0 before `swapBuffers`; launcher and game UI are no longer transparent. `opaquePresent=true` by default; setting it false restores transparency under Vulkan B and is for diagnostics only.
- **Combat A/B (2026-12-26, real game on D)**: guard off was similar; `genirBatch=false` was similar/slightly smoother (not proven); temporarily removing FR was clearly worse → **keep FR, the guard and defaults (`genirBatch=true`, `opaquePresent=true`)**. The remaining slight combat stutter is most likely Zink GL→Vulkan translation/pipeline overhead; no GPU frame-time baseline yet.
- **Attribution**: see [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md); borrowing/copying/adapting the self-developed Vulkan B module requires keeping the attribution and source link.

## General limits
- **No bundled Java**: bring your own Java 17+ (JRE/JDK); StarCore does not download/install Java.
- **Optional components**: FR / Hypernova / VramOptimizer are unchecked by default, never force-installed and not bundled; install only via the component workshop or local zip import. Their compatibility belongs to upstream; VramOptimizer DDS/BC7 still needs the external `DDSCreator.exe`.
- **Verification gaps**: full game flow, legacy saves/92-mod regression, real network component downloads, GPU frame-time/CPU A/B, 4K screenshots, etc. are not all verified; in-game experience is confirmed by the user.
- **No game binaries**: not affiliated with Fractal Softworks; Starsector binaries/commercial assets and the Mesa Zink local payload are not bundled.
