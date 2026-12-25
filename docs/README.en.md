<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# StarCore Engine - Documentation Index (Public)

> Stale: 2026-12-25 reviewed ｜ Single source: [INDEX.en.md](../INDEX.en.md)

This page is a public documentation index only. Current status, version and final package hash policy are defined by [INDEX.en.md](../INDEX.en.md) plus the GitHub Release assets / `SHA256SUMS.txt`.
This index corresponds to the `main` development build 0.71.0 (placeholder); **the 0.71 development build is implemented and has passed local offline/scenario acceptance**; the Release is unpublished and the latest stable release remains v0.70.1; real-machine, user-environment and real-network verification is not fully proven; the formal Release notes prevail.

## User documentation (0.71 development / bilingual)
| Topic | English | 简体中文 |
|---|---|---|
| Quick start | [QUICKSTART.md](en/QUICKSTART.md) | [快速开始](QUICKSTART.md) |
| Install / upgrade / uninstall | [INSTALL.md](en/INSTALL.md) | [安装](INSTALL.md) |
| FAQ | [FAQ.md](en/FAQ.md) | [FAQ](FAQ.md) |
| Troubleshooting (including Moci) | [TROUBLESHOOTING.md](en/TROUBLESHOOTING.md) | [故障排查](TROUBLESHOOTING.md) |
| Compliance / licenses | [COMPLIANCE.md](en/COMPLIANCE.md) | [合规与许可](COMPLIANCE.md) |
| Known limitations | [LIMITATIONS.md](en/LIMITATIONS.md) | [已知限制](LIMITATIONS.md) |

- Root entries: [README.en.md](../README.en.md) and [INDEX.en.md](../INDEX.en.md); Chinese root: [README.md](../README.md), [INDEX.md](../INDEX.md).
- Language switching uses top-of-page links (GitHub has no dynamic locale switch); English pages are synchronized translations of the corresponding Chinese page, with the Stale line as the review date.

## 0.70.1 current stable documentation
- [CHANGELOG.md](CHANGELOG.md) | [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md): change history (0.70.1 current; earlier history in archive)
- [FLAGS.md](FLAGS.md): feature flags, defaults and config entry points
- [TESTING.md](TESTING.md): 0.70.1 release baseline and 0.71 development-build verification facts / unverified boundaries | [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md): gaps
- [BAKING.md](BAKING.md): component workshop and optional components | [MOD-PACKAGING.md](MOD-PACKAGING.md): mod, install/uninstall and packaging
- [GAME-CONFIG.md](GAME-CONFIG.md): game settings mapping and config preservation | [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md): implementation map
- [MOD-COMPAT-API.md](MOD-COMPAT-API.md): public mod compatibility API v1.0 (C4 complete; no real-game E2E)
- [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md): license/component inventory | [MEMORY-INDEX.md](MEMORY-INDEX.md): long-term knowledge index

## Historical baselines (traceability only; not current 0.70.1/0.71 state)
- Design contracts (historical): [archive/DESIGN-0.70.0.md](archive/DESIGN-0.70.0.md) | [archive/DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md)
- 0.61/0.62/0.60/0.50 baselines: [archive/DESIGN-0.62-UPLINK.md](archive/DESIGN-0.62-UPLINK.md) | [archive/UNFINISHED-0.62.md](archive/UNFINISHED-0.62.md) | [archive/RELEASE-READY-0.61.md](archive/RELEASE-READY-0.61.md) | [archive/ACCEPTANCE-0.50.md](archive/ACCEPTANCE-0.50.md) | [archive/ARCHITECTURE-V2.md](archive/ARCHITECTURE-V2.md) | [archive/PARALLEL-DESIGN.md](archive/PARALLEL-DESIGN.md)
- Technical references (historical): [archive/HOOKS.md](archive/HOOKS.md) | [archive/JAR-CONVERTER.md](archive/JAR-CONVERTER.md) | [archive/MOD-MANAGER.md](archive/MOD-MANAGER.md) | [archive/OPTIMIZATION-INDEX.md](archive/OPTIMIZATION-INDEX.md) | [archive/OPTIMIZATIONS.md](archive/OPTIMIZATIONS.md)
- Public history archive: [archive/ARCHITECTURE-legacy.md](archive/ARCHITECTURE-legacy.md) | [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md) | [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md) | [archive/TESTING-0.50.md](archive/TESTING-0.50.md) | [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)

## Public attachments and entries
- Root: [README.en.md](../README.en.md) | [INDEX.en.md](../INDEX.en.md) | Mod front page: [mod/galaxy-kernel/README.md](../mod/galaxy-kernel/README.md)
- License attachment: [LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt) | Donation images: [assets/donate-alipay.jpg](assets/donate-alipay.jpg), [assets/donate-wechat.png](assets/donate-wechat.png)

## Public documentation rules
1. Single source: status and final hashes live only in [INDEX.en.md](../INDEX.en.md) and the release record / `SHA256SUMS.txt`; topic pages do not duplicate status tables or hashes.
2. Active docs keep a `Stale: YYYY-MM-DD reviewed` line and a single-source link at the top; stale or older docs move to `archive/` and are marked as historical.
3. The 0.71 development build is implemented and has passed local offline/scenario acceptance; Release unpublished, latest stable v0.70.1; never describe unverified real-machine/user-environment/real-network items as passed and mark those boundaries explicitly.
4. Public docs contain only reproducible public facts and repository-relative paths; no local absolute paths, member names, internal work records.

