# 并行设计（0.60 统一底座 → 0.61 现状）

> Stale: 2026-12-21 已复核（含 0.61 交接） ｜ 0.60 线程契约保留；0.61 按 D4 放宽 Mod 回调可进 worker，实际接线见 0.61 交接与重写计划（历史记录）；未实机项不写成已验证
> 单一源入口：[INDEX.md](../INDEX.md)

本文是 0.60 并行设计与线程契约的唯一真源；星域层候选/批次设计见 0.60 星域并行设计（历史记录）。指标定义见 0.60 指标口径（历史记录），92 Mod 兼容矩阵见 0.60 兼容矩阵（历史记录），测试记录见 [TESTING.md](TESTING.md)，限制见 [LIMITATIONS.md](LIMITATIONS.md)。

## 1. 0.60 已确认口径（维护者 2026-12-20）

- 重负载**有效占用 ≥80–90% 为硬目标**；空闲允许降载、不空转；冲突时**有效占用优先**，帧时间允许小幅波动。
- **星域 + 战斗共用统一并行底座**；Intel/AMD 与不同核数自动适配。
- AI 语义**不再要求**与 0.50.5/官方逐帧等价；可改 AI 逻辑，但玩法需合理、无明显退化。
- 旧存档**必须可加载**；允许增改存档数据，但必须先备份可回滚。
- Mod 兼容 = 官方 API + 当前 **92 个启用 Mod 全量硬验收**；Mod 回调/GL/存档/UI 必须在主线程。
- P0 + P1 必交，P2 按实测选做；默认自动开启、高级菜单可调可回退；时间分片按收益实验、默认谨慎可回退。

## 2. 当前实现基线（2026-12-20 只读审计；不是 0.60 最终形态）

- **配置单一源**：`config/galaxy-kernel.properties`；当前 `profile=all`、`marketDivisor=4`、`parallelThreads=auto`、`maxWorkers=24`、`minParallelItems=256`、`parallelMetrics=true`、`wave4BvhCertified=true`、`marketCommodityParallel=true`、`batchCommodityParallel=true`、`starSystemSchedule=true`、`marketEventCache=true`；Combat Turbo `wave4-ai-parallel-loop=true` 及 12 项守卫默认开启，`patch.collision-grid.enabled=false`（由 BVH 接管）。
- **星域池（PerfRuntime，2026-12-20 16:50 核对）**：`PerfRuntime` 以 **main-helping worker pool** 承载（worker 阻塞队列挂起；主线程承担最后一块 chunk；静态 CallState + ChunkTask 对象池；**不再用 ForkJoinPool**）；`autoWorkers(logical) = max(1, min(maxWorkers=24, logical - 1))`（`RESERVED_CORES=1`）；`parallelThreads` 显式值 clamp 到 `1..maxWorkers`；`GalaxyParallelTest` 断言 20→19、12→11、8→7、4→3、3→2、1→1、64→24；`forEachCatching` 最小 chunk 目标 `workers*2`，`forEach`/`chunkSize` 目标 `workers*4`、clamp 1..256、单块覆盖全部时二分。
- **策略更新**：0.61 起 `RESERVED_CORES=1`（保留 1 核、上限 24；20→19 worker）；0.60 的 `logical-2`/保留 2 与历史“60% / 上限 8”均为过时记录。`CpuTopology` 的 P/E 与 AMD 权重仍未实现。
- **CPU 拓扑**：`CpuTopology` 解析 launcher 传入的 `-Dstarsector.galaxy.topology=logical=...,physical=...,p=...,e=...,amd=...`；`PerfRuntime.autoWorkers` 只使用 `logical`，Intel P/E 与 AMD 当前没有不同权重；AMD 6C12T 仅有受限/合成验证，无真机数据。
- **消费者**：`CommodityBatch`（精确 `CommodityOnMarket` 白名单；2026-12-20 起单市场/跨市场商品循环取消 `minParallelItems=256` 门槛，`advanceMarkets` 将到期白名单市场的全部商品展平为商品粒度批次调 PerfRuntime（2+ 商品即并行）并维护 `PRECOMPUTED` 标记）；`MarketBatch`（`divisor` 1..16、按 `identityHashCode % divisor` 分相、累计时间量 `totalAmount - lastTotals[phase]`）；`StarSystemSchedule`（见 §7）。
- **PerfRuntime API**：`forEach(count,minItems,action)`、`forEach(count,minItems,chunkHint,action)`、`forEachCatching`、`isWorkerThread`；`MIN_CHUNK=1`、`MAX_CHUNK=256`；0.61 增加静态 CallState 与 ChunkTask 池；`GalaxyParallelTest` 断言 `chunkSize(37,18)==1`、`chunkSize(1000,18)<=256`。
- **战斗池（Combat Turbo Wave 4）**：`agentsrc/io/combatturbo/agent/ai/CombatWorkerPool.java` 已替换为 `PerfRuntime` 适配器（保留上游 `run/tripped/close` 契约，使用 `forEachCatching` 收集首个异常并走上游串行回退）；最终 agent jar 已包含该适配器。wave4 在真实战斗中的加载/启用/性能仍未实机验证。
- **Wave4 BVH 认证（`wave4BvhCertified=true`，待发布）**：`GalaxyBvhGuard`（`agentsrc/io/combatturbo/agent/GalaxyBvhGuard.java`）在 `wave4BvhCertified=true`、live JAR `perf/galaxy/converter.info` 的 `collisionGridBvh=true` 且 `perf.galaxy.combat.CollisionGridBvh` 存在时，反射替换 `Wave4Ai.REQUIRED` 的 `collision-grid` 为 `galaxy-bvh-ai-readonly` 并报告 `APPLIED`；**不伪造 `collision-grid`**；开关 false/不满足时不认证，Wave4 保持门控（不并行）。维护者 报告 probe `REQUIRED` 已替换、`NEW_GUARD=APPLIED`；**wave4 实机仍未验证**（本地验证记录）。
- **指标采集**：`parallelMetrics=true`（默认）时 `PerfRuntime` 每 5s 写 `logs/galaxy-parallel-metrics.log` 并重置窗口计数；0.61 `BatchMetrics.maybeLog()` 在同一 `FrameBatch.commit()` 周期追加 `%` 口径阶段行并 reset；另有 `frame-probes.log`/`gc-probes.log`/`render-probes.log`/`hotspot-probes.log`/`manager-probes.log`（0.61 P0 探针）；`analyze-baseline.mjs` 已兼容 phase `effective=` 带/不带 `%`（自测 12 项）。正式 125% 旧存档/800 生涯战斗数据仍缺。
- **前端状态回退（遗留不一致）**：`GalaxyKernelModPlugin` 反射不到 `GalaxyParallel` 时仍按 `min(maxWorkers, logical-2)` 估算（`:114-120`）；0.61 实际为 `logical-1`（20→19），该兜底显示可能少 1，仅为反射失败兜底、不参与调度；待 维护者 对齐代码（文档无法改源码）。

