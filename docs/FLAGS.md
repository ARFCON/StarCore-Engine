# 功能开关与默认值（0.70.0 发布准备 / 0.62.0 基线 / 历史）

> Stale: 2026-12-23 已复核 ｜ 0.70.0 发布准备中（0.63 开发线特性归入 0.70.0；未发布/未部署；启动验证由用户最后自做，我方未实机启动）｜ 单一真源：`config/galaxy-kernel.properties`（+ 系统属性覆盖；模板与 mod 副本一致）｜ 0.70.0 当前模板 **72 键**；旧 0.62.0 基线见下文历史节。
> 单一源入口：[INDEX.md](../INDEX.md)

## 0. 0.70.0 新口径与默认快照（发布准备中；未实机）

- **0.70.0 默认模板 72 键（68→72，+4 FighterAI 键，0 删除）**：`profile=all`、`marketDivisor=4`、`parallelThreads=auto`、`maxWorkers=24`、`minParallelItems=256`；`parallelMetrics=false`、`fleetCacheMetrics=false`（诊断指标默认关，Java 侧 `PerfRuntime.METRICS_LOG`/`FleetCacheMetrics.ENABLED` 同步默认 false）；`wave4BvhCertified=true`；`collisionGridBvh=true`、`collisionImpulseClamp=true`；`frameBatch`/`genirBatch` 等按系统属性/GalaxySettings 默认值读取（模板未全部列出，见 `§1`/`§3`）；`aggressiveCampaignParallel=true`；`safeMode=false`。
- **Combat Turbo 0.9.5 相关 72 键要点**：`enabled=true`、`log.level=INFO`、`log.path=logs/combat-turbo.log`、`verify.bytecode=true`；`patch.collision-grid.enabled=false`、`patch.method-timing.enabled=false`、`telemetry.enabled=false`；`patch.mod-profiler=false`；**新增 4 个 FighterAI 键默认 true**：`patch.fighter-ai-target-wing-fastpath`、`patch.fighter-ai-returning-race-guard`、`patch.fighter-ai-leader-threat-snapshot`、`patch.fighter-ai-missile-squad-cache`；**CT campaign 3 键关闭（均 false）**：`patch.campaign-market-fastpath`、`patch.campaign-entity-scripts-empty-guard`、`patch.campaign-memory-empty-guard`；Wave4 AI 12 个 guard 键默认 true；**5 个已退役键已删除（仅注释保留说明）**：`render-sprite-batch`、`render-engine-flame-batch`、`campaign-reach-economy-cache`、`campaign-fleet-broadphase`、`campaign-pattern-cache`；`tesselator-bounds-cache=true`（升级遇到 incoming transformation drift 时自动跳过）。
- **W4 探针/合批开关新语义**：行为键（默认 true）：`-Dstarsector.galaxy.feature.memoryAdvanceFastPath`、`feature.contrailAlphaSkip`、`feature.contrailScratch`、`feature.marketSkipGate`；纯诊断键（默认 false）：`-Dstarsector.galaxy.diagnostics.hotspotProbe`。旧 `-Dstarsector.galaxy.hotspotProbe` 兼容：缺省→行为 4 键 true/诊断 false；显式 true→行为 true/诊断 true；显式 false→`memoryAdvanceFastPath`/`contrailAlphaSkip`/`contrailScratch` 默认 false（保留旧 opt-out），诊断 false，**`marketSkipGate` 保持 true**（修复旧 `hotspotProbe=false` 关闭 skip gate 导致的市场重复 advance）；新键显式设置优先于旧键。
- **`frameBatch=false` 真关（W4 R1）**：无 ThreadLocal/pending/gate/outcome/action；`AggressiveFleetBatch.enabled()` 首行检查 `!FrameBatch.enabled()`，People/Faction/Market/Entity enabled 全 false。启动期 JVM 属性，无运行中热切换；`frameBatch=false` 时 `AggressiveMarketBatch.preAdvanceEntitiesAuto` 仍可能走 `CommodityBatch` 旧直通路径（skip 由 CommodityBatch 自身 precomputed 标记保证，全链路未实机跑）。
- **安全模式（`safeMode=false`；`--safe-mode`）**：CLI `--safe-mode` 或配置 `safeMode=true` 开启；向临时 argfile 注入 **13 条 `-D…=false`**（`starsector.galaxy.hotspotProbe`、`genirBatch`、`frameBatch`、`aggressiveCampaignParallel`、`aggressiveManagerParallel`、`aggressiveEntityParallel`、`aggressiveMarketParallel`、`aggressiveScriptParallel`、`mergeMarketPhases`、`fleetViewBatch`、`parallelMetrics`、`fleetCacheMetrics`、`hypernova.frameProbe`）；**原 argfile 不改**；日志 `SAFE_MODE source=cli|config`、`SAFE_MODE applied=13 props=...`。
- **非安全模式默认**：注入 `-Dhypernova.frameProbe=false`，并从旧 argfile 剥离 `-Dhypernova.frameProbe=*`、`-Dstarsector.galaxy.*`、`-Dcombatturbo.dev.allowRetiredExperimental`；不默认开启任何诊断、`aggressiveScriptParallel`、`mergeMarketPhases`、`allowRetiredExperimental`；`RuntimeReportService` 精灵/火焰合批恒 false（CT 0.9.5 已退役）。
- **JDK25 启动参数（`shared/Jdk25LaunchProfile.cs`，profile `jdk25-v1`）**：G1、`-Xss4m`、`-Xms/-Xmx` 由 MemoryAdvisor（本地测试 10240m）、`UseCompactObjectHeaders`、`UseStringDeduplication`、`ReservedCodeCacheSize=256m`、反射阈值、14 项 `--add-opens`、`--enable-native-access`、`-Djdk.xml.maxElementDepth=300`、`-Dhypernova.frameProbe=false`；移除 HotCodeHeap、`--enable-final-field-mutation`、`--enable-preview`、`ZGenerational`、`BytecodeVerification*` 与旧调试参数；Miko_Simple/Miko_Lite 不再改写（仅保留旧文件清理逻辑）。
- **用户配置/参数保留**：默认模板是缺省值来源；**安装/升级必须保留用户已有配置值与未知键、补缺合并，不得覆盖**（默认配置与用户修改的游戏参数保留）。W6 离线夹具（359/359：PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）已验证：9 个用户/存档文件哈希逐字节不变；用户已有值/未知键/用户覆盖保留、仅补缺失默认键、旧托管键迁移清理并留 `.bak-galaxykernel-*` 备份；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除；**未实机/真实安装器与自更新端到端未跑**，发布前待独立复验/全量复核。
- **W1-4 Shenandoah / 堆保留**：真实 Zulu 25.0.5.1 接受用户 `-XX:+UseShenandoahGC -Xms512m -Xmx1024m` @argfile（exit 0、版本 25.0.5.1；加 unlock 同样 exit 0）；净化器 removed=2 保留用户 GC/堆；launcher `--check-argfile` 输出 `ARG_OK`、`PROFILE_ARGS jdk25-v1 keptUser=5 addedDefaults=22 heapMb=1024 heapSource=user gcSource=user`；`ShenandoahGCMode=iu`（及 aggressive/adaptive/compact/bogus）被 Zulu25 拒绝、`satb/passive` 合法；真实游戏启动/帧率未测。
- **安装/环境统一入口 CLI 与退出码（`scripts/Configure-GalaxyEnv.ps1`）**：`-Mode Auto|Install|Upgrade|Repair|FirstRun|Uninstall`；`-DryRun`（有动作 exit 2 / 空 exit 3）；**`-Strict`（`--strict`）**：计划有任何 warning → exit 10 `STRICT_WARNINGS`、零写入；干净 → exit 0；**`-Consent`/`-Confirm`**：接受重叠 Mod 自动禁用，缺省且需确认 → exit 22 `NEEDS_CONSENT`（`-Silent`/无 TTY 同样 exit 22）；`-TestConsentAnswer y|n` 仅测试模拟（真 TTY 交互未测）；**`-RecoverStaleTxn`**（恢复残留 txn，失败 exit 12）；`-AfterSelfUpdate`（自更新联动，强制 Upgrade）；`-PurgeUserConfig`（卸载显式清除用户配置；默认保留）；退出码 `0` 成功/无操作、`2` dry-run 有动作、`3` dry-run 空、`10` 预检/规则/strict、`11` 失败已回滚、`12` 失败回滚不完整/恢复失败、`20` 锁、`21` 只读/游戏占用、`22` 无 consent；`-NoAutoDisable`/`-NoEnable`/`-SkipJarPatch`/`-RestoreDisabledMods`/`-Remove*`/`-RestoreJar` 等迁移/卸载选项见脚本说明。**未实机；GUI/真实 TTY 未测。**
- **FirstRun 首次运行闭环**：`-Mode FirstRun` 同步执行环境动作与 `patch-jar`（**不再 `FIRSTRUN_DEFERRED`**；成功/失败回滚/重试均有夹具验证；B2 已完成）；缺 JDK/Mod/`enabled_mods` 时以 warning `*_MISSING skipped-firstrun` 跳过不阻塞；不产生后台/重启任务；**未实机**。
- **清理/迁移规则（`config/migrations.json` 26 条单一源）**：20 条执行型 + 4 条等价映射（`DEP-FR-VMPARAMS-AGENT`、`DEP-OLD-CONFIG-KEYS`、`HARM-ORPHAN-MOD-ENABLE`、`HARM-CONFLICT-MOD`）+ 2 条只报告（`UNN-OLD-DOWNLOAD-ZIP`、`UNN-TEMP-UPDATE-DIRS`，user/temp scope 不执行）。执行型覆盖：CT 退役/诊断键清理、`jdk-28+13`/`jdk28.zip` 迁移、Mikohime 标记清理、`HARM-STALE-NEW`（>24h 的 `.new` 移 compat 备份；新鲜仅告警）、`HARM-BROKEN-TMP`（`.gk-preflight-*`/`.gk-wtest-*`/`.gk-write-probe-*`）、重复属性键（保留最后生效行）、无效 agent 路径、备份保留（逐文件 2 份/30 天；bake 2 份/30 天；组件目录 1 份/30 天）、旧 bundled 7z（>7 天且 bundled 完整）、孤儿 DDSCache（>30 天）、我方日志（>14 天或超限；`starsector.log` 不动）、旧缓存代（1 代/7 天）；所有移动入 compat 备份，未知用户文件/键/agent 保留；DryRun 输出 `ruleMappings` 与 `modHints`（只读）；**规则配置已测（B4 已完成），真实游戏安装器端到端未跑**。
- **启动链只读审计**：`fr.bat`/`starsector.bat`/未知 `.bat`/其它含 `StarfarerLauncher` 的 `.txt` → `WARN_ONLY_LAUNCH_CHAIN`（不修改）；`Miko_Rouge.bat`/`vmparams` → `WARN_LAUNCH_CHAIN`（缺/错序/重复）；`vmparams` 重复托管 agent 行去重且保留用户参数；用户文件 SHA 不变；**仅只读告警 + 托管文件去重，不自动重写所有 bat**。
- **DryRun/动作 JSON schema**：`schemaVersion=1`、`actionSchemaVersion=1`；每个动作含 `before/after/diff/requiresConsent/backup`（行级 diff）；`invariants`：`starsector-core-allowlist-only`、`starcore-data-no-loss`、`no-probe-files`；`last-apply.json` 含 `actionSchemaVersion/invariants/modHints/actions`；B3 已完成并测试通过；`-Strict` 对 warning 生效。
- **边界**：0.70.0 未发布/未部署；以上为模板与本地测试/代码口径；启动验证由用户最后自做，我方未实机启动；实机 on/off A/B 与帧时/GC 收益未测；W6 C1–C3 已实现（离线 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；基线 PS5.1 145.8s / pwsh7 ≥190s；B2–B7 已完成）、6 模块、26 条清理规则、`-Strict`/FirstRun 闭环/退出码 21/22/12/stale txn/自更新联动；未实机、发布前待独立复验）；W7 全面优化推迟到 0.70.0 之后；W1-2 硬化 259 PASS/0 FAIL；W1-4 JDK28 非备份残留 52 文件/170 行、生产版本判断 0；`CompilerDirectivesFile` 探针缺陷已修复（FileOptions 加入该文件；修复后硬化 harness failures=0 待维护者最终复跑确认；见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 0.62.0 基线口径与 UI/程序默认（历史）

