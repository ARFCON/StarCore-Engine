# 自动分核与模拟逻辑全开设计稿

> Stale: 2026-12-19 已复核

## 1. 目标与用户已确认口径

- 所有已实现和后续模拟优化默认开启；不再以“保守默认关闭”为目标。
- 旧存档兼容可以放弃；新存档仍应可正常创建与读取。
- 允许改变市场/经济与星系模拟的内部调度、数据结构与更新节奏。
- 自动判断 CPU 核数并建立有界 worker 池；不需要玩家手写线程数。
- MOD 脚本、EveryFrameScript、GL/渲染与存档提交仍必须在主线程；未知 MOD 实现自动串行回退。
- 顺序依赖通过阶段屏障、版本/依赖检查、确定性提交与主线程顺序阶段解决，不能靠“碰巧不冲突”。

## 2. 当前基线

- 当前 live JAR 已按 aggressive profile 转换：索引 + fastpath + 市场调度 + `marketDivisor=4`；shadow/probe 关闭。
- 运行期验证已记录：打开新任务前的 Aggressive JFR 中 `CommodityOnMarket.reapplyEventMod` 14.68% self、`HashMap.getNode` 12.59% self、`Market.advance` inclusive 20.47%、`Economy.advance` inclusive 16.18%；`CampaignEngine.advance` 仍有全量星系列表扫描自耗。
- 旧 `aggressive` profile 与 backup/state 保留为回滚路径；新全开模式将用新 profile 名称（`all`）。

## 3. 线程所有权模型

### 主线程（唯一允许以下操作）

- `CampaignEngine.advance`、`StarSystem/BaseLocation.advance`、`Market.advance` 的编排入口
- 任何 MOD/插件/条件/工业/监听器回调、EveryFrameScript
- GL/渲染/声音/输入
- 事件、存档读写、角色/舰队/势力的共享状态写入

### Worker（仅白名单纯计算）

- 只处理已经按索引/对象切分好的独立单元（例如标准 `CommodityOnMarket` 的自身 stat/eMod 更新）
- 不调用 MOD 子类/插件，不读写共享全局单例，不创建 GL 资源
- 不允许长时间阻塞；所有 worker 均为 daemon 线程，阶段结束必须 await

### 不做的并行

- 不把整个 `CampaignEngine.advance` 丢进线程池
- 不并行 EveryFrameScript、MOD 插件、实体 advance、GL
- 不在 worker 直接提交共享经济/市场/势力状态

## 4. 自动分核策略

- 逻辑核数：`Runtime.getRuntime().availableProcessors()`。
- 自动 worker 数：`clamp(logical - 2, 1, 8)`，预留主线程/GC/系统；核数不足时退化为 1（纯串行）。
- 可用 `-Dstarsector.galaxy.parallelThreads=N` 调试覆盖，最终 clamp 到 1..8；转换器 `all` profile 默认不写覆盖，使用自动值。
- 本机 i7-13700H：20 逻辑核，自动 worker 上限为 8。
- 线程名 `GalaxyParallel-N`，daemon；首次使用时到一条状态日志：`PARALLEL_AUTO logical=... workers=...`。
- 任何 `count < minItems` 或 worker=1 的阶段直接串行，避免小任务调度开销。

## 5. 阶段化调度与顺序依赖

每个可并行阶段使用统一模式：

1. **主线程准备**：收集工作单元，生成只读输入快照/索引数组，记录输入版本 token。
2. **阶段屏障**：主线程调用并行框架，worker 只写各自独占的结果/对象。
3. **合并前校验**：比较版本 token；若输入在阶段内被修改，丢弃结果并回退串行重算（或直接主线程执行）。
4. **确定性提交**：按输入索引顺序合并/提交；同一阶段不允许跨单元写入同一共享对象。
5. **主线程后续**：MOD 回调、事件、GL、存档与跨对象命令按原顺序继续。

依赖规则：

- 单个对象的读/写集合按单元声明；跨对象依赖（如跨市场价格/贸易链）保留在主线程阶段。
- 需要顺序的对象不被分到同一并行阶段；必要时拆成多个 barrier 阶段。
- 白名单外对象（MOD 子类、未知实现、含脚本回调）自动串行执行，不进入 worker。
- worker 抛异常时阶段失败，主线程记录并中止该阶段；不得在已部分写入后静默重复执行。

## 6. 市场/经济优化路线

### 6.1 商品循环白名单并行（第一优先）

