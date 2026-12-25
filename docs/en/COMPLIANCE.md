<p align="right"><a href="../COMPLIANCE.md">简体中文</a> | <a href="COMPLIANCE.md">English</a></p>

# Compliance, Third-Party Licenses and Distribution Boundaries (0.71 development docs)

> Stale: 2026-12-25 reviewed ｜ Single source: [INDEX.en.md](../../INDEX.en.md) ｜ Related: [BAKING.md](../BAKING.md), [0.70.1-LICENSE-INVENTORY.md](../0.70.1-LICENSE-INVENTORY.md)
> Version note: `main` development build **0.71.0 (placeholder)**; **the 0.71 development build is implemented and has passed local offline/scenario acceptance**; Release unpublished, latest stable **v0.70.1**; real-machine, user-environment and real-network verification is not fully proven. This page covers 0.70.1 distribution facts and 0.71 development-build boundaries; no automatic publishing.

## 1. Distribution scope (0.70.1 published facts; 0.71 development-build distribution boundary unchanged)
- **StarCore original code**: MIT.
- **No bundled Java**: no Java/JDK/JRE is packaged, downloaded or installed; user-provided Java 17+ remains under its own license. Release packages contain no JDK, `jdk25.zip` or Java runtime files; the 0.71 development-build Java discovery/switching only scans existing local Java (background scan, cache, low-version hint) and never downloads or installs it.
- **No component bundle**: release packages contain no `bundled/` directory, no FR / FR Resource Cache / Hypernova / VramOptimizer zips or binaries, and no license texts for those components (they are no longer distributed). Only after a user manually selects components in the component workshop are they downloaded directly from official GitHub Releases on the user device under their upstream licenses.
- **Combat Turbo 0.9.5**: distributed with the mod; MIT (`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`) and embedded relocated OW2 ASM (`THIRD-PARTY-ASM.txt`, BSD-3-Clause, etc.); sources and modifications are in [MOD-PACKAGING.md](../MOD-PACKAGING.md) and the mod license files.
- **No game files**: Starsector itself and commercial assets are not included or redistributed; only the user local installation copy is optimized at runtime, and `starfarer_obf.jar` is backed up before changes with restore support.

## 2. Optional third-party component licenses (only when the user downloads them from official channels)
| Component | Upstream | License | Notes |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | User downloads from official channels; the 0.71 development build's RenderGuard provides a local fallback only for the Moci `SparkRenderer` no-OpenGL-context exception (does not fix the rendering root cause or edit user mods; real-machine/user environments not fully verified); whether the FR version/thread triggers it remains unconfirmed |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | Unofficial FR add-on, not affiliated with FR authors or Fractal Softworks; real-game compatibility not verified |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0 (keep LICENSE/NOTICE) | User downloads from official Releases |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | 0.70.1+ selects a compatible official release for the current game version; the 0.71 development build passed real-network Resolve 3/3 (rate limit remaining 36) and C# fixtures (8/74/0); real-machine/other versions/network conditions not fully verified; DDS/BC7 conversion still requires manually running `DDSCreator.exe` |

- StarCore provides official Releases queries/hints and manual download entry points only; it does not redistribute component binaries and does not guarantee compatibility with game versions or other mods.
- Any future bundled third-party distribution must restore a separate license list and NOTICE and verify each item.

## 3. Starsector / Fractal Softworks boundary
- **Not an official Fractal Softworks project** and not affiliated with Starsector or third-party component authors.
- No game download is provided; `starfarer_obf.jar` is backed up (`.bak`/state record) before changes and native JAR can be restored.
- Re-verify Fractal Softworks modification/distribution license boundaries before public distribution.

## 4. 0.71 development-build compatibility guard and compliance boundary (implemented; local offline/scenario acceptance passed; Release unpublished; real-machine/user-environment/real-network verification not fully proven)
- **Moci RenderGuard**: only guards `render`/`cleanup`/`deleteGpu` for the publicly confirmed `Moci_MeleeHitEffects$SparkRenderer` no-OpenGL-context exception with a fail-open fallback; after the first exception it disables that renderer and logs once; can be disabled with `-Dstarsector.galaxy.mociRenderGuard=false`; does not edit user mods, other classes/methods, or fix the rendering root cause; offline TestMain 218/0 includes 2 new tests; user environment not verified on a real machine and no guarantee for all environments; see [TROUBLESHOOTING.md](TROUBLESHOOTING.md).
- **History**: the published 0.62 `bundled.7z` included `mikohime.zip` (GitHub API license was `NOASSERTION`); old packages are not redistributed or taken down, and the risk is unresolved. Mikohime and JDK25 were removed from 0.70.0; `bundled/` and Java distribution were removed from 0.70.1.
- Public docs/packages contain no local absolute paths, member names, internal work records; donation QR images may remain in the public package (voluntary, no effect on functionality).

## 5. License summary
- StarCore original code: MIT; full license and sources are in repository root `LICENSE` (where provided), mod license files and [0.70.1-LICENSE-INVENTORY.md](../0.70.1-LICENSE-INVENTORY.md).
- Third-party names and licenses belong to their respective owners; report omissions or questions through repository issues.