## 1. 读取优先级与边界

- 星域/转换器配置：系统属性 `-Dstarsector.galaxy.<key>=...` > `-Dstarsector.galaxy.config=<外部 properties>` > JAR 内 `perf/galaxy/optimization.properties` > marker `perf/galaxy/converter.info`（`GalaxySettings`）。唯一手工源是 `config/galaxy-kernel.properties`；构建生成 jar/mod 副本，不双改。
- Combat Turbo 上游键同源于 `config/galaxy-kernel.properties`，构建复制为 `mod/galaxy-kernel/config/combat_turbo.properties` 与 `combat_turbo.properties`；覆盖优先级以上游文档为准（内置默认 → `saves/common/combat_turbo_user.properties.data` → `-Dcombatturbo.*`）。
- launcher 额外注入 `-Dstarsector.galaxy.topology=logical=...,physical=...,p=...,e=...,amd=...`（由 `GalaxyKernelLauncher` 选择器生成；`CpuTopology` 解析）。
- 本审计不修改、不安装到任何用户启动文件（`Miko_Simple.txt`/`vmparams` 等）；修改启动配置必须经用户明确同意并先备份 `.bak`。

## 2. 0.62.0 历史默认快照（2026-12-20，`config/galaxy-kernel.properties`；0.70.0 当前见 §0）

