# 优化总索引（0.60）

> Stale: 2026-12-21 已复核 ｜ 本页是 Galaxy Kernel 优化目录（配置键/目标/来源/状态）；**0.60 实机验收状态以 [TESTING.md](TESTING.md)、0.60 兼容矩阵（历史记录）、0.60 指标口径（历史记录） 为准**
> 单一源入口：[INDEX.md](../INDEX.md)

状态说明：`代码/配置已并入` 仅表示源码/单一源 config 中存在该实现（0.50 基线沿用），**不等于 0.60 已通过实机/92 Mod 验收**；0.60 新目标（统一并行底座、空闲降载、指标接线等）未完成项不得写成已启用。配置默认值快照见 [FLAGS.md](FLAGS.md) §2；并行现状见 [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md)。

## 1. 代码/配置已并入项（0.60 待验收）

| ID | 功能 | 配置键/来源 | 目标/文件 | 来源/许可 | 状态（2026-12-20 审计） |
|---|---|---|---|---|---|
| entity-id-index | BaseLocation 实体 ID 索引 | profile 启用（旧 agent 键 `index`） | BaseLocation / LocationEntityMap | 自有 | 代码已并入；0.60 待验收 |
| campaign-id-index | CampaignEngine 全局 ID 镜像 | profile 启用（旧 agent 键 `index`） | CampaignEngine / CampaignEntityIdMap | 自有 | 代码已并入；0.60 待验收 |
| star-system-index | 星系名称索引 | profile 启用（旧 agent 键 `index`） | StarSystem / StarSystemIndex | 自有 | 代码已并入；0.60 待验收 |
| tag-index | 实体标签索引 | profile 启用（旧 agent 键 `index`） | BaseLocation / TagIndex | 自有 | 代码已并入；帧级缓存；0.60 待验收 |
| emod-fastpath | eMod flatMods 快路径 | profile 启用（旧 agent 键 `fastpath`） | CommodityOnMarket | 自有 | 代码已并入；0.60 待验收 |
| market-batch | 市场分帧推进 | `marketDivisor=4`（1..16；1 回退原逻辑） | Economy / MarketBatch | 自有 | 代码已并入；改变时序，92 Mod 待验收 |
| commodity-parallel | Market 商品并行 | `marketCommodityParallel=true` | MarketCommodityPatcher / CommodityBatch | 自有 | 代码已并入；白名单精确 `CommodityOnMarket`；待指标验证 |
| batch-commodity-parallel | 跨市场批次商品并行 | `batchCommodityParallel=true` | MarketBatch / CommodityBatch.advanceMarkets | 自有 | 代码已并入；0.60 待验收 |
| star-system-schedule | 星系 60 槽调度 | `starSystemSchedule=true` | StarSystemSchedulePatcher / StarSystemSchedule | 自有 | 代码已并入；无调度环/增删重建（见 LIMITATIONS）；待验收 |
| market-event-cache | eMod 输入缓存 | `marketEventCache=true` | CommodityDirtyPatcher | 自有 | 代码已并入；局部输入缓存；待验收 |
| collision-bvh | 战斗碰撞 BVH | `collisionGridBvh=true` | combat/E/G / CollisionGridBvh | SSOptimizer MIT | 代码已并入；战斗实机待验收 |
| collision-impulse-clamp | 碰撞冲量 NaN/Inf 钳制 | `collisionImpulseClamp=true` | combat/E/A/ooOO | SSOptimizer MIT | 代码已并入；0.60 待验收 |
| fastmath-hypot | Math.hypot 快速路径 | `fastMathHypot=true` | 全局类 | SSOptimizer MIT | 代码已并入；0.60 待验收 |
| fastmath-normalize-angle | normalizeAngle 快速路径 | `fastMathNormalizeAngle=true`；Misc agent always-on | prototype/Utils + api/util/Misc | SSOptimizer MIT | 代码已并入；0.60 待验收 |
| fastxml-reader | 存档 XML 快速读取 | `fastXmlReader=true` | CampaignGameManager$5.createReader | SSOptimizer MIT | 代码已并入；**旧存档必须可加载，0.60 待验收** |
| fastxml-writer | 存档 XML 快速写入 | `fastXmlWriter=true` | FastUtf8XmlWriter | 自有/借鉴 | 代码已并入；0.60 待验收 |
| compact-stat-map | CompactStatMap | `compactStatMap=true`（agent 默认 true） | stat / CompactStatMap* | 自有 | 代码已并入；存档/反射曾有离线验证；0.60 待验收 |
| stat-mutation | StatMutationBridge 代际 | `statMutation=true`（agent 默认 true） | mutable stat agent 注入 | 自有 | 代码已并入；0.60 待验收 |
| fleet-membership / fleet-counts / fleet-strength / fleet-hull-mod | 舰队成员版本/计数/强度/船插缓存 | `fleetMembership=true`、`fleetCounts=true`、`fleetStrength=true`、`fleetHullMod=true` | fleet/Fleet*、transformer | 自有（FleetCallSite 等） | 代码已并入；历史无完整实机验证；0.60 待验收（历史检查：部分调用点曾未完全验证） |
| object-repository-batch / layered-renderer-index / combat-membership / frame-clock | 容器/渲染成员索引/战斗成员/帧时钟 | `objectRepositoryBatch=true`、`layeredRendererIndex=true`、`combatMembership=true`、`frameClock=true` | 对应 transformer | 自有 | 代码已并入；0.60 待验收 |
| combat-ai-parallel | 战斗 Wave 4 双通道 6 线程 AI | `patch.wave4-ai-parallel-loop=true` + 12 项守卫；`-Dcombatturbo.ai.workers` | Combat Turbo（并入 agent/mod jar） | Combat Turbo MIT | 上游 0.9.3 功能、默认开启；**独立于星域 PerfRuntime 池**；0.60 未验收，统一底座待实现 |
| osd-all-core | 全核剩余 OSD | agent 常驻 `FpsDisplayTransformer`（`AllCoreLoad`，非 config 键） | FpsDisplayTransformer / AllCoreLoad | 自有 | 代码已并入；0.60 待验收 |
| priority-launch | 高优先级启动 | 启动器参数/选项 | GalaxyKernelLauncher | 自有 | 代码已并入；0.60 待验收 |
| combat-collision-grid-flat | 扁平碰撞网格（上游） | `patch.collision-grid.enabled=false` | — | Combat Turbo MIT | **关闭**，由 BVH 替代 |

