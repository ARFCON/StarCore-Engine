# Mod、安装与打包（MOD-PACKAGING）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[BAKING.md](BAKING.md)、[GAME-CONFIG.md](GAME-CONFIG.md)、[COMPLIANCE.md](COMPLIANCE.md)、[LIMITATIONS.md](LIMITATIONS.md)

## 0. 当前状态

- **正式版 0.80.2（2026-12-26 发布）**：配置/Mod/引擎/安装器/发布包统一 0.80.2；在 0.80.1 基础上合入 Vulkan B 一直回退正式修复（`BattleModePromptScript` 标 `MainThreadScript` 跳过脚本并行、`DesktopModeDialog` 用主线程预计算状态 + `PendingModeChoice` 队列）；组件工坊恢复、手动可选组件、不随包分发；FR 保留。
- **修复版 0.80.4（2026-12-26）**：配置/Mod/引擎/安装器统一 0.80.4；修复 0.80.3 Refit 闪退——`ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；`AggressiveScriptBatch` 单脚本隔离、`EntityLookup`/Map/Patch 并发加固与 repatch 铁律保留；0.80.4 已发布 GitHub Release `v0.80.4`、打包 84/84 PASS、公开仓库已同步并部署 D/A；未启动游戏，用户完整包实机复测待完成（资产与 SHA256 见 Release 与 `SHA256SUMS.txt`）。
- **正式版 0.80.3（2026-12-26 发布，上一正式版，历史）**：配置/Mod/引擎/安装器/发布包统一 0.80.3；纳入 0.80.2 后累计修复——Vulkan B 二次根因（渲染线程 GL 快照）、动效判定 D62-23、`ScriptThreadPolicy` 自身+父类链/接口扫描（含 `addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）预分类 + `AggressiveScriptBatch` 单脚本按类隔离、`EntityLookup`/Map/Patch 并发加固、`niko_MPC` 基类+5 个具体子类 6/6 回主线程（CME 修复；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤；长跑/帧耗实机未证）；版本统一到 `config/engine-version.txt`、`config/env-manifest.json`、`config/migrations.json` 的 `minEngineVersion`、`mod/galaxy-kernel/mod_info.json`、`mod/galaxy-kernel/engine-version.txt`、`shared/EnvContract.cs`、`scripts/lib/GalaxyEnv.Common.psm1` 与 `tools/acceptance/` 两文件；0.80.3 已发布并部署 D/A，打开 Refit 面板闪退由 0.80.4 修复。
- **实机验证与 repatch（2026-12-26 21:37-21:39）**：用户短时启动/读档/战斗日志确认 `OPAQUE_PRESENT switch=true glcapture=REGISTERED`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok`（Mesa zink Vulkan 1.4 / Mesa 26.3.3）、`render-backend` `status=applied/reason=mesa-zink-verified`、battle-mode `applied=vulkan`，无 `configure failed`/新 `NoSuchMethodError`；新 run 仅 1 条 `aggressive-script-isolated`（`niko_MPC_conditionRemovalScript` CME，为 0.80.3 CME 修复前序记录），无 `FALLBACK phase=SCRIPT`。**repatch 铁律**：用户环境 `starfarer_obf.jar` 内旧 perf 类遮蔽新 agent jar，任何 perf helper 改动必须同步备份并 repatch `starfarer_obf.jar`（还原原始基线→重新 patch→注入 `frfix`），核对 state/jar 新类/类加载探针，不能只替换 agent jar；旧嵌套重复目录（agent/api/jars）已清理。
- **当前累计验证（0.80.4）**：build EXIT=0（`sources=239`、`TESTS 321/0`、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B、6 项 AgentSmoke + 行为 smoke）；C# 18 夹具 334/0（`UiMotionTests` 71/0、warnings=0）；真实 D 类探针：`CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；并行覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，65.32s）；0.80.4 已发布、打包 84/84 PASS、公开仓库已同步并部署 D/A；未启动游戏，用户完整包实机复测待完成（资产与 SHA256 见 Release 与 `SHA256SUMS.txt`）；0.80.2 官方基线见 [TESTING.md](TESTING.md)。
- **配置**：`config/galaxy-kernel.properties` 模板 79 键（62 个预期优化布尔为 true、六项并行 true、`safeMode=false`）；Mod 副本由构建同步；`config/migrations.json` 当前 18 条，`minEngineVersion=0.80.4`。