| 键 | 当前值 | 作用/备注 |
|---|---|---|
| `profile` | `all` | 转换器默认档；`safe`/`aggressive` 保留用于回滚/对照 |
| `parallelThreads` | `auto` | 非 auto 时整数并 clamp 到 `1..maxWorkers`（当前 24） |
| `maxWorkers` | `24` | `PerfRuntime` worker 上限 |
| `minParallelItems` | `256` | 其他阶段最小并行项数门槛；商品循环自 2026-12-20 起不再受此门槛限制（`CommodityBatch` 恒允许商品并行，2+ 商品即用 worker） |
| `parallelMetrics` | `true` | PerfRuntime 每 5s 把 `metricsSummary`（含 `phases=[commodity-market/commodity-list/...]` 阶段明细）追加到 `logs/galaxy-parallel-metrics.log` 并重置窗口计数；诊断用 |
| `aggressiveCampaignParallel` | **`true`（0.61.5 默认开启）** | **实验性激进模式（默认 ON）**：在 `BaseLocation.advance` 前并行执行非玩家 `CampaignFleet.advance`，并作为 `aggressiveEntityParallel`/`aggressiveMarketParallel`/`aggressiveManagerParallel` 的总闸（`AggressiveFleetBatch.enabled()`）；开启时 Mod AI/hullmod/脚本离开主线程，需 92 Mod 回归。0.61.5：`GameConfig`/模板 config/`mods/galaxy-kernel/config` 与 `combat_turbo.properties` 默认 true；安装器把旧配置迁移为 true（输出 `DEFAULT_AGGRESSIVE true`）；控制台总览页「激进并行（实验）」可取消勾选（写回 false）；异常时按阶段自动回退并弹窗，错误写 `starsector-core/aggressive-errors.log`；实机验收未做 |
| `fleetCacheMetrics` | `true` | 舰队 counts/strength 缓存只读观测计数，每 5s 追加 `logs/fleet-cache-metrics.log`（countsCalls/Hits/Misses/Completed/Invalidations、strengthOwn/Other calls/hits）；仅观测，不改变缓存语义；C1 基线用 |
| `wave4BvhCertified` | `true` | Wave4 BVH 安全开关；false 时 `GalaxyBvhGuard` 不认证（Wave4 保持门控、不并行）；true 且 live JAR `converter.info` 的 `collisionGridBvh=true` + `CollisionGridBvh` 存在时，把 `Wave4Ai.REQUIRED` 的 `collision-grid` 替换为 `galaxy-bvh-ai-readonly` 并报告 `APPLIED`，不伪造 `collision-grid` |
| `marketDivisor` | `4` | 市场分帧间隔（1..16；1 等价逐帧原逻辑；4 表示每市场每 4 帧推进并传累计时间） |
| `marketCommodityParallel` | `true` | `Market.advance` 商品循环白名单并行（精确 `CommodityOnMarket`） |
| `batchCommodityParallel` | `true` | `MarketBatch` 跨市场批量并行；需 `marketCommodityParallel=true` |
| `starSystemSchedule` | `true` | 星系 60 槽到期调度 |
| `marketEventCache` | `true` | `CommodityDirtyPatcher` 输入缓存 |
| `collisionGridBvh` | `true` | 战斗碰撞 BVH |
| `collisionImpulseClamp` | `true` | 碰撞冲量 NaN/Inf 钳制 |
| `fastMathHypot` / `fastMathNormalizeAngle` | `true` | 数学快路径（后者配合 Misc agent always-on） |
| `fastXmlReader` / `fastXmlWriter` | `true` | 存档 XML 读写快路径 |
| `compactStatMap` / `statMutation` | `true` | CompactStatMap 与代际桥（agent 默认 true） |
| `fleetMembership` / `fleetCounts` / `fleetStrength` / `fleetHullMod` | `true` | 舰队版本/计数/强度/船插缓存（agent 默认 true） |
| `objectRepositoryBatch` / `layeredRendererIndex` / `combatMembership` / `frameClock` | `true` | 容器/渲染成员/战斗成员/帧时钟相关补丁 |
| `enabled`（Combat Turbo） | `true` | 上游总开关 |
| `patch.wave4-ai-parallel-loop` + 12 项 `patch.wave4-ai-guard-*` | `true` | 战斗 Wave4 原版 AI 调度器及守卫；**0.60 后期已将 CombatWorkerPool 改为 PerfRuntime 统一池适配器**（不再创建独立 6 线程池；`CombatWorkerPool.configuredWorkers()` 返回 `PerfRuntime.workers()`）；Wave4 需 `GalaxyBvhGuard` 以 `galaxy-bvh-ai-readonly` 认证，实机并发仍未验证 |
| `patch.listener-range-fastpath`, `ship-advance-empty-modules-guard`, `repo-getlist-cache`, `fow-*`, Wave3/Wave4 其余补丁 | 见 config | 当前均为 `true` |
| `patch.campaign-market-fastpath`, `campaign-entity-scripts-empty-guard`, `campaign-memory-empty-guard` | `true` | 上游 0.8.0 默认开启 |
| `patch.collision-grid.enabled` | `false` | 由 SSOptimizer BVH 接管碰撞查询 |
| `patch.method-timing.enabled` / `telemetry.enabled` / `patch.mod-profiler` | `false` | 计时/遥测/剖析诊断，默认关闭 |
| `patch.campaign-reach-economy-cache` / `campaign-fleet-broadphase` / `campaign-pattern-cache` | **`true`（本地 config）** | 场景化优化；`README-UPSTREAM` 与 `COMPLIANCE` 称默认关闭，**口径冲突待维护者 确认** |
| `patch.render-sprite-batch` / `render-engine-flame-batch` | **`true`（本地 config）** | 实验性 GL 渲染合批；上游默认关闭、本地为 true，**未验证与 GraphicsLib 的安全性**，待确认发布默认 |
| `verify.bytecode` | `true` | 上游字节码校验 |
| `log.level` / `log.path` | `INFO` / `logs/combat-turbo.log` | 上游日志 |

