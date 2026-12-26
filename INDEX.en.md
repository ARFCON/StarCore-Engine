<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# StarCore Engine · Single Source Index

> Stale: 2026-12-26 reviewed
> Current status: **StarCore Engine 0.80.3 is released** (2026-12-26, [GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3)); it includes all fixes since 0.80.2: Vulkan B second root cause (render-thread GL snapshot), motion policy D62-23, self+inheritance-chain script-parallel preclassification and single-script isolation, niko base + 5 concrete subclasses 6/6 back on the main thread (CME fix; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending)), `EntityLookup`/Map/Patch concurrency hardening, and the repatch root cause/iron rule. User real-machine short-run launch/load/battle verified Vulkan `applied/mesa-zink-verified` and the parallel isolation path on 2026-12-26 21:37-21:39; full 0.80.3 release-package re-verification, long runs and multi-monitor motion remain unproven — see [LIMITATIONS.md](docs/en/LIMITATIONS.md).
> Final package sizes/SHA256 are authoritative on the GitHub Release assets and repository `SHA256SUMS.txt`; the two 0.80.3 assets are `StarCore-Engine-v0.80.3-final.zip` and `StarCore-Engine-v0.80.3-mod.zip` (verify SHA256 after download; 0.80.2 is the previous release).

## Start here
- User entry: [README.en.md](README.en.md) | [简体中文](README.md)
- Documentation index: [docs/README.en.md](docs/README.en.md) | [docs/README.md](docs/README.md)
- Download: [GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3) (`final.zip` + `-mod.zip`; no Java or component bundle)
- Self-developed Vulkan B attribution/borrowing requirement: [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)

## 0.80.3 release (published)
- Main changes and full details: [README.en.md](README.en.md) (Vulkan second root cause / repatch iron rule, motion D62-23, self+inheritance-chain script-parallel preclassification + niko_MPC CME fix (niko 6/6 back on main thread), EntityLookup concurrency hardening; retains the 0.80.2 Vulkan B fallback fix, transparency guard, component workshop and Vulkan B attribution).
- User docs: [Quick Start](docs/en/QUICKSTART.md) | [Install](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 中文: [快速开始](docs/QUICKSTART.md) ｜ [安装](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [故障排查](docs/TROUBLESHOOTING.md)
- Verification and boundaries: [TESTING.md](docs/TESTING.md) | [LIMITATIONS.md](docs/en/LIMITATIONS.md) | [UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md) (historical gap list)
- 0.80.3 local verification: build exit 0, `MAIN_COMPILE_OK sources=239`, `TESTS passed=320 failed=0`, agent 888939 B, combined 1843266 B; C# fixtures 18/18, 334/0; real D-class probes: niko base + 5 concrete subclasses 6/6=true, `qolp_clock=true`, `BUtil_CampaignEFS=true`, `No101_VoyagerDerelictFleetManager=false`, `No101_DerelictFleetManager=true`; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending); FastVerify passed (PS5.1 500/0 + pwsh7 500/0, 66.36s), packaging and final asset sizes/SHA per the Release and release notes. See [TESTING.md](docs/TESTING.md) section 2.
- Real-machine results and residual: user real-machine short-run test on 2026-12-26 21:37-21:39 confirmed Vulkan `applied/mesa-zink-verified`, `ZINK_GL_CAPTURE thread=Thread-2-FR-Render`, no `configure failed`; the pre-fix run had only 1 `aggressive-script-isolated` (niko_MPC CME) and no `FALLBACK`; 0.80.3 inheritance-chain scan keeps niko base + 5 concrete subclasses out of workers. **Residual**: full 0.80.3 release-package real-machine verification, long runs and multi-monitor motion are unproven; parallel coverage 369/848 = 43.5%, conservative safety exclusion with no pure-ordinary-script misclassification (real long-run/frame-cost verification pending).
- Vulkan B remains experimental (long runs/multi-monitor motion unproven); 0.80.2 transparency and battle-performance A/B conclusions remain: `opaquePresent` off showed no difference, `genirBatch` off was roughly the same/slightly smoother subjectively (not proven), temporarily removing `fr.jar` was noticeably worse -> keep FR, the guard and default optimizations.

## Documentation and configuration
- Changes: [CHANGELOG.md](docs/CHANGELOG.md) | [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- Limits/switches/config: [LIMITATIONS.md](docs/en/LIMITATIONS.md) | [FLAGS.md](docs/FLAGS.md) | [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- Compatibility/components/compliance/attribution: [BAKING.md](docs/BAKING.md) | [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) | [COMPLIANCE.md](docs/en/COMPLIANCE.md) | [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md) | [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- Interfaces and implementation: [MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) | [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) | [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 baseline (historical reference): [UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md) and other archives remain; historical 0.70.1 numbers are in README and TESTING.

## Support and license
- Donations (voluntary, never affect functionality): [Alipay/WeChat QR codes](README.en.md#support-and-donations); images live in `docs/assets/`: `donate-alipay.jpg`, `donate-wechat.png`.
- StarCore original code is MIT; **self-developed Vulkan B modules credit StarCore Engine / ARFCON (ARFCON/StarCore-Engine); borrowing, copying, modifying or redistributing requires keeping the credit and source link under MIT** — see [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) and [README.en.md](README.en.md#license-and-notices).
- Not an official Fractal Softworks project; third-party licenses/boundaries are in [COMPLIANCE.md](docs/en/COMPLIANCE.md) and [README.en.md](README.en.md#license-and-notices).