## 1. Mod 包结构

- `mod/galaxy-kernel/`：`mod_info.json`、`engine-version.txt`（0.80.4）、`agent/galaxy-kernel-agent.jar`、`jars/galaxy-kernel-mod.jar`、`config/galaxy-kernel.properties`、`config/combat_turbo.properties`、README/许可/`THIRD-PARTY-ASM.txt`；`modsrc` 仅含 `GalaxyKernelModPlugin`，`BattleModePromptPlugin` 位于 `src/perf/galaxy/mod/` 并编入 agent。
- 发布 `mod.zip` 根前缀为 `galaxy-kernel/`；由 `New-ReleasePackage.ps1` 打包并校验条目；不含 bundled/组件二进制/Java/组件许可清单。
- Mod 启用 ID 为 `galaxy_kernel`；安装/修复时确保在 `mods/enabled_mods.json` 中启用；版本与包内非 `config/` 文件哈希完全一致时再次安装为 `ENV_NOOP`；同版本但内容哈希不同（热修包）触发 `ensure-mod` 同步；安装/更新/修复/卸载不自动移除旧组件启用项 `hypernova_infinite_engine`/`VramOptimizer`。

## 2. 一键安装 / 更新

- Core「一键安装 / 更新」调用环境统一入口 `Configure-GalaxyEnv.ps1`（安装包装器转发）。安装/修复内容：同步 `mods/galaxy-kernel`、更新 `mods/enabled_mods.json`（自动处理重叠 Mod，可用 `-NoAutoDisable` 关闭）、按迁移规则清理旧属性键/重复键/临时文件、按需处理旧 `Miko_Rouge.bat`（备份后改写为调用 `GalaxyKernelLauncher.exe`）。
- **不安装任何 Java**、不下载 JDK、不生成 `Miko_Simple.txt`/`Miko_Lite.txt`/`Miko_Info.txt`/`vmparams`/`fr.vmparams`、不编辑旧启动文件中的 agent 行。
- **组件边界**：组件工坊/下载器/本地 zip 导入/续传缓存/清空缓存可用；FR / Hypernova / VramOptimizer 仍可选、默认不勾选、不强制，仅用户手动勾选下载或本地 zip 导入才安装；安装/更新/修复/卸载不自动安装、不自动移除/移走已有组件，也不从 `enabled_mods.json` 去掉组件启用项。
- **安装后兼容修复**：自动执行 SGB 与 Polaris Prime 的 `settings.json` 映射修复（仅确定性修复，先备份/临时文件替换/回读校验/幂等；不改游戏 jar/DDSCache/不覆盖已有键）；启动前只读检查异常时记 `COMPAT_OK`/`COMPAT_WARN`，提醒但允许启动。
- 旧组件文件/备份默认保留；用户配置、未知键与 saves 默认保留；详见 §4 与 §6。

### 2.1 同版本热修包内容哈希判定

- **问题**：`GalaxyEnv.Plan.psm1` 的 `ensure-mod` 原先只比较 `engine-version.txt` 版本字符串与必需文件是否存在；同版本但 agent/mod/api jar 不同时可能规划 `NOOP`（actions=[]），旧 jar 不替换。
- **判定**：`Get-EnvModHashDiff` 对包内**非 `config/` 文件**逐一 SHA-256 比较（含 agent jar、mod jar、api jar、`mod_info.json` 等）；任一缺失/不同即 `ensure-mod`；`config/` 保留/合并文件不触发，仅配置差异仍 NOOP。差异同时作为 `MOD_HASH_MISMATCH` 诊断与哈希复验。
- **Apply/Core**：沿用 `ensure-mod` 的备份、用户配置保留/默认键合并、事务与失败回滚；Core 安装后检查 `EngineVersion.NeedsInstallOrUpdate`，仍不一致则 `Warn` 具体状态，不再打印“安装器完成”。
- **覆盖**：`Test-GalaxyEnv` 的 `HS.*` 断言 46 条保留；0.80.2 官方验证 `Test-GalaxyEnv` 497/0。