## 2.1 0.61 历史新增/变更开关（0.61 代码默认值；0.70.0 当前见 §0）

| 键（`-Dstarsector.galaxy.<key>`） | 代码默认 | 作用/现状 |
|---|---|---|
| `frameBatch` | `true` | 0.61 帧级统一批次（`FrameBatchTransformer` 在 CampaignEngine.advance 入口 `begin()`）；0.61.5 live 已接管 People/Economy（Commodity+Market）/Faction/Entity/Fleet；回退 `=false` |
| `genirBatch` / `genirBatch.initialVertices` | `true` / `4096` | P3 Genir 5 个 GL11 立即模式命令合批 + VertexInterceptor scratch 预分配（clamp 16..65536）；离线 61 PASS，已部署，实机 A/B 未证；回退 `genirBatch=false` |
| `aggressiveManagerParallel` | `true` | People/Faction 管理器并行（`PeopleBatchTransformer`/`FactionBatchTransformer`）；受 `aggressiveCampaignParallel` 总闸控制；回退 `=false` |
| `aggressiveEntityParallel` | `true` | 非舰队实体预跑（`EntityLoopSkipTransformer`）；受 `aggressiveCampaignParallel` 总闸控制；回退 `=false` |
| `aggressiveScriptParallel` | `false` | EveryFrameScript 并行（`ScriptBatchTransformer`）；实机因脚本列表并发增删崩溃后默认关闭，勿在未验证前开启 |
| `mergeMarketPhases` | `false` | GalaxySettings/config 可配；`false` 时 Economy 在 FrameBatch 内走 COMMODITY→MARKET 两次 commit（安全双屏障），`true` 时合并为单屏障；0.61.5 默认保持 false |
| `contrailScratch` / `factionRelationCache` / `objectRepositoryListenerCache` / `baseLocationFastAdvance` / `fleetViewBatch` / `hotspotProbe` | `true` | 0.61 已部署：ContrailScratch、FactionRelation/FactionLookup/StarSystemId 缓存、ObjectRepositoryListener 幂等、BaseLocationFastAdvance、FleetViewBatch、P0/P4 探针（frame/gc/render/manager）；各自可 `=false` 回退 |
| `fleetCounts` / `fleetStrength` | `true` | 缓存本体保留；16:47 修复零命中（`syncIfNeeded` 移出 mutators + `getMembersNoSync`），命中率待实机验证；诊断可用 `fleetCacheMetrics` |

