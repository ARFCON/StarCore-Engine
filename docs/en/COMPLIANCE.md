# Compliance, Third-Party Licenses and Distribution Boundaries (0.80.1 stable)

> Stale: 2026-12-26 reviewed | Single source: [INDEX.en.md](../../INDEX.en.md) | Related: [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md), [0.70.1-LICENSE-INVENTORY.md](../0.70.1-LICENSE-INVENTORY.md)

## 1. Distribution scope
- **Own code**: MIT, Copyright (c) 2026 StarCore Engine Contributors (ARFCON/StarCore-Engine).
- **Self-developed Vulkan B attribution**: the self-developed Vulkan B module (Mesa Zink integration, render backend selection/fallback, Vulkan guidance, `OpaqueSwapGuard`) is MIT-licensed. **If you borrow, reference, copy, adapt or redistribute it, keep the attribution "StarCore Engine / ARFCON" and link https://github.com/ARFCON/StarCore-Engine**. Full notice: [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).
- **No Java bundled**: StarCore does not package, download or install any Java; user-provided Java 17+ is under its own license.
- **No bundled components**: FR / Hypernova / VramOptimizer are optional, unchecked by default and never force-installed; only manual component-workshop download or local zip import installs them. Install/update/repair/launch never auto-remove existing components.
- **Mesa Zink (local Vulkan B payload)**: Mesa 3D 26.3.3 release-msvc is used only as a local driver payload (`starcore-data/vulkan` or `STARCORE_ZINK_DIR`) under upstream Mesa license; **Mesa binaries are not distributed in the repo/release packages**. Upstream declares MIT; check the upstream package LICENSE for details.
- **Combat Turbo 0.9.5**: distributed with the mod; MIT (`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`) plus ASM notices (`THIRD-PARTY-ASM.txt`).

## 2. Optional third-party components (not bundled)
| Component | Upstream | License | Notes |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | Optional; official Releases/local zip import |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | Not an official FR add-on; launcher does not load its agent |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0 (keep LICENSE/NOTICE) | Optional; official Releases/local zip import |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | Optional; DDS/BC7 still requires external `DDSCreator.exe` |

## 3. Starsector / Fractal Softworks boundary
- No game binaries or commercial assets are included or redistributed; not affiliated with Fractal Softworks.
- Before modifying `starfarer_obf.jar`, keep `.bak` and `.state`; restore/rollback is supported; optimizations apply only to the user local installation copy.
