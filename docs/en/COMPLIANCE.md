<p align="right"><a href="../COMPLIANCE.md">简体中文</a> | <a href="COMPLIANCE.md">English</a></p>

# Compliance, Third-Party Licenses and Distribution Boundaries (0.80.4 fix release docs)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md) ｜ Related: [BAKING.md](../BAKING.md), [0.70.1-LICENSE-INVENTORY.md](../0.70.1-LICENSE-INVENTORY.md), [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md)
> Version note: **0.80.4 fix release (current, 2026-12-26)**: fixes the 0.80.3 Refit-panel crash (parallel script preclassification adds API UI/Input/CampaignUI/CombatUI prefixes, superclass/interface reference scanning and same-code-source helper scanning; actual policy coverage 848 scripts = 771 main / 77 parallel; helper scan is the main conservative cost; real long-run/frame-cost verification pending). 0.80.4 local verification: build exit 0, `TESTS passed=321 failed=0`, C# fixtures 18/18 at 334/0 (`UiMotionTests` 71/0, `compileWarnings=0`), FastVerify 65.32s (PS5.1 500/0 + pwsh7 500/0); see [TESTING.md](../TESTING.md) section 2. **0.80.4 is published on GitHub Release `v0.80.4` (id 498519634) and deployed to D/A; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); user real-machine verification of the full 0.80.4 package is pending; 0.80.3 is the previous release (published and deployed to D/A; historical); 0.80.2 is earlier history.** Vulkan B remains experimental; full game flow/GPU frame-time baselines/full 92-mod old-save regression are not fully verified (see [LIMITATIONS.md](LIMITATIONS.md)).

## 1. Distribution scope (0.80.4 current; 0.80.2/0.80.3 boundaries retained and 0.70.1 boundaries retained)
- **StarCore original code**: MIT.
- **No bundled Java**: no Java/JDK/JRE is packaged, downloaded or installed; user-provided Java 17+ remains under its own license. Release packages contain no JDK, `jdk25.zip` or Java runtime files; Java discovery/switching introduced in 0.80.2 (retained in 0.80.4) only scans existing local Java (background scan, cache, low-version hint) and never downloads or installs it.
- **No component bundle**: release packages contain no `bundled/` directory, no FR / FR Resource Cache / Hypernova / VramOptimizer zips or binaries, and no license texts for those components (they are no longer distributed). Only after a user manually selects components in the component workshop are they downloaded directly from official GitHub Releases on the user device under their upstream licenses.
- **Combat Turbo 0.9.5**: distributed with the mod; MIT (`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`) and embedded relocated OW2 ASM (`THIRD-PARTY-ASM.txt`, BSD-3-Clause, etc.); sources and modifications are in [MOD-PACKAGING.md](../MOD-PACKAGING.md) and the mod license files.
- **No game files**: Starsector itself and commercial assets are not included or redistributed; only the user local installation copy is optimized at runtime, and `starfarer_obf.jar` is backed up before changes with restore support.

## 2. Optional third-party component licenses (only when the user downloads them from official channels)
| Component | Upstream | License | Notes |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | User downloads from official channels; the RenderGuard introduced in 0.80.2 (retained in 0.80.4) provides a local fallback only for the Moci `SparkRenderer` no-OpenGL-context exception (does not fix the rendering root cause or edit user mods; real-machine/user environments not fully verified); whether the FR version/thread triggers it remains unconfirmed |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | Unofficial FR add-on, not affiliated with FR authors or Fractal Softworks; real-game compatibility not verified |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0 (keep LICENSE/NOTICE) | User downloads from official Releases |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | 0.70.1+ selects a compatible official release for the current game version; 0.80.2 (retained in 0.80.4) passed real-network Resolve 3/3 (rate limit remaining 36) and C# fixtures (17/17, 263/0); real-machine/other versions/network conditions not fully verified; DDS/BC7 conversion still requires manually running `DDSCreator.exe` |

- StarCore provides official Releases queries/hints and manual download entry points only; it does not redistribute component binaries and does not guarantee compatibility with game versions or other mods.
- Any future bundled third-party distribution must restore a separate license list and NOTICE and verify each item.

## 3. Starsector / Fractal Softworks boundary
- **Not an official Fractal Softworks project** and not affiliated with Starsector or third-party component authors.
- No game download is provided; `starfarer_obf.jar` is backed up (`.bak`/state record) before changes and native JAR can be restored.
- Re-verify Fractal Softworks modification/distribution license boundaries before public distribution.

## 4. Compatibility guard and compliance boundary retained since 0.80.2 (0.80.4 current; 0.80.2 published historical; local offline/scenario acceptance passed; real-machine/user-environment/real-network verification not fully proven)
- **Moci RenderGuard**: only guards `render`/`cleanup`/`deleteGpu` for the publicly confirmed `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception with a fail-open fallback; after the first exception it disables that renderer and logs once; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; does not edit user mods, other classes/methods, or fix the rendering root cause; offline TestMain 313/0 includes 2 new tests; user environment not verified on a real machine and no guarantee for all environments; see [TROUBLESHOOTING.md](TROUBLESHOOTING.md).
- **History**: the published 0.62 `bundled.7z` included `mikohime.zip` (GitHub API license was `NOASSERTION`); old packages are not redistributed or taken down, and the risk is unresolved. Mikohime and JDK25 were removed from 0.70.0; `bundled/` and Java distribution were removed from 0.70.1.
- Public docs/packages contain no local absolute paths, member names, internal work records; donation QR images may remain in the public package (voluntary, no effect on functionality).

## 4.1 Self-developed Vulkan B attribution, Mesa Zink and 0.80.2 A/B historical boundaries (retained in 0.80.4)
- **Self-developed Vulkan B modules**: attribution headers were added to 14 related self-developed Java files (`StarCore Engine / ARFCON`, Copyright (c) 2026 StarCore Engine Contributors, source https://github.com/ARFCON/StarCore-Engine, MIT); full statement in [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md). **Borrowing, referencing, copying, modifying or redistributing requires retaining this credit and source link under MIT**.
- **Mesa 3D / Zink**: a third-party MIT local payload (Mesa 26.3.3), not distributed in the repo/release package; StarCore only provides loading/switching and self-developed `OpaqueSwapGuard`/`OpaquePresentTransformer`, and does not redistribute Mesa binaries.
- **Vulkan B remains experimental**: A/B showed `opaquePresent=false` had no difference (transparent UI expected), `genirBatch=false` was about the same/slightly smoother subjectively (not proven), and temporarily removing `fr.jar` was noticeably worse -> keep FR, the transparency guard and default optimizations (`opaquePresent=true`, `genirBatch=true`); remaining stutter is more likely Zink translation/pipeline overhead, with no GPU frame-time baseline.
- **Public docs and donation images**: root [README.en.md](../../README.en.md) and [README.md](../../README.md) retain the Alipay/WeChat QR blocks (`docs/assets/donate-alipay.jpg`, `docs/assets/donate-wechat.png`); donations are voluntary and never affect functionality; public packages contain no local absolute paths, member names or internal work records.

## 5. License summary
- StarCore original code and self-developed Vulkan B modules: MIT; full license and sources are in repository root `LICENSE` (where provided), mod license files, [0.70.1-LICENSE-INVENTORY.md](../0.70.1-LICENSE-INVENTORY.md) and [VULKAN-ATTRIBUTION.md](../VULKAN-ATTRIBUTION.md).
- Third-party names and licenses belong to their respective owners; report omissions or questions through repository issues.