## 3. 线程所有权模型（0.60 不变）

**0.61 更新**：D4 已允许 Mod 回调进入 worker；0.61 live 的 FrameBatch 已接管 People/Faction/Entity/Fleet（`aggressiveCampaignParallel` 开启时含 Mod 回调并行），`aggressiveScriptParallel` 因实机脚本列表列表竞争崩溃默认 false；Market/Economy 仍走旧两阶段。GL/UI/存档主线程边界保留。下列 §3 为 0.60 原始契约，仅作历史/边界参考。

### 主线程（唯一允许）

- 星域/战斗编排入口（`CampaignEngine.advance`、`StarSystem/BaseLocation.advance`、`Market.advance` 等）与它们调用的 MOD/插件/条件/工业/监听器回调、EveryFrameScript。
- 全部 Mod 回调、第三方监听器、UI、沙箱脚本、角色/舰队/势力/市场/存档共享状态写入。
- GL/渲染/着色器/音效/输入；存档读写与提交。

### Worker（只做白名单纯计算）

- 只处理按索引切分、互不共享写入的独立单元；不调用 Mod 子类/插件，不读写共享全局单例，不创建 GL 资源。
- 不长时间阻塞；daemon 线程；阶段结束由调用方 `invoke` 等待全部任务完成。

### 不做的并行

- 不把整个 `CampaignEngine.advance` 丢进池；不并行 EveryFrameScript、Mod 插件、实体 advance、GL/UI/存档。
- 不在 worker 直接提交跨单元共享的经济/市场/势力状态；不通过“碰巧不冲突”替代显式依赖/版本检查。

## 4. 自动分核策略（当前代码 vs 0.60 目标）