- 目标位置：`Market.advance(float)` 的 `for (CommodityOnMarket ...)` 循环。
- 每个标准 CommodityOnMarket 的四个 `MutableStatWithTempMods.advance` + `reapplyEventMod` 只写自身状态。
- 用新 patcher 替换成 `perf.galaxy.parallel.CommodityBatch.advance(market, days)`。
- 仅当列表全部为精确 `CommodityOnMarket` 类、数量达到阈值且 worker>1 时并行；否则主线程原样串行。
- 需要测量 per-market 任务开销；若开销大于收益，改为 Economy/MarketBatch 层的全局批处理阶段（保持等价顺序验证后再切换）。
- 已实现 `CommodityBatch` + `MarketCommodityPatcher`（最小并行阈值 8，精确 `CommodityOnMarket` 白名单；小列表/子类串行）；临时补丁 JAR 上验证上游 `MarketFastpathPatch` 仍 APPLIED。存档分布观察：完全市场约 150 个拥有 11–23 个商品，其余多为 0；尚需真实帧开销测量。

### 6.2 dirty/事件化重算

- 给市场/商品增加 transient dirty/version 字段（旧存档不要求兼容，新存档可含默认值）。
- 改变 `reapplyEventMod`、临时 stat advance、价格/行业重算等入口的触发条件；无所变输入则跳过。
- 所有外部改变入口（事件、条件、工业、市场链接、MOD API 写入）必须设置版本/dirty，未知入口走强制重算。
- dirty 重算可作为一个独立的阶段并行：输入快照 -> worker 计算需重算集合/结果 -> 主线程按市场顺序提交。

### 6.3 保持主线程的部分

- 市场条件插件、Submarket 插件、Industry.advance、CampaignPlugin、Memory 监听器
- `Market.advance` 的条件/工业顺序和 MOD 可见顺序
- 跨市场贸易/价格更新，除非引入显式版本与命令缓冲区且验证等价

## 7. 星系活动集/到期队列

当前正常路径：`CampaignEngine.advance` 每帧遍历 `starSystems`，按 `frame % 60` 决定非当前星系是否推进，并对每个星系设置 `activeThisFrame`。

改进方案：

- 为星系列表维护 60 槽调度环（按当前 `starSystems` 顺序/插入索引分配槽）；每帧只取一个槽，不再扫描全部。
- 维护上一帧 active 集合，清理 `activeThisFrame` 时只清理上一帧 active 项，不再对所有星系写 false。
- 保留原语义：当前星系每帧推进；非当前星系仍按 60 帧节奏；fast-advance 分支保持全量推进。
- 已实现（all）：`StarSystemSchedulePatcher` 替换正常分支循环 + `StarSystemSchedule` 助手按 `(i+1)%60 == frame%60` 步进；不额外维护调度环，直接使用列表索引；反射读取 `starSystems`/`frame`，`WeakHashMap` 保存上一帧 due/current 用于 `activeThisFrame` 清理；fast-advance 保持原全量。
- 星系列表增删时重建调度环；记录版本，避免迭代过程中并发修改。
- EveryFrameScript、实体/MOD 回调仍主线程；这项首先减少扫描/取模/清理开销，不把星系推进放到 worker。
- 商品/市场并行阶段与星系调度环独立开关；`all` profile 默认都开。

## 8. 转换器与默认全开

- 新 profile：`all`，默认包含索引、fastpath（可匹配时）、市场调度、市场商品白名单并行、星系活动集/到期队列（`StarSystemSchedule`）；shadow/probe 关闭；已设为默认并应用到 live。
- marker `perf/galaxy/converter.info` 增加 `profile=all`、`parallelThreads=auto`、`marketDivisor=4` 等键；runtime helper 优先读 marker，其次系统属性，最后自动策略。
- converter 继续保留 `safe`/`aggressive` 与 backup/state/restore；`all` 的安装前必须生成 `.bak`/`.state`。
- 旧存档不保证；新存档验证通过后才作为默认发布。

## 9. 验证与验收

1. 自动分核单测：核数策略、worker 上限、阈值串行、异常与结果一致性。
2. 商品并行行为测试：串行/并行结果逐项相等；MOD 子类回退；阶段异常不半提交。
3. 市场/经济 dirty 测试：无变化时跳过；变化后结果与强制重算一致；未知入口保守重算。
4. 星系到期队列：对比原 `frame % 60` 调度与 activeThisFrame 语义；列表增删重建；new game 加载。
5. 转换器 `all`：干净副本/当前 JAR 的 check/patch/restore；marker/默认值检查。
6. 游戏内：启动、进入新存档、运行一段时间；记录 JFR/错误日志；失败用 backup/state restore。

## 10. 风险与回退

- 最大风险：跨市场/跨星系隐式顺序、MOD 子类对标准类的替换、旧存档与新字段。
- 回退：converter restore 恢复原 JAR；`all` profile 的每项优化有独立内部开关/该 profile 可重新打包；出现异常不覆盖备份。
- 公开分发前需确认 Fractal Softworks 许可；本地反编译参考不入分发包。
