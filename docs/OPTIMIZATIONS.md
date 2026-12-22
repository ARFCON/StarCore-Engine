# 已实现优化详解

> Stale: 2026-12-21 已复核 ｜ 0.60 状态以 [OPTIMIZATION-INDEX.md](OPTIMIZATION-INDEX.md)、[TESTING.md](TESTING.md)、0.60 指标口径（历史记录） 为准
> 单一源入口：[INDEX.md](../INDEX.md)

本文件按优化项记录目标、做法、开关、验证与回滚。设计边界见 [ARCHITECTURE-V2.md](ARCHITECTURE-V2.md)，钩子描述符见 [HOOKS.md](HOOKS.md)，测试明细见 [TESTING.md](TESTING.md)，硬限制见 [LIMITATIONS.md](LIMITATIONS.md)。

## 1. BaseLocation ID 索引

**目标**：旧 JFR（`emodstate-20261206-211736`，Thread-3，3302 样本）显示 `BaseLocation.getEntityById` 27.41% inclusive、`HashMap.getNode` 20.29% self、`StringLatin1.toLowerCase` 5.88% self；主因是 ID 查询反复扫描实体并做 `toLowerCase`。

**做法**：

- [LocationEntityMap](../src/perf/galaxy/index/LocationEntityMap.java) 继承 `HashMap`，放入 `BaseLocation.idToEntity`，额外维护折叠索引和身份成员集；重复键/冲突时标记 degraded。
- [EntityLookup](../src/perf/galaxy/index/EntityLookup.java) 负责构建、增删 hooks、快路径查询与降级扫描；健康 map 的精确命中只做一次 `get`。
- [LocationIndexPatcher](../src/perf/galaxy/agent/LocationIndexPatcher.java) 替换 `getEntityById`/`rebuildIDToEntityMap`，在 `addObjectReal`/`removeObjectReal` 后挂钩子，移除 `advance` 开头的 `idToEntity` 清空。
- 旧的 `perf.EntityLookupCache` / `perf.EntityIdAliases` 留在游戏 jar 中但不再被新路径调用。

**开关**：`-Dstarsector.galaxy.index=true`；`-Dstarsector.galaxy.index.shadow=true` 可并行跑参考扫描并写失配日志。

**验证**：`LocationIndexPatcherTest` 5 项；离线行为测试覆盖 exact/folded、增量 add、remove、降级回退、5,000 次随机增删查 shadow 0 mismatch，标记 `INDEX_BEHAVIOR_OK`、`INDEX_SHADOW_OK`。

**限制/回滚**：直接改写 `objects` 字段或绕过 hooks 会绕过索引；shadow 仅用于验证，默认关闭。异常时去掉 index 相关属性，保持原引擎路径。

## 2. BaseLocation.getEntitiesWithTag 帧级缓存

**目标**：旧 JFR 中 `getEntitiesWithTag` 占 4.58% inclusive（主要来自 No101_DerelictFleetManager 的全星系扫描）。

**做法**：

- [TagIndex](../src/perf/galaxy/index/TagIndex.java) 按 `location + tag` 缓存查询结果，返回独立副本。
- `CampaignEngine.advance` 入口由 [StarSystemIndexPatcher](../src/perf/galaxy/agent/StarSystemIndexPatcher.java) 注入 `beginFrame()` 清空全部帧缓存；`BaseLocation` 增删对象时失效该 location。
- [LocationIndexPatcher](../src/perf/galaxy/agent/LocationIndexPatcher.java) 整体替换 `getEntitiesWithTag`。

**开关**：随 `-Dstarsector.galaxy.index=true`；`-Dstarsector.galaxy.index.shadow=true` 时每次与实时 `hasTag` 扫描对照并写失配日志。

**验证**：行为测试覆盖 tag 顺序/内容、独立返回列表、remove 后失效、shadow 0 mismatch，标记 `TAG_SHADOW_OK`。

**限制/回滚**：缓存只在帧内有效；同帧内不挂钩 tag 变更，因为 JDK28 下无法用 agent 改写 `BaseCampaignEntity`（见 [LIMITATIONS.md](LIMITATIONS.md)）。如果绕过 hooks 修改实体，需到下一帧生效；shadow 可发现失配。

## 3. CampaignEngine 全局 idToEntity 增量镜像

**目标**：`CampaignEngine.idToEntity` 原本只在首次需要时重建一次，之后动态生成的实体不在 map 中，`getEntityById` 每次 miss 都回退遍历全部星系（旧 JFR 中 `CampaignEngine.getEntityById` 27.65% inclusive、`BaseLocation.getEntityById` 27.41% inclusive）。