**0.61.5 非开关行为**：总览「更新软件」= GitHub Release 多源测速 + 最多 6 线程 Range 分块下载 + 校验 + `Apply-SelfUpdate.ps1`（真实 141MB 下载未端到端验证）；Launcher 在游戏 `exit != 0` 时 `MessageBoxW` 置顶闪退弹窗（含日志路径）；发布记录见 [RELEASE-READY-0.61.md](RELEASE-READY-0.61.md)。

## 3. 并行 worker 策略（与旧文档差异）

- 当前代码（0.61）：`RESERVED_CORES=1`，`PerfRuntime.autoWorkers(logical) = max(1, min(maxWorkers=24, logical - 1))`；`GalaxyParallelTest` 断言 20→19、12→11、8→7、4→3、3→2、1→1、64→24；`parallelThreads` 显式值 clamp 到 1..24；`PerfRuntime` 为 main-helping 池（主线程帮助最后一块 chunk）。
- 历史“60% 逻辑核、上限 8”以及 0.60 的“logical-2/保留 2”均已被 0.61 的保留 1 核取代；`CpuTopology` 只提供描述/解析，Intel P/E 与 AMD 仍无不同权重。
- `PerfRuntime` 分块：`MIN_CHUNK=1`、`MAX_CHUNK=256`；`forEachCatching` 最小 chunk 目标 `workers*2`，`forEach`/chunkSize 目标 `workers*4`（`ceil(count/targetTasks)` 后 clamp，单块覆盖全部且 count>1 时二分）；`GalaxyParallelTest` 断言 `chunkSize(37,18)==1`、`chunkSize(1000,18)<=256`；维护者 报告 BVH 并发只读查询测试 120 PASS（本审计未复跑）。
- `GalaxyKernelModPlugin` 状态行无法反射 `GalaxyParallel` 时仍按 `min(maxWorkers, logical-2)` 估算；0.61 `PerfRuntime` 已改为 `logical-1`（20→19），该兜底少 1（仅显示兜底、不参与调度；待维护者 对齐）。

