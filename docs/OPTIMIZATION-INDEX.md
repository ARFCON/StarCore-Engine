# 优化总索引（书同文 · 车同轨）

> Stale: 2026-12-19 已复核

本页是 Galaxy Kernel 唯一优化目录：配置键、目标类、索引、来源、状态、验证入口。新增优化必须在这里登记，禁止再维护第二份口径。

## 1. 已启用优化（转换器 / live 构建）

| ID | 功能 | 配置键 | 目标/文件 | 来源/许可 | 状态 |
|---|---|---|---|---|---|
| entity-id-index | BaseLocation 实体 ID 索引 | 默认开启 | BaseLocation / LocationEntityMap | 自有 | 已并入 |
| campaign-id-index | CampaignEngine 全局 ID 镜像 | 默认开启 | CampaignEngine | 自有 | 已并入 |
| star-system-index | 星系名称索引 | 默认开启 | StarSystem | 自有 | 已并入 |
| tag-index | 实体标签索引 | 默认开启 | BaseLocation / TagIndex | 自有 | 已并入 |
| emod-fastpath | eMod flatMods 快路径 | 默认开启 | CommodityOnMarket | 自有 | 已并入 |
| market-batch | 市场分片推进 | marketDivisor=4 | Economy / MarketBatch | 自有 | 已并入 |
| commodity-parallel | Market 商品并行 | marketCommodityParallel=true | MarketCommodityPatcher | 自有 | 已并入 |
| batch-commodity-parallel | 跨市场批次商品并行 | batchCommodityParallel=true | MarketBatch | 自有 | 已并入 |
| star-system-schedule | 星系 60 槽调度 | starSystemSchedule=true | StarSystemSchedulePatcher | 自有 | 已并入 |
| market-event-cache | eMod 输入缓存 | marketEventCache=true | CommodityDirtyPatcher | 自有 | 已并入 |
| collision-bvh | 战斗碰撞 BVH | collisionGridBvh=true | combat/E/G | SSOptimizer MIT | 已并入 |
| collision-impulse-clamp | 碰撞冲量 NaN/Inf 钳制 | collisionImpulseClamp=true | combat/E/A/ooOO | SSOptimizer MIT | 已并入 |
| fastmath-hypot | Math.hypot 快速路径 | fastMathHypot=true | 全局类 | SSOptimizer MIT | 已并入 |
| fastmath-normalize-angle | Utils/Misc.normalizeAngle 快速路径 | fastMathNormalizeAngle=true；Misc agent always-on | prototype/Utils + api/util/Misc | SSOptimizer MIT | 已并入（Utils 转换器，Misc agent） |
| fastxml-reader | 存档 XML 快速读取 | fastXmlReader=true | CampaignGameManager$5.createReader | SSOptimizer MIT | 已并入 |
| combat-ai-parallel | 双通道 6 worker AI | combat_turbo.properties | Combat Turbo | Combat Turbo MIT | 已并入 |
| combat-collision-grid-flat | 扁平碰撞网格（上游） | patch.collision-grid.enabled=false | — | Combat Turbo MIT | **关闭，由 BVH 替代** |
| osd-all-core | 全核剩余 OSD | always-on | FpsDisplayTransformer | 自有 | 已并入 |
| priority-launch | 高优先级启动 | 启动器参数 | Launcher | 自有 | 已并入 |

## 2. 运行期索引/集合基础设施

| 组件 | 用途 | 状态/消费者 |
|---|---|---|
| `perf/galaxy/index/EntityIdIndex` | 稳定 ID → 实体 | 已接入 |
| `LocationEntityMap` | BaseLocation 精确/折叠查询 + 成员 | 已接入 |
| `EntityLookup` | 索引钩子与 shadow 对账 | 已接入 |
| `CampaignEntityIdMap` | 全局实体 ID | 已接入 |
| `StarSystemIndex` | 星系索引 | 已接入 |
| `TagIndex` | 标签查询 | 已接入 |
| `FastContainsArrayList` | O(1) contains 列表 | 基础设施，待接入 |
| `WeakKeyMap` | 弱键映射 | 基础设施，待接入 |
| `StatIndex` | MutableStat key 反向索引 | 待 MutableStat 钩子接入 |

## 3. 已审计但尚未并入

