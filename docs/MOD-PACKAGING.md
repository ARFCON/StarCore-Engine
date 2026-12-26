# Mod、安装与打包（0.70.1 / 0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[BAKING.md](BAKING.md)、[GAME-CONFIG.md](GAME-CONFIG.md)、[COMPLIANCE.md](COMPLIANCE.md)

## 1. Mod 包结构

- `mod/galaxy-kernel/`：`mod_info.json`、`engine-version.txt`（0.80.1）、`agent/galaxy-kernel-agent.jar`、`jars/galaxy-kernel-mod.jar`、`config/galaxy-kernel.properties`、`config/combat_turbo.properties`、README/许可/THIRD-PARTY-ASM；`modsrc/perf/galaxy/mod/` 仅含 `GalaxyKernelModPlugin`；九轮起 `BattleModePromptPlugin` 位于 `src/perf/galaxy/mod/`，编入 agent 与 combined agent jar（系统类加载器经 `-javaagent` 可见），mod 前端 jar 不再含该类。七轮恢复组件运行态但不把组件二进制放入本 Mod 目录。
- 发布 `mod.zip` 根前缀 `galaxy-kernel/`；由 `New-ReleasePackage.ps1` 打包并校验条目。
- Mod 启用 ID 为 `galaxy_kernel`；安装/修复时确保在 `mods/enabled_mods.json` 中启用；版本与包内非 `config/` 文件哈希完全一致时再次安装 `ENV_NOOP`；同版本但内容哈希不同（热修包）会触发 `ensure-mod` 同步（0.80.0 开发版，见 §2.1）。七轮起安装/更新不再移除旧组件启用项 `hypernova_infinite_engine`/`VramOptimizer`；八轮恢复组件工坊与手动可选组件安装（见 §2.5）。

## 2. 一键安装 / 更新（0.80.0 默认只装 Mod 与启动器；安装器不自动装/不自动移除组件；组件工坊手动可选）