## 4. 旧版 agent 调试开关（仅配合旧 agent 路径时）

| 属性 | 默认 | 现状 |
|---|---|---|
| `-Dstarsector.galaxy.kernel=off\|shadow\|on` | `off` | 仅控制 `GalaxyTransformer`（probe/index/fastpath/schedule 四类旧补丁）是否安装；**不是**所有 agent 变换器的总开关 |
| `-Dstarsector.galaxy.probe=true\|false` | `false` | 旧 probe 计数变换（诊断） |
| `-Dstarsector.galaxy.index=true\|false` | `false` | 旧 index 补丁（BaseLocation/CampaignEngine/StarSystem 索引） |
| `-Dstarsector.galaxy.index.shadow=true\|false` | `false` | index 启用时做参考扫描对照并写 `galaxy-index-shadow.log` |
| `-Dstarsector.galaxy.fastpath=true\|false` | `false` | 旧 `reapplyEventMod` eMod 缓存快路径 |
| `-Dstarsector.galaxy.schedule=true\|false` | `false` | 旧 `Economy.advance` 市场分帧 |
| `-Dstarsector.galaxy.marketDivisor=1..16` | 代码回退 `1`；当前 config 为 `4` | 市场更新间隔帧数 |
| `-Dstarsector.galaxy.threads=N` | — | **未实现**（当前实际键为 `parallelThreads`） |
| `-Dstarsector.galaxy.profile=true\|false` | — | **未实现**（当前无代码读取） |