**做法**：

- [CampaignEntityIdMap](../src/perf/galaxy/index/CampaignEntityIdMap.java) 在 BaseLocation 增删实体时把 ID 同步到 `CampaignEngine.idToEntity`；同 ID 替换和移除时避免误删其他对象。
- 通过反射读取 `CampaignEngine.instance` 静态字段，**不调用** `CampaignEngine.getInstance()`；后者在实例为空时会懒构造 CampaignEngine 并调用 `Global.setSector`。
- 仅在 `instance` 非空且 `idToEntity` 非空时更新；不改变 CampaignEngine 原有的首次构建与 fallback。
- 同一 CampaignEngine 补丁把 `getEntityById` 的两处 `getAllEntities().contains` membership 检查替换为 `EntityLookup.containsInLocation`（`BaseLocation.getObjects().contains`，O(1)）；不改变查找遍历与 fallback。

**开关**：随 `-Dstarsector.galaxy.index=true`。

**验证**：`CampaignEntityIdMapTest` 2 项；游戏验证开关下的 `CampaignEntityIdMapBehaviorMain` 验证 patched BaseLocation hooks 能同步 map，并验证空实例不会被懒构造，标记 `CAMPAIGN_ID_MAP_BEHAVIOR_OK`。

**限制/回滚**：直接写 `ObjectRepository` 或绕过 BaseLocation hooks 的实体不会进入增量镜像，仍依赖原 fallback；如果 hooks 行为异常，关闭 index 即回退。

## 4. CampaignEngine.getStarSystem 名称索引

**目标**：原方法每次线性遍历全部星系并逐项 `toLowerCase`。

**做法**：

- [StarSystemIndex](../src/perf/galaxy/index/StarSystemIndex.java) 缓存规范化 ID/名称到星系的映射（首项优先；optional unique id 优先于 base name）。
- [StarSystemIndexPatcher](../src/perf/galaxy/agent/StarSystemIndexPatcher.java) 替换 `CampaignEngine.getStarSystem`，在 `createStarSystem`/`removeStarSystem` 与 `StarSystem.setBaseName`/`setOptionalUniqueId` 入口失效缓存。
- 静态缓存按列表身份/大小重建；shadow 模式与线性参考扫描对照。

**开关**：`-Dstarsector.galaxy.index=true` 与 `-Dstarsector.galaxy.index.shadow=true`。

**验证**：`StarSystemIndexTest` 4 项、`StarSystemIndexPatcherTest` 2 项、agent index 冒烟加载；`StarSystemIndexBehaviorMain` 直接运行 patched `CampaignEngine.getStarSystem`，验证 base name/optional id/首项优先/null，标记 `STAR_SYSTEM_BEHAVIOR_OK` 且 shadow 0 mismatch。

**限制/回滚**：`getStarSystem` 查询已有方法级行为测试；`createStarSystem`/`removeStarSystem`/`setBaseName`/`setOptionalUniqueId` 的失效钩子仍只有结构/冒烟；绕过 setter 的改名路径或直接改 `starSystems` 列表不会触发失效。正式启用前仍需授权后的游戏内验证。

## 5. CommodityOnMarket.reapplyEventMod eMod 快路径

**目标**：旧 JFR 中 `reapplyEventMod` 11.31% inclusive，约 390/3449 样本落在重复的 `HashMap.containsKey("eMod")`/`getNode`。

**做法**：

- [CommodityOnMarketPatcher](../src/perf/galaxy/agent/CommodityOnMarketPatcher.java) 只保留首次 `containsKey("eMod")` 探测；后续改为读取已有的 `perfHasEMod` 缓存。
- 在添加 eMod 后显式写 `true`，在取消或无 eMod 分支显式写 `false`，删除末尾再次查询 `containsKey` 的代码。
- 依赖现有 `perfEModChecked`/`perfHasEMod` 字段与“eMod 只由本方法维护”的假设。

**开关**：`-Dstarsector.galaxy.fastpath=true`。

**验证**：`CommodityOnMarketPatcherTest` 验证结构；`CommodityEventModBehaviorMain` 在真实 patched 类上验证 eMod 存在且交易修正为 0 时的清理路径，标记 `COMMODITY_BEHAVIOR_OK`；`AGENT_FASTPATH_SMOKE_OK`。

