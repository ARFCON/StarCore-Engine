> Stale: 2026-12-21 已归档复核 ｜ 归档说明：历史内容（归档日期 2026-12-21），原文保留，不作现状依据；单一源入口：[INDEX.md](../../INDEX.md)（现状/链接见该入口）。

> Stale: 2026-12-19 已复核

# 历史变更（0.49 及更早）

### 0.49 默认激进性能配置 + 重打包

- 配置默认：`maxWorkers=64`、`minParallelItems=32`、`marketDivisor=1`、`parallelThreads=auto`。
- 自动并行策略：`WORKER_PERCENT=100`、`RESERVED_CORES=0`，自动用满逻辑核（上限 `maxWorkers`）。
- 并行粒度：GalaxyParallel / CommodityBatch 从 8 降到 4；商品并行阈值从 256 降到 32。
- 核管理器 C# 默认值同步（MaxWorkers=64、MinParallelItems=32、MarketDivisor=1）；相关测试更新到新默认。
- 115 PASS / 0 FAIL；live=`69D5322589B2F8E5A3BFB162C8A6B8A5AB872B4AEFF89A38A2A77F99740C9438`；agent=`671210A24306EBC02CFB53C875DEB4CA4142ED372D55046F8B022ED189BC60E1`。

### 0.48.1 进入游戏 VerifyError 热修复

- 现象：`starsector.log` 报 `java.lang.VerifyError: Inconsistent stackmap frames at branch target 635`，位置 `CampaignFleet.updateCounts()V @622`。
- 根因：`FleetCountsTransformer` 把 `StatBonus.computeEffective(F)F` 的 `invokevirtual` 改为静态 `computeProfile/computeStrength(StatBonus,F)F` 时只改 owner/name，未改描述符，两个 StatBonus 残留在操作数栈，stackmap 与原始方法不一致。
- 修复：`rewriteComputeEffectiveCalls` 同步设置 `desc=(Lcom/fs/starfarer/api/combat/StatBonus;F)F`；重新构建 115 PASS；更新 agent jar（live JAR 不变）。
- 验证缺口：未启动游戏；已按日志定位并修复；若仍报错请提供新的日志行。

# 变更记录

> Stale: 2026-12-19 已复核

### 0.1 立项、基线与维护索引

- 2026-12-18：创建维护索引；登记 `DueQueue`、BaseLocation/CampaignEngine 候选钩子与计划开关。
- 2026-12-18：用户允许更激进（大地图内能做的 CPU 优化都做，允许改内部调度/更新节奏）；ARCHITECTURE 第 9 节更新。
- 2026-12-18：新增 ASM probe 变换/agent 构建与离线冒烟；新增 `EntityIdIndex` 与 5 项测试；测试总计 16 PASS / 0 FAIL。

### 0.2 索引层、影子校验与名称索引

- 2026-12-18：实现 BaseLocation 索引补丁（getEntityById/rebuild/add/remove/advance 清空移除）；新增 `LocationEntityMap`、`EntityLookup`、`LocationIndexPatcher`；离线行为测试 `INDEX_BEHAVIOR_OK`；测试总计 21 PASS / 0 FAIL；JDK17/28 通过。
- 2026-12-18：加入 `index.shadow` 影子对照与 5,000 次随机增删查；`INDEX_BEHAVIOR_OK` + `INDEX_SHADOW_MISMATCHES=0`（`INDEX_SHADOW_OK`）。
- 2026-12-18：新增 CampaignEngine/StarSystem 名称索引与失效钩子；`StarSystemIndexTest` 4 项、`StarSystemIndexPatcherTest` 2 项；测试总计 27 PASS / 0 FAIL；agent index 冒烟加载三类目标类。
- 2026-12-18：新增 `ShadowLog` 文件日志与 `ShadowLogTest`；新增 `scripts/Prepare-ShadowRun.ps1` 与 `archive/RUNTIME-TEST.md`；测试总计 28 PASS / 0 FAIL。

### 0.3 市场快路径、Tag 缓存与分批调度

- 2026-12-18：新增 `CommodityOnMarketPatcher`（eMod 快路径）与 `fastpath` 开关；`COMMODITY_BEHAVIOR_OK`；`AGENT_FASTPATH_SMOKE_OK`；测试总计 29 PASS。
- 2026-12-18：新增帧级 `TagIndex`（`getEntitiesWithTag`）与 `TAG_SHADOW_OK`；发现并绕过 JDK28 下 agent 改写 `BaseCampaignEntity` 的限制。
- 2026-12-18：新增 `MarketBatch`/`MarketSchedulePatcher` 与 `schedule`/`marketDivisor` 开关；生成 Shadow 与 Aggressive 启动器；测试总计 30 PASS。
- 2026-12-18：EntityLookup 精确命中移除冗余 IdentityHashMap 成员检查；新增 `MarketBatchDefaultTest`；测试总计 31 PASS。
- 2026-12-18：MarketBatch 改用 `getMarkets`（divisor=1 时返回拷贝；divisor>1 不再整表复制）；新增 `AGENT_COMBINED_SMOKE_OK`。

### 0.4 全局实体映射与验证工具

- 2026-12-18：新增 `CampaignEntityIdMap`，由 BaseLocation 增删钩子增量镜像 `CampaignEngine.idToEntity`；通过静态 instance 字段避免 `getInstance()` 懒构造；`CampaignEntityIdMapTest` 2 项 + 行为测试；测试总计 33 PASS / 0 FAIL。
- 2026-12-18：新增 `tools/JfrHotspots.java` 与 `scripts/Check-ShadowLogs.ps1`；JFR 工具在旧 emodstate capture 验证，日志审计脚本正反路径验证。

### 0.5 文档分工与索引拆分

- 2026-12-18：`docs/README.md` 成为文档索引与软规则入口；历史维护索引只保留维护入口地图；详细内容拆分到 OPTIMIZATIONS/HOOKS/FLAGS/TESTING/MAINTENANCE/CHANGELOG。

### 0.6 CampaignEngine.getEntityById membership O(1)

- 2026-12-18：`StarSystemIndexPatcher` 把 `CampaignEngine.getEntityById` 两处 `getAllEntities().contains` 替换为 `EntityLookup.containsInLocation`（`ObjectRepository.contains`）；保留原查找遍历与 fallback；结构测试与 helper 行为 check 通过；33 PASS / 0 FAIL，JDK17/28 通过。

### 0.7 CampaignEngine.getStarSystem 方法级行为验证

- 2026-12-18：`PatchDumpMain` 额外写出 patched CampaignEngine；新增 `StarSystemIndexBehaviorMain` 直接调用 patched `getStarSystem`（base name/optional id/首项优先/null + shadow），标记 `STAR_SYSTEM_BEHAVIOR_OK` + `STAR_SYSTEM_REAL_MISMATCHES=0`；JDK17/28 通过。

### 0.8 2026-12-19 游戏内验证与启动器修正

- 用户授权后启动游戏，修复两处仅真实加载暴露的字节码/栈帧问题：BaseLocation.advance 残留 `aload_0`；CommodityOnMarket 新增早返回缺少 StackMapTable（改用 `COMPUTE_FRAMES`）。
- 新增 `-Perf` 启动器；Aggressive 改为 `index.shadow=false`；修复 `Capture-Starsector.ps1` 对 `@argfile` 启动进程的识别。
- Shadow 60s 运行 0 mismatch；Index-only/Aggressive/Baseline 三组 JFR 及证据目录写入 `runtime/evidence/`；基线为无 agent 正常启动。
- 基线运行出现存量 MOD 空指针（`CampaignState.startEncounterInvolvingPlayerFleet` / `com.fs.starfarer.D.return`），非 agent 触发。

### 0.9 JAR 转换器原型

