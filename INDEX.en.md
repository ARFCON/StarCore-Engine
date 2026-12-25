<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# StarCore Engine - Single Source Index

> Stale: 2026-12-25 reviewed
> Current status: `main` development build **0.71.0 (placeholder)**; **the 0.71 development build is implemented and has passed local offline/scenario acceptance**; **no GitHub Release has been published**, and the latest stable release remains **v0.70.1**; real-machine, user-environment and real-network verification is not fully proven; no automatic Releases or deployments.
> Final package sizes and SHA256 values are defined by the GitHub Release assets and the repository `SHA256SUMS.txt`; they are not hard-coded here.

## Start here
- User entry: [README.en.md](README.en.md) | [简体中文](README.md)
- Documentation index: [docs/README.en.md](docs/README.en.md) | [中文文档](docs/README.md)
- Download: [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1) (0.71 development build Release unpublished; no download link yet)

## 0.71 development build (implemented; local offline/scenario acceptance passed; Release unpublished)
- Implemented content and verification boundaries: [README.en.md](README.en.md) (Java auto-discovery/switching, homepage integration, FleetCounts fallback, VO version matching, Moci RenderGuard, uninstall S10).
- User docs: [Quick Start](docs/en/QUICKSTART.md) | [Install](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- Chinese: [快速开始](docs/QUICKSTART.md) | [安装](docs/INSTALL.md) | [FAQ](docs/FAQ.md) | [故障排查](docs/TROUBLESHOOTING.md)
- The 0.71 development build is implemented and has passed local offline/scenario acceptance; Release unpublished, latest stable v0.70.1; real-machine, user-environment and real-network verification is not fully proven; unverified items and boundaries are in [LIMITATIONS](docs/en/LIMITATIONS.md), [TROUBLESHOOTING](docs/en/TROUBLESHOOTING.md) and the formal Release notes.
- Latest local verification of the 0.71 development build: final full build (JDK17) exit 0, `MAIN sources=170`/`API=17`/`test sources=77`, `TESTS 218/0`, `AGENT`/`CORE`/`LAUNCHER` OK, `AGENT_*SMOKE_OK`, `PATCH_DUMP_OK`; C# fixtures 8/74/0; `Test-GalaxyEnv -SkipPwsh 431/0`; `FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`; UI verify 19/19; VO Resolve 3/3 (real network, rate limit remaining 36); Moci guard offline TestMain 218/0 with 2 new tests; see [TESTING.md](docs/TESTING.md) §1.

## 0.70.1 current stable release (published)
- Changes: [CHANGELOG.md](docs/CHANGELOG.md) | [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- Verification and gaps: [TESTING.md](docs/TESTING.md) | [UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md)
- Limitations / flags / config: [LIMITATIONS.md](docs/LIMITATIONS.md) | [FLAGS.md](docs/FLAGS.md) | [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- Compatibility / components / compliance: [BAKING.md](docs/BAKING.md) | [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) | [COMPLIANCE.md](docs/COMPLIANCE.md) | [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md)
- API and implementation: [MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) | [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) | [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 released verification numbers: `TESTS passed=226 failed=0`, `TEST_COMPILE_OK sources=77`, Test-GalaxyEnv `374/0`, FastVerify `ps51 374/0 + pwsh7 374/0` (total `748/0`), installer/launcher/uninstall `15/15`; full real-machine play/load/combat and real component downloads remain unverified; see `TESTING.md` and `UNFINISHED-0.70.1.md`.

## Support and license
- Donations (optional, never affect functionality): [Alipay/WeChat QR codes](README.en.md#support-and-donations); images are in `docs/assets/`.
- StarCore original code is MIT; not an official Fractal Softworks project; see [COMPLIANCE.en](docs/en/COMPLIANCE.md) and [README.en.md](README.en.md#license-and-notices) for license and third-party boundaries.