**实际注册行为（`GalaxyAgent`，2026-12-20 16:49 核对）**：无条件加入 `FpsDisplayTransformer`、`MiscNormalizeAngleTransformer`；默认 true 依次加入 hotspotProbe 探针（MemoryAdvance/ContrailRender/ContrailScratch/MarketAdvanceProbe/FrameProbe/RenderProbe）、GenirBatch（`:44-46`）、MusicSpecGuard、CompactStatMap、StatMutation、FleetMembership、FleetCounts、FleetStrength、FleetHullMod、BaseLocationFastAdvance、FactionRelation/FactionLookup/StarSystemId、ObjectRepositoryListener、ObjectRepositoryBatch（Wave4 请求时跳过，`io.combatturbo.ai.requested=true`）、LayeredRendererIndex、FrameClock；`GalaxyTransformer` 仅在 `kernel` 非 off 且有 probe/index/fastpath/schedule 时安装；FrameBatch（`:106-108`）、PeopleBatch、ManagerProbe（`canRetransform=true`）、FactionBatch、ScriptBatch（默认关）；FleetViewBatch、AggressiveFleetBatch、EntityLoopSkip（受 aggressiveCampaignParallel 总闸）。

## 5. 0.60 默认/回退口径

- 0.60 目标：默认自动开启，高级菜单可调可回退；时间分片按收益实验、默认谨慎可回退。当前只验证了单一源 config 与系统属性回退路径；高级菜单接线/时间分片实验未在本次审计验证。
- 常用回退：`-Dstarsector.galaxy.frameBatch=false`、`-Dstarsector.galaxy.genirBatch=false`、`-Dstarsector.galaxy.aggressiveCampaignParallel=false`、`-Dstarsector.galaxy.aggressiveScriptParallel=false`、`-Dstarsector.galaxy.mergeMarketPhases=false`、`-Dstarsector.galaxy.marketDivisor=1`、`-Dstarsector.galaxy.marketCommodityParallel=false`、`-Dstarsector.galaxy.batchCommodityParallel=false`、`-Dstarsector.galaxy.starSystemSchedule=false`；Combat Turbo Wave 4 用 `-Dcombatturbo.patch.wave4-ai=false` 或 `patch.wave4-ai-parallel-loop=false`；JAR 级回退走 converter restore（保留 `.bak`/`.state`）。
- 历史测试启动文件说明与旧结果已归档：[archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)（不作 0.60 现状依据）；[scripts/Prepare-ShadowRun.ps1](../scripts/Prepare-ShadowRun.ps1) 仅为历史测试辅助脚本，运行前须确认不修改用户启动配置。