- 新增 `src/perf/galaxy/convert/GalaxyJarConverter.java`，生成 `dist/galaxy-converter.jar`，支持 check/patch/restore；构建门禁新增 `CONVERTER_JAR_OK`/`CONVERTER_CHECK_OK`。
- 在干净备份 JAR 临时副本上验证：3/3 必需索引补丁通过；CommodityOnMarket fastpath 为 optional skip；restore 恢复 SHA-256；转换后类初始化通过。
- 新增 `scripts/Convert-GalaxyKernel.ps1/.bat` 包装脚本与 [JAR-CONVERTER.md](../JAR-CONVERTER.md)。
- 本地反编译参考目录：`<反编译参考目录>`（不入分发包）。

### 0.10 转换器可回退状态

- `GalaxyJarConverter` 新增 `starfarer_obf.jar.galaxy-kernel.state`（format 1，记录 converterVersion/profile/originalSha256/patchedSha256/backupFile/createdAtMillis）；patch 前校验无 marker/备份/状态，备份先校验再原子替换。
- restore 校验备份哈希与当前 JAR 哈希；不匹配拒绝并保留备份/状态；`--force` 支持强制还原；成功后清理 backup/state。
- 包装脚本支持 `-Force`；新增 `scripts/Test-ConverterRollback.ps1`；干净备份 JAR 副本上 `CONVERTER_ROLLBACK_OK` / `ROLLBACK_CASES=4`。

### 0.11 转换后 JAR 真实启动验证

- 2026-12-19：转换后的干净备份 JAR（SHA-256 `1C7647C4…`）替换 live JAR，使用原始 `Miko_Simple.txt` 启动（无 galaxy-agent）；用户确认进入生涯；未发现类加载/栈帧错误；`jcmd` 确认 helper 类加载。
- 验证后停止游戏并还原 live JAR，SHA-256 恢复为 `3B8B6A7A…`；证据保存在本地 `converter/live-validation/20261219`，不入分发包。

### 0.12 Aggressive profile 与 live JAR 全开

- `GalaxyJarConverter` 支持 `--profile aggressive`：附加 Economy 市场调度补丁，marker 写 `profile=aggressive` / `marketDivisor=4`；`MarketBatch` 在无 JVM 属性时读取 marker 默认 divisor。
- 干净与当前工作 JAR 的 aggressive check 均为 4/4；当前工作 JAR（SHA-256 `3B8B6A7A…`）已按 aggressive 转换，生成 `.galaxy-kernel.bak` + `.state`，转换后 SHA-256 `C71A0AE1…`。
- 用原始 `Miko_Simple.txt` 启动（无 galaxy-agent）验证可进入游戏，新日志未发现类加载/栈帧错误；仍在运行。
- `build.ps1` 的 converter check 在 live 已转换时改用 `.galaxy-kernel.bak` 作为源，并新增 `CONVERTER_AGGRESSIVE_CHECK_OK`。

### 0.13 自动分核设计稿与 worker 池

- 新增 [PARALLEL-DESIGN.md](../PARALLEL-DESIGN.md)：自动分核策略、阶段屏障/版本校验/确定性提交、市场/商品并行路线、星系活动集/到期队列与 `all` 默认 profile 设计。
- 新增 `src/perf/galaxy/parallel/GalaxyParallel.java`：按逻辑核数 `clamp(logical-2,1,8)` 自动决定 daemon worker 数；支持 `-Dstarsector.galaxy.parallelThreads` 覆盖、小任务串行回退与有界 ForkJoinPool；`GalaxyParallelTest` 3 项。
- 测试总计 36 PASS / 0 FAIL。

### 0.14 第三方 Combat Turbo 0.9.3 整合进 galaxy_kernel Mod

- 新增 `mod/galaxy-kernel`：`mod_info.json` id=`galaxy_kernel`，内含上游 `combat-turbo-mod.jar`、`combat-turbo-agent.jar`、配置、MIT/ASM 许可与上游 README/CHANGELOG。
- 上游 agent 的 shaded ASM 9.7.1 替换为 9.11.1，解决 JDK28/major 72 下 24 项 `FAILED_VERIFY`；原件保存在本地 reference，新 agent SHA-256 `1FA9A11D…`。
- 新增 `scripts/Install-GalaxyKernel.ps1` / `Uninstall-GalaxyKernel.ps1`：复制 Mod、加 `-javaagent`（放在现有 agent 前，带备份）、启用 Mod、检查/应用 JAR 转换；已安装到本机并验证 `Miko_Simple.txt` 启动，无新类/栈帧错误；`tesselator-bounds-cache` 因 incoming transformation drift 自动 SKIPPED。
- 已写入 Miko_Simple/vmparams 的 agent 行、启用 galaxy_kernel；live JAR 保持 aggressive 转换。
- 新增 [MOD-PACKAGING.md](../MOD-PACKAGING.md)。
- 验证缺口：合装后未做完整生涯/战斗 A/B、全 MOD 回归；上游可选实验项仍默认关闭。

### 0.15 商品循环白名单并行模块

- 新增 `CommodityBatch` 与 `MarketCommodityPatcher`：`Market.advance` 商品循环改走 `GalaxyParallel`，仅精确 `CommodityOnMarket` 且 ≥8 项并行；子类/小列表串行回退。
- 新增 `CommodityBatchTest`、`MarketCommodityPatcherTest`；测试总计 38 PASS / 0 FAIL。
- 在临时 Market 补丁 JAR 上探测：上游 Combat Turbo 0.9.3 `MarketFastpathPatch` 仍 `APPLIED`。

### 0.16 转换器 all 默认 profile 与 live 应用

- `GalaxyJarConverter` 新增 `profile=all` 并设为默认：在 aggressive 基础上追加 `MarketCommodityPatcher` 与 helper 类；`safe`/`aggressive` 保留。marker 增加 `parallelThreads=auto` / `marketCommodityParallel=true`。
- 构建门禁新增 `CONVERTER_ALL_CHECK_OK`；原始 JAR 副本 `all` 检查 `requiredOk=5/5 runtimeHelpers=13`；原始哈希 `3B8B6A7A…` 经 restore → all patch 后 live 哈希 `F763ECAB…`，回滚脚本 `CONVERTER_ROLLBACK_OK` / 4 cases。
- 用已安装 Miko_Simple/Combat Turbo agent 启动 all live JAR 45 秒：进程存活，无新类/栈帧错误；测试进程已停止。`JAR-CONVERTER.md`、`FLAGS.md`、`PACKAGE-README.md` 等同步。

### 0.17 CampaignEngine 星系 60 槽到期调度

- 新增 `StarSystemSchedule` + `StarSystemSchedulePatcher`：all profile 下将 `CampaignEngine.advance` 正常分支星系列表循环改为 60 槽步进调度，保留 fast-advance 全量；用反射读取 `starSystems`/`frame`、调用 `advanceEvenIfPaused/advance`，维护上一帧 due/current 的 `activeThisFrame` 清理。
- 测试：`StarSystemSchedulePatcherTest`、`StarSystemScheduleTest`；总计 40 PASS / 0 FAIL；`all check` 现为 `requiredOk=5/5 runtimeHelpers=15`。
- live 再次 restore → all patch 得 `8A233FB1…`；Miko_Simple 启动 45 秒存活、无新错误；`StarSystemSchedule` 反射初始化在游戏 flags 下 `SCHEDULE_INIT_OK`；测试进程已停止。

### 0.18 CommodityOnMarket eMod 输入缓存（market dirty）