### 2.2 SGB / Polaris Prime 兼容修复

- **SGB**：`getSpriteName("terrain", X)` 只查合并 `settings.json` 的 `graphics.terrain` 映射；SGB 2.0.0 缺 4 个键（`SGB_Ostuon`/`SGB_Ostuon_Cloud`/`SGB_Ougest`/`SGB_Ougest_v2`），对应 PNG 在 `graphics/planets`。`shared/SettingsJsonText.cs` + `SpriteMappingCompatFixer` 文本扫描并追加 4 条映射（不复制 PNG、不覆盖已有键），由 `SgbCompatFixer` 薄策略包装；识别真实 `mod_info.json` 的 `id=SGB`（去 `#` 注释；目录名仅兜底）。
- **Polaris Prime**：`Polaris_Prime` 的 `settings.json` 缺整段 `graphics.illustrations`，导致 `PLSP_perun` 等 5 张图找不到；`PolarisCompatFixer` 复用同一文本扫描器在 `graphics` 内创建 `illustrations` 并补 5 条映射；不改 DDSCache/jar、不覆盖已有键；识别真实 `id=Polaris_Prime`。
- 两者均保留注释/CRLF/BOM，先备份、写临时文件替换、回读校验、二次运行 no-op；缺源 PNG/尾部注释/非对象等边界跳过或 fail-closed；Core 启动、启动前、安装后与 Launcher 启动前共用 `ApplySpriteCompatFixes`；提供 `core --sgb-fix` / `--polaris-fix --game-root --report` CLI。修复后真实游戏新开局/渲染未验证。

### 2.3 并行回退与默认开关