**限制/回滚**：非零交易修正的修改分支尚无行为测试；不参与 index.shadow。游戏内如出现商品状态异常，关闭 `starsector.galaxy.fastpath` 复测。

## 6. Economy.advance 市场帧分批调度

**目标**：旧 JFR 中 `Market.advance` 7.84% self、23.31% inclusive；商品循环回边占 176/3449 样本。用户允许改变更新节奏，因此实现可选的分帧推进。

**做法**：

- [MarketBatch](../src/perf/galaxy/schedule/MarketBatch.java)：按 market 身份分相，每 N 帧推进一次；通过累计总量差（`totalAmount - lastTotals[phase]`）传入每个市场应得的累计时间，模拟时间总量保持连续。
- [MarketSchedulePatcher](../src/perf/galaxy/agent/MarketSchedulePatcher.java)：把 `Economy.advance` 的市场循环接入 `MarketBatch.beginFrame`/`amountForFrame`，并把 `getMarketsCopy()` 改为 `getMarkets()`；divisor=1 时由 MarketBatch 返回拷贝，保持原行为。
- 代码在 divisor=1 时等价于原逐帧逻辑；当前单一源 config 默认 `marketDivisor=4`（0.60 可回退为 1），见 FLAGS。

**开关**：旧 agent 键 `-Dstarsector.galaxy.schedule=true`；单一源 `marketDivisor=1..16`（当前 config 为 4，1 回退原逻辑）。

**验证**：`MarketSchedulePatcherTest` 验证补丁结构；`MarketBatchBehaviorMain`（divisor=4）验证分相、到期列表顺序、累计时间量、每个市场更新次数；`MarketBatchDefaultTest` 验证 divisor=1 透传；agent 冒烟标记 `AGENT_SCHEDULE_SMOKE_OK`、行为标记 `MARKET_BATCH_BEHAVIOR_OK`。

**限制/回滚**：改变市场更新节奏，不走 shadow；尚未在游戏内验证市场/事件/插件对较大 dt 的行为。异常时关闭 `starsector.galaxy.schedule` 或令 `marketDivisor=1`。

## 7. 基础原语与工具

- [DueQueue](../src/perf/galaxy/schedule/DueQueue.java)：到期队列；8 项单测含 50,000 次随机差分。
- [ShadowLog](../src/perf/galaxy/diag/ShadowLog.java)：影子失配文件日志，限制 stderr/文件行数，异常吞掉。
- [JfrHotspots.java](../tools/JfrHotspots.java)：JDK28 JFR CPU 热点分析器；已在旧 capture 上验证。
- [Check-ShadowLogs.ps1](../scripts/Check-ShadowLogs.ps1)：运行时日志/失配审计。

## 8. Market.advance 商品循环白名单并行

**目标**：将 `Market.advance` 的四个 stat advance + `reapplyEventMod` 循环按白名单放到有界 worker 池，缩短 `reapplyEventMod` 热点。

**做法**：`MarketCommodityPatcher` 把 `Market.advance` 的 for-each 商品循环整体替换为 `CommodityBatch.advanceCommodities(market, days)`；列表全部为精确 `CommodityOnMarket` 类时不再受 256 商品数门槛限制（2+ 商品即用 worker；`advanceMarkets` 将到期白名单市场的全部商品展平为并行批次）；调用 `GalaxyParallel.forEach`，否则主线程串行；阈值可用 `-Dstarsector.galaxy.minParallelItems=N` 覆盖；每个 worker 只写该商品自身的四个 `MutableStatWithTempMods` 和 eMod 状态，无共享写入，阶段屏障由 `ForkJoinPool.invoke` 保证。

**开关**：`profile=all` / `marketCommodityParallel=true` 已在单一源配置中；源码已并入，0.60 待实机与指标验收（历史 all 转换器验证不等于 0.60 通过）。

**验证**：`MarketCommodityPatcherTest`（结构）；`CommodityBatchTest`（非白名单/小列表串行回退、四个 stat 与 reapply 调用次数）；`GalaxyParallelTest`（自动核数与结果一致性）；总共 38 PASS / 0 FAIL。用补丁后的 Market 临时 JAR 加载验证：上游 Combat Turbo 的 `MarketFastpathPatch` 仍为 `APPLIED`。