| 项 | 当前代码（2026-12-20） | 0.60 目标/状态 |
|---|---|---|
| worker 数 | `max(1, min(24, logical - 1))`（RESERVED_CORES=1）；`parallelThreads` 显式覆盖 clamp 1..24 | 0.61 已自适应当前核数（Intel/AMD 统一按 logical；P/E 权重未做）；上限 24 |
| 拓扑输入 | launcher 写入 `-Dstarsector.galaxy.topology`；`CpuTopology` 解析 | 保持；P/E 与 AMD 权重/策略尚未实现 |
| 最小任务量 | `minParallelItems=256`；跨市场调用门槛 1 由内部块化 | 按实测调优；时间分片/粒度按收益实验，可回退 |
| 任务切块 | `targetTasks=workers×4`，chunk 1..256，大任务二分 | `CommodityBatch` 单市场粒度常量 8 仍保留为调用参数；总体粒度按收益实验 |
| 空闲/降载 | 无动态缩池/空闲降载；池静态 | 空闲允许降载不空转（待实现/验证） |
| 统一池 | 星域 PerfRuntime + 战斗 `CombatWorkerPool` 适配器（无独立线程） | 代码已统一；wave4 需 GalaxyBvhGuard 认证，**实机未验证** |

## 5. 阶段化调度与顺序依赖

1. **主线程准备**：收集工作单元与只读输入；不把共享对象交给 worker 写。
2. **阶段屏障**：`PerfRuntime.forEach` 使用 `POOL.invoke` 等待本次任务完成；worker 只写各自独占结果。
3. **白名单/回退**：仅精确白名单对象并行（当前为精确 `CommodityOnMarket`；其他对象/子类/未知实现串行）。`CommodityBatch` 的 `PRECOMPUTED`、`MarketBatch` 的 `frame/totalAmount/lastTotals`、`StarSystemSchedule` 的 `STATES` 均为主线程假设的静态状态，不得从 worker 调用。
4. **错误处理**：`PerfRuntime.forEach` 不吞异常，阶段异常向上传播并中止该阶段；不在已部分写入后静默重跑。
5. **后续主线程**：MOD 回调、事件、GL、存档与跨对象命令按原顺序继续。
6. **依赖规则**：跨对象依赖（跨市场贸易/价格链、事件、工业、条件插件、舰队/势力状态）留在主线程；市场分帧与星系 60 槽调度改变输入/时序，必须做 92 Mod 全量回归（见 0.60 兼容矩阵）。

## 6. 市场/经济路线

### 6.1 商品白名单并行（已并入代码，仍需 0.60 验收）

- `MarketCommodityPatcher` 将 `Market.advance` 商品循环接入 `CommodityBatch.advanceCommodities`；`CommodityBatch` 仅对全部精确 `CommodityOnMarket` 且数量 ≥ `minParallelItems`（默认 256）的单市场走 `GalaxyParallel.forEach(size, GRANULARITY=8, ...)`；`MarketBatch.beginFrame` 在 `batchCommodityParallelEnabled` 时调用 `CommodityBatch.advanceMarkets(due, amount)` 跨市场批量并行并用 `PRECOMPUTED` 防止重复推进。
- 回退：配置 `marketCommodityParallel=false`/`batchCommodityParallel=false`（系统属性 `-Dstarsector.galaxy.*` 可覆盖）。历史上线上 JFR 显示每市场小阈值触发 `ForkJoinPool.deactivate` 开销，阈值已提高到 256；0.60 需按 METRICS 重新实测，不沿用旧结论作为通过依据。

### 6.2 dirty/事件化输入缓存（已并入代码，局部）

- `CommodityDirtyPatcher` 为 `CommodityOnMarket` 增加 transient 缓存字段（qty/available/valid），输入不变时跳过 eMod 重算；并非全市场/全事件 dirty/version 系统，未知写入路径不保证失效。
- 0.60 禁止把未实现的 dirty 重算/全局版本机制登记为已启用；若扩展存档字段，必须先备份、验证旧存档可加载（0.60 要求）。

### 6.3 保持主线程的部分

- 市场条件/Submarket/Industry.advance/CampaignPlugin/Memory 监听器；`Market.advance` 条件与工业顺序、MOD 可见顺序；跨市场贸易/价格更新（除非未来引入显式版本与命令缓冲区并验证）。
- 时间分片：当前只有 `marketDivisor=4` 帧分片（可回退 `1`）；自适应时间分片/空闲降载属于待实验项，默认谨慎、可回退。星域层下一候选（舰队缓存批次 C1）与不并行边界见 0.60 星域并行设计（历史记录）。

## 7. 星系活动集/到期队列（当前实现）

- `StarSystemSchedulePatcher` 将 `CampaignEngine.advance` 正常分支循环接入 `StarSystemSchedule.advance(engine, frameTime, newArg)`；按 `startIndex(frame) = (floorMod(frame,60)+59)%60` 步进 `+60`，保持 `(i+1)%60 == frame%60` 的到期槽语义；当前星系跳过（后续由原代码推进），到期星系调用 `perfAdvanceEvenIfPaused`/`perfAdvance`（MethodHandle，`frameTime*60`）；`activeThisFrame` 用 `WeakHashMap<CampaignEngine,State>` 记录上一帧 due/current 清理；fast-advance 分支保持原全量推进。
- **与旧稿差异（已纠正）**：当前代码没有独立“60 槽调度环/版本 token/列表增删时重建调度环”；它直接按当前 `starSystems` 列表索引推进。列表插入/删除会改变槽位归属，属已知语义风险，必须做旧存档/增删星系/92 Mod 回归。
- 指标/开关：`starSystemSchedule=true`；异常回退可设置 false/关闭对应 profile（回退需走 converter restore 或配置开关，不自动覆盖备份）。