- Core「一键安装 / 更新」调用环境统一入口 `Configure-GalaxyEnv.ps1`（安装包装器转发）。
- 安装/修复内容：同步 `mods/galaxy-kernel`、更新 `mods/enabled_mods.json`（自动处理重叠 Mod，可用 `-NoAutoDisable` 关闭）、按迁移规则清理旧属性键/重复键/临时文件、按需处理旧 `Miko_Rouge.bat`（备份后改写为调用 `GalaxyKernelLauncher.exe`）。
- **不安装任何 Java**、不下载 JDK、不生成 `Miko_Simple.txt` / `Miko_Lite.txt` / `vmparams` / `fr.vmparams`、不编辑旧启动文件中的 agent 行。
- **八轮组件状态**：组件工坊、下载器/续传缓存、本地 zip 导入、清空下载缓存与手动可选安装已恢复（见 §2.5）；FR / Hypernova / VramOptimizer 仍为可选、默认不勾选、不强制安装，只有用户在组件工坊手动勾选下载（官方 Releases 渠道）或本地 zip 导入才安装；安装/更新/修复与卸载**不自动安装、也不自动移除/移走旧组件文件，也不自动从 `enabled_mods.json` 去掉组件启用项**（`GalaxyEnv` 只保留旧残留备份识别能力）；环境脚本仍无 `-InstallComponents`、env manifest 无 `components`；发布包仍无 `bundled/` 或组件二进制。启动器按文件存在挂载 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`，FR 存在时把 `fr.jar` 置于 classpath 首位修复 VOpt 误判 FR 启动崩溃。
- **安装后 SGB / Polaris Prime 兼容修复**：0.71 开发版在安装后自动执行 `SgbCompatFixer` 与 `PolarisCompatFixer`（见 §2.2/§2.3）。

### 2.1 同版本热修包内容哈希判定（0.71 开发版）

- **根因**：`GalaxyEnv.Plan.psm1` 的 `ensure-mod` 原先只比较 `engine-version.txt` 版本字符串与 4 个必需文件是否存在；live 与新包同为 0.70.1 但 agent/mod/api jar 不同时，`-Mode Auto` 解析为 `Repair` 后规划 `NOOP`（`actions=[]`、exit 0），旧 jar 不替换，Core 仍打印「安装器完成」。
- **判定**：新增 `Get-EnvModHashDiff`，对包内**非 `config/` 文件**逐一 SHA-256 比较（含 `agent/galaxy-kernel-agent.jar`、`jars/galaxy-kernel-mod.jar`、`api/galaxy-api-1.0.0.jar`、`mod_info.json` 及其他包文件）；任一缺失/不同即 `ensure-mod`；`config/` 保留/合并文件不触发；仅配置差异仍为 NOOP。差异写入 `MOD_HASH_MISMATCH` 警告与动作 Summary `hash-mismatch=N`；`Auto`/`Repair` 均生效。
- **Apply**：沿用既有 `ensure-mod` 备份、用户配置保留/默认键合并、事务与失败回滚逻辑。
- **Core 复核**：`ExecuteInstall` 安装后检查 `EngineVersion.NeedsInstallOrUpdate`，仍不一致则 `Warn` 具体状态、不再打印「安装器完成」；`RunInstallerCore` 不再提前打印完成。
- **覆盖**：`Test-GalaxyEnv` 的 `HS.*` 断言 46 条（同版本哈希修复、`MOD_HASH_MISMATCH`、仅配置差异 NOOP/零写入等）保留；七轮最终 `Test-GalaxyEnv` 497/0 通过（`r7-env-final2.log`，`TEST_GALAXY_ENV_OK`）；八轮最终 `Test-GalaxyEnv` 仍为 **497/0**（`TEST_GALAXY_ENV_OK`）。

### 2.2 SGB 兼容修复（0.71 开发版，三轮热修；四轮抽取通用修复）

- **根因更正**：不是 PNG 丢失；`getSpriteName("terrain", X)` 只查合并 `settings.json` 的 `graphics.terrain` 映射（不扫目录/DDSCache）；SGB 2.0.0 的 `settings.json` 缺 4 个键 `SGB_Ostuon`/`SGB_Ostuon_Cloud`/`SGB_Ougest`/`SGB_Ougest_v2`（PNG 在 `graphics/planets`，DDSCache 有 planets DDS），只复制 PNG 到 terrain 无效。
- **实现**：`shared/SettingsJsonText.cs` + `shared/SpriteMappingCompatFixer.cs` 文本扫描 `settings.json`（通用映射修复，`SgbCompatFixer` 为薄策略包装），保留注释/CRLF/BOM，在 `graphics.terrain` 追加 4 条映射指向 `graphics/planets/*.png`（不复制 PNG、不改 DDSCache/jar、不覆盖已有键）；先备份 `settings.json`、写临时文件替换、回读校验、幂等；缺源 PNG 跳过并给 `MissingAssets` 警告；terrain 尾部含注释 fail-closed。
- **识别**：`mod_info.json` 去掉 `#` 注释后解析/正则取真实 `id=SGB`；F1（注释里的 `id=SGB` 误改其他 Mod）与 F2（目录名 `XXVIIBattleGroup` 但 id 非 SGB 也改）已修；目录名 fallback 仅在 `mod_info` 无 id 时使用。
- **调用点**：Core 启动（`ConsoleShell.Uplink`）、启动游戏前（`ConsoleShell.Launch`）、安装后（`ConsoleShell.Actions`）；`GalaxyKernelLauncher` 启动前；两种修复共用 `ConsoleShell.Compat.cs` 的 `ApplySpriteCompatFixes`；新增 `core --sgb-fix` / `--polaris-fix --game-root --report` CLI（`core/App/Program.cs`）。
- **验证**：真实 settings 副本与实机验证 SHA256 `6fbdc525…` → `2e9bbfd3…`，备份 `settings.json.bak-galaxykernel-20261226-103740`（SHA=原 `6fbdc525…`），新增 4 键行 64-67，二次运行 no-op、无新备份；`SgbCompatTests` 24/0；未验证修复后真实游戏新开局/渲染。

### 2.3 Polaris Prime 兼容修复（0.71 开发版，2026-12-26 四轮热修）

- **根因**：用户实测三轮包启动日志显示 SGB 已通过并进入 Exerelin New game，随后 `Triglav.generate` 调 `setInteractionImage("illustrations","PLSP_perun")` 崩溃：`Texture [PLSP_perun] from category [illustrations] not found`。`Polaris_Prime` 0.4.3 的 `data/config/settings.json` 没有 `graphics.illustrations` 整段，而 `graphics/illustrations/` 下 5 张 PNG（`PLSP_perun`/`PLSP_veles`/`PLSP_hors`/`PLSP_chernobog`/`PLSP_belobog`）存在。
- **实现**：`shared/PolarisCompatFixer.cs` 复用 `SettingsJsonText`/`SpriteMappingCompatFixer`，在 `graphics` 内创建 `illustrations` 并补 5 条映射；保留注释/CRLF/BOM，先备份、临时文件替换、回读校验、幂等；缺源跳过并告警；尾部注释/非对象 fail-closed；不改 DDSCache/jar、不覆盖已有键。`SgbCompatFixer` 同步改为薄策略包装，行为与 24/0 测试保持。
- **识别/调用**：`mod_info.json` 去 `#` 注释后取真实 `id=Polaris_Prime`；目录名 fallback 仅在无 id 时使用；Core 启动/启动前/安装后、Launcher 启动前自动检查；`core --polaris-fix --game-root --report` CLI。
- **验证**：真实 settings 副本与实机 D SHA256 `74dd654ad05ad677f5aa06a95f8a6056298c7860490f91c735dc5703349ceb15` → `231c503b35d0be3b19123cf6578e36d82b4423855b7a560ecf08ef2c7fcd7d98`，备份 `settings.json.bak-galaxykernel-20261226-110310`（原文件同哈希），新增 5 行 110-115，二次运行 no-op；真实副本经去注释/尾逗号后 `json.loads` 通过；`PolarisCompatTests` 32/0；未验证修复后真实游戏新开局/渲染。

### 2.4 激进并行回退修复与默认开关（0.71 开发版；十轮更新）

- **五轮根因**：用户 D 实机 11:15 启动（当轮 `aggressiveCampaignParallel=true`、`aggressiveEntityParallel=true`）后 `aggressive-errors.log` 记录 3 条回退：FLEET `TagIndex.scan` CME；ENTITY `Memory.getExpire` CME（MagicLib 小行星带地形）；ENTITY `LayeredRendererIndex.add` `ArrayIndexOutOfBoundsException: Index 34 out of bounds for length 33`（MagicLib 小行星场地形）。`AggressiveEntityBatch.collect` 把 `CampaignTerrain`（vanilla/MagicLib 小行星带/场）放进 worker 并行 `advance`，它们在 worker 中修改共享 `BaseLocation` 对象仓库、`Memory` 与 `LayeredRenderer`。
- **实现（五轮/六轮）**：`AggressiveEntityBatch.isParallelCandidateType` 排除 `CampaignTerrain`（含子类）、`CampaignFleet` 与 `CustomCampaignEntity`（避免懒加载 GPU 贴图等共享状态竞争）；`TagIndex.scan` 改 6 次有界重试 + `scanSnapshot` 先复制再过滤，耗尽返回空不抛；`LayeredRendererIndex` 的 add/remove/clear/backfill/flush/compact/batch 与计数全部 `synchronized`，保留顺序/去重/owner 语义。`build.ps1` 的 TestMain 测试 JVM 增 `-noverify` 与游戏启动一致（加载 `BaseCampaignEntity` 层级所需）。
- **七轮默认关闭（历史；十轮已改为六项默认开启）**：`aggressiveCampaignParallel` 与 `aggressiveMarketParallel` 七轮曾默认 `false`（模板、`GalaxyAgent`、`AggressiveFleetBatch`、`AggressiveMarketBatch` 同步）；十轮起六项默认 `true`（模板与 Mod 副本 79 键），新增 `ParallelLocks`/`ParallelGuardTransformer`/`BatchDiagnostics.trip` 会话级回退与 `# RUN` 日志（见 2.4A）；`FleetData.syncMemberLists` 空成员与 `RouteManager.addRoute` 回退保护保留。
- **验证**：五轮新增 `EntityParallelPolicyTest`、`TagIndexConcurrencyTest`（2 项）、`LayeredRendererConcurrencyTest`（2 项）共 5 项；旧实现并发探针 8 轮中 3 次失败（9600 项只留 4273–7577 项），修复后同一探针 8/8 轮 9600 项、`PROBE_FAILURES=0`；七轮最终 `build-r7-c` 282/0、C# 12 夹具 143/0、FastVerify ps51 500/0 + pwsh7 500/0（`r7-fv-final2.log`，79.09s，run `20261226-135012`）通过；未由我方实机进入新开局/生涯，待用户实机确认。 十轮构建/单测见 TESTING §1；六项并行默认开启后的真实生涯长跑未实机。

### 2.4A 十轮：游戏内战斗模式对话、临时存档策略、并行与玩家舰船修复（2026-12-26）

- **并行**：六项并行默认 `true`（`aggressiveCampaignParallel`、`aggressiveMarketParallel`、`aggressiveManagerParallel`、`aggressiveEntityParallel`、`aggressiveScriptParallel`、`mergeMarketPhases`；模板与 Mod 副本 79 键）；`ParallelLocks` 按依赖 owner（location/market/fleet）分区，同 key 串行、不同 key 并行；`ParallelGuardTransformer` 在 `anyAggressive` 时注册，给 FleetData/BuffManager/RouteManager 共享状态加会话级后备同步锁与 FleetData comparator null 守卫；`BatchDiagnostics.trip` 使失败阶段在本局一次性回退（`FALLBACK ... scope=session run=<id>`），重开游戏复位；旧 `aggressive-errors.log` 归档为 `aggressive-errors.history.log`，新日志首行 `# RUN <runId> <epochMillis>`；`RuntimeReportService` 只统计最后一个 RUN 后的 `FALLBACK`；快捷路径按原生 `feature.marketSkipGate`/`feature.memoryAdvanceFastPath` 计算；精灵/火焰合批（CT 0.9.5 已退役）在报告/UI 标“已退役”，不参与未启用统计。
- **战斗模式**：`BattleModePromptPlugin` 注册 `BattleModePromptScript`，进入战役地图后/普通遭遇战后以 `CampaignUIAPI.showInteractionDialog` 打开 `RenderModeSelectDialog`；`BattleRenderGuidance` 金色推荐 Vulkan B — Mesa Zink 并附 5 步（选择→保存进度并关闭游戏→重启→读取正常存档进入生涯→再进战斗；普通遭遇新生成 `save_StarCoreBattleTemp`）；`BattleModeContext` 区分普通遭遇/战役任务或直接战斗/模拟战；`BattleModeFlow` 仅普通遭遇保存 `save_StarCoreBattleTemp`（失败只提示、不阻断），其余直接应用已选预设；`pickBattleCreationPlugin` 只做分类、应用与战后提示；真实界面/点击/读回未实机。
- **玩家舰船参战**：`FleetMember.writeReplace` 在 combined AI fleet 下清空玩家成员 `crewComposition`，导致临时存档/内存玩家舰船 `crewFraction=0→CR=0` 不可部署；`FleetSaveCrewSupport.shouldClearCrewOnSave` + `FleetCountsTransformer.patchFleetMember` 注入守卫，玩家成员保留 live crew、非玩家 AI 不变，异常 fail-open；`FleetSaveCrewGuardTest`。
- **十轮最终验收（代码冻结；本地打包/D 待回填）**：`build.ps1` EXIT=0（`r10-build-4.log`）、C# 17 夹具 263/0、`Test-GalaxyEnv` 497/0、FastVerify 1000/0（`r10-fv-2.log`，71.51s）、InstallerLauncher 15/15、UI 35/35（`UI_VERIFY_OK`）、类加载探针 PASS；本地打包/D 更新待回填；游戏内验证由用户完成。

### 2.5 八轮组件工坊回归、手动可选组件与历史（2026-12-26）

- **八轮现状**：恢复 `ComponentManager*`、`ComponentDownloader*`、`DownloadCache`、`core/Baking/*`、组件工坊 UI（主页组件卡/快捷宫格、星核链路组件状态与动态布局、设置页组件工坊、`--smoke-bake`/`--open-bake`）、下载器（16 路 Range 分段、多源探测/慢源过滤、逐段重试换源、校验、取消即停）、续传缓存与本地 zip 导入；三组件可选、默认不勾选、不强制，仅用户手动勾选下载/导入时安装。`GalaxyEnv` 安装/更新/修复与卸载**不自动安装、也不自动移除/移走** FR 文件、`fr-resource-cache`、`mods/hypernova_infinite_engine`、`mods/VramOptimizer`，也不自动去掉 `enabled_mods.json` 中的组件启用项；旧文件保留。启动器 `GameLaunchSpec.AgentDefs` 顺序为 `galaxy-kernel-agent.jar` → `hypernova.agent.jar` → `fr.jar`（文件存在才加入；FR 存在时加 `-Dstarsector.galaxy.frPresent=true`），且 FR 存在时 `fr.jar` 位于 classpath 首位（修复 VOpt 误判 FR 启动崩溃）。
- **D 更新记录（0.80.1）**：D 更新到 0.80.0（`ENV_OK mode=Upgrade actions=5`，二次 dry-run `actions=0`、exit=3）；`enabled_mods=92`（含 `VramOptimizer`、`hypernova_infinite_engine`），FR 6 文件与两组件目录在，配置/组件未自动移除；默认 GL（无 `render-backend`）。实机启动冒烟 **PASS**（VOpt 输出 `Suitable FR Version found, skipping DDS file handling`，无 `FR not enabled`/`Failed to set texture float`/`ERROR DeCell`/CombatMain java 异常；未进入新开局/战斗），详见 [TESTING.md](TESTING.md) §1。
- **仍不提供/仍不分发**：发布包不含 `bundled/` 或组件二进制；无组件专用卸载开关；`fr-resource-cache` 不在三 agent 列表（目录保留/保护）；VramOptimizer 的 `DDSCreator.exe` 仍由用户手动运行，星核不做 DDS/BC7 重编码；干净环境通过组件工坊手动下载或本地 zip 导入获取组件，但真实网络下载/人工点击全流程未证。
- **历史**：六轮 W2 曾彻底移除三组件并自动备份移走旧文件、清理 enabled 项（`COMPONENT_REMOVED`/`COMPONENT_DISABLED`）；七轮恢复三组件运行态、停止自动移除但不恢复工坊；八轮恢复组件工坊与手动可选安装。历史 `NoComponent*` 夹具已被八轮 `ComponentLaunchTests` 15/0、`ComponentReportTests` 10/0、`ComponentSurfaceTests` 8/0 取代；六轮 `Test-GalaxyEnv 506/0` 与七轮 `497/0`/`1000/0` 为历史数字。
- **验证（八轮最终）**：`Run-InstallerLauncherAcceptance` 15/15 PASS（J1 `noBundledPackage=true componentsPreserved=true workshopRestored=true`、`mod=0.80.0`，E1 args=38）；`Test-GalaxyEnv 497/0`、`FastVerify ps51 500/0 + pwsh7 500/0`、`build.ps1` 282/0、C# 15 夹具 226/0、UI 27/27。

### 2.6 W1 live JAR 源码指纹重打补丁（0.71 六轮保留）

- `GalaxyEnv.Common.psm1` 新增 `Get-EnvJarSourceFingerprint`：对转换脚本、转换器 JAR、agent JAR、`galaxy-kernel.properties` 与 `engineVersion` 组合求 SHA-256；`Apply` 写 state 时带 `sourceFingerprint`。
- `Plan` 的 `alreadyPatched` 仅在 `engineVersion`、`jarSha256`、`sourceFingerprint` 都匹配时跳过 `PATCH-JAR`；同版本但补丁源码/agent 变化或旧 state 无指纹时规划 `repatch-jar`（`restore`→`patch`→写回状态，保留备份/回滚）；转换器备份缺失时 `REPATCH_BACKUP_MISSING` 告警跳过。
- 验证：六轮 `Test-GalaxyEnv` 含指纹/重打补丁断言；七轮最终 `Test-GalaxyEnv` 497/0（`r7-env-final2.log`）；D 七轮恢复后的 JAR/state 与重打补丁未由文档审阅核对；D 部署/实机数字待 项目负责人 回传。

### 2.7 HUD / 战斗提示 / Vulkan B / FR 共存（十轮更新）

- **HUD（九轮更新）**：`FpsDisplayPatcher` 把标签改为 `FPS: %3d, AllCore Idle: %3d%%`（不显示 `1%Low`），把第 2 个整数注入为 `perf/galaxy/perf/AllCoreLoad.remainingPercent()`（全核 CPU 空闲率 0..100，缓存 500ms）；`FrameProbe.low1Fps()` 保留内部用；`FpsDisplayPatcherTest` 2 项 PASS；七轮“仅校验不改写”为历史。
- **战斗提示与临时存档（十轮更新）**：`BattleModePromptScript` 在进入战役地图后及普通遭遇战后、战役 UI 空闲时打开游戏内原生 `InteractionDialog`（`RenderModeSelectDialog`/`RenderModePanel`/`BattleRenderGuidance`）；大号金色推荐“★ 推荐方案（实验）：Vulkan B — Mesa Zink”并附 5 步启动步骤（选择→保存进度并关闭游戏→重启→读取正常存档进入生涯→再进战斗；普通遭遇新生成 `save_StarCoreBattleTemp`）；`BattleModeContext` 区分普通战役遭遇/战役任务或直接战斗/模拟战；`BattleModeFlow` 仅普通遭遇先保存固定临时槽 `save_StarCoreBattleTemp`（失败只提示、不自动读档），其余跳过临时存档并直接应用已选预设；`pickBattleCreationPlugin` 只做分类、应用与设置战后提示，不再在 `pick` 中弹窗/询问；`BattleModePromptPlugin` 九轮起位于 agent jar（系统类加载器可见，避开脚本沙箱限制），`applyRenderMode` 直接调用 `BattleRenderMode.apply(mode)`，`log()` 捕获 `Throwable` 并回退 `Global.getLogger`；`GalaxyKernelModPlugin.onGameLoad` 通过系统类加载器注册 `CampaignPlugin`、入口/catch 仅安全日志；`-Dstarsector.galaxy.battleModePrompt=false` 可跳过对话；**真实游戏内显示/点击、普通遭遇存档读回与 B 重启后生效仍未实机**。
- **Vulkan B / Mesa Zink**：`BattleRenderMode` 方式 B 通过 `ZinkDriver`/`ZinkDriverCli` 与 `ZinkPreload` 实现：launcher 读取 `starsector-core/render-backend`，当 `backend=vulkan` 时调用 `ZinkDriverCli stage` 暂存 Mesa 的 `opengl32.dll`/`libgallium_wgl.dll`（备份 `starcore-data/vulkan/zink-backup`，manifest `starcore-data/vulkan/zink-staging.properties`），设置 `GALLIUM_DRIVER=zink`/`MESA_LOADER_DRIVER_OVERRIDE=zink`、插入 `-Dstarsector.galaxy.renderBackend=vulkan`，退出 restore；失败/非零退出写回 `render-backend` 的 GL/fallback。首次选 B 或从 Zink 切回 GL 会写 `restart-required` 并提示重启；`ZinkPreload` 仅在 B 启动时加载 DLL，GL 模式不加载。独立 LWJGL2 探针（Mesa 26.3.3，RTX 4060，GL_VENDOR=Mesa/zink）PASS；**Zink CLI 真 D `validate/stage/restore` PASS、批处理 LWJGL2 冒烟 PASS（`GL_VENDOR=Mesa`/`GL_RENDERER=zink Vulkan RTX4060`）；真实 Starsector 全流程/长稳/回退未实机验证**。
- **FR 共存**：FR 存在或 Vulkan B 启动时 `starsector.galaxy.renderFabric.enabled` 默认 `false`（避免双重 GL 拦截）；FR 存在时方式 A 也关闭 Fabric；**FR 下 `tesselator-bounds-cache` 明确 DISABLED、非 FR 为 APPLIED；Wave4 required guard 16/16 certified；真实游戏 B/FR 实机与 FPS/均核 A/B 未验证，不宣称性能收益已达成**。**音乐守卫**：`MusicSpecGuardTransformer` 已覆盖市场类 `D/class` 与遭遇类 `D/OO0...`（null spec 安全返回 + 一次性 `MUSIC_SPEC_GUARD` 日志，非空/幂等/无关 owner 测试通过），未在真实遭遇/市场/旧存档实机验证。

## 3. 启动器与 Java

- 启动参数由 `GalaxyKernelLauncher` 自建并直传：classpath、主类、`--add-opens`（14 条）、agents（`galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`，存在才加）、`--enable-native-access`、`-Djdk.xml.maxElementDepth=300`、内存参数（`memoryMinMb`/`memoryMaxMb`）、safe-mode。
- Vulkan B 额外参数/环境见 §2.7；`GalaxyKernelLauncher` 不修改游戏源码文件，Zink DLL staging 由 `ZinkDriverCli` 以备份/manifest 方式管理并在退出时恢复。
- Java 解析顺序：`--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；最低 Java 17，低版本阻止启动并提示；不下载/不安装。
- `jcmd.exe` 线程绑定仅在 Java 同目录存在时启用，否则日志记录跳过。

## 4. 迁移规则（18 条）

- 执行型：`DEP-CT-RETIRED-5KEYS`、`DEP-CT-DIAG-KEYS`、`HARM-STALE-NEW`、`HARM-BROKEN-TMP`、`HARM-DUP-PROP-KEYS`、`UNN-BACKUP-RETENTION`、`UNN-BAKE-BACKUP-RETENTION`、`UNN-MOD-BACKUP-DIRS`、`UNN-ORPHAN-DDSCACHE`、`UNN-OUR-LOGS`、`UNN-STALE-CACHE-GENS`、`DEP-LEGACY-MIKO-BAT`；映射/报告/警告型：`DEP-OLD-PACKAGE-DIR`、`DEP-OLD-CONFIG-KEYS`、`HARM-ORPHAN-MOD-ENABLE`、`HARM-CONFLICT-MOD`、`UNN-OLD-DOWNLOAD-ZIP`、`UNN-TEMP-UPDATE-DIRS`。`config/migrations.json` 仍为 18 条（已核对）；六轮的组件自动迁移逻辑已不再执行，组件文件不自动移除。
- 已移除 `UNN-OLD-BUNDLED-ARCHIVE` 与所有 JDK/旧启动文件迁移规则；`DEP-LEGACY-MIKO-BAT` 仅处理旧 `Miko_Rouge.bat`，其它旧启动文件不触碰；`UNN-BAKE-BACKUP-RETENTION` 保留用于清理历史烘焙备份。
- 默认保留用户配置、未知键与 saves；`-PurgeUserConfig` 只在卸载时显式清除；旧组件文件/备份默认保留。