**限制/回滚**：仅精确 `CommodityOnMarket` 可并行，MOD 子类自动串行；线上 JFR 显示 3017 个市场约 30.2 万个 CommodityOnMarket（平均约 100/市场），原阈值 8 使每市场触发一次 ForkJoin，`ForkJoinPool.deactivate` 9.17% 高于 `reapplyEventMod` 2.59%；2026-12-19 将阈值改为 128，线上 A/B 确认 ForkJoin 热点消失；0.26 将默认阈值继续提高到 256（当前实测 2587 个市场 × 约 100 商品，全部已在 128 以下，故对当前存档无额外行为变化）。若并发或兼容异常，回退主线程/不启用该 patcher。

## 9. CampaignEngine.advance 星系 60 槽到期调度

**目标**：正常路径不再每帧遍历全部 `starSystems`，只推进按原 `frame % 60` 规则到期的星系。

**做法**：`StarSystemSchedulePatcher` 将 `CampaignEngine.advance` 正常分支中的 `for (starSystems)` 循环替换为 `perf.galaxy.schedule.StarSystemSchedule.advance(engine, f2, new_)`；槽位 `i` 仍满足 `(i+1) % 60 == frame % 60`，`startIndex(frame)` 从对应槽开始每次步进 60；当前星系跳过，之后仍由原代码推进；助手用反射读取 `frame`/`starSystems`，用 `WeakHashMap` 记录上一帧 due 与 current 清理 `activeThisFrame`。`BaseLocationBridgePatcher` 给 BaseLocation 添加 `perfAdvanceEvenIfPaused`/`perfAdvance` 桥方法，助手改用 `MethodHandle.invokeExact`，不再逐星系反射调用/装箱。

**开关**：仅 `profile=all` 默认启用；`starSystemSchedule=true` 写入 marker。

**验证**：`StarSystemSchedulePatcherTest`（CampaignEngine 结构）；`StarSystemScheduleTest`（槽位公式）；`BaseLocationBridgePatcherTest`（桥方法）；收编入 `converter all`；42 PASS / 0 FAIL。离线用 all 补丁 JAR + 游戏 flags 运行 `ScheduleProbe`：`SCHEDULE_INIT_OK`（MethodHandle 桥初始化成功）；未启动游戏。

**限制/回滚**：只减少扫描，不改推进频率；未在完整生涯中验证 `activeThisFrame` 全语义；MOD 脚本/GL 仍主线程；如异常可退回 aggressive/安全转换。

## 10. CommodityOnMarket.reapplyEventMod 输入缓存（market dirty）

## 11. 战斗碰撞网格 BVH（SSOptimizer 借鉴）

**做法**：转换器改写 `com/fs/starfarer/combat/E/G`（混淆后 CollisionGridQuery）的 `addObject/removeObject/getCheckIterator`，把均匀网格查询替换为 SSOptimizer（MIT）的懒构建扁平 BVH；保留幽灵条目/重复注册语义；helper 类注入游戏 JAR；配置 `collisionGridBvh=true`（safe 档关闭）。

**验证**：`CollisionGridBvhTest`（查询/移除/重复注册/越界）；转换器对原始 JAR 临时副本 patch 成功，helper 注入、`E/G` 新增 `perfGalaxyBvh` 字段；`CONVERTER_ALL_CHECK_OK`。

**限制**：未启动游戏做实机战斗帧时间 A/B；与 Combat Turbo AI 并行/NaN 补丁共存需实机验证。

## 12. CommodityOnMarket.reapplyEventMod 输入缓存（market dirty）

**目标**：当商品组合贸易修正量与 `available` 已修改值都未变化时，跳过 eMod 的重新计算与写回。

**做法**：`CommodityDirtyPatcher` 在 `CommodityOnMarketPatcher` 之后运行，为 CommodityOnMarket 增加 transient 字段 `perfCacheQty` / `perfCacheAvailable` / `perfCacheValid`；在已计算 `getCombinedTradeModQuantity()` 后插入 guard，输入一致则直接返回；否则将 valid 置 false 并执行原逻辑；在原方法最终 return 前写回 cache。只由 all profile 启用。

**验证**：`CommodityDirtyPatcherTest`（字段/结构）；在原始 JAR 副本 all 检查 `PATCH_OK` 并成功加载 `CommodityOnMarket`；live all 应用并启动 45 秒存活、无新类/栈帧/NPE/初始化错误；总计 41 PASS / 0 FAIL。

**限制/回滚**：缓存基于 combined trade quantity 与 available 总值；外部直接改 eMod 而总值不变等非常规路径可能不触发重算；尚未在真实市场帧验证缓存命中率与收益；异常可退回 aggressive 或 safe。