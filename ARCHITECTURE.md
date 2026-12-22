# Starsector 星系运行时 CPU 内核重写（GRK）

> 历史设计文档（2026-12-18 初稿）。0.70.0 已改为 JDK 25、移除 Mikohime，并加入 W6 强兼容/环境入口；文中提及的 JDK28/Miko 启动配置与旧计划仅作历史记录，当前架构与限制以 [README.md](README.md)、[INDEX.md](INDEX.md)、[docs/README.md](docs/README.md) 为准。

日期：2026-12-18（初稿）；2026-12-18 晚更新（用户允许更激进）  
状态：M1 进行中 — 索引/调度原语与 BaseLocation 索引补丁离线通过；调度接管与运行时验证待做  
对象：Starsector 0.98a-RC8 大地图 / 战役 / 星系运行时（CPU 侧）

## 1. 目标与非目标

### 目标

把星系运行从“每帧遍历大量系统/实体并做重复查询”的内核，改成“索引化 + 到期/活跃集合 + 确定性纯计算并行”的内核：

- 引擎自身的查询从 O(N) 扫描降为索引查找（实体 ID、标签、空间、星系/舰队/市场关系）。
- 帧内只遍历本 tick 到期或活跃的系统/对象，不再为少数工作扫描整个宇宙。
- 可并行的阶段限定为不碰 GL、不碰全局单例、不写共享状态的纯计算；结果稳定排序后由主线程提交。
- 兼容现有 90+ MOD 公共 API 与旧存档作为“尽量保持”目标，不再是硬门槛；若激进优化必须改变内部行为，提供开关、降级与回滚。
- 每个阶段都有独立开关和回滚路径，默认行为可退回原版。

### 非目标

- 不改画面/显卡/渲染配置，不动 Fast Rendering、Hypernova、DDS 缓存等既有组合。
- 不通过减少 MOD、星系或舰队数量来“优化”。
- 不做全量 `CampaignEngine.advance` 并行，不并行 `EveryFrameScript`。
- 不强行用源码 fork 重编整个混淆 JAR；A2 已表明反编译源码路径成本更高，采用 A1（Java agent + ASM + 独立内核源码）。
- 不在未获用户指示时启动游戏或修改启动配置。

### 2026-12-18 更激进授权

用户明确允许“更激进”，要求能做的大地图 CPU 优化都做。由此放宽：

- 允许改变内部调度、非当前星系的更新机制、数据结构与线程模型，不再要求与原版逐 tick 完全等价。
- MOD/旧存档兼容从硬约束降为尽量保持、可降级回退；不得静默破坏，必须有开关与回滚。
- 其他 CPU 侧优化（加载、分配、日志、缓存等）可顺手纳入，但独立计量，不改画面/显卡配置。
- 仍然禁止：擅自启动游戏、修改 Miko 启动/画面配置、把 GL 或任意 MOD 脚本并入 worker。

## 2. 已验证基线与历史证据

2026-12-18 核实：

- 游戏目录：`<游戏根>`。
- `Miko_Simple.txt` 当前堆为 `-Xms8192m -Xmx12288m`；已有 javaagent 为 Hypernova、FR、FR 资源缓存；**并行 agent 不在启动配置中**。
- 已有并行原型在 `<内部工作目录>\parallel-fork`；旧 agent 在对 `BaseLocation.advance` 的实体循环做整体替换前就已停止，未安装。
- 现有重构目录为 `<内部工作目录>\agent`，含 ASM 变换与旧 JFR 工具链。

2026-12-06 快照（需复测，不能当成当前数字）：

- 全量实体并行（含 `CustomCampaignEntity`）因 worker 无 GL context 崩溃；显式白名单 `CampaignPlanet` / `JumpPoint` / `CampaignAsteroid` 可进档，但 JFR p99 为 211 / 208 / 208 ms，早先 53 ms 未复现，无稳定收益。
- JFR 热点：`HashMap.getNode` 16.52%、`BaseLocation.getEntityById` 14.36%、`MutableStatWithTempMods.advance` 9.13%、`toLowerCase` 5.52%。
- 设计稿记录的大图规模：7,518 星系 / 6,059 市场 / 2,344 舰队。

结论：先改算法与调度内核，再考虑并行；不再把 worker 直接接到 `entity.advance`。

## 3. 目标架构

```text
主线程（GL / 输入 / 存档 / MOD 脚本）
  CampaignEngine.advance / BaseLocation.advance
    1. beginTick：更新帧号，取到期系统与活跃对象
    2. 引擎自有阶段：索引查询、纯计算、只读快照
       └─ 可选 worker：白名单纯计算 → 命令/提案缓冲
    3. 主线程按稳定顺序提交与写回
    4. MOD 脚本（EveryFrameScript / CampaignPlugin）原顺序执行
    5. 原版渲染与 GL，仅主线程

旁路：IndexLayer 由集合变更钩子维护；--shadow 模式与原始集合逐项校验
```

