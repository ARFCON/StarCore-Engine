<p align="right"><a href="INDEX.md">简体中文</a> | <a href="INDEX.en.md">English</a></p>

# 星核引擎 · 单一源索引

> Stale: 2026-12-26 已复核
> 当前状态：**0.80.3 正式版已发布**（2026-12-26，[GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3)）；纳入 0.80.2 后累计修复：Vulkan B 二次根因（渲染线程 GL 快照）、动效判定 D62-23、脚本并行自身+继承链预分类与单脚本隔离、`niko_MPC` 基类+5 个具体子类 6/6 回主线程（CME 修复；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤；长跑/帧耗实机未证）、`EntityLookup`/Map/Patch 并发加固，以及 repatch 根因/铁律。用户实机 2026-12-26 21:37-21:39 短时启动/读档/战斗已验证 Vulkan `applied/mesa-zink-verified` 与并行隔离链路；0.80.3 完整发布包实机复验、长跑/多屏动效未证，详见 [LIMITATIONS.md](docs/LIMITATIONS.md)。
> 最终包大小/SHA256 以 GitHub Release 资产与仓库 `SHA256SUMS.txt` 为准；0.80.3 两资产为 `StarCore-Engine-v0.80.3-final.zip` 与 `StarCore-Engine-v0.80.3-mod.zip`（下载后请自行计算 SHA256 比对；0.80.2 为上一正式版历史）。

## 先看这里
- 用户入口：[README.md](README.md) ｜ [English](README.en.md)
- 文档总目录：[docs/README.md](docs/README.md) ｜ [English docs](docs/README.en.md)
- 下载：[GitHub Release v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3)（`final.zip` + `-mod.zip`，不包含 Java 或组件包）
- 自研 Vulkan B 署名与借鉴要求：[docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)

## 0.80.3 正式版（已发布）
- 主要变化与完整说明：[README.md](README.md)（Vulkan 二次根因/repatch 铁律、动效 D62-23、自身+继承链并行预分类 + niko_MPC CME 修复（niko 6/6 回主线程）、EntityLookup 并发加固，并保留 0.80.2 的 Vulkan B 回退修复/透明守卫/组件工坊/自研 Vulkan B 署名等能力）。
- 用户文档：[QUICKSTART](docs/QUICKSTART.md) ｜ [INSTALL](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)
- English: [Quick Start](docs/en/QUICKSTART.md) ｜ [Install](docs/en/INSTALL.md) ｜ [FAQ](docs/en/FAQ.md) ｜ [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 验证与边界：[TESTING.md](docs/TESTING.md) ｜ [LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md)（历史缺口清单）
- 0.80.3 本地验证：构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=320 failed=0`、agent 888939 B、combined 1843266 B；C# 夹具 18/18、334/0；真实 D 类探针：niko 基类+5 个具体子类共 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，66.36s），打包与最终资产大小/SHA 以 Release 与发布说明为准。详见 [TESTING.md](docs/TESTING.md) §2。
- 实机与残余：2026-12-26 21:37-21:39 用户实机短时验证已确认 Vulkan `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、无 `configure failed`，修复前序热修新 run 仅 1 条 `aggressive-script-isolated`（niko_MPC CME）、无 `FALLBACK`；0.80.3 继承链扫描后 niko 基类+5 个具体子类均不再进 worker。**残余**：0.80.3 完整发布包实机复验、长跑/多屏动效未证；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证）。
- Vulkan B 仍为实验方案（长跑/多屏动效未证）；0.80.2 的透明与战斗性能 A/B 结论保留：关 `opaquePresent` 无差异、关 `genirBatch` 主观略顺（未证明）、临时移除 `fr.jar` 明显更卡 → 保留 FR、守卫与默认优化。

## 文档与配置
- 变更：[CHANGELOG.md](docs/CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 限制/开关/配置：[LIMITATIONS.md](docs/LIMITATIONS.md) ｜ [FLAGS.md](docs/FLAGS.md) ｜ [GAME-CONFIG.md](docs/GAME-CONFIG.md)
- 兼容/组件/合规/署名：[BAKING.md](docs/BAKING.md) ｜ [MOD-PACKAGING.md](docs/MOD-PACKAGING.md) ｜ [COMPLIANCE.md](docs/COMPLIANCE.md) ｜ [0.70.1-LICENSE-INVENTORY.md](docs/0.70.1-LICENSE-INVENTORY.md) ｜ [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- 接口与实现：[MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md) ｜ [IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md) ｜ [MEMORY-INDEX.md](docs/MEMORY-INDEX.md)
- 0.70.1 基线（历史参照）：[UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md) 等保留；0.70.1 历史验证数字见 README 与 TESTING。

## 支持与许可
- 捐献（自愿，不影响功能）：[支付宝/微信赞赏码](README.md#支持与捐献)；两张图位于 `docs/assets/`：`donate-alipay.jpg`、`donate-wechat.png`。
- 星核自有代码 MIT；**自研 Vulkan B 模块署名 StarCore Engine / ARFCON（ARFCON/StarCore-Engine），借鉴/复制/改写/再分发须保留署名与来源链接并遵守 MIT**，详见 [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md) 与 [README.md](README.md#许可与声明)。
- 非 Fractal Softworks 官方；第三方许可与边界见 [COMPLIANCE.md](docs/COMPLIANCE.md) 与 [README.md](README.md#许可与声明)。