- 新增 `CommodityDirtyPatcher`：在 `reapplyEventMod` 已计算 combined trade quantity 后加入 guard，比较缓存 qty 与 available modified value；相同直接返回，否则清缓存并重算，最终 return 前写回缓存；新增 transient 字段 `perfCacheQty`/`perfCacheAvailable`/`perfCacheValid`。
- 仅 `profile=all` 链接在 `CommodityOnMarketPatcher` 之后；`all check` 仍 `requiredOk=5/5 runtimeHelpers=15`，`CommodityOnMarket PATCH_OK`；`CommodityDirtyPatcherTest` 加入，总计 41 PASS / 0 FAIL。
- live 再次 restore → all patch 得 `28244E0B…`；`marketEventCache=true`；Miko_Simple 启动 45 秒存活、无新类/栈帧/NPE/初始化错误；测试进程已停止。

### 0.19 Galaxy Kernel Mod 前端

- 新增 `modsrc/perf/galaxy/mod/GalaxyKernelModPlugin.java`，由 `build.ps1` 编译生成 `mod/galaxy-kernel/jars/galaxy-kernel-mod.jar`；mod_info `modPlugin` 改为 `perf.galaxy.mod.GalaxyKernelModPlugin`，`jars` 同时加载上游 `combat-turbo-mod.jar`。
- 前端委托 `TurboModPlugin` 的 onApplicationLoad/onGameLoad（保留上游 Ctrl+Shift+F7 热键），并在加载/进入游戏时输出自动分核 worker 数、JAR profile、商品并行、星系调度、eMod 缓存状态；状态写入日志、尝试写 `logs/galaxy-kernel-status.txt` 并在大地图 `CampaignUI.addMessage` 显示。
- `build.ps1` 新增 `MOD_FRONTEND_JAR_OK`；状态行在游戏 flags 下通过探针验证为 `8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`；游戏内日志可见前端状态行。
- 已知：辅助类在游戏类加载器中可见，但前端跨 classloader 反射未命中，worker 数使用同一自动公式回退；完整 UI 消息未逐帧截图验证。

### 0.20 最终游戏验证与合规文档

- 2026-12-19 最终游戏验证：进入新战役加载，前端状态行显示 `8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`；`jcmd` 可见 8 个 `GalaxyParallel-*` daemon 线程、`CommodityOnMarket` 231600、`StarSystemSchedule$State` 1、`LocationEntityMap` 270；最近 5000 行日志无 `perf.galaxy` 辅助类异常/类加载错误。证据在 `converter/live-validation/20261219-final-validation/`。
- 新增 [COMPLIANCE.md](../COMPLIANCE.md)：游戏 JAR/反编译源码不分发、公开分发前需 Fractal 许可、Combat Turbo MIT 与 ASM BSD 3-Clause、旧存档兼容放弃、可选渲染项默认关闭等边界。
- 文档检查 `docs=14`；测试仍 41 PASS；发布包按最新文档/前端重建。

### 0.21 代码级合并上游 agent/mod 类

- 将上游 `io.combatturbo.mod.*` 合并进 `jars/galaxy-kernel-mod.jar`；`mod_info.json` 只加载这一个 mod jar；上游 `combat-turbo-mod.jar` 从 mod 目录移除。
- 将上游 `io.combatturbo.agent.*`（含 ASM 9.11.1）与我们的 `perf.galaxy.agent.*` 合并为 `agent/galaxy-kernel-agent.jar`，manifest `Premain-Class: perf.galaxy.agent.GalaxyCombinedAgent`；`GalaxyCombinedAgent` 先调用上游 `AgentMain.premain`，再调用我们的 `GalaxyAgent.premain`。
- 构建增加到 `MOD_FRONTEND_JAR_OK`（24972 bytes）、`COMBINED_AGENT_JAR_OK`（1077194 bytes）；安装器将启动参数迁移到新 agent 路径并清理旧文件；卸载器兼容旧路径。
- 合并后游戏启动并进入新战役：状态行 8/20 workers、profile=all、商品并行/星系调度/eMod 缓存=true；无新类加载/栈帧错误；`jcmd` 见 `StarSystemSchedule$State`、`GalaxyParallel` lambda、`TurboModPlugin`、`GalaxyKernelModPlugin`；agent 日志出现 `APPLIED`。证据在 `converter/live-validation/20261219-merged-agent/`。

### 0.22 离线性能收尾：MethodHandle 桥、线程命名、内存 10G

- 新增 `BaseLocationBridgePatcher`：给 BaseLocation 添加 `perfAdvanceEvenIfPaused`/`perfAdvance` 桥方法；`StarSystemSchedule` 改为 MethodHandle.invokeExact，不再逐星系反射调用/装箱；`GalaxyParallel` worker 线程名改为顺序编号。
- 离线测试 42 PASS / 0 FAIL；all check 通过；用 all 补丁 JAR + 游戏 flags 的 ScheduleProbe 通过 `SCHEDULE_INIT_OK`；未启动游戏。live JAR 从 restore → all patch 得 `A749B1E6…`。
- 启动内存改为 10G：`Miko_Simple.txt` 的 `-Xms/-Xmx` 为 10240m，`vmparams` 为 10g/10g；备份 备份文件（本地保留）；未启动游戏验证。
- 上游可选开关审计：campaign-reach-economy-cache 目标 Economy/Market、campaign-fleet-broadphase 目标 BaseLocation 均与我们已修补类重叠；render 项涉及渲染/GL；在无实机 A/B 条件下保持关闭。

### 0.48 核心优化收尾：Fleet Strength/HullMod 调用点 + 战斗容器批量索引

- Fleet：
  - `FleetHullModTransformer` + `HullVariantCampaignModsBridge` / `HullVariantModsCacheSupport` / `DModManagerCacheSupport` / `FleetHullModSupport` / `CampaignHookClassifier`；HullVariantSpec 8 类变更/readResolve/clone 失效，CampaignFleet.advance 只遍历有战役 advance 钩子的 hullmod，DModManager.getNumDMods 缓存。
  - `FleetStrengthTransformer` 扩展：TacticalModuleStrengthCache.pickEncounterOption 选项缓存（原方法改名 `ssoptimizer$pickEncounterOptionVanilla`，新方法走 helper，加 bridge 与访问器）；`FleetCallSiteTransformerTest` 7 项。
- 战斗容器：
  - `ObjectRepositoryBatchCompactor`、`BatchRemovable`、`LayeredRendererIndex`、`CombatEngineMembershipHost/Support`；`ObjectRepositoryBatchTransformer`、`LayeredRendererTransformer` 走 always-on agent；`CombatEngineMembershipTransformer` 走离线 converter（CombatEngine 含非法 JVM 字段名，agent 路径 ClassFormatError，离线 301→305 方法可加载）。
  - FastContainsArrayList 接入 CombatEngine 待增删/机库列表；executeRemoves 批删启用 ObjectRepository/LayeredRenderer 单遍保序压缩。
  - 配置 `fleetHullMod=true`、`objectRepositoryBatch=true`、`layeredRendererIndex=true`、`combatMembership=true`（safe 档关闭）；`ObjectRepositoryBatchTransformerTest` / `LayeredRendererTransformerTest` / `CombatEngineMembershipTransformerTest` 8 项。
- 全量构建：`MAIN_COMPILE_OK sources=99`；`CONVERTER_ALL_CHECK_OK`；`115 PASS / 0 FAIL`；最终转换器 check/patch、live 与 agent 部署、公共版同步见下。
- 仍保留的边界：未启动游戏/实机战斗 A/B；TacticalModuleStrengthCacheSupport 部分函数 >30 行；active-stats 不整包并入；MixinFR 因 GPL-3.0/FR 冲突不并入；Hypernova 保留外部。

### 0.47 CampaignFrameClock 帧计数桥

