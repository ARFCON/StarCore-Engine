<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# StarCore Engine - Documentation Index (Public)

> Stale: 2026-12-26 reviewed ｜ Single source: [INDEX.en.md](../INDEX.en.md)

This page is a public documentation index only. Current status, version and final package hash policy are defined by [INDEX.en.md](../INDEX.en.md) plus the GitHub Release assets / `SHA256SUMS.txt`.
This index corresponds to **StarCore Engine 0.80.4 fix release** (2026-12-26, published as GitHub Release `v0.80.4` (id 498519634) and deployed to D/A; fixes the 0.80.3 Refit-panel crash); public docs are updated with 0.80.4 facts and donation images; 0.80.3 is the previous release (published 2026-12-26 and deployed to D/A; historical), 0.80.2 is earlier history; D/A live has been upgraded to 0.80.4 (deployed 2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); game not launched; user real-machine verification is pending; full game flow/GPU frame-time baselines/full old-save regression are not fully verified — see [LIMITATIONS.md](en/LIMITATIONS.md).

## User documentation (0.80.4 / bilingual)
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
- Self-developed Vulkan B attribution/borrowing requirement: [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md) (StarCore Engine / ARFCON + source link + MIT).

## 0.80.4 current fix-release documentation
- [CHANGELOG.md](CHANGELOG.md) | [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md): change history (0.80.4 current; 0.80.3/0.80.2 history in CHANGELOG and archive)
- [FLAGS.md](FLAGS.md): feature flags, defaults and config entry points
- [TESTING.md](TESTING.md): 0.80.4 fix-release verification facts / unverified boundaries (with 0.80.3 history and 0.70.1 baseline) | [UNFINISHED-0.70.1.md](archive/UNFINISHED-0.70.1.md): gaps
- [BAKING.md](BAKING.md): component workshop and optional components | [MOD-PACKAGING.md](MOD-PACKAGING.md): mod, install/uninstall and packaging
- [GAME-CONFIG.md](GAME-CONFIG.md): game settings mapping and config preservation | [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md): implementation map
- [MOD-COMPAT-API.md](MOD-COMPAT-API.md): public mod compatibility API v1.0 (C4 complete; no real-game E2E)
- [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md): license/component inventory | [MEMORY-INDEX.md](MEMORY-INDEX.md): long-term knowledge index
- [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md): self-developed Vulkan B attribution and borrowing requirement (StarCore Engine / ARFCON, source link, MIT, Mesa Zink third-party boundary)

## Historical baselines (traceability only; not current 0.80.4 state)
- Public history archive: [archive/ARCHITECTURE-legacy.md](archive/ARCHITECTURE-legacy.md) | [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md) | [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md) | [archive/TESTING-0.50.md](archive/TESTING-0.50.md) | [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)

## Public attachments and entries
- Root: [README.en.md](../README.en.md) | [INDEX.en.md](../INDEX.en.md) | Mod front page: [mod/galaxy-kernel/README.md](../mod/galaxy-kernel/README.md)
- License attachment: [LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt) | Donation images: [assets/donate-alipay.jpg](assets/donate-alipay.jpg), [assets/donate-wechat.png](assets/donate-wechat.png)

## Public documentation rules
1. Single source: status and final hashes live only in [INDEX.en.md](../INDEX.en.md) and the release record / `SHA256SUMS.txt`; topic pages do not duplicate status tables or hashes.
2. Active docs keep a `Stale: YYYY-MM-DD reviewed` line and a single-source link at the top; stale or older docs move to `archive/` and are marked as historical.
3. 0.80.4 fixes the Refit crash and passed local build/offline tests and independent read-only review (build exit 0, TESTS 321/0, C# 334/0, FastVerify 65.32s); 0.80.4 is published and deployed to D/A (2026-12-26 22:46 Asia/Shanghai, stamp 20261226-224646-f92681); game not launched; user real-machine verification of the full 0.80.4 package is pending; 0.80.3 (published 2026-12-26 and deployed to D/A) and 0.80.2 (published 2026-12-26) are historical; legacy status wording applies only to historical pages; never describe unverified full game flow/GPU frame-time/full old-save items as passed and mark those boundaries explicitly.
4. Public docs contain only reproducible public facts and repository-relative paths; no local absolute paths, member names, internal work records.