- 六项激进并行默认 true（`aggressiveCampaignParallel`/`aggressiveMarketParallel`/`aggressiveManagerParallel`/`aggressiveEntityParallel`/`aggressiveScriptParallel`/`mergeMarketPhases`）；`ParallelLocks` 按依赖 owner 分区，`BatchDiagnostics.trip` 保留其它阶段的会话级回退。
- 五轮根因修复保留：`AggressiveEntityBatch.isParallelCandidateType` 排除 `CampaignTerrain`（含子类）、`CampaignFleet`、`CustomCampaignEntity`；`TagIndex.scan` 改为 6 次有界重试 + `scanSnapshot`/耗尽空返回；`LayeredRendererIndex` 的 add/remove/clear/backfill/flush/compact/batch 与计数 `synchronized`。
- 0.80.4：`ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描（修复 Refit 闪退）；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`；并行覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；`AggressiveScriptBatch` 单脚本 quarantine 与其它并发加固保留。
- 0.80.3（历史）：`ScriptThreadPolicy` 排除 `MainThreadScript`、类文件引用 GL/渲染/图形/UI/Swing 的脚本，并扫描自身+父类链/接口的脚本列表修改类（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`；niko 基类+5 个具体子类 6/6 预分类主线程，避免 worker 上 `CampaignEngine.removeScript` 引发 CME；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证））；`AggressiveScriptBatch` 单脚本失败按类 quarantine（`aggressive-script-isolated`，不写 `FALLBACK`、不触发 SCRIPT 会话回退、其它脚本继续并行、失败脚本回主线程循环并可重试），其它阶段仍保留会话回退；`EntityLookup` 快照最多 16 次重试，`LocationEntityMap` 核心方法、`CampaignEntityIdMap` 同步，`LocationIndexPatcher` 的 `addObjectReal`/`removeObjectReal` 加 `ACC_SYNCHRONIZED`。

### 2.4 其它兼容修复与启动前检查

- **VIC**：`id=vic` 且缺 `alcoholism` 时备份并删除 `special_items.csv` 中 `AlcoholItemPlugin` 行（幂等）；未在真实 VIC 环境端到端验证。
- **LunaLib `frfix`**：已安装 LunaLib 引用 `frfix.CsvFix` 而核心 JAR 缺类时，备份核心 JAR/状态并注入项目自带 `frfix/CsvFix.class`；不修改原版 `LunaLib.jar`，支持幂等/回滚/状态哈希校验；启动前只读检查提醒但允许继续。
- **字体 DDS 缓存清理**：当 `mods/DDSCache` 字体元数据与 `starsector-core/graphics/fonts` 源 PNG 可判定时，校验 DDS 是否存在且尺寸一致；过期/缺失条目先备份再把过期 DDS 移到备份并从元数据移除；无法判定条目不误删。

## 3. 组件工坊集成（0.80.2）

- 组件工坊/下载器/续传缓存/本地 zip 导入/清空缓存恢复；三组件来源、下载分段/镜像/缓存、卸载边界与未证项见 [BAKING.md](BAKING.md)。
- 启动器 agents 顺序固定 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（存在才加）；FR 存在时 `fr.jar` 置于 classpath 首位（修复 VramOptimizer 1.0.48 误判 FR 启动崩溃），并加 `-Dstarsector.galaxy.frPresent=true`；不加载 `fr-resource-cache-agent.jar`。

## 4. 启动器、Java 与 Vulkan B

- 启动参数由 `GalaxyKernelLauncher` 自建并直传：classpath、主类、`--add-opens`（14 条）、agents（存在才加）、`--enable-native-access`、`-Djdk.xml.maxElementDepth=300`、内存参数（`memoryMinMb`/`memoryMaxMb`）、safe-mode；保留 `-noverify`、诊断选项顺序（unlock 在诊断选项之前）与 `-Djava.util.Arrays.useLegacyMergeSort=true`（避免 `ClassFormatError`/`Comparison method violates its general contract`）。
- Java 解析顺序：`--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；最低 Java 17，低版本阻止启动并提示；不下载/不安装。`jcmd.exe` 线程绑定仅在 Java 同目录存在时启用，否则日志记录跳过。
- Vulkan B（实验）：仅 B 模式由启动器设置 `GALLIUM_DRIVER=zink`、`MESA_LOADER_DRIVER_OVERRIDE=zink`、`-Dstarsector.galaxy.renderBackend=vulkan`，`ZinkDriverCli stage` 以备份/manifest 暂存 `opengl32.dll`/`libgallium_wgl.dll` 并在退出时恢复；Mesa 仅本地载荷、不随包分发；`BattleRenderMode` 读写 `starsector-core/render-backend`。
- `renderFabric.enabled` 在 FR 存在或 Vulkan B 启动时默认 `false`，否则 `true`；`BattleModePromptScript` 用游戏内 `InteractionDialog` 推荐 Vulkan B 与 5 步；临时存档策略：普通遭遇保存/读回、战役任务/直接战斗/模拟战跳过临时存档；`FleetMember.writeReplace` 修复保留玩家舰船 `crewComposition`。
- 0.80.2/0.80.3 修复链（历史）：`BattleModePromptScript` 标 `MainThreadScript`；`DesktopModeDialog` 不在 EDT 探测/应用模式，选择经 `PendingModeChoice` 排队由主线程排空；0.80.3 二次根因修复：`OpaqueSwapGuard.forceOpaque()` 在渲染线程调用 `ZinkProbe.captureRenderThreadGl()` 缓存 GL 快照，Zink 启动始终注册捕获钩子；日志 `ZINK_GL_CAPTURE`/`OPAQUE_PRESENT ... glcapture=...`（21:37-21:39 实机确认 `applied/mesa-zink-verified`）。

## 5. 迁移规则（18 条）