- 新增 `perf/galaxy/fleet/CampaignFrameClock`（currentFrame/advanceFrame/advanceFrameBy）与 `FleetFrameClockTransformer`（always-on agent，在 `CampaignEngine.advance(FLcom/fs/starfarer/util/A/new;)V` HEAD 注入 advanceFrame）。
- 配置 `frameClock=true`（`-Dstarsector.galaxy.frameClock=false` 关闭）；新增 `FleetFrameClockTransformerTest`；100 PASS / 0 FAIL。
- 修复测试发现的 `COMPUTE_FRAMES` 触发 obf 类加载 `Illegal method name while.super`：改为 COMPUTE_MAXS。
- 按用户要求：核心未完成前暂不更新公共版；本轮只同步 core 包/live/游戏 Mod。

### 0.46 CampaignFleet UpdateCounts / TravelSpeed 缓存 + StrengthBridge

- 新增 `FleetCountsTransformer`（CampaignFleet.updateCounts HEAD 缓存复用、SensorProfile/SensorStrength base 捕获、RETURN end、readResolve/clone 失效；CampaignFleetView.advance begin/end；CampaignFleetMemberView.advance 的 getTravelSpeed → getFrameTravelSpeed）与 `FleetStrengthTransformer`（CampaignFleet 实现 FleetStrengthCacheBridge，readResolve/clone 失效）。
- 新增 fleet helpers：FleetCountsCacheSupport、FleetTravelSpeedCacheSupport、FleetStrengthCacheSupport、FleetStrengthCacheBridge、FleetTtlCache；TTL=12 帧、成员版本、战斗中禁用、读档/克隆失效。
- 配置 `fleetCounts=true`、`fleetStrength=true`；新增 FleetCacheTransformerTest（5 项）；99 PASS / 0 FAIL。
- 未移植：HullModFilter call-site、TacticalModuleStrengthCache/pickEncounterOption、CampaignFrameClock 帧计数；StrengthBridge 在游戏内暂无调用方。

### 0.45 FleetData 成员版本桥

- 新增 `perf/galaxy/fleet/FleetMembershipVersionBridge`、`FleetMembershipVersionPatcher`、`FleetMembershipVersionTransformer`（always-on agent）：为 FleetData 注入 `ssoptimizer$membershipVersion` 字段、get/bump 方法与成员变化方法 RETURN 自增（add/remove/clear/sort/swap/sync/readResolve/clone）。
- 配置 `fleetMembership=true`，可用 `-Dstarsector.galaxy.fleetMembership=false` 关闭；`FleetMembershipVersionPatcherTest`；94 PASS / 0 FAIL。
- 这是 Fleet UpdateCounts/StrengthCache 的版本基础；缓存本体尚未并入。

### 0.44 StatMutationBridge 代际注入

- 新增 `StatMutationPatcher` + `StatMutationClassTransformer`（always-on，紧随 CompactStatMap）：MutableStat 实现 StatMutationBridge，添加 16 位代际字段与 `ssoptimizer$getMutationGeneration/onMutated/markMutatedFromExternal`；所有 `needsRecompute` PUTFIELD 经 `StatMutationSupport.afterNeedsRecomputeWrite` 在值=true 时递增代际并回调。
- 配置 `statMutation=true`，可用 `-Dstarsector.galaxy.statMutation=false` 关闭；离线 agent 验证：MutableStat 接口包含 CompactStatMapOwner/StatMutationBridge，`modifyFlat` 后 GEN=0→1。
- 新增 `StatMutationPatcherTest`；93 PASS / 0 FAIL；live 重新转换注入 `StatMutationSupport`；未启动游戏。

### 0.43 CompactStatMap 并入（MutableStat/StatBonus/TempMods）

- 从 SSOptimizer（MIT）移植 CompactStatMap 系列：`perf/galaxy/stat/`（CompactStatModMap、SyncCompactStatModMap、CompactStatModHashMapView、CompactStatModMapViews、KeySet/Values/EntrySet、StatMutationBridge、Owner 等）与 `CompactStatMapTransformer`（MutableStat/StatBonus/MutableStatWithTempMods 字节码改写；API jar 走 always-on agent）。
- 文件拆分到 ≤500 行（最大 486）；8 项 CompactStatMap 测试；92 PASS / 0 FAIL。配置 `compactStatMap=true`，可用 `-Dstarsector.galaxy.compactStatMap=false` 关闭；StatMutationBridge 代际注入未移植（instanceof 守卫，当前 no-op；视图写仍标脏）。
- live 重新转换注入 stat helpers；agent 更新；未启动游戏。

### 0.42 Misc.normalizeAngle 的 API 类补丁

- 新增 always-on agent 变换器 `MiscNormalizeAngleTransformer` + `MiscNormalizeAnglePatcher`，把 `com.fs.starfarer.api.util.Misc.normalizeAngle` 替换为 FastMath；因为 Misc 位于 starfarer.api.jar，转换器不能改它，改走 agent。
- 新增 `MiscNormalizeAnglePatcherTest`；84 PASS / 0 FAIL；live JAR 不变（FastMath helper 已在 live 中）；agent jar 已更新。

### 0.41 单一配置源 + 索引注册表 + FastXmlWriter

- `config/galaxy-kernel.properties` 合并 Combat Turbo 上游所有 `patch.*` 键为单一源；`build.ps1` 生成 `mod/galaxy-kernel/config/combat_turbo.properties` 供上游 agent 读取；删除静态重复配置，消除双改。
- 新增 `perf/galaxy/index/IndexRegistry`：统一登记 entity-id/campaign-entity-id/star-system/location-entity/tag/stat-key/fast-contains/weak-key 索引；3 项测试。
- 新增 FastUtf8XmlWriter（同步分块 UTF-8，去 jctools/log4j/进度协调；7 项往返/转义/异常测试）；转换器把 CampaignGameManager$5.createWriter 与 createReader 一并替换；配置 `fastXmlWriter=true`。
- 83 PASS / 0 FAIL；原始 JAR 5/5 + helpers=48；live 已重建。

### 0.40 FastXml Reader + 索引基础设施

- 新增 SSOptimizer（MIT）FastUtf8XmlReader（从 SSOptimizer sso-save 适配）；转换器把 `CampaignGameManager$5.createReader` 替换为 FastUtf8XmlReader；配置 `fastXmlReader=true`；保留原 writer 路径（异步 writer 依赖 jctools/进度协调，未并入）。
- 新增索引/集合基础设施（开发成员）：`FastContainsArrayList`（O(1) contains）、`WeakKeyMap`（弱键映射）、`StatIndex`（MutableStat key 索引，已实例化构造、移除 AstatsConfig 静态依赖）；17 项测试；当前无消费者，供后续 eMod/Fleet/资源索引扩展。
- 测试 73 PASS / 0 FAIL；原始 JAR `PATCH_OK com/fs/starfarer/campaign/save/CampaignGameManager$5`；`requiredOk=5/5 runtimeHelpers=42`。
- 全量审计报告已登记：SSOptimizer 历史记录/OTHER、探针历史记录。

### 0.39 FastMath 合并 + 全量审计

- 新增 SSOptimizer（MIT）FastMath / MathBits：转换器全局把 `java/lang/Math.hypot(DD)D` 调用重写为 `perf/galaxy/math/FastMath.hypot`；`prototype.Utils.normalizeAngle`（混淆 `o00000(F)F`）替换为 FastMath 版本；配置 `fastMathHypot=true`、`fastMathNormalizeAngle=true`；`com.fs.starfarer.api.util.Misc` 在 starfarer.api.jar，本轮未改（需 agent 通道）。
- 新增 `FastMathTest` 3 项；测试 55 PASS / 0 FAIL；原始 JAR `PATCH_OK com/fs/starfarer/prototype/Utils`、`requiredOk=5/5 runtimeHelpers=30`。
- 全量审计：docs/SSOptimizer 历史记录（122 文件）、docs/SSOptimizer 历史记录（其余模块）、docs/探针历史记录（Hypernova/MixinFR/active-stats）；开发成员完成审计记录。
- 结论：Hypernova 1.9.10 与已装哈希一致、保留；MixinFR 为 GPL-3.0 组合体且捆绑 FR 0.9.5、与已装 FR 1.0.8/VramOptimizer 冲突、不并入；active-stats 快进合并与现有 CampaignEngine/Market/Economy 补丁冲突且需改启动参数，本轮仅借鉴设计，不整包并入。
- live `373C6566BFFED939C86CFB926F1AEA1701D95E1559BF3FE92DEBDACE43439885`；未启动游戏。

