<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# StarCore Engine · Single Source Index

> Stale: 2026-12-26 reviewed
> Current status: **StarCore Engine 0.80.1 is released** (2026-12-26, [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)); it integrates the 0.71/0.80.0 rounds and r11/r12 hotfixes (Vulkan B transparency fix and battle-performance A/B, `opaquePresent`/`genirBatch` switches, self-developed Vulkan B attribution/borrowing requirement). Local offline/scenario acceptance and user real-machine A/B passed; full game flow, GPU frame-time baselines, old saves and full 92-mod regression are not fully proven — see [LIMITATIONS.md](docs/en/LIMITATIONS.md).
> Final package sizes/SHA256 are authoritative on the GitHub Release assets and repository `SHA256SUMS.txt`; the two 0.80.1 assets are `final.zip` 5,211,697 bytes (SHA256 `E415215A...CF236C`) and `-mod.zip` 1,782,694 bytes (SHA256 `10F1F70E...AD7CA`).

## Start here
- User entry: [README.en.md](README.en.md) | [简体中文](README.md)
- Documentation index: [docs/README.en.md](docs/README.en.md) | [docs/README.md](docs/README.md)
- Download: [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1) (`final.zip` + `-mod.zip`; no Java or component bundle)
- Self-developed Vulkan B attribution/borrowing requirement: [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)

## 0.80.1 release (published)
- Main changes and full details: [README.en.md](README.en.md) (Java auto-discovery/switching, home integration and fold ball topmost removal, FleetCounts fallback, VO version matching, Moci RenderGuard, Vulkan B + OpaqueSwapGuard, six aggressive parallel defaults with safe fallback, player-ship battle fix, S10 uninstall fix, self-developed Vulkan B attribution).
- User docs: [Quick Start](docs/en/QUICKSTART.md) | [Install](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 中文: [快速开始](docs/QUICKSTART.md) ｜ [安装](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [故障排查](docs/TROUBLESHOOTING.md)
- Verification and boundaries: [TESTING.md](docs/TESTING.md) | [LIMITATIONS.md](docs/en/LIMITATIONS.md) | [UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md) (historical gap list)
- 0.80.1 local verification: build exit 0, `MAIN_COMPILE_OK sources=236`, `TESTS passed=309 failed=0`; C# fixtures 17/17, 263/0; `Test-GalaxyEnv -SkipPwsh` 497/0; installer/launcher/uninstall 15/15; UI 35/35; `FastVerify ps51 500/0 + pwsh7 500/0` (62.93s); package report 80 PASS/0 FAIL. See [TESTING.md](docs/TESTING.md) section 0.
- Vulkan B battle-performance A/B (user real machine): `opaquePresent` off showed no difference; `genirBatch` off was roughly the same/slightly smoother subjectively (not proven); temporarily removing `fr.jar` was noticeably worse -> keep FR, the guard and default optimizations; Vulkan B remains experimental, minor stutter is more likely Zink translation/pipeline overhead, and no GPU frame-time baseline was measured.

## Documentation and configuration
- Changes: [CHANGELOG.md](docs/CHANGELOG.md) | [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- Limits/switches/config: [LIMITATIONS.md](docs/en/LIMITATIONS.md) | [FLAGS.md](docs/FLAGS.md) | [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- Compatibility/components/compliance/attribution: [BAKING.md](docs/BAKING.md) | [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) | [COMPLIANCE.md](docs/en/COMPLIANCE.md) | [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md) | [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- Interfaces and implementation: [MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) | [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) | [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 baseline (historical reference): [UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md) and other archives remain; historical 0.70.1 numbers are in README and TESTING.

## Support and license
- Donations (voluntary, never affect functionality): [Alipay/WeChat QR codes](README.en.md#support-and-donations); images live in `docs/assets/`: `donate-alipay.jpg`, `donate-wechat.png`.
- StarCore original code is MIT; **self-developed Vulkan B modules credit StarCore Engine / ARFCON (ARFCON/StarCore-Engine); borrowing, copying, modifying or redistributing requires keeping the credit and source link under MIT** — see [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) and [README.en.md](README.en.md#license-and-notices).
- Not an official Fractal Softworks project; third-party licenses/boundaries are in [COMPLIANCE.md](docs/en/COMPLIANCE.md) and [README.en.md](README.en.md#license-and-notices).