### 3.1 分层模块

| 模块 | 职责 | 关键约束 |
|---|---|---|
| Agent 层 | premain + ASM 注入，保留旧路径并转接选定方法 | 不重算栈帧导致混淆类校验失败；每个注入点可开关 |
| IndexLayer | 对象 ID、星系、舰队、市场、标签、空间索引 | 生命周期跟随对象移除/过期/读档；提供版本与一致性审计 |
| Scheduler | 到期队列/时间轮、活跃集合、稳定 tick 语义 | 不丢更新、不时间分片；顺序用 golden trace 对齐原版 |
| QueryAdapters | 替换 `getEntityById`、标签查询、系统/舰队列表扫描等热点 | 返回值、迭代顺序、惰性缓存行为必须与原实现等价 |
| ComputeGraph | 纯计算白名单、快照、命令缓冲、确定性合并 | 不碰 GL/全局单例/共享可变状态；默认 `threads=1` |
| Diagnostics | 影子校验、分阶段耗时、计数、checksum | 默认关闭或仅低开销计数；不逐帧刷日志 |

### 3.2 维护索引

本项目同时维护两类索引：

1. **运行时数据索引**（IndexLayer）：供内核热路径查询。
2. **维护索引**（[docs/OPTIMIZATION-INDEX.md](docs/MAINTENANCE-INDEX.md)）：登记模块、源文件、测试、钩子类/方法、功能开关、风险与回滚。

新增或修改钩子必须在同一批更新维护索引与测试；没有索引条目的注入点视为未完成。

## 4. 运行规则（硬约束）

1. **不得静默丢状态**：调度优化可以合并、降频或事件驱动，但必须由独立开关控制，可观测（计数/日志/影子对账）、可回滚；禁止无记录地跳过更新。
2. **脚本主线程**：MOD 的 `EveryFrameScript`、`CampaignPlugin` 及任意回调不迁入 worker；执行顺序不得被索引迭代顺序改变。
3. **GL 主线程**：worker 不得调用会触发纹理/GL 懒加载的对象方法；只消费原始数值快照或拷贝。
4. **写入串行**：worker 只产出命令/结果；主线程用稳定 ID + 序排序后提交。
5. **索引一致性**：索引不能拥有比原集合更长的对象生命周期；读档、清空、对象过期必须使条目失效。无法确认的集合改动触发该星系索引重建并记日志。
6. **默认安全**：Kernel 关闭或初始化失败时走原引擎；激进模式必须显式开启；除用户批准外不改游戏 JAR 与启动配置。
7. **可验证性**：同一开关配置下 worker 合并结果必须确定；与原版状态 checksum 对比仅作为兼容模式判据，激进模式以状态守恒、无丢更新和无崩溃为判据。

## 5. 首批热点替换候选

以 2026-12-06 JFR 为起点，实现前必须重新采样确认分母：

1. `BaseLocation.getEntityById`：线性查找改为生命周期同步的 ID 索引，负结果也缓存。
2. 重复 `toLowerCase` / 字符串查找：规范键只生成一次；结果缓存失效随集合版本。
3. 星系/舰队/市场全量遍历：`CampaignEngine` 的调度只取到期/活跃集合；空间查询走原始数组网格。
4. `MutableStatWithTempMods.advance` 等重复计算：按 tick 内脏标记缓存，不按时间跳过。
5. 集合/临时对象分配：迭代器换成数组/游标；空集合和空 eMod 早退。

任何“替换整方法”必须先有语义摘录与等价测试；无法安全替换的混淆方法保留原实现，只替换其内部热点子调用。

## 6. 实施阶段

### M0 基线与契约（已完成）
- 2026-12-18 只读冻结配置、jar 哈希、备份与无游戏进程状态。
- 架构/基线文档与任务树已建立。

### M1 离线工程骨架（进行中）
- 已建 `build.ps1`、`README.md`、ASM 9.7.1 依赖；`DueQueue`、`EntityIdIndex`、`LocationEntityMap`、`EntityLookup`、帧级 `TagIndex`、BaseLocation 索引补丁、CampaignEngine/StarSystem 名称索引与 agent jar 离线通过（33 项单测 + probe/index/fastpath/schedule/combined 冒烟（五类目标类同时加载） + patched BaseLocation 行为测试 + shadow 5,000 次随机查询 0 mismatch + STAR_SYSTEM_SHADOW_OK + TAG_SHADOW_OK + COMMODITY_BEHAVIOR_OK + CAMPAIGN_ID_MAP_BEHAVIOR_OK + MARKET_BATCH_BEHAVIOR_OK；JDK17/28）。Runtime shadow/A-B 方案与 rollback 见 `docs/RUNTIME-TEST.md`（未启动游戏）。
- 待完成：调度接管、其余索引、影子对账与真实游戏 A/B；仍不修改 `Miko_Simple.txt`、不启动游戏。