### 0.38 对比后择优：BVH + NaN 冲量钳制 + 关闭重复网格补丁

- 对比 Combat Turbo 的 `CollisionGridPatch`（扁平网格+零分配小集合）与 SSOptimizer 的 CollisionGridBvh（Morton 排序 BVH，SSOptimizer 文档给出大查询显著收益）；最终保留 SSOptimizer BVH，并在 `combat_turbo.properties` 关闭 `patch.collision-grid.enabled`，避免双层改写。
- 新增 SSOptimizer `CollisionImpulseClampProcessor` 等价实现：`CollisionImpulseClampPatcher` + `CombatNaNGuard`，在 `CollisionHandlerImpl.applyCollisionImpulse`（混淆 `E/A/ooOO`）写入槽 16 后钳制 NaN/Inf 冲量；配置 `collisionImpulseClamp=true`（safe 档关闭）。
- 对比 AI/市场/eMod：保留 Combat Turbo 双通道 6 worker AI 并行（12 项并发守卫，已实机运行）与我们的 Market 分片/商品批次并行；SSOptimizer 的 autofire batch、Stat 代际和 Fleet 缓存依赖其 Mixin/Stat 字段基础设施，列为后续独立迁移候选。
- 50 PASS / 0 FAIL；原始 JAR check `requiredOk=5/5 runtimeHelpers=28`；live `77594DAE…`；未启动游戏。

### 0.37 SSOptimizer 碰撞 BVH 合并

- 借鉴 SSOptimizer（MIT）CollisionGridBvh：新增 `perf/galaxy/combat/CollisionGridBvh`、`CollisionGridBvhBuild`、`CollisionGridBridge`；转换器把混淆类 `com/fs/starfarer/combat/E/G` 的碰撞查询改为懒构建扁平 BVH，helper 注入 JAR；配置 `collisionGridBvh=true`（safe 档不启用）。
- 新增 BVH 单元测试（查询/移除/重复注册/越界）；历史优化对照记录逐项列出借鉴/不并入的优化及架构原因；增加 SSOptimizer MIT 许可。
- 其余 SSOptimizer 优化本轮评估后在映射文档中明确：渲染线程/GL/原生加载/字体/IME/存档/Stat 代际缓存不直接并入（依赖独立 Launcher+RFB+Mixin+原生库，和现有 Miko+FR+Combat Turbo+agent 链冲突）。
- 结果：50 PASS / 0 FAIL；`CONVERTER_ALL_CHECK_OK`；原始 JAR check `requiredOk=5/5 runtimeHelpers=27`；live JAR `6ECB99473818FE42A2BADFBBDB27A0710233CC175EEC67ECF41FD9DCB33426EA`；未启动游戏。

### 0.36.1 组件识别修复

- 修复 `GalaxyKernel\public` 启动时游戏根目录自动探测错误（向上逐级查找 `Starsector\starsector-core\starfarer_obf.jar`，不再返回不存在的兄弟目录）。
- Miko 已安装但无版本标记时识别为「已安装」，不再显示 missing；未知版本在自动更新时按需安装。
- VramOptimizer 1.0.51 已从本地官方发布包安装到 `mods/VramOptimizer` 并启用；`全部烘焙=是`。
- 修复后诊断：FR=v1.0.8、Hypernova=1.9.10、Miko=已安装、VramOptimizer=v1.0.51；live 不变；47 PASS。

### 0.36 高质 UI 与内容滚动

- 核心管理器所有标签页支持纵向滚动（AutoScroll + AutoScrollMinSize），窗口可调整大小（最小 980×740）；状态页/组件页按钮不再被裁切。
- 新增 UiTheme.cs 高质主题控件：渐变标题栏+GK 徽章、圆角现代按钮（悬停/按下/禁用状态）、OwnerDraw 圆角标签栏、圆角卡片状态面板、渐变进度条；统一微软雅黑字体与配色。
- 重排状态页（运行状态/硬件占用/全部核心剩余性能/游戏目录/状态卡片/操作按钮）、组件页和配置页间距；文字中文化保持。
- 47 PASS / 0 FAIL；CORE_EXE_OK（54272 bytes）；live `4CC7AEF1…` 不变；未启动游戏。

### 0.35 VramOptimizer 烘焙 mod 与游戏目录选择

- 组件页新增 VramOptimizer（烘焙 mod / DDS 贴图优化）：官方 GitHub `DeCEll-1/VramOptimizer` 最新 release（win-x64-sc.zip），一键下载安装到 `mods/VramOptimizer` 并启用；保存版本标记；显示已装/最新版本与缺失状态。
- 新增「打开 Vram 烘焙工具」按钮，启动原版 `mods/VramOptimizer/bin/DDSCreator.exe` 交互菜单进行 DDS 烘焙。
- 「全部烘焙」状态纳入 VramOptimizer；烘焙检查要求 mod_info/DDSCreator 存在（已删空 bin 的旧安装会显示缺失）。
- 状态页新增「选择游戏目录」文件夹选择器+路径框，校验 `starsector-core/starfarer_obf.jar`，保存到 exe 同级 `galaxy-kernel-game-root.txt`，下次启动自动读取；切换后刷新 Java/配置/组件/live 状态。
- 公开版策略：公开文件夹只保留主页 README 与运行文件，不含 docs/PACKAGE-README/其他 Markdown；旧公开版清理为单一最新目录。
- 47 PASS / 0 FAIL；CORE_EXE_OK（47616 bytes）；live `4CC7AEF1…` 不变；未启动游戏。

### 0.34 烘焙按钮只安装、烘焙质量与中文化

- 「烘焙并启动」改为「开始烘焙（只安装，不启动）」；不再自动启动游戏，烘焙完成后使用「启动游戏」或「优先启动」。
- 烘焙页新增烘焙质量（profile）：安全（仅索引/快路径）、均衡（经济调度）、极限（全部优化）；写入单一源 config 并由安装器/转换器读取（wrapper 不再强制 all，installer 不再传 -Profile all）。
- 组件页保留 FR、Hypernova、Miko/JDK28 勾选与自动获取最新、镜像测速、进度条、全部烘焙状态。
- 核心管理器整体中文化，新增顶部标题栏/主题色、统一按钮样式，状态/进度/配置标签中文化。
- 47 PASS / 0 FAIL；CORE_EXE_OK（44544 bytes）；live `4CC7AEF1…` 不变；未启动游戏。

### 0.33 组件更新/镜像测速/SDK 下载/烘焙状态

- 核心管理器新增「优化组件 / 烘焙」页：FR、Hypernova Infinite Engine、Miko/Mikohime + JDK 28 可勾选下载安装；自动从官方 GitHub API 获取最新 release，自动探测镜像测速（gh-proxy.com 等，失败回退直连）；Adoptium API 最新 JDK 28。
- 显示全局下载/安装进度（进度条 + 阶段文本）；新增「检查最新版本」「下载并安装选中组件」「烘焙并启动」按钮；「全部烘焙」状态检查 live profile=all + Mod/agent + FR/Hypernova agent 行 + Miko/JDK 目录。
- 早期优化清单显示在状态页：galaxy-kernel、hypernova、fr、fr-resource-cache、SpeedUp、AITweaks、BoxUtil、GraphicsLib、Particle Engine 等。
- 47 PASS / 0 FAIL；CORE_EXE_OK（42496 bytes）；live `4CC7AEF1…`；未启动游戏。

