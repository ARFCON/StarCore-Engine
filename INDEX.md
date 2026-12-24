# 星核引擎 · 单一源索引

> Stale: 2026-12-24 已复核 ｜ 当前版本 **0.70.1**：已发布 GitHub Release v0.70.1（tag v0.70.1）；本地验证、本地打包并已部署本机 live 与本地发布区；上一发布版 v0.70.0 为历史。0.70.1 不捆绑/不下载/不安装 Java（用户自备任意 Java 17+）；**不再提供 `bundled/` 组件包**，FR / Hypernova / VramOptimizer 为可选、默认不勾选、不强制安装，仅保留官方最新版下载渠道与提示；旧 `Miko_Rouge.bat` 自动备份改写；旧 Miko/vmparams 文件不读取不生成；已用新启动器在全新 0.98a-RC8 安装（D）实机启动到 Starsector 启动器主界面并关闭（未进入存档/战斗），完整游戏流程由用户自行验证。
> 最终包大小/SHA256 以 GitHub Release 资产与 `SHA256SUMS.txt` 为准（本页不写死）。
> 本页只做导航，不复制版本表/长说明。

## 先看这里
- 用户入口：[README.md](README.md) ｜ 文档总目录：[docs/README.md](docs/README.md)
- 公开文档子集与收录边界：[docs/README.md](docs/README.md)
- 发布记录与最终包哈希：以 [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1) 与 `SHA256SUMS.txt` 为准（不写死）

## 当前状态与验证（0.70.1）
- 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md) ｜ 人话版：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 测试验证：[docs/TESTING.md](docs/TESTING.md) ｜ 未完成/验证缺口：[docs/UNFINISHED-0.70.md](docs/UNFINISHED-0.70.md) ｜ 0.62 历史：[docs/UNFINISHED-0.62.md](docs/UNFINISHED-0.62.md)
- 已知限制：[docs/LIMITATIONS.md](docs/LIMITATIONS.md) ｜ 开关默认值：[docs/FLAGS.md](docs/FLAGS.md) ｜ 合规/许可：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)

## 0.70.1 设计与实现
- 总设计（含 0.70.1 取代说明）：[docs/DESIGN-0.63.md](docs/DESIGN-0.63.md) ｜ [docs/0.63-LICENSE-INVENTORY.md](docs/0.63-LICENSE-INVENTORY.md)
- 强兼容/公开接口：[docs/DESIGN-0.63-COMPAT.md](docs/DESIGN-0.63-COMPAT.md) ｜ [docs/MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md)
- 组件/打包：[docs/BAKING.md](docs/BAKING.md) ｜ [docs/MOD-PACKAGING.md](docs/MOD-PACKAGING.md)
- 游戏配置：[docs/GAME-CONFIG.md](docs/GAME-CONFIG.md) ｜ 文件索引：[docs/IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md)
- 0.70.1 验证摘要（2026-12-24 自动兼容修复最终版）：构建 `EXIT=0`、`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、`FRFIX_CLASS_OK bytes=4006`、`CORE_EXE_OK bytes=367104`；环境/启动器离线夹具 `Test-GalaxyEnv` **374/0**（PS5.1 全量含 pwsh7 段）；全量分片 `Run-FastVerify -Full` **ps51 374/0 + pwsh7 374/0 = 748/0**（51.59s）；安装/启动器/卸载场景验收 **15/15**；本地打包（`New-ReleasePackage.ps1`）`RP|PACKAGE_OK version=0.70.1 mainEntries=82 modEntries=14`、final.zip 82 条目、mod.zip 14 条目（无 bundled/ 组件包、无 Java 归档；具体大小/SHA256 见本地打包报告与 `SHA256SUMS.txt`）。LunaLib frfix 自动注入与字体 DDS 缓存自动清理已接入安装/修复/更新并完成 D 真机故障重放（dry-run exit=2 → apply exit=0 → 二次 dry-run exit=3）；D 实机到 Starsector 主菜单并截图（中文正常），C 启动 Hypernova 转 HD 字体后自动清理 11 条过期字体缓存并由用户确认可正常进入游戏；健康 C/D `--dump-ui` 输出 `features=27`/`兼容修复=正常`，启动器 `COMPAT_OK`/`COMPAT_WARN` 只读提醒不阻塞。真实安装器 GUI 全页点击/卸载/自更新端到端、完整游戏/存档/战斗/性能 A/B 未验；DD 完全未动、待用户用发布包自测；详见 [TESTING.md](docs/TESTING.md)、[UNFINISHED-0.70.md](docs/UNFINISHED-0.70.md)。

## 0.62 基线（历史发布 v0.62.0）
- 需求/UI 契约：[docs/DESIGN-0.62-UPLINK.md](docs/DESIGN-0.62-UPLINK.md)
- 历史：[docs/UNFINISHED-0.62.md](docs/UNFINISHED-0.62.md) ｜ [docs/RELEASE-READY-0.61.md](docs/RELEASE-READY-0.61.md)

## Mod 与历史
- Mod 前端入口：[mod/galaxy-kernel/README.md](mod/galaxy-kernel/README.md)
- 历史归档：[CHANGELOG-2026-legacy.md](docs/archive/CHANGELOG-2026-legacy.md) ｜ [LIMITATIONS-HISTORY.md](docs/archive/LIMITATIONS-HISTORY.md)
