# 功能开关与默认值（0.70.1）

> Stale: 2026-12-23 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 唯一手工源：`config/galaxy-kernel.properties`（模板与 Mod 副本一致）

## 0. 0.70.1 关键口径

- **Java 选择**：`--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；最低 Java 17，低版本阻止启动并提示；不下载、不安装 Java。
- **内存配置**：`mods/galaxy-kernel/config/galaxy-kernel.properties` 的 `memoryMinMb` / `memoryMaxMb` 由启动器读取并直接生成 `-Xms` / `-Xmx`；内存推荐仍按系统内存与可用内存动态计算（一般 8G 够用，尽量不超过 12G；修改不设硬上限，超过 12G 仅提示/确认）。
- **启动参数**：由 `GalaxyKernelLauncher` 自建并直传（classpath、主类、14 条 `--add-opens`、agents、native-access、XML 深度、内存、safe-mode）；不读取 `Miko_*` / `vmparams` / `fr.vmparams` / argfile。
- **安全模式**：`safeMode=false`（默认）；`--safe-mode` 或配置 `safeMode=true` 时注入 13 条关闭开关的 `-D...=false`；启动器直接追加参数，不修改任何旧启动文件。
- **组件**：FR / Fast Rendering（含资源缓存）、Hypernova、VramOptimizer 均为**可选、默认不勾选、不强制安装**；不随包分发、不内置组件包。Core 组件工坊提供「检查官方最新版（仅提示）」与手动「下载并安装选中组件（官方最新版）」；环境脚本不再有 `-InstallComponents` 开关。
- **旧启动文件**：`Miko_Rouge.bat` 若存在会先备份为 `Miko_Rouge.bat.bak-galaxykernel-<时间戳>` 再改写为调用 `GalaxyKernelLauncher.exe`；`Miko_Simple.txt` / `Miko_Lite.txt` / `Miko_Info.txt` / `vmparams` / `fr.vmparams` 不读取、不改写、不删除。
- **VIC 兼容修复**：`id=vic` 缺少 `alcoholism` 时，备份并删除 `special_items.csv` 中 `AlcoholItemPlugin` 行（幂等）。
- **占用检测**：不把 `GalaxyKernel*` 自身程序或转换器 Java 计为游戏进程；只读文件或真实游戏进程运行时会阻止安装/更新/写配置。

## 1. 模板与默认快照（Combat Turbo 0.9.5 / W4，保持 0.70.0 口径）

- 默认模板 **72 键**：`profile=all`、`marketDivisor=4`、`parallelThreads=auto`、`maxWorkers=24`、`minParallelItems=256`；`parallelMetrics=false`、`fleetCacheMetrics=false`；`wave4BvhCertified=true`；`collisionGridBvh=true`、`collisionImpulseClamp=true`；`aggressiveCampaignParallel=true`；`safeMode=false`。
- CT 0.9.5 要点：`enabled=true`、`verify.bytecode=true`；`patch.collision-grid.enabled=false`、`patch.method-timing.enabled=false`、`telemetry.enabled=false`、`patch.mod-profiler=false`；4 个 FighterAI 键默认 true；CT campaign 3 键关闭（`patch.campaign-market-fastpath`、`patch.campaign-entity-scripts-empty-guard`、`patch.campaign-memory-empty-guard`）；5 个已退役键（`render-sprite-batch`、`render-engine-flame-batch`、`campaign-reach-economy-cache`、`campaign-fleet-broadphase`、`campaign-pattern-cache`）仅保留注释说明。
- W4 探针/合批：行为键 `starsector.galaxy.feature.memoryAdvanceFastPath/contrailAlphaSkip/contrailScratch/marketSkipGate` 默认 true；诊断键 `starsector.galaxy.diagnostics.hotspotProbe` 默认 false；旧 `starsector.galaxy.hotspotProbe` 兼容但新键优先；`frameBatch=false` 真关。
- 用户配置保留：安装/升级保留用户已有配置值与未知键、补缺合并，不覆盖；卸载默认保留用户配置，`-PurgeUserConfig` 显式清除。

## 2. 环境统一入口与迁移规则

- 入口：`scripts/Configure-GalaxyEnv.ps1 -Mode Auto|Install|Upgrade|Repair|FirstRun|Uninstall`。
- 退出码：`0` 成功/无操作、`2` dry-run 有动作、`3` dry-run 空、`10` 预检/规则/strict、`11` 失败已回滚、`12` 失败回滚不完整/恢复失败、`20` 锁、`21` 只读/游戏占用、`22` 无 consent。
- 开关：`-DryRun`、`-Strict`、`-Consent`/`-Confirm`、`-RecoverStaleTxn`、`-AfterSelfUpdate`、`-NoAutoDisable`、`-NoEnable`、`-SkipJarPatch`、`-RestoreDisabledMods`、`-Replace.../ -Remove*`、`-RestoreJar`、`-PurgeUserConfig`。
- 迁移/清理规则：`config/migrations.json` 共 **18 条**（含 `DEP-LEGACY-MIKO-BAT`；已移除旧 bundled 归档清理规则与所有 JDK/旧启动文件规则）。DryRun 输出 `ruleMappings` 与 `modHints`；`-Strict` 有告警即零写入。
- 只读/占用预检：游戏进程检测排除星核自身 exe 与转换器 Java；只读文件 / 游戏运行中返回 exit 21；敏感操作需 consent 缺省 exit 22。

## 3. 并行 worker 与回退

- `PerfRuntime` 统一池：`RESERVED_CORES=1`、`autoWorkers(logical)=max(1,min(maxWorkers=24,logical-1))`；`parallelThreads` 显式值 clamp 到 1..24；分块 `MIN_CHUNK=1`、`MAX_CHUNK=256`。
- 常用回退：`-Dstarsector.galaxy.frameBatch=false`、`genirBatch=false`、`aggressiveCampaignParallel=false`、`aggressiveScriptParallel=false`、`mergeMarketPhases=false`、`marketDivisor=1`、`marketCommodityParallel=false`、`batchCommodityParallel=false`、`starSystemSchedule=false`；Combat Turbo Wave4 用 `-Dcombatturbo.patch.wave4-ai=false` 或 `patch.wave4-ai-parallel-loop=false`；JAR 级回退走 converter restore（保留 `.bak`/`.state`）。
- 旧版 agent 调试开关（`-Dstarsector.galaxy.kernel/probe/index/index.shadow/fastpath/schedule`）仅用于旧补丁路径诊断；`threads=N`/`profile=true` 未实现。
- 详细历史开关口径见 [CHANGELOG.md](CHANGELOG.md) 的 0.70.0/0.62.0 历史小节与 [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)。

