# 实现索引（0.70.1 / 0.71 开发中）

> Stale: 2026-12-25 已复核（含 0.71 开发中当前工作树更新）
> 单一源入口：[INDEX.md](../INDEX.md)

本页只做 0.70.1 公开实现与文档导航，不复制状态/hash；0.70.1 已发布 GitHub Release v0.70.1（tag v0.70.1），并已本地验证、本地打包与部署本机 live 与本地发布区；验证见 [TESTING.md](TESTING.md) 与打包报告。启动验证由用户自行完成，我方未在正常流程实机进入游戏。

## 1. 核心源码与构建入口

| 层 | 入口/位置 | 说明 |
|---|---|---|
| 构建 | `build.ps1` | API/主程序/agent/CT 源码/测试总入口；0.70.1 发布基线：EXIT=0、TESTS 226/0、TEST_COMPILE_OK sources=77、agent smoke/PATCH_DUMP_OK；0.71 开发中当前：TESTS 218/0（源数 17/170/77，编译 exit=0/warning=0），见 [TESTING.md](TESTING.md) §1 |
| API | `api/perf/galaxy/api/**`、`dist/galaxy-api-1.0.0.jar` | 公开 Mod 适配接口 v1.0（17 源/21 class，major 61）；说明见 [MOD-COMPAT-API.md](MOD-COMPAT-API.md) |
| 兼容层 | `src/perf/galaxy/compat/**` | 声明加载、策略映射、适配器注册、渲染批次/并行策略消费 |
| Agent | `agentsrc/**`、`dist/galaxy-agent.jar` | 组合 agent：星核自有 + CT 0.9.5（92/93 源 + 1 adapter）+ `GalaxyBvhGuard`；说明见 [COMPLIANCE.md](COMPLIANCE.md) |
| Mod 前端 | `mod/galaxy-kernel/**` | `mod_info.json`、`jars/galaxy-kernel-mod.jar`、`agent/galaxy-kernel-agent.jar`、配置与许可 |
| 启动器/核心 | `launcher/**`、`shared/**`、`core/**`、`dist/GalaxyKernelLauncher*.exe`、`dist/GalaxyKernelCore.exe` | WinForms 控制台、JavaDiscovery/JavaRuntime 解析、启动参数自建（classpath/主类/4 个校验关闭标志/`--add-opens`/agents/safe-mode/内存）、环境配置/安装/卸载/自更新入口；组件工坊仅官方最新版渠道手动下载；0.71 开发中新增本机 Java 自动检测/切换与主页整合（未发布） |
| 环境脚本 | `scripts/Configure-GalaxyEnv.ps1`、`scripts/lib/GalaxyEnv.{Plan,Apply,Verify,Transforms,Compat,Common}.psm1` | 统一环境入口 + 6 模块：配置合并/保留、重叠 Mod 关闭、**18 条**迁移/清理规则（含 `DEP-LEGACY-MIKO-BAT`）、事务/回滚/stale txn 恢复、`-Strict`/consent、FirstRun 闭环、自更新联动、只读启动链审计、DryRun 动作/不变量；无 `-InstallComponents`、无 components/env 清单 |
| 安装/卸载/更新 | `scripts/Install-GalaxyKernel.ps1`、`Uninstall-GalaxyKernel.ps1`、`Apply-SelfUpdate.ps1`、`scripts/New-ReleasePackage.ps1` | 安装包装器转发环境入口；卸载保留用户配置（`-PurgeUserConfig` 清除）；0.71 开发中：`-RemoveModFolder` 仅删 `mods/galaxy-kernel` + enabled id，`-RemoveEngine` 完整引擎清理并恢复旧 Miko bat，`-RemoveFr` 移除 9 个 FR 活动文件；自更新保留配置与标记；发布打包校验无 `bundled/` 组件包与无 Java 归档 |
| 旧启动文件处理 | `core/LegacyMikoBatFixer.cs`、`scripts/lib/GalaxyEnv.Plan.psm1`/`Apply.psm1`/`Transforms.psm1` | 仅备份并改写旧 `Miko_Rouge.bat` 为调用 `GalaxyKernelLauncher.exe`；`Miko_Simple/Lite/Info`、`vmparams`、`fr.vmparams` 不读取/不改写/不删除；0.71 开发中：`-RemoveEngine` 识别星核改写签名且存在备份时恢复最新备份（`restore-miko-bat` / `UNINSTALL-MIKO-BAT`，事务+回滚），`-RemoveModFolder` 不恢复 |
| 兼容修复 | `core/VicCompatFixer.cs`、`core/App/Program.cs --vic-fix`、`shared/CompatHealth.cs`、`scripts/lib/frfix/CsvFix.class` | `id=vic` 缺 `alcoholism` 时备份并删除 `AlcoholItemPlugin` 行（幂等）；LunaLib `frfix` 自动注入与过期字体 DDS 缓存清理（备份/回滚/幂等）；启动前只读 `COMPAT_OK`/`COMPAT_WARN` 提醒 |
| 配置单一源 | `config/galaxy-kernel.properties`、`mod/galaxy-kernel/config/combat_turbo.properties`、`config/env-manifest.json`、`config/migrations.json`、`config/overlap-mod-rules.json`、`config/engine-version.txt` | 默认模板 72 键；env 清单无 `runtime`/`agents`/`launchFiles`/`components`；开关/默认/冲突见 [FLAGS.md](FLAGS.md) |
| 测试 | `test/**`、`tools/acceptance/**`（本地开发脚本，不随公开发布包携带） | 0.70.1 发布基线：226 项单测、Test-GalaxyEnv 374/0、Run-FastVerify Full ps51 374/0 + pwsh7 374/0（合计 748/0）、Run-InstallerLauncherAcceptance 15/15；0.71 开发中当前：218 项单测、Test-GalaxyEnv 431/0（PS5.1，`-SkipPwsh`；夹具 `-WithFrLayout` 等），FastVerify/场景验收未在当前树复跑；证据/缺口见 [TESTING.md](TESTING.md) 与 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md) |
| 文档 | `docs/README.md` | 公开文档子集与历史基线导航 |

## 2. 0.70.1 文档导航

- 状态/入口：[INDEX.md](../INDEX.md)、[README.md](../README.md)
- 变更：[CHANGELOG.md](CHANGELOG.md)、[CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)
- 契约/设计：[DESIGN-0.70.0.md](archive/DESIGN-0.70.0.md)（含 0.70.1 取代说明）、[DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md)、[MOD-COMPAT-API.md](MOD-COMPAT-API.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)
- 开关/测试/限制/缺口：[FLAGS.md](FLAGS.md)、[TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)、[UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)
- 许可/组件：[COMPLIANCE.md](COMPLIANCE.md)、[0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)、[BAKING.md](BAKING.md)
- 历史基线/归档：[README.md](README.md) 的公开历史基线与归档列表

## 3. 边界

- 0.70.1 已发布 GitHub Release v0.70.1，并已本地验证、本地打包与部署本机 live 与本地发布区；0.70.0 发布记录保留为历史。
- 未实机启动游戏；真实安装器/卸载/自更新端到端、真实组件网络下载、WinForms 全页人工点击未验；详见 [TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)。