### 0.32 核心管理器配置页、优先启动与外部单一源

- 核心管理器新增四个标签页：状态/安装、性能配置、屏幕配置、内存分配；状态/安装页新增「优先启动 (High)」按钮；显示已安装优化清单（javaagent + 已存在 MOD）。
- 性能配置：编辑 maxWorkers/parallelThreads/minParallelItems/marketDivisor/四个开关，写回 `config/galaxy-kernel.properties` 并调用安装器重生成 marker。转换器脚本支持 `-Dstarsector.galaxy.config=...`，`GalaxySettings` 优先读外部单一源。
- 屏幕配置：编辑 `settings.json` 的 fps/vsync，保留备份；内存分配：同步 `Miko_Simple.txt`、`vmparams`、`Miko_Info.txt`，保留备份。
- 启动器 `--priority high/above-normal` 使用 `SetPriorityClass`；核心管理器优先启动按钮调用该路径。
- 47 PASS / 0 FAIL；CORE_EXE_OK；live `38D37D4B…`；未启动游戏。

### 0.31 全核 OSD、全核启用 P-core 优先、核心管理程序

- 右上角 FPS/Idle 显示：agent 新增 always-on `FpsDisplayTransformer`，转换 `com.fs.graphics.util.A` 的 render 方法，把第二个数值改为 `AllCoreLoad.remainingPercent()`（`com.sun.management.OperatingSystemMXBean.getSystemCpuLoad/getCpuLoad`，500ms 缓存），标签改为 `FPS: %3d, AllCore Idle: %3d%%`。`FpsDisplayPatcherTest` 覆盖。
- 主线程：launcher 从硬 affinity 改为 `SetThreadIdealProcessor`，所有核心默认启用，仅把低负载 P-core 作为 ideal；日志 `main ideal ... (all cores enabled)`。
- worker：20 逻辑核 → 12，8 → 5，4 → 2，3 → 1，64 → max 24；`maxWorkers=24` 来自单一源。
- 核心管理程序：`core/GalaxyKernelCore.cs` + `core/CpuStats.cs` 编译为 `GalaxyKernelCore.exe`；WinForms 显示 P/E 拓扑、全核剩余性能、worker 策略、Java/优化/live/Mod/启动器状态；一键安装 Java 28（Adoptium API 下载）与运行安装器安装全部优化；启动游戏；`CORE_EXE_OK`。
- 47 PASS / 0 FAIL；live `F8A7CE70…`；游戏未启动。

### 0.30 worker 自动扩展（60% 逻辑线程，上限 24）

- `GalaxyParallel.autoWorkers` 从「logical - 2，上限 8」改为「60% logical，且不超过 logical - 2 与 maxWorkers」；默认 `maxWorkers=24`。
- 本机 20 逻辑核（6 P + 8 E）将使用 12 个 worker（原 8）；8 逻辑核用 5，4 逻辑核用 2，3 逻辑核用 1，64 逻辑核上限 24。
- 配置 `maxWorkers=24`；测试 `GalaxyParallelTest`/`GalaxySettingsTest` 更新；45 PASS / 0 FAIL。
- 当前游戏仍在运行，未写入 live；重启后生效。FPS 设置核对：`starsector-core/data/config/settings.json` 的 `fps` 已是 360（原文件修改时间 2026-12-06），无需改动。

### 0.29 启动器尾随反斜杠参数修复

- 现象：`Miko_Rouge.bat` 调用 `GalaxyKernelLauncher.exe --game-root "%~dp0"` 时，`%~dp0` 末尾的反斜杠转义了结束引号，C# 解析出的路径带非法引号字符，报「路径中具有非法字符」并退出。
- 修复：启动器 `CleanPath` 清理首尾引号；`Miko_Rouge.bat`/`Launch_Silently.bat` 改为 `--game-root "%~dp0."`（无尾随反斜杠）；旧 bat 备份 备份文件（本地保留）。
- 验证：cmd 直接传 `--game-root "D:\...\Starsector\"` 与 `"...\."` 均 `cmd_exit=0`，输出 `selected cpu=1 efficiency=1 load=0.000 P=6 E=8`；45 PASS / 0 FAIL；未启动游戏。

### 0.28 多核批次商品并行 + 上游可选开关启用

- 多核：`MarketBatch.beginFrame` 在 `batchCommodityParallel=true` 时对全部 due markets 调用一次 `CommodityBatch.advanceMarkets`，在 worker 池内按市场串行推进商品（实际一次 754 市场批量任务，而非每市场一次 ForkJoin）；`Market.advance` 的 CommodityBatch 调用通过 `PRECOMPUTED` 身份表跳过已预推进市场。
- 语义：所有 due markets 的商品循环在各自 `market.advance` 之前完成；这是有意的调度顺序变化，需要实机 A/B。
- 单一源新增 `batchCommodityParallel=true`；marker/配置同步；44→45 PASS（新增 empty market batch 测试）。
- 上游可选开关：`campaign-reach-economy-cache`、`campaign-fleet-broadphase`、`campaign-pattern-cache`、`render-sprite-batch`、`render-engine-flame-batch` 全部设为 true。离线探针：render 两项 APPLIED（Sprite/G）；campaign reach/fleet 在离线探针中 SKIPPED_STRUCTURAL，pattern-cache 依赖的 `com/fs/graphics/A/Object` 未在探针中加载，需实机日志确认是否最终 APPLIED；均为上游 fail-open，不阻断启动。
- live 已应用 `2781F80F…`；当前无 Java 进程；未启动游戏。

### 0.27 单一源配置（自有 converter/agent/helper）

- 新增唯一手工维护源 `config/galaxy-kernel.properties`：profile/marketDivisor/parallelThreads/maxWorkers/minParallelItems/marketCommodityParallel/starSystemSchedule/marketEventCache。
- 构建把该文件生成进 jar 的 `perf/galaxy/optimization.properties` 与 Mod config；转换器 marker 由同一配置生成；`GalaxySettings` 统一读取：系统属性 `-Dstarsector.galaxy.<key>` > 生成资源 > marker 回退。
- `MarketBatch` 删除自带 marker 解析；`CommodityBatch` 删除硬编码 256；`GalaxyParallel` 读取 maxWorkers/parallelThreads；`GalaxyJarConverter` 默认 profile 与 marker 全部读配置。
- 新增 `GalaxySettingsTest`，验证默认配置 profile=all、marketDivisor=4、minParallelItems=256、maxWorkers=8；44 PASS / 0 FAIL。
- live 已应用 `117760D4…`，marker 包含完整配置；未启动游戏。
- 范围说明：上游 Combat Turbo 的 `combat_turbo.properties`、启动器亲和策略/堆参数仍在各自子系统，尚未并入此配置源。

### 0.26 商品并行阈值 128→256 安全线

- 线上 0.23/0.25 验证：2587 个 Market、258700 个 CommodityOnMarket，平均正好 100/市场；阈值 128 已使全部当前市场走串行，ForkJoin 线程不再启动。
- 默认阈值提高到 256，只影响商品数 ≥256 的极端 MOD 市场；当前游戏不会产生额外变化；`-Dstarsector.galaxy.minParallelItems=N` 可覆盖。
- 值更新：阈值测试 100/128 串行、256/512 可并行；43 PASS；未启动游戏。

### 0.25 代码质量/性能收尾、主线程亲和启动器与崩溃定位