- 迁移规则覆盖清理旧 Combat Turbo/诊断键、过期备份、临时文件、重复属性键、孤立 DDSCache、旧日志、旧缓存代际与备份保留等；已移除 `UNN-OLD-BUNDLED-ARCHIVE` 与所有 JDK/旧启动文件迁移规则。
- `DEP-LEGACY-MIKO-BAT` 仅处理旧 `Miko_Rouge.bat`，其它旧启动文件不触碰；`UNN-BAKE-BACKUP-RETENTION` 保留用于清理历史烘焙备份。
- 默认保留用户配置、未知键与 saves；`-PurgeUserConfig` 只在卸载时显式清除；旧组件文件/备份默认保留；迁移与兼容修复均有事务/回滚保护（视阶段而定）。前序热修部署已清理旧嵌套 `config/config` 与重复 `agent/agent`/`api/api`/`jars/jars` 目录；0.80.3/0.80.4 部署/升级时仍需检查旧嵌套目录。

## 6. 卸载 / 清理边界

- 卸载由 `Uninstall-GalaxyKernel.ps1` / `Configure-GalaxyEnv.ps1 -Mode Uninstall` 与 UI 卸载弹窗提供；`-RemoveModFolder` 仅移除 `mods/galaxy-kernel` 及 enabled 项；`-RemoveEngine` 清理星核本体并恢复旧 `Miko_Rouge.bat`（`restore-miko-bat`/`UNINSTALL-MIKO-BAT`）。
- 不自动移除 FR / Hypernova / VramOptimizer 文件或启用项；没有组件专用卸载开关；默认保留用户配置、saves、`starcore-data` 备份与第三方 Mod；二次卸载 `ENOOP`。

## 7. 打包与发布

- `New-ReleasePackage.ps1` 生成 final/mod 两件套并校验条目；公开包只带公开文档白名单/附件，不含内部工作记录、个人路径、人员名或非公开资料（组件/Java 归档亦不包含）；最终包大小/SHA256 以 GitHub Release 与 `SHA256SUMS.txt` 为准，公开文档不写死 hash。
- 发布/部署前必须取得用户明确同意，并先把改动写入本地 CHANGELOG/变更记录；不自动 commit/push/发布/部署 live。

## 8. 验证与未证

- **0.80.2 官方验证（历史）**：build EXIT=0（238 源、313/0、agent 882176 B、combined 1836503 B）；C# 17/263；Env 497/0；ILA 15/15；UI 35/35；FastVerify 500/0×2（72.44s）；打包 84 PASS/0 FAIL。**0.80.3 历史验证**：239 源、320/0、agent 888939 B、combined 1843266 B；C# 18/334/0（`UiMotionTests` 71/0）；真实 D 类探针 niko 6/6/qolp_clock/BUtil=true、No101_Voyager=false、No101_Derelict=true；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤；FastVerify 66.36s；0.80.3 已发布并部署 D/A。**0.80.4 当前验证**：239 源、**321/0**、agent **891271 B**、combined **1845598 B**；C# 18/334/0（`UiMotionTests` 71/0、warnings=0）；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、qolp_clock/BUtil=true、No101_Voyager=false、No101_Derelict=true；并行覆盖 **771 main / 77 parallel（848）**（0.80.3 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，**65.32s**）；0.80.4 已发布、打包 84/84 PASS、公开仓库已同步并部署 D/A；未启动游戏，用户完整包实机复测待完成。
- **未证**：真实安装器 GUI 全页人工点击、卸载/自更新端到端、真实网络组件下载/人工点击、旧存档/92 Mod 长跑、长跑/多屏动效、其它脚本/间接引用长期隔离表现、用户 0.80.4 完整发布包实机复测；见 [LIMITATIONS.md](LIMITATIONS.md)。

## 9. 沿革

- 0.80.0 为开发/热修汇总（不单独发布）；0.80.1 首次加入 Vulkan B 透明守卫/诊断开关与署名并整合 r11/r12；0.80.2 合入 Vulkan 一直回退正式修复并恢复组件工坊；更早版本细节见 [CHANGELOG.md](CHANGELOG.md) 与 `docs/archive/`。
