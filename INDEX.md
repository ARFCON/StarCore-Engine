<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# 星核引擎 · 单一源索引

> Stale: 2026-12-26 已复核
> 当前状态：**0.80.1 正式版已发布**（2026-12-26，[GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)）；整合 0.71/0.80.0 十轮与 r11/r12 热修（Vulkan B 透明修复与战斗性能 A/B、`opaquePresent`/`genirBatch` 开关、自研 Vulkan B 署名与借鉴声明）。本地离线/场景验收与用户实机 A/B 已通过；完整游戏流程、GPU 帧时基准、旧存档与 92 Mod 全量回归未全证，详见 [LIMITATIONS.md](docs/LIMITATIONS.md)。
> 最终包大小/SHA256 以 GitHub Release 资产与仓库 `SHA256SUMS.txt` 为准；0.80.1 两资产为 `final.zip` 5,211,697B（SHA256 `E415215A…CF236C`）与 `-mod.zip` 1,782,694B（SHA256 `10F1F70E…AD7CA`）。

## 先看这里
- 用户入口：[README.md](README.md) ｜ [English](README.en.md)
- 文档总目录：[docs/README.md](docs/README.md) ｜ [English docs](docs/README.en.md)
- 下载：[GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)（`final.zip` + `-mod.zip`，不包含 Java 或组件包）
- 自研 Vulkan B 署名与借鉴要求：[docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)

## 0.80.1 正式版（已发布）
- 主要变化与完整说明：[README.md](README.md)（Java 自动检测/切换、主页整合与折叠小球去置顶、FleetCounts 回退、VO 版本匹配、Moci RenderGuard、Vulkan B + OpaqueSwapGuard、六项激进并行默认开启与安全回退、玩家舰船参战、S10 卸载修复、自研 Vulkan B 署名）。
- 用户文档：[QUICKSTART](docs/QUICKSTART.md) ｜ [INSTALL](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)
- English: [Quick Start](docs/en/QUICKSTART.md) ｜ [Install](docs/en/INSTALL.md) ｜ [FAQ](docs/en/FAQ.md) ｜ [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 验证与边界：[TESTING.md](docs/TESTING.md) ｜ [LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md)（历史缺口清单）
- 0.80.1 本地验证：构建 exit 0、`MAIN_COMPILE_OK sources=236`、`TESTS passed=309 failed=0`；C# 夹具 17/17、263/0；`Test-GalaxyEnv -SkipPwsh` 497/0；安装/启动器/卸载 15/15；UI 35/35；`FastVerify ps51 500/0 + pwsh7 500/0`（62.93s）；打包报告 80 PASS/0 FAIL。详见 [TESTING.md](docs/TESTING.md) §0。
- Vulkan B 战斗性能 A/B（用户实机）：关 `opaquePresent` 无差异；关 `genirBatch` 差不多/主观略顺（未证明）；临时移除 `fr.jar` 明显更卡 → 保留 FR、守卫与默认优化；Vulkan B 仍为实验方案，轻微卡顿更像 Zink 翻译/管线开销，GPU 帧时基准未测。

## 文档与配置
- 变更：[CHANGELOG.md](docs/CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 限制/开关/配置：[LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [FLAGS.md](docs/FLAGS.md) ｜ [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- 兼容/组件/合规/署名：[BAKING.md](docs/BAKING.md) ｜ [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) ｜ [COMPLIANCE.md](docs/COMPLIANCE.md) ｜ [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md) ｜ [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- 接口与实现：[MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) ｜ [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) ｜ [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 基线（历史参照）：[UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md) 等保留；0.70.1 历史验证数字见 README 与 TESTING。

## 支持与许可
- 捐献（自愿，不影响功能）：[支付宝/微信赞赏码](README.md#支持与捐献)；两张图位于 `docs/assets/`：`donate-alipay.jpg`、`donate-wechat.png`。
- 星核自有代码 MIT；**自研 Vulkan B 模块署名 StarCore Engine / ARFCON（ARFCON/StarCore-Engine），借鉴/复制/改写/再分发须保留署名与来源链接并遵守 MIT**，详见 [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) 与 [README.md](README.md#许可与声明)。
- 非 Fractal Softworks 官方；第三方许可与边界见 [COMPLIANCE.md](docs/COMPLIANCE.md) 与 [README.md](README.md#许可与声明)。
