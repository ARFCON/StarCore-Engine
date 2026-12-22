# 实现索引（0.70.0）

> Stale: 2026-12-23 已复核
> 单一源入口：[INDEX.md](../INDEX.md)

本页只做 0.70.0 公开实现与文档导航，不复制状态/hash；0.70.0 未发布/未部署，最终验证以 [INDEX.md](../INDEX.md)、[TESTING.md](TESTING.md) 与发布记录为准。启动验证由用户最后自做；我方未实机启动。

## 1. 核心源码与构建入口

| 层 | 入口/位置 | 说明 |
|---|---|---|
| 构建 | `build.ps1` | API/主程序/agent/CT 源码/测试/打包总入口；最新 Zulu25 结果见 [TESTING.md](TESTING.md)（EXIT=0、TESTS 224/0、TEST_COMPILE_OK sources=76；C4 55/55；W1-2 硬化 259/0；JDK17 本轮未单独复跑） |
| API | `api/perf/galaxy/api/**`、`dist/galaxy-api-1.0.0.jar` | 公开 Mod 适配接口 v1.0（17 源/21 class，major 61）；说明见 [MOD-COMPAT-API.md](MOD-COMPAT-API.md) |
| 兼容层 | `src/perf/galaxy/compat/**` | 声明加载、策略映射、适配器注册、渲染批次/并行策略消费 |
| Agent | `agentsrc/**`、`dist/galaxy-agent.jar` | 组合 agent：星核自有 + CT 0.9.5（92/93 源 + 1 adapter）+ `GalaxyBvhGuard`；说明见 [COMPLIANCE.md](COMPLIANCE.md) |
| Mod 前端 | `mod/galaxy-kernel/**` | `mod_info.json`、`jars/galaxy-kernel-mod.jar`、`agent/galaxy-kernel-agent.jar`、配置与许可 |
| 启动器/核心 | `core/**`、`dist/GalaxyKernelCore.exe` | WinForms 控制台、环境配置、安装/卸载/更新入口（C# 接入 W6 环境模块） |
| 环境脚本 | `scripts/Configure-GalaxyEnv.ps1`、`scripts/lib/GalaxyEnv.{Plan,Apply,Verify,Transforms,Compat,Common}.psm1` | 0.70.0 统一环境入口 + **6 模块**（Plan 408/Apply 464/Verify 89/Transforms 405/Compat 141/Common 358 行；旧 Engine 已移除）：配置合并/保留、托管 agent 顺序、重叠 Mod 关闭、26 条清理/迁移规则、事务/回滚/stale txn 恢复、`-Strict`/`--strict`、consent、FirstRun 同步闭环、自更新联动、只读启动链审计、DryRun 动作/不变量 |
| 安装/卸载/更新 | `scripts/Install-GalaxyKernel.ps1`、`Uninstall-GalaxyKernel.ps1`、`Apply-SelfUpdate.ps1`、`scripts/New-ReleasePackage.ps1` | 安装/升级/卸载/自更新与发布卫生检查；W6 离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）；`-AfterSelfUpdate` 联动；真实安装器/真实自更新包替换端到端未跑 |
| 组件准备 | `scripts/Prepare-BundledComponents.ps1`、`bundled/**` | FR 1.0.10 + FRRC 0.6.1、Hypernova 1.9.11、VramOptimizer 1.0.51、Zulu 25.0.5.1；无 Mikohime；清单/许可见 [COMPLIANCE.md](COMPLIANCE.md)、[BAKING.md](BAKING.md) |
| 配置单一源 | `config/galaxy-kernel.properties`、`config/combat_turbo.properties`、`config/env-manifest.json`、`config/migrations.json`、`config/overlap-mod-rules.json`、`config/engine-version.txt` | 默认模板 72 键（68→72）；开关/默认/冲突见 [FLAGS.md](FLAGS.md) |
| 测试 | `test/**`、维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带） | 224 项测试（含 C4 55/55）+ W6 离线夹具 359/359 + CT 守卫 6 项 + W1-2 硬化 259/0（独立套件）；证据/缺口见 [TESTING.md](TESTING.md) 与 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) |
| 文档 | `docs/README.md` | 公开文档子集与历史基线导航 |

## 2. 0.70.0 文档导航

- 状态/入口：[INDEX.md](../INDEX.md)、[README.md](../README.md)
- 变更：[CHANGELOG.md](CHANGELOG.md)、[CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)
- 契约/设计：[DESIGN-0.63.md](DESIGN-0.63.md)、[DESIGN-0.63-COMPAT.md](DESIGN-0.63-COMPAT.md)、[MOD-COMPAT-API.md](MOD-COMPAT-API.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)
- 开关/测试/限制/缺口：[FLAGS.md](FLAGS.md)、[TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)
- 许可/组件：[COMPLIANCE.md](COMPLIANCE.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)、[BAKING.md](BAKING.md)
- 历史基线/归档：[docs/README.md](README.md) 的公开历史基线与归档列表

## 3. 边界

- 0.70.0 未打包/未发布/未部署；版本一致性当前已同步 0.70.0，发布前仍以最终全量 build/测试与维护者独立复核为准。
- W7 全面优化推迟到 0.70.0 之后；W3 免烘焙仅设计、未实现；W6 C1–C3 离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s；B2–B7 已完成），6 模块/26 条规则/`-Strict`/FirstRun 闭环/退出码/恢复/自更新联动；未实机/真实安装器/真实网络/GUI/TTY 未跑，残余见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5；W1-2 硬化 259/0；W1-4 Shenandoah @argfile exit0/25.0.5.1；JDK28 非备份残留 52 文件/170 行、生产版本判断 0；外部 JDK 路径 `CompilerDirectivesFile` 探针缺陷已修复（FileOptions 加入该文件；修复后硬化 harness failures=0 待维护者最终复跑确认；LIMITATIONS）。
- 完整验证缺口与“启动验证由用户最后自做；我方未实机启动”口径见 [TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)。