## 2. 本地 config 为 true 的实验/场景项（口径冲突待确认，不当作已验证默认）

| 键 | 本地 config 值 | 上游说明/冲突 | 状态 |
|---|---|---|---|
| `patch.render-sprite-batch` / `patch.render-engine-flame-batch` | `true` | 上游 README 与 COMPLIANCE 称实验性渲染合批默认关闭；与 GraphicsLib/GL 主线程未验证 | 口径冲突，待 维护者 确认发布默认；0.60 未验收 |
| `patch.campaign-reach-economy-cache` / `patch.campaign-fleet-broadphase` / `patch.campaign-pattern-cache` | `true` | 上游 README 称场景化优化默认关闭；历史测试曾出现 fail-open/结构跳过 | 口径冲突，待 维护者 确认；0.60 未验收 |
| `patch.mod-profiler` / `patch.method-timing.enabled` / `telemetry.enabled` | `false` | 诊断/剖析用 | 默认关闭 |

## 3. 运行期基础设施

| 组件 | 用途 | 状态/消费者 |
|---|---|---|
| `perf/galaxy/parallel/PerfRuntime` | 星域统一 FJ 池、chunk、指标 | 已接入（`GalaxyParallel` 门面）；Combat Wave4 未共用 |
| `perf/galaxy/parallel/CpuTopology` | 拓扑解析/描述 | 已接入（launcher 传入 `-Dstarsector.galaxy.topology`）；无 P/E/AMD 权重差异 |
| `perf/galaxy/parallel/ParallelMetrics` | 并行指标计数 | 已接入池；`parallelMetrics=true` 时每 5s 输出 `logs/galaxy-parallel-metrics.log` 并重置窗口计数（`PerfRuntime.java:29-31,146-168`）；维护者 报告 BVH 并发只读测试 120 PASS |
| `perf/galaxy/index/*` | 索引/实体查找/弱键/快集合 | 代码已并入；部分基础设施待接入或仅离线验证 |
| `perf/galaxy/combat/*` | BVH、成员索引、批处理 | 代码已并入；战斗实机待验收 |
| `perf/galaxy/fleet/*` | 舰队缓存/版本/桥 | 代码已并入；StrengthBridge 等调用点历史未完全验证 |
| `perf/galaxy/stat/*` | CompactStatMap/代际 | 代码已并入；0.60 待验收 |

