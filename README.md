# 星核引擎 · StarCore Engine

> Stale: 2026-12-23 已复核
> 单一源入口：[INDEX.md](INDEX.md)

星核引擎是面向 Starsector 0.98a-RC8（Windows）的终端风格可视化性能控制台：安装/更新、JAR 转换、Java agent/ASM 优化、Mod/组件管理、游戏设置、备份回滚，都在一个深色窗口里用鼠标完成。

**GitHub Releases v0.70.0（tag v0.70.0；两件套发布版）**；本地 live/package 保持 0.62.0 未部署；启动验证由用户最后自做（我方未实机启动）；最终包大小/SHA256 以发布页与 `SHA256SUMS.txt` 为准（不写死）。

**0.70.0 两件套发布版**：本地发布目录与 **GitHub Releases v0.70.0（tag v0.70.0）** 资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；**本地 live/package 保持 0.62.0 未部署**；启动验证由用户最后自做（我方未实机启动）。在 0.62.0 基础上把 0.63 开发线特性统一归入 **0.70.0**：

- **Java 25**：换装 Azul Zulu 25.0.5.1（CA），星核自有 JDK25 启动参数（`jdk25-v1`），ASM 9.11.1 内嵌；Mikohime 已移除。
- **内置组件（两件套）**：FR v1.0.10 + FR Resource Cache v0.6.1、Hypernova 1.9.11、VramOptimizer v1.0.51 随 `final.zip` 内嵌在 `bundled/`（15 文件：3 组件 zip + manifest + NOTICE + LICENSES 10）；**不再提供 `bundled.7z`**。**JDK 25（Azul Zulu 25.0.5.1）首次安装时自动在线下载并校验 SHA256**（env-manifest 2 个在线源；也可手动把 `jdk25.zip` 放到主程序包根 `bundled/` 离线安装）；Mikohime/JDK28 已移除。
- **Combat Turbo 0.9.5**：近全量源码并入（上游 92/93 源文件编译为 236 类 + 1 adapter 覆盖 `CombatWorkerPool` = 93/93 覆盖；CFR 回退 0；仅 shaded ASM 9.9.1 保留二进制）；own-bundle 守卫 / `GalaxyBvhGuard` / MIT + ASM 双声明。
- **W4 探针/合批修复**：诊断默认关、5 个退役键移除、`--safe-mode`（13 项）、`hotspotProbe` 行为/诊断拆分、`frameBatch=false` 真关等；**用户配置/参数保留**（默认模板 72 键，安装/升级保留用户已有值与未知键、补缺合并；W6 离线夹具已验证）。
- **W6**：C4 公开 Mod 适配接口（**55/55 测试**，45 项计划全覆；T5 6/6、T6 5/5、T7 4/4、T8 5/5、T9 1/1 离线）；**C1–C3 实现完成**（环境自动配置 / 重叠 Mod 自动关闭 / 升级清理：统一入口 + 6 模块（Plan 408/Apply 464/Verify 89/Transforms 405/Compat 141/Common 358 行）、**26 条迁移/清理规则**（20 执行型 + 4 等价映射 + 2 报告型）、`-Strict`/`--strict`、`-Consent/-Confirm`、退出码 21/22/12、stale txn 崩溃恢复、`-AfterSelfUpdate` 自更新联动、FirstRun 同步闭环含 patch-jar、在线 JDK `file://` 夹具；离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；总墙钟 95.21s，PS5.1 93.95s / pwsh7 90.64s；基线 PS5.1 145.8s、pwsh7 ≥190s；维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果））；B2–B7 已完成；用户配置/游戏参数逐键/逐字节保留；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除；托管 agent 统一顺序 galaxy→hypernova→fr-resource-cache→fr；未实机；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120））；**W7 全面优化已推迟到 0.70.0 之后**；W3 免烘焙仅设计、未实现。
- **验证边界**：最新 Zulu 25 全量构建通过（EXIT=0、**TESTS 224/0**、6 项 agent smoke、`PATCH_DUMP_OK`；CT 93/93）；W1-2 硬化 **259 PASS/0 FAIL**（真实 Zulu25）；W1-4 真实 Zulu25 接受 `-XX:+UseShenandoahGC` @argfile（exit 0、25.0.5.1）；W1-4 JDK28 非备份残留 52 文件/170 行，**生产版本判断 0**；W6 离线夹具 **359/359**（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）、B2–B7 已完成、C# 0 错 0 警；**启动验证由用户最后自做；我方未实机启动**；真实安装器/卸载/自更新端到端、真实整包 HTTPS 在线 JDK 下载、真实游戏新 agent 顺序、92 Mod、旧存档、战斗与性能 A/B 未验；两件套发布版已验证：dry-run 99/99 PASS、夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）、两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署。

## 快速开始
1. 解压 `StarCore-Engine-v0.70.0-final.zip`（内置组件已在包内 `bundled/`，不再有 `bundled.7z`）与 Mod zip（解压到游戏 mods 目录；以官方发布页说明为准）。
2. 运行 `GalaxyKernelCore.exe`，选择含 `starsector-core` 的游戏根。
3. 点「一键安装 / 更新」（首次安装需联网自动下载 Zulu JDK 25；也可手动把 `jdk25.zip` 放到主程序包根 `bundled/` 离线安装），完成后用「启动游戏」或「优先启动」；启动验证请自行完成。

## 文档入口
- **单一源索引**：[INDEX.md](INDEX.md)（当前状态、最终 hash 口径与全部公开专题文档都从这里进入）
- 文档总目录：[docs/README.md](docs/README.md)
- 人话更新：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md) ｜ 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md)
- 下载：[GitHub Releases](https://github.com/ARFCON/StarCore-Engine/releases)
- 许可与来源：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)（自有代码 MIT）｜ 已知限制：[docs/LIMITATIONS.md](docs/LIMITATIONS.md) ｜ 未完成/缺口：[docs/UNFINISHED-0.70.md](docs/UNFINISHED-0.70.md)
- 已修复：外部 Zulu25 路径下 `CompilerDirectivesFile` 探针误拒（`shared/JvmArgumentSanitizer.cs` 的 `FileOptions` 已加入 `CompilerDirectivesFile`；修复后维护者最终复跑通过（EXIT=0、failures=0）；真实游戏启动由用户最后自做）；详见 [LIMITATIONS.md](docs/LIMITATIONS.md)

**完全免费！** 详细版本状态、验证数字、已知限制与待验证缺口不在本页重复，见 [INDEX.md](INDEX.md) 指向的专题文档。
