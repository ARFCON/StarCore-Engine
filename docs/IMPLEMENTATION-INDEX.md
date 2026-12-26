# 实现索引（0.80.2 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页只做实现与文档导航，不复制状态/hash；最新正式版 **0.80.2** 已发布 GitHub Release `v0.80.2` 并同步公开仓库。自研 Vulkan B 模块署名与借鉴要求见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)；0.80.2 合入 Vulkan B 一直回退正式修复（主线程 GL 探测 + Swing EDT 队列）。

## 1. 核心源码与构建入口

| 层 | 入口/位置 | 说明 |
|---|---|---|
| 构建 | `build.ps1` | API/主程序/agent/CT 源码/测试总入口；0.80.2 验证：EXIT=0、`MAIN_COMPILE_OK sources=238`、`TEST_COMPILE_OK sources=100`、`TESTS passed=313 failed=0`、agent/mod/launcher/core 产物 OK、6 项 smoke 与 `PATCH_DUMP_OK`；详见 [TESTING.md](TESTING.md) |
| API | `api/perf/galaxy/api/**`、`dist/galaxy-api-1.0.0.jar` | 公开 Mod 适配接口 v1.0；说明见 [MOD-COMPAT-API.md](MOD-COMPAT-API.md) |
| 兼容层 | `src/perf/galaxy/compat/**` | 声明加载、策略映射、适配器注册、渲染批次/并行策略消费 |
| Agent | `agentsrc/**`、`src/perf/galaxy/agent/**` | 星核自有 + Combat Turbo 0.9.5（MIT）+ 适配器；`GalaxyAgent` 负责按开关/环境注册优化；`OpaquePresentTransformer` 生成 Vulkan B 透明守卫初始化；`ParallelGuardTransformer` 提供并行安全回退；`FleetCountsTransformer`/`FleetSaveCrewSupport` 保留玩家舰船 `crewComposition`；`SoundStoreGuardTransformer`/`MusicSpecGuardTransformer`/`ZinkPreload` 等保留 |
| 自研渲染与战斗提示 | `src/perf/galaxy/render/**`、`src/perf/galaxy/mod/**`、`modsrc/perf/galaxy/mod/GalaxyKernelModPlugin.java` | Render Fabric：`observer`/`batch`，在 FR 存在或 Vulkan B 启动时默认关闭；游戏内 `InteractionDialog`（`BattleRenderGuidance`/`RenderModeSelectDialog`/`BattleModeFlow`）推荐 Vulkan B + 5 步与临时存档策略；`BattleModePromptPlugin` 注册代理；默认回退仅回退渲染，其余优化保持 |
| Vulkan B（Mesa Zink，实验） | `src/perf/galaxy/render/{ZinkDriver,ZinkDriverCli,ZinkPreload,ZinkProbe,RenderBackendState,FrPresence,BattleRenderMode,RenderModePanel,ModeDialogSurface,OpaqueSwapGuard}.java`、`launcher/GalaxyKernelLauncher.cs` | `BattleRenderMode` 读写 `starsector-core/render-backend`；launcher 在 `backend=vulkan` 时经 `ZinkDriverCli stage` 暂存本地 Mesa DLL（备份/恢复）并设置 Zink 环境；`OpaqueSwapGuard` 在 Zink 下于 swap 前把默认帧缓冲 alpha 清为 1.0；`opaquePresent=true`/`genirBatch=true` 可做 A/B；Mesa 载荷不随包分发；详见 [README.md](../README.md) 与 [FLAGS.md](FLAGS.md) |
| 自研资产 | `src/perf/galaxy/assets/**` | `LaunchFileIndex`、`TextureResidencyManager`/`AssetCacheStore`、Janino/GraphicsLib 缓存、`CachedFontBridge`/`FontRequest`；缓存根 `starcore-data/cache/assets/`；未接 TextureLoader/上传钩子、未实机接线；不做 PNG→DDS/BC7 重编码 |
| 战斗/并行 | `src/perf/galaxy/campaign/**`、`src/perf/galaxy/batch/{ParallelLocks,BatchDiagnostics,BatchExecutor}.java`、`src/perf/galaxy/index/TagIndex.java`、`src/perf/galaxy/combat/LayeredRendererIndex.java`、`src/perf/galaxy/parallel/PerfRuntime.java` | 六项激进并行默认开启（campaign/market/manager/entity/script/mergeMarketPhases）；`ParallelLocks` 按依赖 owner 分区；会话级回退与旧回退日志归档；`CampaignTerrain`/`CampaignFleet`/`CustomCampaignEntity` 排除与 `TagIndex` 有界重试保留；帧探针 `FrameProbe.low1Fps()` 仅内部保留 |
| 组件工坊 | `core/ComponentManager*.cs`、`core/ComponentDownloader*.cs`、`core/DownloadCache.cs`、`core/Baking/*`、`core/UI/ConsoleShell.Bake*.cs`、`core/UI/ConsoleShell.Settings.cs` | 组件状态/版本检测、官方 Releases 手动下载/本地 zip 导入/清空缓存、分段续传与镜像回退；三组件可选、默认不勾选、不强制，发布包不含组件二进制；VramOptimizer 的 DDS/BC7 转换仍需手动 `DDSCreator.exe` |
| Mod 前端 | `mod/galaxy-kernel/**`、`modsrc/**` | `mod_info.json`、`jars/galaxy-kernel-mod.jar`、`agent/galaxy-kernel-agent.jar`、配置与许可；`modsrc` 仅含 `GalaxyKernelModPlugin`；`BattleModePromptPlugin` 位于 `src/perf/galaxy/mod/` 编入 agent；不含组件二进制 |
| 启动器/核心 | `launcher/**`、`shared/**`、`core/**` | WinForms 控制台、Java 自动检测/切换、启动参数自建（agents `galaxy-kernel → hypernova → fr`，存在才加；FR 存在时 `fr.jar` 位于 classpath 首位）、Zink stage/restore、组件工坊、布局自检、`SettingsJsonText`/`SpriteMappingCompatFixer`/`SgbCompatFixer`/`PolarisCompatFixer`、`--sgb-fix`/`--polaris-fix` CLI |
| 环境脚本 | `scripts/Configure-GalaxyEnv.ps1`、`scripts/lib/GalaxyEnv.{Plan,Apply,Verify,Transforms,Compat,Common}.psm1` | 统一环境入口 + 6 模块：配置合并/保留、重叠 Mod 关闭、迁移/清理规则、事务/回滚、`-Strict`/consent、FirstRun、只读启动链审计；保留 W1 `sourceFingerprint`/`repatch-jar`；不自动移除/安装旧组件；`config/migrations.json` 共 18 条（`minEngineVersion=0.80.2`） |
| 安装/卸载/更新 | `scripts/Install-GalaxyKernel.ps1`、`scripts/Uninstall-GalaxyKernel.ps1`、`scripts/Apply-SelfUpdate.ps1`、`scripts/New-ReleasePackage.ps1` | 安装包装器转发环境入口；卸载默认保留用户配置/存档/备份（`-PurgeUserConfig` 显式清除）；`-RemoveEngine` 完整清理并恢复旧 Miko bat；发布包含 final/mod 两件套，不含 bundled/组件 zip 与 Java 归档 |
| 旧启动文件处理 | `core/LegacyMikoBatFixer.cs`、`scripts/lib/GalaxyEnv.{Plan,Apply,Transforms}.psm1` | 仅备份并改写旧 `Miko_Rouge.bat` 为调用 `GalaxyKernelLauncher.exe`；`Miko_Simple/Lite/Info`、`vmparams`、`fr.vmparams` 不读取/不改写/不删除；`-RemoveEngine` 恢复最新备份（`restore-miko-bat`/`UNINSTALL-MIKO-BAT`），`-RemoveModFolder` 不恢复 |
| 兼容修复 | `core/VicCompatFixer.cs`、`core/App/Program.cs --vic-fix`、`shared/CompatHealth.cs`、`scripts/lib/frfix/CsvFix.class`、`shared/{SettingsJsonText,SpriteMappingCompatFixer,SgbCompatFixer,PolarisCompatFixer}.cs` | VIC 兼容、LunaLib `frfix` 自动注入与过期字体 DDS 清理、启动前只读 `COMPAT_OK`/`COMPAT_WARN`、SGB `graphics.terrain`、Polaris Prime `graphics.illustrations` 修复 |
| 配置单一源 | `config/galaxy-kernel.properties`、`mod/galaxy-kernel/config/combat_turbo.properties`、`config/{env-manifest,migrations,overlap-mod-rules}.json`、`config/engine-version.txt` | 模板以 `config/galaxy-kernel.properties` 为唯一手工源（0.80.2 共 **79 键**，含 `opaquePresent=true`/`genirBatch=true`）；Mod 副本由构建同步；开关/默认/冲突见 [FLAGS.md](FLAGS.md) |
| 测试 | `test/**`、`tools/acceptance/**`（本地开发脚本，不随公开发布包携带） | 0.80.2：Java 313/0、C# 17 夹具 263/0、Env 497/0、FastVerify 500/0×2、ILA 15/15、UI 35/35、打包校验通过；0.70.1 基线见 [TESTING.md](TESTING.md) |
| 文档 | `docs/README.md` | 公开文档子集与公开历史归档导航；自研 Vulkan B 署名见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md) |

## 2. 文档导航

- 状态/入口：[INDEX.md](../INDEX.md)、[README.md](../README.md)
- 变更：[CHANGELOG.md](CHANGELOG.md)、[CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)
- 接口/打包：[MOD-COMPAT-API.md](MOD-COMPAT-API.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)、[FLAGS.md](FLAGS.md)
- 测试/限制/历史缺口：[TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)、[UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)
- 许可/合规/署名：[COMPLIANCE.md](COMPLIANCE.md)、[0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)、[VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)
- 历史归档：[README.md](README.md) 的公开历史归档列表（仅追溯，不作 0.80.2 现状依据）

## 3. 边界

- 0.80.2 已发布 GitHub Release `v0.80.2`（2026-12-26），本地离线/场景验收与用户实机 A/B 通过；完整游戏流程、GPU 帧时基准、旧存档/92 Mod 全量回归、真实网络组件下载与人工点击全流程未全证。
- Vulkan B 仍为实验方案，Mesa Zink 为本地载荷、不随包分发；A/B 结果见 [README.md](../README.md) 与 [TESTING.md](TESTING.md)。
- 组件（FR/Hypernova/VramOptimizer）可选、不随包分发；自研 Vulkan B 模块署名与借鉴要求见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。
