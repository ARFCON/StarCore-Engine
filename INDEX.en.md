# StarCore Engine - Single Source Index

> Stale: 2026-12-26 reviewed | Latest stable **0.80.1**: published as GitHub Release v0.80.1 (tag `v0.80.1`); previous stable v0.70.1 is historical, 0.80.0 is an internal dev/hotfix rollup.
> Package size/SHA256 are authoritative on the GitHub Release assets and `SHA256SUMS.txt`.

## Start here
- User entry: [README.en.md](README.en.md) | [简体中文](README.md)
- Docs: [docs/README.en.md](docs/README.en.md) | [简体中文](docs/README.md)
- Download: [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)

## 0.80.1 current stable
- Changelog: [docs/CHANGELOG.md](docs/CHANGELOG.md) | Limitations: [docs/LIMITATIONS.md](docs/LIMITATIONS.md) | Testing: [docs/TESTING.md](docs/TESTING.md)
- Flags/config: [docs/FLAGS.md](docs/FLAGS.md) | [docs/GAME-CONFIG.md](docs/GAME-CONFIG.md)
- Compliance: [docs/en/COMPLIANCE.md](docs/en/COMPLIANCE.md) | Self-developed Vulkan B attribution: [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- User docs: [QUICKSTART](docs/en/QUICKSTART.md) | [INSTALL](docs/en/INSTALL.md) | [FAQ](docs/en/FAQ.md) | [TROUBLESHOOTING](docs/en/TROUBLESHOOTING.md)
- 0.80.1 summary: collapsible ball without TopMost + startup geometry fix; in-game Vulkan B recommendation dialog; parallel defaults/locks/session fallback; player-ship participation fix; `OpaqueSwapGuard` opacity fix; `opaquePresent`/`genirBatch` default true; FR kept (removing it was worse in A/B); self-developed Vulkan B attribution doc.
- 0.80.1 local verification: build `TESTS 309/0`; C# fixtures 263/0; Env 497/0; ILA 15/15; UI 35/35; FastVerify 500/0 + 500/0; full game flow/GPU frame-time not fully verified.

## License & attribution
- Own code MIT; self-developed Vulkan B attribution/borrowing terms: [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) (keep "StarCore Engine / ARFCON" and the source link if borrowing).
- FR / Hypernova / VramOptimizer are optional third-party components, not bundled; Mesa Zink is a third-party MIT local payload, not bundled.
- Not affiliated with Fractal Softworks; does not include game binaries or commercial assets.