## 8. 转换器、profile 与默认值

- `config/galaxy-kernel.properties` 是唯一手工源；`profile=all` 为当前默认，`safe`/`aggressive` 保留用于回滚/对照；marker `perf/galaxy/converter.info` 写入 profile/parallelThreads/maxWorkers/minParallelItems 等键。
- 转换器安装前必须生成 `.bak`/`.state`；`restore` 回退原 JAR；任何构建/部署/live 写入先写 [CHANGELOG.md](CHANGELOG.md) 并取得用户同意（本次审计不构建/不部署/不启动游戏）。
- 0.60 默认自动开启 + 高级菜单可调可回退：配置/高级菜单的具体 UI 接线与验证不在本次审计范围；当前未验证前不得宣称已完成。
- 本地 `config` 中 `patch.render-sprite-batch=true`、`patch.render-engine-flame-batch=true`、`patch.campaign-reach-economy-cache=true`、`patch.campaign-fleet-broadphase=true`、`patch.campaign-pattern-cache=true` 与上游 README“实验/场景项默认关闭”及 `COMPLIANCE.md` 表述冲突，已记录在 0.60 兼容矩阵 §5，待 维护者 确认发布默认；0.60 不将它们当作已通过验证的默认。

## 9. AI 语义与 Mod 兼容约束

- AI 语义不再要求与 0.50.5/官方逐帧等价，可改 AI 逻辑；但玩法必须合理、无明显退化（需要实机 A/B 与 92 Mod 回归记录，当前未做）。
- 所有 Mod 回调/监听器/GL/存档/UI 必须在主线程；Combat Turbo Wave 4 对第三方射程/伤害监听器采用保守回退（上游 0.8.1 说明：非 AI 阶段的 `ShipDamageTracker`/`DamageListener`/`AdvanceableListener` 不全场一刀切，AI 阶段可达的第三方射程监听器退回安全通道）；需按 0.60 兼容矩阵 重点验证 MagicLib、Ship Mastery System、GraphicsLib、BoxUtil、Particle Engine 等。

## 10. 验证与验收（0.60 必交）

1. 指标口径与基线：按 0.60 指标口径（历史记录） 采集重负载有效占用（硬目标 ≥80–90%）、worker 有效工作占比、空闲降载、帧时间 P50/P95/P99；用 `tools/audit/analyze-baseline.mjs --strict` 判定；无实测数据不得写通过。
2. 92 Mod 全量硬验收：按 0.60 兼容矩阵（历史记录） 统一用例逐项回归，重点 Nexerelin/LunaLib/MagicLib；逐项更新通过/失败与证据。
3. 旧存档：先备份，验证旧存档可加载；增改存档数据需可回滚。
4. 回滚演练：converter restore、`marketDivisor=1`/并行开关关闭、Wave 4 关闭、备份恢复。
5. 自动化测试：`GalaxyParallelTest`（0.61/0.61.5 断言 logical-1/上限 24：20→19、12→11、8→7、4→3、3→2、1→1、64→24；chunk 37→1、1000→≤256）、`CommodityBatchTest`、`MarketBatch*`、`StarSystemSchedule*`、`FrameBatch*` 由构建方运行（维护者/CHANGELOG 报 120 PASS、TEST 49、AGENT_*_SMOKE_OK）；本审计未构建/未运行测试；0.61 当前 155 源构建未实机，0.60 的 logical-2 断言与历史 PASS 数不得当作现状。

## 11. 风险与回退

- 最大风险：跨市场/跨星系隐式顺序、MOD 子类/监听器、旧存档兼容、统一池未实现导致的星域/战斗负载不均衡、渲染实验开关与 GraphicsLib 叠加、AMD/低核数行为未实测。
- 回退：converter restore 原 JAR；`marketDivisor=1`/关闭并行开关；Wave 4 用 `-Dcombatturbo.patch.wave4-ai=false` 或 `patch.wave4-ai-parallel-loop=false`；存档/配置先备份再改，失败可恢复。
- 公开分发前需确认 Fractal Softworks 许可与第三方许可；本地反编译参考不入发布包。