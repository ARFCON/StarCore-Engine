<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# 星核引擎 · 文档总目录（公开版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页只做公开文档导航；当前状态、版本与最终包 hash 口径以 [INDEX.md](../INDEX.md) 与 GitHub Release/`SHA256SUMS.txt` 为准。
本页对应 **0.80.4 修复版**（2026-12-26，已发布 GitHub Release `v0.80.4`（id `498519634`）并部署 D/A；修复 0.80.3 的 Refit 面板闪退）；公开文档已同步 0.80.4 事实与捐献图；0.80.3 为上一正式版历史（2026-12-26 已发布并部署 D/A），0.80.2 为更早历史；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；未启动游戏，用户实机复测待完成；完整游戏流程/GPU 帧时基准/旧存档全量未全证，请以 Release 说明与 [LIMITATIONS.md](LIMITATIONS.md) 为准。

## 用户文档（0.80.4 / 中英双语）
| 主题 | 中文 | English |
|---|---|---|
| 快速开始 | [QUICKSTART.md](QUICKSTART.md) | [Quick Start](en/QUICKSTART.md) |
| 安装/升级/卸载 | [INSTALL.md](INSTALL.md) | [Install](en/INSTALL.md) |
| 常见问题 | [FAQ.md](FAQ.md) | [FAQ](en/FAQ.md) |
| 故障排查（含 Moci 说明） | [TROUBLESHOOTING.md](TROUBLESHOOTING.md) | [Troubleshooting](en/TROUBLESHOOTING.md) |
| 合规与许可 | [COMPLIANCE.md](COMPLIANCE.md) | [Compliance](en/COMPLIANCE.md) |
| 已知限制 | [LIMITATIONS.md](LIMITATIONS.md) | [Limitations](en/LIMITATIONS.md) |

- 英文文档索引：[README.en.md](README.en.md)；根入口：[../README.en.md](../README.en.md) 与 [../INDEX.en.md](../INDEX.en.md)。
- 自研 Vulkan B 署名与借鉴要求：[VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)（StarCore Engine / ARFCON + 来源链接 + MIT）。
- 语言切换采用顶部链接（GitHub 不支持动态切换）；英文页为对应中文页的同步译文，版本/日期以页首 Stale 行为准。

## 0.80.4 当前修复版文档
- [CHANGELOG.md](CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)：变更记录（0.80.4 当前；0.80.3/0.80.2 历史见 CHANGELOG 与归档）
- [FLAGS.md](FLAGS.md)：功能开关、默认值与配置入口
- [TESTING.md](TESTING.md)：0.80.4 修复版验证事实/未证边界（含 0.80.3 历史与 0.70.1 基线） ｜ [UNFINISHED-0.70.1.md](archive/UNFINISHED-0.70.1.md)：未完成/缺口
- [BAKING.md](BAKING.md)：组件工坊与可选组件 ｜ [MOD-PACKAGING.md](MOD-PACKAGING.md)：Mod、安装/卸载与打包
- [GAME-CONFIG.md](GAME-CONFIG.md)：游戏设置映射与配置保留 ｜ [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md)：实现与入口索引
- [MOD-COMPAT-API.md](MOD-COMPAT-API.md)：公开 Mod 适配接口 v1.0（C4 已完成；未实机 E2E）
- [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)：许可与组件盘点 ｜ [MEMORY-INDEX.md](MEMORY-INDEX.md)：长期知识主题入口
- [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)：自研 Vulkan B 模块署名与借鉴要求（StarCore Engine / ARFCON、来源链接、MIT、Mesa Zink 第三方边界）

## 历史基线（仅追溯，不作 0.80.4 现状依据）
- 公开历史归档：[archive/ARCHITECTURE-legacy.md](archive/ARCHITECTURE-legacy.md) ｜ [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md) ｜ [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md) ｜ [archive/TESTING-0.50.md](archive/TESTING-0.50.md) ｜ [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)

## 公开附件与入口
- 根入口：[../README.md](../README.md) ｜ [../INDEX.md](../INDEX.md) ｜ Mod 前端：[../mod/galaxy-kernel/README.md](../mod/galaxy-kernel/README.md)
- 许可附件：[LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt) ｜ 捐献图：[assets/donate-alipay.jpg](assets/donate-alipay.jpg)、[assets/donate-wechat.png](assets/donate-wechat.png)

## 公开文档维护规则
1. 单一源：当前状态与最终 hash 只由 [INDEX.md](../INDEX.md) 与发布记录/`SHA256SUMS.txt` 承载；专题文档不复制状态表/hash。
2. 活跃文档顶部保留 `Stale: YYYY-MM-DD 已复核` 与单一源入口；超过 90 天或过时内容移入 `archive/` 并标“不作现状依据”。
3. 0.80.4 修复 Refit 闪退，本地构建/离线测试/独立只读复核通过（build exit 0、TESTS 321/0、C# 334/0、FastVerify 65.32s）；0.80.4 已发布并部署 D/A（2026-12-26 22:46，stamp 20261226-224646-f92681）；未启动游戏，用户 0.80.4 完整包实机复测待完成；0.80.3（2026-12-26 已发布并部署 D/A）与 0.80.2（2026-12-26 已发布）为历史；旧口径仅适用于历史页；不得把完整游戏流程/GPU 帧时基准/旧存档全量等未全证项写成已通过，必须明确标注未证边界。
4. 公开文档只写公开可复现事实与仓库相对路径；不写本地绝对路径、成员名、内部工作记录。

<!-- 英文文档登记（公开渲染隐藏）:
     - [docs/en/QUICKSTART.md](en/QUICKSTART.md)
     - [docs/en/INSTALL.md](en/INSTALL.md)
     - [docs/en/FAQ.md](en/FAQ.md)
     - [docs/en/TROUBLESHOOTING.md](en/TROUBLESHOOTING.md)
     - [docs/en/COMPLIANCE.md](en/COMPLIANCE.md)
     - [docs/en/LIMITATIONS.md](en/LIMITATIONS.md)
-->