### M2 影子层
- 在不改变行为的前提下维护索引与到期集合，和原集合逐 tick 对账。
- 需要启动游戏时由用户授权；否则仅保留离线 fixture 验证。

### M3 查询层接管
- 从 ID/标签查询开始替换，再扩到系统/舰队列表；每替换一类做 A/B。

### M4 调度层接管
- 到期队列/活跃集接管；允许事件驱动、合并、降频等激进调度，但按开关灰度并验证状态守恒。
- MOD 脚本仍默认主线程原顺序；若改变其调用次数必须单列开关并 A/B。

### M5 纯计算并行
- 仅接入通过白名单评审的纯计算阶段；使用独立固定线程池；`threads=1` 回退。
- 不用 worker 调 `entity.advance`，不碰 GL。

### M6 运行时验收与交付
- JFR、帧时间、CPU、GC、读档、MOD smoke、回滚演练；更新 README 与报告。

## 7. 验收口径

| 项目 | 判据 | 当前状态 |
|---|---|---|
| 编译 | 本项目源码 0 error；警告清零或逐条说明 | 部分通过（2026-12-18 M1 首次编译/测试通过） |
| 变换 | ASM 输出通过校验、可加载；不出现 VerifyError | 未开始 |
| 索引一致性 | 离线 fixture 100%；运行影子模式连续 600 tick 0 mismatch | 未开始 |
| 调度正确 | 兼容模式同存档 checksum 一致；激进模式无丢更新、无重复、无崩溃，并有计数器/日志证据 | 待实现 |
| 维护索引 | 每个模块/注入点都有索引条目、测试、开关与回滚说明 | 进行中 |
| 性能 | 大图同存档相对基线，星系推进阶段 CPU p95 降 ≥30% 或帧时 p99 降 ≥30% | 未开始（需基线） |
| 稳定 | 2 小时压力 + 存读档 + 90+ MOD smoke，新 ERROR/崩溃为 0 | 未开始（需授权启动） |
| 回滚 | 关闭开关或移除 agent 行，恢复原行为与启动 | 未开始 |

性能阈值是目标门槛，不是承诺；若测不到，按实测报告，不宣布成功。

## 8. 风险与对策

- **BaseCampaignEntity 不可被 agent 改写（JDK28 实测）**：只要 ClassFileTransformer 对该类返回非空字节，加载即触发 `ClassFormatError: Illegal method name "while.super"`；该类引用 StarfarerSettings 的非法方法名，原类依赖关闭验证的类加载。Tag 缓存改用帧级清空（CampaignEngine.advance 入口）+ 对象增删失效 + shadow 对照，不能挂钩 addTag/removeTag。
- **市场分批调度改变更新节奏**：`Economy.advance` 在 `schedule=true` 且 `marketDivisor>1` 时按累计时间量每 N 帧推进市场；离线测试只验证调度数学与类结构，真实市场/事件/插件对较大 dt 的行为尚未游戏内验证，需独立 Aggressive A/B 与开关回退。
- **隐藏写入**：MOD 可能绕过已挂钩的集合方法直接改内部列表。对策：列出全部写入点、影子对账、集合版本检测、异常时按星系重建。
- **调度语义漂移**：原版错峰/暂停/卸载规则未完全理解。对策：先做 golden trace 对齐；无法证明等价的路径保留原实现。
- **agent 冲突**：与 FR、Hypernova 同为 premain agent。对策：独立命名空间、可关闭、加载顺序测试、失败时透传。
- **栈帧校验**：混淆类用 `COMPUTE_FRAMES` 曾触发 `ClassFormatError`。对策：沿用已验证的 `COMPUTE_MAXS` + helper 方法策略，离线 `CheckClassAdapter` 与真实加载验证。
- **内存**：索引额外占用要受控；大图对象生命周期长，使用数组/原始类型与显式淘汰，不使用易产生 GC 抖动的 WeakHashMap 作为热路径主结构。

## 9. 已确认口径（2026-12-18 更新）

1. 更激进授权：大地图内能做的 CPU 优化都做；允许改变内部调度、更新节奏与数据结构，不再要求逐 tick 等价。
2. 兼容：90+ MOD API 与旧档尽量保持，非硬门槛；不可用项提供开关、降级与回退。
3. 路线 A1，不改游戏 JAR；启动配置只在用户同意后增加测试开关。
4. 不启动游戏；运行时 JFR/A/B 等用户授权。
5. 搭建运行时索引 + 维护索引（`docs/MAINTENANCE-INDEX.md`），后续改动必须同步更新。
