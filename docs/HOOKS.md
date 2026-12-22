# 钩子与补丁索引

> Stale: 2026-12-21 已复核（0.62.0 本地包复核；历史文档口径见正文）
> 单一源入口：[INDEX.md](../INDEX.md)

本文件只记录 ASM 注入/补丁目标的 JVM 描述符、用途、开关、风险和状态。为什么实现、验证证据与回滚详见 [OPTIMIZATIONS.md](OPTIMIZATIONS.md)；硬限制见 [LIMITATIONS.md](LIMITATIONS.md)。

状态说明：`已定位` = 已检查字节码；`待注入` = 尚未改类；`已实现` = 已有离线变换/行为验证；`候选` = 尚未实施。

## 活动补丁

| 目标类.方法（JVM 描述符） | 用途 | 开关 | 风险/注意 | 状态 |
|---|---|---|---|---|
| `com.fs.starfarer.campaign.BaseLocation.getEntityById(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;` | 整方法替换为索引查询（保留懒重建与降级路径） | index | 覆盖旧 EntityLookupCache 前缀与线性回退；含一个 `F_SAME` 帧；需影子对账与回滚 | 已实现，离线行为通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.addObjectReal(Ljava/lang/Object;)V` | 同步 ID 索引、失效 tag 缓存、镜像 CampaignEngine.idToEntity | index | 直接改 `objects` 字段会绕过钩子，待影子对账 | 已实现，离线行为通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.removeObjectReal(Ljava/lang/Object;)V` | 清理 ID 索引、失效 tag 缓存、镜像 CampaignEngine.idToEntity | index | 同上；必须覆盖对象销毁路径 | 已实现，离线行为通过，未部署 |
| `CampaignEngine.idToEntity`（经 BaseLocation 增删钩子） | 动态实体同步进入全局 ID 映射，减少 fallback 扫描 | index | 不调用 `getInstance()`，读取静态 instance 字段避免懒构造；绕过钩子的改动仍需 fallback | 已实现，离线行为通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.getEntitiesWithTag(Ljava/lang/String;)Ljava/util/List;` | 整方法替换为 TagIndex 帧级缓存查询 | index | 帧级缓存每帧在 `CampaignEngine.advance` 清空；同帧内 tag 变更不挂钩，依赖 shadow 对照 | 已实现，离线行为/shadow 通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.rebuildIDToEntityMap()V` | 构建 `LocationEntityMap` 并写回 `idToEntity` | index | 不再调用旧 `EntityIdAliases`；懒重建在首次 `getEntityById` 时触发 | 已实现，离线行为通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.advance(FLcom/fs/starfarer/util/A/new;)V` | 已移除每帧清空 `idToEntity`；实体循环/调度重写待做 | schedule | 不改变实体循环；旧 parallel fork 撞 GL，后续需逐步 A/B | 部分实现，未部署 |
| `com.fs.starfarer.campaign.CampaignEngine.advance(FLcom/fs/starfarer/util/A/new;)V` | index 补丁入口插入 `TagIndex.beginFrame()`；all 下正常分支星系列表循环替换为 `StarSystemSchedule` 60 槽调度 | all | 仅正常分支；保留 fast-advance 全量；反射读取 `starSystems`/`frame`；主线程；active 清理基于上一帧 due/current | 已实现，all 已部署 |
| `com.fs.starfarer.campaign.CampaignEngine.getStarSystem(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;` | 整方法替换为规范化缓存索引 | index | 静态缓存按列表身份/大小与失效钩子更新；只读快照 Map | 已实现，方法级行为通过，未部署 |
| `com.fs.starfarer.campaign.CampaignEngine.getEntityById(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;` | membership 检查由 `getAllEntities().contains` 改为 `EntityLookup.containsInLocation`（O(1) repository contains）；查找/fallback 保留 | index | 依赖 `BaseLocation.getObjects()` 的哈希成员集；绕过 ObjectRepository 的写入可能使检查与列表不一致 | 已实现（结构 + 行为 helper + 冒烟），未部署 |
| `com.fs.starfarer.campaign.CampaignEngine.createStarSystem(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;`、`removeStarSystem(Lcom/fs/starfarer/api/campaign/StarSystemAPI;)V` | 增删星系时失效名称缓存 | index | 入口调用 `StarSystemIndex.invalidate()`；直接改 `starSystems` 字段会绕过 | 已实现（结构 + 冒烟），未部署 |
| `com.fs.starfarer.campaign.StarSystem.setBaseName(Ljava/lang/String;)V`、`setOptionalUniqueId(Ljava/lang/String;)V` | 重命名/改 ID 时失效名称缓存 | index | 入口调用 `invalidate()`；其他绕过 setter 的改名路径未覆盖 | 已实现（结构 + 冒烟），未部署 |
| `com.fs.starfarer.campaign.econ.CommodityOnMarket.reapplyEventMod()V` | 去掉重复 containsKey；all 下再追加 combined qty/available 输入缓存（perfCache* transient 字段） | fastpath / all | 依赖 perfHasEMod/perfEModChecked 与输入总值；外部直接改 eMod 而总值不变不重算；非零分支仅结构/加载验证 | 已实现，all 已部署 |
| `com.fs.starfarer.campaign.econ.Economy.advance(F)V` | 市场循环接入 MarketBatch；改用 `getMarkets` 避免整表复制 | schedule | divisor=1 行为等价；N>1 改变更新节奏，不走 shadow，需游戏内 A/B/回归 | 已实现（结构 + 行为 + 冒烟），未部署 |
| `com.fs.starfarer.campaign.econ.Market.advance(F)V` | 商品循环替换为 `CommodityBatch.advanceCommodities`（白名单并行，子类串行） | all（待接入） | 只允许精确 `CommodityOnMarket`；写各自商品 stat，无共享写入；上游 MarketFastpathPatch 兼容性已探测 | 结构/单元测试通过，未部署 |
| `com.fs.starfarer.campaign.BaseLocation.getEntityByName(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;` | 线性名称查找可接索引/缓存 | index | 语义与特殊 `"Fleet"` 分支需保留 | 候选 |
| `BaseLocation.getCustomEntitiesWithTag` / 标签查询 | 标签索引替换每次扫描 | index | 标签变更失效路径尚未定位 | 候选 |
| `toLowerCase` 热点 | 规范键只构造一次 | index | 先定位调用点，不盲目替换全部字符串逻辑 | 候选 |
| `MutableStatWithTempMods.advance` | tick 内脏标记/记忆化 | cache | 类路径与调用点需以最新 JFR 复测后确认；不能按时间跳过 | 候选 |
| `BaseLocation.advance` / `CampaignEngine.advance`（probe 入口） | 验证 ASM 注入与游戏类加载 | `-Dstarsector.galaxy.probe=true` | 只插 `ProbeHooks.enter` 计数；仅离线冒烟启用 | 已实现（仅 probe） |
| `com.fs.starfarer.campaign.CampaignEngine.getStarSystems()Ljava/util/List;` | 版本化列表/索引缓存，避免重复复制扫描 | 待定 | 调用方是否修改返回列表需核对；旧补丁曾返回不可修改列表 | 已定位，待迁移 |

## 明确不可改写的类

- `BaseCampaignEntity`：JDK28 下任何非空 `ClassFileTransformer` 结果都会导致加载期 `ClassFormatError: Illegal method name "while.super"`；因此不能对其 `addTag`/`removeTag`/`clearTags` 挂钩，详见 [LIMITATIONS.md](LIMITATIONS.md)。

## CollisionGrid BVH（SSOptimizer 借鉴）

- 目标：com/fs/starfarer/combat/E/G（named CollisionGridQuery）。- 方法：ddObject(Object,Vector2f,FF)V、emoveObject(...)、getCheckIterator(Vector2f,FF)Ljava/util/Iterator;。- 注入字段：perfGalaxyBvh (Lperf/galaxy/combat/CollisionGridBvh;)。- 新 helper 类：perf/galaxy/combat/CollisionGridBvh、CollisionGridBvhBuild、CollisionGridBridge（随转换器注入游戏 JAR）。- 开关：collisionGridBvh=true，safe profile 略过。- 验证：BVH 单元测试 3 项；原始 JAR check PATCH_OK com/fs/starfarer/combat/E/G；live JAR 类加载测试通过（13 字段）。


## CollisionImpulseClamp（SSOptimizer 借鉴）

- 目标：com/fs/starfarer/combat/E/A/ooOO（named CollisionHandlerImpl），方法 o00000(CollisionEntity,CollisionEntity,Vector2f)F。
- 锚点：FSTORE 16 唯一；注入 CombatNaNGuard.shouldClampImpulse；helper 注入 perf/galaxy/combat/CombatNaNGuard。
- 开关：collisionImpulseClamp=true。
- 验证：原始 JAR PATCH_OK；未实机。