## 4. 外部组件与不并入项

- **Hypernova 1.9.10**：Apache-2.0；作为外部组件保留，不整包并入；0.60 版矩阵见 0.60 兼容矩阵。
- **MixinFR 1.2.5**：GPL-3.0 组合体且与已装 FR 1.0.8/VramOptimizer 冲突；不并入、不安装。
- **active-stats 1.0**：自定义许可；仅借鉴/适配，不整包并入。
- **FR 渲染线程分离/原生加载/字体/IME/异步存档**：依赖独立 Launcher+RFB+Mixin+原生 DLL，架构/许可冲突；不并入。
- **无头自动烘焙**：VramOptimizer 仅有交互式 `DDSCreator.exe`，无公开无头 CLI 契约（见 BAKING.md）；不伪称内置。

## 5. 0.60 待实现/待验证（禁止登记为已启用）

- 星域 + 战斗**统一并行底座**：0.61 起 Combat Turbo Wave 4 已通过 `CombatWorkerPool` 适配器共用 `PerfRuntime`（不再独立线程池）；Wave4 需 GalaxyBvhGuard 认证，实机未验证。
- 空闲降载/动态缩池与自适应时间分片（仅市场分帧 `marketDivisor` 现有；按收益实验、默认谨慎可回退）。
- 指标运行时输出（`metricsSummary` 周期日志/整机有效占用采集）与基线数据；见 0.60 指标口径 §5。
- 0.61 `GalaxyParallelTest` 新断言（logical-1/上限 24：20→19）的实机运行；当前 155 源全量构建（core=4E3D7290…/agent=F7496A3D…）实机 FPS/GC/占用；92 Mod 全量硬验收；旧存档加载；AMD 6C12T 真机；Wave4 监听器专项回归；旧 0.60 断言（logical-2/20→18）已过时。
- `BakeCoordinator` 编排后端（0.50 Round3 计划，当前未交付）与 UI 向 Baking/事务路径迁移。
- 本地 config 中实验性渲染/场景开关的发布默认确认。

## 6. 配置口径

- 唯一手工源：`config/galaxy-kernel.properties`；Combat Turbo 键由构建复制为 `mod/galaxy-kernel/config/combat_turbo.properties` 供上游 agent 读取，禁止手工双改；系统覆盖 `-Dstarsector.galaxy.<key>`。
- 当前默认值快照与回退开关见 [FLAGS.md](FLAGS.md)；并行策略现状/冲突见 [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md) 与 0.60 指标口径（历史记录）。

## 7. 验证入口

- 构建与测试：`build.ps1`（构建/部署须用户同意并先写 CHANGELOG）；历史记录 0.48/0.49.3 曾为 115 PASS / 0 FAIL、原始 JAR requiredOk=5/5；**0.60 源码/测试已改动，本轮审计未构建、未运行，历史通过数不是当前结果**。
- 0.60 必验清单见 [TESTING.md](TESTING.md)；指标脚本 `tools/audit/analyze-baseline.mjs`（自测 10 项）与 Mod 矩阵脚本 `tools/audit/mod-compat-matrix.mjs`（自测 6 项）。
- 历史记录见 [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)、[archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)；0.43–0.48 的 live/agent 哈希等历史快照已由 [CHANGELOG.md](CHANGELOG.md) 与归档承接，本页不再重复。