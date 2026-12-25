<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# 星核引擎 · 文档总目录（公开版）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页只做公开文档导航；当前状态、版本与最终包 hash 口径以 [INDEX.md](../INDEX.md) 与 GitHub Release/`SHA256SUMS.txt` 为准。
本页对应 `main` 开发版 0.71.0（占位）；**0.71 开发版已实现并通过本地离线/场景验收**；Release 未发布、最新正式版仍为 v0.70.1；真机/用户环境/真实网络未全证，请以正式 Release 说明为准。

## 用户文档（0.71 开发版 / 中英双语）
| 主题 | 中文 | English |
|---|---|---|
| 快速开始 | [QUICKSTART.md](QUICKSTART.md) | [Quick Start](en/QUICKSTART.md) |
| 安装/升级/卸载 | [INSTALL.md](INSTALL.md) | [Install](en/INSTALL.md) |
| 常见问题 | [FAQ.md](FAQ.md) | [FAQ](en/FAQ.md) |
| 故障排查（含 Moci 说明） | [TROUBLESHOOTING.md](TROUBLESHOOTING.md) | [Troubleshooting](en/TROUBLESHOOTING.md) |
| 合规与许可 | [COMPLIANCE.md](COMPLIANCE.md) | [Compliance](en/COMPLIANCE.md) |
| 已知限制 | [LIMITATIONS.md](LIMITATIONS.md) | [Limitations](en/LIMITATIONS.md) |

- 英文文档索引：[README.en.md](README.en.md)；根入口：[../README.en.md](../README.en.md) 与 [../INDEX.en.md](../INDEX.en.md)。
- 语言切换采用顶部链接（GitHub 不支持动态切换）；英文页为对应中文页的同步译文，版本/日期以页首 Stale 行为准。

## 0.70.1 当前正式版文档
- [CHANGELOG.md](CHANGELOG.md) ｜ [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)：变更记录（0.70.1 当前；更早历史见归档）
- [FLAGS.md](FLAGS.md)：功能开关、默认值与配置入口
- [TESTING.md](TESTING.md)：0.70.1 发布基线与 0.71 开发版验证事实/未证边界 ｜ [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)：未完成/缺口
- [BAKING.md](BAKING.md)：组件工坊与可选组件 ｜ [MOD-PACKAGING.md](MOD-PACKAGING.md)：Mod、安装/卸载与打包
- [GAME-CONFIG.md](GAME-CONFIG.md)：游戏设置映射与配置保留 ｜ [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md)：实现与入口索引
- [MOD-COMPAT-API.md](MOD-COMPAT-API.md)：公开 Mod 适配接口 v1.0（C4 已完成；未实机 E2E）
- [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)：许可与组件盘点 ｜ [MEMORY-INDEX.md](MEMORY-INDEX.md)：长期知识主题入口

## 历史基线（仅追溯，不作 0.70.1/0.71 现状依据）
- 设计契约（历史）：[archive/DESIGN-0.70.0.md](archive/DESIGN-0.70.0.md) ｜ [archive/DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md)
- 0.61/0.62/0.60/0.50 基线：[archive/DESIGN-0.62-UPLINK.md](archive/DESIGN-0.62-UPLINK.md) ｜ [archive/UNFINISHED-0.62.md](archive/UNFINISHED-0.62.md) ｜ [archive/RELEASE-READY-0.61.md](archive/RELEASE-READY-0.61.md) ｜ [archive/ACCEPTANCE-0.50.md](archive/ACCEPTANCE-0.50.md) ｜ [archive/ARCHITECTURE-V2.md](archive/ARCHITECTURE-V2.md) ｜ [archive/PARALLEL-DESIGN.md](archive/PARALLEL-DESIGN.md)
- 技术参考（历史）：[archive/HOOKS.md](archive/HOOKS.md) ｜ [archive/JAR-CONVERTER.md](archive/JAR-CONVERTER.md) ｜ [archive/MOD-MANAGER.md](archive/MOD-MANAGER.md) ｜ [archive/OPTIMIZATION-INDEX.md](archive/OPTIMIZATION-INDEX.md) ｜ [archive/OPTIMIZATIONS.md](archive/OPTIMIZATIONS.md)
- 公开历史归档：[archive/ARCHITECTURE-legacy.md](archive/ARCHITECTURE-legacy.md) ｜ [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md) ｜ [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md) ｜ [archive/TESTING-0.50.md](archive/TESTING-0.50.md) ｜ [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)

## 公开附件与入口
- 根入口：[../README.md](../README.md) ｜ [../INDEX.md](../INDEX.md) ｜ Mod 前端：[../mod/galaxy-kernel/README.md](../mod/galaxy-kernel/README.md)
- 许可附件：[LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt) ｜ 捐献图：[assets/donate-alipay.jpg](assets/donate-alipay.jpg)、[assets/donate-wechat.png](assets/donate-wechat.png)

## 公开文档维护规则
1. 单一源：当前状态与最终 hash 只由 [INDEX.md](../INDEX.md) 与发布记录/`SHA256SUMS.txt` 承载；专题文档不复制状态表/hash。
2. 活跃文档顶部保留 `Stale: YYYY-MM-DD 已复核` 与单一源入口；超过 90 天或过时内容移入 `archive/` 并标“不作现状依据”。
3. 0.71 开发版已实现并通过本地离线/场景验收；Release 未发布、最新正式版 v0.70.1；不得把真机/用户环境/真实网络未全证写成已通过，必须明确标注未证边界。
4. 公开文档只写公开可复现事实与仓库相对路径；不写本地绝对路径、成员名、内部工作记录。

<!-- 英文文档登记供 docs-maintenance 使用（公开渲染隐藏）:
     - [docs/en/QUICKSTART.md](en/QUICKSTART.md)
     - [docs/en/INSTALL.md](en/INSTALL.md)
     - [docs/en/FAQ.md](en/FAQ.md)
     - [docs/en/TROUBLESHOOTING.md](en/TROUBLESHOOTING.md)
     - [docs/en/COMPLIANCE.md](en/COMPLIANCE.md)
     - [docs/en/LIMITATIONS.md](en/LIMITATIONS.md)
-->