- 崩溃定位：`startEncounterInvolvingPlayerFleet` 的 NPE 来自 `com.fs.starfarer.D.class.null` 的 `MusicPlayerPluginImpl.getMusicSetIdForCampaignStateToken` 返回了不存在的 music set；`SpecStore` 返回 null 的 `loading.specs.b`（music set spec）。栈内没有 `perf.galaxy.*`；baseline 也出现过同类 NPE。候选冲突：ArmaArmatura 的 `armaa.jar` 内置旧 `MusicPlayerPluginImpl`（hash 与核心不同）且 rules.csv 使用 `music_encounter_mysterious`；MagicBounty/LunaLib 的报错为伴生 MOD 数据问题。未改第三方 MOD。
- 性能：`CommodityBatch.getEMod` 在 flatMods 为空时直接返回 null；`CommodityOnMarketPatcher` 替换 `getModValueForQuantity`/`getQuantityForModValue` 中两处 `getFlatMods().get("eMod")` 为辅助调用。依据 0.23 JFR `HashMap.getNode` 25.78%、其中 334 样本由 `reapplyEventMod` 调用链产生。
- 启动器：新增 `launcher/GalaxyKernelLauncher.cs`，csc 构建 console/silent 两个 exe；按 SMT 线程数识别 P-core（i7-13700H: P=6/E=8），测量 350ms 每核负载后选最低负载 P-core；启动 JVM 后轮询 `jcmd Thread.print` 找 Java main 线程并用 `SetThreadAffinityMask` 绑定；`Miko_Rouge.bat`/`Launch_Silently.bat` 接入并保留旧 java 回退，安装器复制 exe 到游戏根。
- 质量：自有源码无 >500 行文件、无 TODO/FIXME；43 PASS / 0 FAIL；all check 通过；live class load probe 与 ScheduleProbe 通过；live JAR 已更新为 `06EBCDD8…`（profile=all）。本轮未启动游戏。

### 0.24 线上 A/B：阈值 128 生效

- 0.23 已写入 live（`65C4B7DD…`）与游戏 Mod（agent 1078982）；重启实机验证（PID 28792，用户进入战役）：2587 个 Market、258700 个 CommodityOnMarket；`Thread.print` 无 GalaxyParallel worker 线程。
- 60s JFR（`online-023.jfr`）：`HashMap.getNode` 25.78%、`ArrayList.indexOfRange` 2.41%、`CampaignEngine.advance` 2.17%、`Phaser.internalAwaitAdvance` 1.63%、`CommodityBatch.advanceList` 1.26%；`ForkJoinPool.deactivate` 与 `CommodityOnMarket.reapplyEventMod` 退出前 20；前轮分别为 9.17%/2.59%。用户反馈游戏提升巨大。
- 当前实机日志无 `VerifyError`/`ClassFormatError`/`NoClassDefFoundError`/`ExceptionInInitializerError`；有 LunaSettings 缺 IndEvo/CaptainsLog、magicBounty 资源缺失等无关 MOD 错误。
- 下一热点：`HashMap.getNode` 25.78%，优先分析 Memory/EntityLookup/FactionManager 调用链。

### 0.23 线上 JFR 后调整商品并行阈值

- 线上战役验证（A749 live）：3017 个 Market、301700 个 CommodityOnMarket，平均约 100 商品/市场；原阈值 8 使每市场都触发 `GalaxyParallel.forEach`。JFR 60s：`ForkJoinPool.deactivate` 9.17%、`reapplyEventMod` 2.59%。
- `CommodityBatch` 默认阈值从 8 调至 128；支持 `-Dstarsector.galaxy.minParallelItems=N` 覆盖；新增 JFR 阈值测试，43 PASS / 0 FAIL；转换器 all check 通过。
- 0.23 已于用户退出后写入 live 与游戏 Mod；重启 A/B 见 0.24。

## 0.43 最终状态

- live：3659ABF0D34A2E0812EADCD59E848E7F336951782D28B8FB09D3B6A377438432
- agent：9898DDACF3EA9AFF582EBA049D520FB4B02419FDE31B3377C92814A303B7B544
- 92 PASS；CompactStatMap agent 离线反射验证 latMods=perf.galaxy.stat.CompactStatModMap；未启动游戏。

## 0.44 最终状态

- live：50BB84A9B3A3F5C34A75C43A20B26264D9000431F16B06FB7D43091E302ED170
- agent：C85C89210286C517AC362C85D030F8ECCE72F0A870A2005C323340D3E6B82A8C
- 93 PASS；离线 agent 验证 MutableStat 实现 CompactStatMapOwner+StatMutationBridge，modifyFlat 后 GEN=0→1；未启动游戏。

## 0.45 最终状态

- live：50BB84A9B3A3F5C34A75C43A20B26264D9000431F16B06FB7D43091E302ED170
- agent：DE6EC79EFA49F746BA701134ED4C927A8BC10CF0E9743701DB41572EFE26B891
- 94 PASS；FleetData 成员版本桥已并入；未启动游戏。

## 0.46 最终状态

- live：1ED5E1ABD0B770855372BE5B88A82EC99A459EBDF135DA47AAC4A705F79DC53F
- agent：25439309A1E5787448ABD2E75EE9FCD1AF62856C503C972B4B324B8D6F91306E
- 99 PASS；Fleet 缓存核心已并入；StrengthBridge 暂无调用方；未启动游戏。

## 0.48 最终状态

- live：663A2D445305995563A744A2751115FD83D4914B2207562DF450095C37956489
- agent：71BED8BF4B247FB1339C1677A59DAF500292AABFE22C6A4BAC5D19F70FE250E6
- 115 PASS / 0 FAIL；原始 JAR requiredOk=5/5、runtimeHelpers=101；未启动游戏。

## 0.60 / 0.50 人话版历史（2026-12-21 自 CHANGELOG-HUMAN 精简归档，仅作历史）

- 0.60（开发期记录）：目标为 CPU 有效占用 80–90%、星域/战斗统一并行底座、旧存档必须可读、92 启用 Mod 全量兼容验收、回调/GL/存档/UI 主线程；自动生成 Miko 参数（缺 vmparams 才失败）、启动器 `.new` helper 自动替换、内置 bundled 预置包、选择式卸载、UI 4K/DPI 重设计；Mikohime 许可 NOASSERTION 公开再分发前必须复核。
- 0.50.5：修复没装 PowerShell 7 时一键安装报「系统找不到指定的文件」，改用 Windows 自带 PowerShell 优先。
- 0.50.4：修复游戏根直接运行控制台时覆盖自身失败——同版本跳过，新版本暂存 `.new` 后继续。
- 0.50.3：修复 Mod 配置页按钮遮挡兼容性卡片、详情描述过长省略；保留 0.50.2 功能。
- 0.50.2：按钮悬停/下沉回弹/点击涟漪；多层玻璃界面；Mod 页左右分栏（Mod 列表 + 完整详情/兼容性）。
- 0.50.1：DPI 清晰渲染、无边框四边四角缩放、Consolas+微软雅黑、Tokyo Night 配色。
- 0.50.0：终端风格可视化控制台；首页选目录/一键安装/更新/卸载/启动/优先启动；组件工坊（FR/Hypernova/Miko+JDK28/VramOptimizer，进度/取消/重试）；Mod 管理器与预设；17 项游戏设置与按键 JSON（diff/备份/回滚）；备份与回滚页；当时默认稳定档不拉满。
- 0.49.1：撤回 0.49 过于激进默认并行；修复 `CampaignFleet.updateCounts` VerifyError。


## 技术 CHANGELOG 历史（0.49–0.61，2026-12-21 自 docs/CHANGELOG.md 归档；原文未改）

### 0.60 版本显示 / UI 重设计与 4K / 工具修复（待发布，未实机验收）