| 候选 | 来源 | 阻塞/风险 | 优先级 |
|---|---|---|---|
| FastUtf8XmlWriter（同步版） | SSOptimizer | 已并入；异步进度协调/日志未搬，writer 同步写 | 已完成 |
| MutableStat 代际 + CommodityOnMarket 刷新 | SSOptimizer | 需改 starfarer.api.jar（agent 通道），与现有 eMod 缓存统一 | P0 |
| CampaignFleet UpdateCounts / StrengthCache | SSOptimizer | 已并入：FleetData 版本桥、UpdateCounts/TravelSpeed、StrengthBridge、HullModFilter、DModManager、TacticalModuleStrengthCache 调用点；无实机验证 | 已并入 |
| CompactStatMap | SSOptimizer | 已并入（perf/galaxy/stat + agent transformer；StatMutationBridge 代际/onMutated 已追加注入；视图/序列化/临时 mod 测试） | 已完成 |
| ObjectRepositoryBatch / LayeredRendererIndex / CombatEngineFastMembership | SSOptimizer | 已并入：OR/LR agent transformer；CE 离线 converter（非法字段名不能走 agent）；FastContainsArrayList 接入 | 已并入 |
| active-stats 快进合并/活跃 stat | active-stats 1.0 | 自定义许可（可自由使用），但同改 CampaignEngine/Market/Economy 且需要启动参数；先接入 StatIndex | P1 |
| Hypernova 1.9.10 | Hypernova | Apache-2.0；本机 1.9.10 与已装哈希一致，1.9.11 未证；作为外部组件 | 保留外部 |
| MixinFR 1.2.5 | MixinFR | GPL-3.0 组合体（MixinLib GPL + FR 0.9.5）；与已装 FR 1.0.8/VramOptimizer 冲突 | 不并入 |
| FR 渲染线程分离/原生加载/字体/IME/异步存档 | SSOptimizer | 独立 Launcher+RFB+Mixin+原生 DLL，架构/许可冲突 | 不并入 |

## 3.5 Agent/索引补充

- FleetData 成员版本桥：`fleetMembership=true`（agent always-on），供后续 FleetCounts/StrengthCache 使用。
- StatMutationBridge：`statMutation=true`（agent always-on）；CompactStatMap：`compactStatMap=true`。

## 3.9 默认性能档（0.49.1 回退原默认）

- `profile=all`；`marketDivisor=4`；`parallelThreads=auto`（60% 逻辑核，保留 2 核，上限 maxWorkers=24）；`minParallelItems=256`；并行粒度 8。


## 4. 配置口径

- 自有配置单一源：`config/galaxy-kernel.properties`（转换器 marker + 核心管理器写入）。
- Combat Turbo 上游键已并入同一 `config/galaxy-kernel.properties`（单一源）；`build.ps1` 将它复制到 `mod/galaxy-kernel/config/combat_turbo.properties` 供上游 agent 契约读取，禁止手工双改。
- `patch.collision-grid.enabled=false` 保留在单一源中，由 BVH 接管碰撞查询。

## 4.5 三包最终处置

- Hypernova 1.9.10：Apache-2.0；本机已装哈希一致，保留外部组件，不重复整包并入。
- MixinFR 1.2.5：GPL-3.0 组合体且内置 FR 0.9.5，与已装 FR 1.0.8/VramOptimizer 冲突；不并入、不安装。
- active-stats 1.0：自定义许可可自由使用；StatIndex 已适配移植，快进合并/其他探针因与现有 Campaign/Market/Economy 补丁重叠、需启动参数，本轮只借鉴不整包并入。
- FR 渲染线程/原生加载/字体/IME/异步存档：依赖独立 Launcher+RFB+Mixin+原生 DLL，架构/许可冲突，不并入。

## 5. 验证入口

- 构建/测试：`build.ps1`；当前 115 PASS / 0 FAIL。
- 转换器 check：原始 JAR requiredOk=5/5、runtimeHelpers=42。
- live：`53567EF7FB3C579C200A2F1D60FEDE598075DB738ACDA558C7337D6482D14160`。
- 审计：`archive/SSOPTIMIZER-AUDIT-CORE.md`、`archive/SSOPTIMIZER-AUDIT-OTHER.md`、`archive/AGENT-PACKS-AUDIT.md`。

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
