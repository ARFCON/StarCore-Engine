# 星核引擎 · 单一源索引

> Stale: 2026-12-26 已复核 ｜ 最新正式版 **0.80.1**：已发布 GitHub Release v0.80.1（tag `v0.80.1`）；上一正式版 v0.70.1 为历史，0.80.0 为内部开发/热修汇总版本。
> 最终包大小/SHA256 以 GitHub Release 资产与 `SHA256SUMS.txt` 为准（本页不写死）。

## 先看这里
- 用户入口：[README.md](README.md) ｜ [English](README.en.md)
- 文档总目录：[docs/README.md](docs/README.md) ｜ [English docs](docs/README.en.md)
- 下载：[GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)

## 0.80.1 当前正式版
- 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md) ｜ 人话版：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 验证与缺口：[docs/TESTING.md](docs/TESTING.md) ｜ [docs/LIMITATIONS.md](docs/LIMITATIONS.md)
- 开关/配置：[docs/FLAGS.md](docs/FLAGS.md) ｜ [docs/GAME-CONFIG.md](docs/GAME-CONFIG.md)
- 合规与许可：[docs/COMPLIANCE.md](docs/COMPLIANCE.md) ｜ 自研 Vulkan B 署名与借鉴声明：[docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- 用户文档：[QUICKSTART](docs/QUICKSTART.md) ｜ [INSTALL](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)
- English: [Quick Start](docs/en/QUICKSTART.md) ｜ [Install](docs/en/INSTALL.md) ｜ [FAQ](docs/en/FAQ.md) ｜ [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 0.80.1 摘要：保留折叠小球仅去 `TopMost` 并修复启动折叠图形；游戏内推荐 Vulkan B + 5 步；六项并行默认开启与分区锁/回退；玩家舰船参战修复；Vulkan B `OpaqueSwapGuard` 透明修复；`opaquePresent`/`genirBatch` 默认 true；FR 保留（去掉更卡）；自研 Vulkan B 署名与借鉴需署名文档。
- 0.80.1 本地验证：build `TESTS 309/0`；C# 夹具 263/0；Env 497/0；ILA 15/15；UI 35/35；FastVerify 500/0 + 500/0；完整实机流程/GPU 帧时未全证。

## 0.70.1 历史正式版
- 变更/限制/合规：[CHANGELOG](docs/CHANGELOG.md)、[LIMITATIONS](docs/LIMITATIONS.md)、[COMPLIANCE](docs/COMPLIANCE.md)、[0.70.1-LICENSE-INVENTORY](docs/0.70.1-LICENSE-INVENTORY.md)
- 0.70.1 已发布验证数字：`TESTS 226/0`、Test-GalaxyEnv 374/0、FastVerify 748/0、安装/启动器 15/15。

## 支持与许可
- 自有代码 MIT；自研 Vulkan B 署名与借鉴要求见 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)。
- 第三方组件（FR / Hypernova / VramOptimizer）可选、不随包分发；Mesa Zink 为第三方 MIT 本地载荷，不随包分发。
- 非 Fractal Softworks 官方项目；不包含或重新分发游戏本体与商业资源。