- **引擎版本单一源**：新增 `config/engine-version.txt` = `0.60.0`（`core/EngineVersion.cs`）：`Packaged` 读 `<PackageRoot>/config|mod/galaxy-kernel/engine-version.txt`，`Installed` 读 `<GameRoot>/mods/galaxy-kernel/engine-version.txt`；窗口标题/头部/总览 `statusLine` 显示「最新 0.60.0 / 已安装版本 / 未安装或旧版 → 点击一键安装/修复更新」（`ConsoleShell.cs:46,141,317`；`ConsoleShell.Pages.cs:20-34`）。总览不再显示发布包目录（包目录只在环境检查日志出现，`Actions.cs:68-81`）。`PathOptions.FindPackageRoot` 支持 `dist` 上一级包根（`PathOptions.cs:65-80`）；`build.ps1:75-77` 把版本文件同步到 `mod/galaxy-kernel/engine-version.txt`；安装器后置校验要求 `mods/galaxy-kernel/engine-version.txt`（`Install-GalaxyKernel.ps1:255-262`）。
- **UI 重设计 / 4K / 性能（维护者 报告，本审计未运行 UI）**：`AutoScaleDimensions=96` + `AutoScaleMode=Dpi`，默认窗口按 `GetDpi` 缩放（`ConsoleShell.cs:44-45,198-199`）；头部/侧栏/日志/内容双缓冲（`ConsoleBufferedPanel.cs:11`、`ConsoleShell.cs:56-57,165,177`）；总览玻璃卡片与流式按钮、两列响应式 `BuildHintCard`（`Pages.cs:20-55`）、页面淡入（`ConsoleFadeOverlay.cs`/`fadeTimer`）、彩色日志（`ConsoleLogView.cs`）、头部 60fps 脉冲 + 小区域 `Invalidate`（`ConsoleShell.cs:208-221,236-253`）、静态背景 Bitmap 缓存（`headerCache`/`sideCache`）、失活暂停 `uiTimer`（`Activated`/`Deactivate`，`:64-65`）。实测 2560x1440 全屏无重叠；本机 20 逻辑核 UI 空闲总 CPU 约 1.76% → 约 0.16%（曾测 30fps 约 0.06%，保留 60fps）；**真实 3840x2160 未验**。
- **工具修复**：环境检查扩为 7 项只读（游戏核心/Java/Miko/mods enabled/安装器/Live JAR state/包版本，`Actions.cs:68-81`）；`CheckUpdates` 逐组件 `try/catch` 记录失败，不因单个组件中断（`Settings.cs:124-141`）；`ChooseGameRoot` 保存指针失败只 Warn 不崩溃（`Actions.cs:136`）；启动器替换 helper 4h 超时后写 `timed out waiting for <dst>` 日志（`Install:102`，仅 helper 存活时）；此前 12:21–12:31 的 `OperationLock`、`WritePerformance` 回滚、`BackupStore` SHA256 校验、`RestoreJarBackup` 超时抛错、`GameRunning` 进程路径、Mod 保存保留未注册旧 ID、`GameConfig` 字段校验与 g/m、JDK 28 校验+旧 JDK 备份、`EnsureAgent` 全 Miko、`EnsureEnabledMod` JSON 解析保持。
- **文档数字口径**：隔离验收最近一次（上一轮）22/22 PASS、Java 测试 120 PASS、UI smoke=0；**本轮 UI/版本/动画改动后的运行结果待更新，不写成已通过**；真实 3840x2160、wave4 实机、旧存档、92 Mod、真实游戏 GUI 仍未验证；Mikohime 许可 `NOASSERTION` 仍未解决。

### 0.60 并行度量日志 / Wave4 BVH 认证 / 安装确定性与工具加固（待发布，未构建未发布）

- **新配置键（`config/galaxy-kernel.properties`）**：`parallelMetrics=true`（`PerfRuntime` 每 5s 把 `metricsSummary()` 追加到 `logs/galaxy-parallel-metrics.log` 并重置窗口计数，`PerfRuntime.java:29-31,146-168`）；`wave4BvhCertified=true`（Wave4 BVH 安全开关；false 时 `GalaxyBvhGuard` 不认证，Wave4 保持门控不并行）。
- **Wave4 BVH 守卫**（`agentsrc/io/combatturbo/agent/GalaxyBvhGuard.java`，12:28）：读取 live JAR `perf/galaxy/converter.info` 的 `collisionGridBvh=true` 且 `perf.galaxy.combat.CollisionGridBvh` 存在时，反射把 `Wave4Ai.REQUIRED` 的 `collision-grid` 替换为 `galaxy-bvh-ai-readonly` 并 `TurboRuntime.report(..., APPLIED)`；**不伪造 `collision-grid`**；关闭/不满足时不认证。维护者 报告 probe：`REQUIRED` 已替换、`NEW_GUARD=APPLIED`（未实机，本审计未复跑）。
- **PerfRuntime 扩展**：`forEach(count,minItems,chunkHint,action)`、`forEachCatching`、`isWorkerThread`；`MIN_CHUNK=1`、`MAX_CHUNK=256`；`GalaxyParallelTest` 断言 `chunkSize(37,18)==1`、`chunkSize(1000,18)<=256`；维护者 报告 BVH 并发只读查询测试 **120 PASS**（`test/perf/galaxy/test/CollisionGridBvhTest.java`）。
- **确定性/验收**：`GalaxyJarConverter` 固定 ZIP entry time `1609459200000L`（`:46,526`），重复安装 `patchedHashChanged=False`；最新隔离验收报告 本地验证记录（12:24）**22 PASS / 0 FAIL**（原 16 项 + G1 Miko 回退、H1 staged replace、U1–U3 选择式卸载、J1 内置组件；脚本 hash 0AD0B4…/2ABB17…；本审计未复跑）。
- **工具加固（12:21–12:31 并发改动，只读核对）**：`OperationLock` 接入控制台安装/卸载/烘焙（`ConsoleShell.Actions.cs:46`、`Uninstall.cs:62`、`Bake.cs:38`）；`WritePerformance` 失败回滚（`GameConfig.cs:70-106`）；`BackupStore` 恢复前全量 SHA256 校验且不修改 live；`RestoreJarBackup` 超时抛错；`GameRunning` 改为按游戏根进程路径（MainModule 前缀）+窗口标题兜底；Mod 保存保留未注册旧 ID；`GameConfig` 屏幕/内存字段校验与 g/m 单位；`ComponentManager`：JDK 安装先 `VerifyJava28` 校验 28、旧 JDK 备份并在失败时恢复（`:293-330`），`EnsureAgent` 处理全部 `Miko_*.txt`，`EnsureEnabledMod` 改用 `EnabledModsStore` JSON；FR/Hypernova/Vram/Mikohime 内置优先流程见 `docs/BAKING.md`。
- **仍未证**：wave4 实机、旧存档加载、92 Mod 全量回归、真实游戏 GUI 操作；Mikohime 预置包许可 `NOASSERTION` 未解决（公开再分发前必须复核）；0.60 有效占用/帧时间基线无实测数据。

### 0.60 文档/指标/兼容审计更新（2026-12-20，未发布、未构建）

- 口径同步（以 维护者 2026-12-20 工作项为准）：重负载有效占用 ≥80–90% 硬目标，空闲允许降载不空转；星域+战斗统一并行底座为目标；AI 语义不要求与 0.50.5/官方逐帧等价；旧存档**必须可加载**（增改存档数据前先备份可回滚）；Mod 兼容=官方 API+当前 92 启用 Mod 全量硬验收，回调/GL/存档/UI 主线程；P0+P1 必交、P2 按实测选做；默认自动开启、高级菜单可调可回退；时间分片按收益实验、默认谨慎可回退。
- 新增 0.60 指标口径（有效占用/worker 有效工作占比/帧时间 P50·P95·P99/空闲降载定义与基线步骤，当前**无实测数据**）、0.60 兼容矩阵（92 项只读静态兼容矩阵，0/92 实机验收）。
- 新增只读审计脚本：`tools/audit/analyze-baseline.mjs`（自测 10 项 PASS）、`tools/audit/mod-compat-matrix.mjs`（自测 6 项 PASS；92/92 解析，hash `4c815dd88fc7006d`）。