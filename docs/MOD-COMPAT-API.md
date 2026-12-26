# 星核引擎 Mod 适配接口（Galaxy Compat API）v1.0（C4 已实现；0.70.0 起发布；未实机）

> Stale: 2026-12-26 已复核 ｜ 状态：**C4 已补全（B7 交付；0.70.0 起发布，0.70.1 与 0.71 开发版七轮仍为 v1.0）**；0.71 七轮恢复 FR / Hypernova / VramOptimizer 运行态（不随包分发/不下载/无组件工坊入口；六轮去组件化为历史），API 口径未变：0.70.1 最终构建 EXIT=0、**TESTS 226/0（含 C4 55/55）**、`TEST_COMPILE_OK sources=77`、API jar 17 源/21 class/major 61；**未实机**，真实游戏 E2E/T9 实机热路径未测；0.70.1 最终离线验收 Test-GalaxyEnv 374/0、FastVerify 748/0（51.59s）；C1–C3 旧 359/359 与旧 Zulu25 构建为 0.70.0 历史快照（0.70.1 已改 Java 17+ 自备）；残余见 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md) §2/§3；完整验收见 [archive/DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md) §6 与本文件 §11/§13；启动验证由用户最后自做，我方未实机启动。
> 单一源入口：[INDEX.md](../INDEX.md)
> 读者：Starsector Mod 作者、整合包作者、星核引擎（galaxy-kernel）集成者
> 公开约定：示例仅用占位符与仓库相对路径。`galaxy-compat.json` 是唯一 Mod 声明文件名（不使用其他别名）。

## 1. 目标与非目标

**目标**：给第三方 Mod 作者与整合包作者一个稳定、版本化、低耦合、默认零开销、异常不伤游戏的接入面：

1. 声明式告知星核「哪些优化功能请让渡/关闭」（`yields`）与「哪些并行/批次/渲染/补丁行为需要让路」（`parallel`/`batch`/`render`/`patches`）；
2. 可选地提供 Java 适配器（`GalaxyCompatAdapter`，经 `ServiceLoader` 加载）返回更细的策略或注册数量受限的回调；
3. 声明 Mod 间依赖/冲突（`requires`/`conflicts`，用 `ModRef` + 动作）；
4. 版本协商与失败隔离：声明/适配器出错时**游戏与星核默认优化继续运行**，不让单个 Mod 拖垮游戏。

**非目标（v1.0 明确不做）**：

- 不是安全沙箱：适配器与 Mod 同处游戏 JVM，拥有同等权限；Java 17+ 已无 SecurityManager，适配器只是隔离加载与异常处理。
- 不替代游戏/启动器的 Mod 依赖与加载系统；`requires`/`conflicts` 只用于宿主的策略仲裁与报告。
- 本接口不直接写 `mods/enabled_mods.json`；自动关闭重叠 Mod 由星核环境/清理事务执行（读本接口产出的 `CompatReport` + 星核自有注册表）。**v1.0 中，第三方 Mod 清单的单方面 `DISABLE_OTHER`/`HALT` 不会直接禁用其他 Mod**（降级为报告/告警，需星核自有注册表命中与用户/环境事务确认）。
- 不开放任意 GLCommand 合批扩展：v1 只允许让渡/拒绝，内置 5 类白名单不变；扩展第三方命令需未来单独安全评审。
- 不承诺覆盖未列出的消费点；`FeatureIds` 中不存在的 id 视为未知并只告警。

## 2. 版本与兼容承诺

- API 包：`perf.galaxy.api`；交付物 `galaxy-api-1.0.0.jar`（无第三方依赖、无游戏类依赖、`--release 17` 编译，class major 61；随星核包分发作编译期依赖；实际产物 `dist/galaxy-api-1.0.0.jar` 与 `mod/galaxy-kernel/api/galaxy-api-1.0.0.jar` 字节一致（cmp=0，21 class 全部 `perf/galaxy/api`）；JDK25 运行未在此 API 测试中单独验证）。
- API 版本常量 `GalaxyApi.VERSION = "1.0"`（`MAJOR.MINOR`，PATCH 不计入协商，单一真源）。
- 宿主支持 `MAJOR==1` 且 `adapter.minor <= host.minor`；适配器声明 `MAJOR>1` 或非法版本 → `UNSUPPORTED_API_VERSION`（跳过该适配器/清单并记日志，不崩溃）。
- `apiVersion()` 与 `galaxy-compat.json` 的 `apiVersion` 双声明时必须一致，否则 `INVALID_DECLARATION`。
- 1.x 只做加法：新增方法一律 `default`；新增可选字段/功能 id/能力查询；删除/改语义只在 2.0，且提前 ≥1 个 minor 标 `@Deprecated`。
- 清单 `schemaVersion` 当前只支持 `1`；其它 → `UNSUPPORTED_SCHEMA`（整份跳过，不影响其他 Mod/游戏）。
- 功能 id 一旦发布不回收；退役后状态 `RETIRED`，`yields` 命中返回 `skipped:retired`，不再表示其他含义。

## 3. 交付物与最小接入

| 交付物 | 位置（相对游戏根或 Mod 根） | 说明 |
|---|---|---|
| 公开 API jar | 随星核分发（建议 `mods/galaxy-kernel/api/galaxy-api-1.0.0.jar`） | 仅编译/测试用（compileOnly）；运行期由星核 system classloader 提供 API 类；**不要在适配器 jar 中打包/重定位 API 类**（类标识不一致会被跳过） |
| 声明文件 | `<mod-root>/galaxy-compat.json` | 与 `mod_info.json` 同目录；UTF-8，≤256 KiB；纯声明模式不需要写 Java |
| 可选适配器 jar | `<mod-root>/<adapterJar>`（清单指定，必须在 Mod 目录内） | 仅含适配器类与其 manifest `Class-Path` 内辅助类；不依赖 `perf.galaxy.*` 内部包或游戏类 |
| SPI 声明 | 适配器 jar 内 `META-INF/services/perf.galaxy.api.GalaxyCompatAdapter` | 每行一个实现类全限定名；设计允许一个 jar 多个 provider（**C4 实际仅实例化首个 provider、其余告警忽略**，见 §7/§13） |

接入步骤：

1. 在 `mod_info.json` 同级放 `galaxy-compat.json`；`id` 优先取 `mod_info.json` 的 `id`（区分大小写、不 trim，须满足 `[A-Za-z0-9_.-]{1,64}`）。
2. 纯声明模式到此完成（`yields`/`parallel`/`batch`/`render`/`patches` 等无需写 Java）。
3. 适配器：用 `javac -cp <星核包>/mods/galaxy-kernel/api/galaxy-api-1.0.0.jar` 编译；打成独立小 jar 放 Mod 目录；写 SPI 文件；清单里填 `adapterJar`（可选 `apiVersion`）。
4. 启动游戏；在 `galaxy-agent.log` 兼容段或控制台状态/报告（`CompatReport`）看 `COMPAT_LOADED` / `COMPAT_SKIPPED` / `ADAPTER_DISABLED_AFTER_ERRORS` 等结果。

## 4. `galaxy-compat.json` 声明式契约

| 字段 | 类型 | 必填 | 语义/校验 |
|---|---|---|---|
| `schemaVersion` | int | 是 | 仅 `1`；其它 → `UNSUPPORTED_SCHEMA` 跳过该 Mod |
| `id` | string | 是 | 唯一 id（优先 `mod_info.json` 的 id）；`[A-Za-z0-9_.-]{1,64}`；重复 → `DUPLICATE_ID`（后者跳过） |
| `name` / `version` | string | 否 / 是 | `version` 为语义版本（冲突/依赖比较用；纯声明建议必填） |
| `apiVersion` | string | 存在 `adapterJar` 时必需 | `MAJOR.MINOR`；与 `adapter.apiVersion()` 一致 |
| `adapterJar` | string | 否 | 相对 Mod 目录；必须留在 Mod 目录内（拒绝 `../` 逃逸与绝对路径）；文件缺失 → `ADAPTER_MISSING`，但 JSON-only 声明仍生效 |
| `yields` | string[] | 否 | 让渡的 `FeatureIds` 列表；未知 id 告警忽略（不中断） |
| `requires` | object[] | 否 | `ModRef` 列表（`id`、可选 `minVersion`/`maxVersion`）；未安装依赖 → 该适配器不启用（`MISSING_REQUIRED_MOD`） |
| `conflicts` | object[] | 否 | `ModRef` + `action`（`DISABLE_SELF`/`WARN`/`DISABLE_OTHER`/`HALT`）+ `reason`；双方同时启用时按动作处理并写日志；不自动删除文件 |
| `parallel` | object | 否 | `allowClasses`、`denyClasses`、`mainThreadOnly`、`listenerPolicy`、`maxLanes`；类名支持精确或 `pkg.*`（仅末尾通配，禁止正则回溯） |
| `batch` | object | 否 | `denyStages`（`PEOPLE`/`ECONOMY`/`FACTION`/`DUE_LOCATIONS`/`CURRENT_LOCATION`）、`denyPhases`（`PEOPLE`/`MARKET`/`COMMODITY`/`FLEET`/`ENTITY`/`FACTION`）、`mainThreadClasses`、可选 `mergeMarketPhases` 建议值（宿主最终裁决，安全默认 false） |
| `render` | object | 否 | `yieldFeatures`（`render.genir-batch`/`render.frame-probe`）、`denyBatchClasses`、`allowBatchClasses`（v1 只记日志，不改变内置 5 类白名单） |
| `patches` | object | 否 | `disable[]`（converter patch id 或 agent transformer id）、`yield[{feature,by}]`；未知 id 告警忽略 |

说明：未知顶层/嵌套字段忽略并告警；所有字段可选（除必需项）；单文件 ≤256 KiB、单 Mod 声明条目 ≤4096、枚举/类名长度 ≤256；JSON 用宿主自带严格解析（拒绝重复 key/NaN/深层嵌套 >16），读取失败记录行号/原因且不抛到游戏主流程。

`conflicts.action` 在 v1.0 的落地语义：

| 动作 | 宿主行为（v1.0） |
|---|---|
| `WARN` | 写日志/报告，不禁用任何一方 |
| `DISABLE_SELF` | 声明方自行让路：宿主在 `CompatReport` 标记该 Mod 的适配器/功能不生效（不删除文件、不改 `enabled_mods.json`；是否在下次启动真正停用由环境事务按报告处理） |
| `DISABLE_OTHER` | **不**由第三方清单直接禁用对方；降级为告警并写入 `CompatReport`，仅当星核自有注册表也命中该对且环境事务获准执行时才可能关闭 |
| `HALT` | 仅用于明确不可共存的同进程 agent 对（如独立 Combat Turbo 与星核，先例见 CT 0.9.5 冲突守卫）；本清单声明本身不执行停进程，由星核自有注册表/环境事务与 CT 合并方案处理；普通 Mod 不应使用 |

示例：

```json
{
  "schemaVersion": 1,
  "id": "com.example.myoptimizer",
  "name": "My Optimizer",
  "version": "1.4.2",
  "apiVersion": "1.0",
  "adapterJar": "jars/myoptimizer-compat.jar",
  "yields": ["render.genir-batch", "campaign.market.parallel"],
  "requires": [{ "id": "starsector_combat_turbo", "minVersion": "0.9.5" }],
  "conflicts": [{ "id": "com.example.othercache", "action": "DISABLE_SELF", "reason": "两套渲染缓存互斥" }],
  "parallel": { "denyClasses": ["com.example.myoptimizer.unsafe.*"], "mainThreadOnly": ["com.example.myoptimizer.BossAI"], "maxLanes": 2 },
  "batch": { "denyStages": ["ECONOMY"], "denyPhases": ["COMMODITY"] },
  "render": { "denyBatchClasses": ["com.example.myoptimizer.GlCustom"] },
  "patches": { "disable": ["campaign-market-fastpath"], "yield": [{ "feature": "converter.collision-grid", "by": "com.example.myoptimizer" }] }
}
```

版本比较：`ModRef` 的 `minVersion`/`maxVersion` 使用语义版本；未知/不可解析版本 → 该条规则跳过并告警（不误判、不自动禁用）。`yields` 与 `patches` 是“让渡给 Mod”的声明：只影响星核自身优化，不会开启 Mod 的代码。

## 5. 功能 id、消费点与有效状态

`FeatureIds` 常量（示例，完整常量表以实际 API jar/源码为准）：`campaign.parallel`、`campaign.market.parallel`、`combat.ai.parallel`、`render.genir-batch`、`render.frame-probe`、`agent.instrument`、`converter.market`、`converter.collision-grid`，以及 `probe.manager` 等诊断类。不存在于 `FeatureIds` 的 id 视为未知并告警。

| 功能 id | 含义 | 星核消费点（仓库相对路径:行） | `yields` / 策略语义 | 状态与限制 |
|---|---|---|---|---|
| `campaign.parallel` | 星域并行底座（PerfRuntime + Aggressive*Batch + FrameBatch） | `src/perf/galaxy/parallel/PerfRuntime.java:67-115,130-176`；`src/perf/galaxy/campaign/Aggressive*Batch.java`（`enabled/preAdvance`）；`src/perf/galaxy/batch/FrameBatch.java:30-73,96-112` | `yields` 命中：对应 `enabled()`/stage 直接返回 false，写 `YIELDED_TO_MOD`；`ParallelPolicy` 的 deny/mainThreadOnly 在**收集阶段**过滤 items（不把匹配类交给 worker）；`denyStages`/`denyPhases` 在 `FrameBatch.addWork` 入口判定（清 gate 并退回 vanilla） | 不在 `PerfRuntime.runParallel` 内逐 item 回调；不把 adapter 代码放到 worker 线程。**C4 实际**：`FrameBatch.addWork` 单点短路（清 gate、batch deny/campaign yield/BatchHook）与 `PerfRuntime` yield 串行回退已实现并测；`Aggressive*Batch.enabled/preAdvance` 与 `CombatWorkerPool` 逐 item 采集过滤**未接**（campaign/、agentsrc/ 不在写集，见 §13） |
| `campaign.market.parallel` | 市场/经济并行（FrameBatch/市场阶段） | 同上；`AggressiveMarketBatch`、`StarSystemSchedule.java:48-58`、`FleetViewBatchTransformer.java:50-75` | 与上条同机制；`mergeMarketPhases` 仅建议，宿主最终裁决 | 0.62 本地默认 `mergeMarketPhases=false` |
| `combat.ai.parallel` | 战斗并行 AI（CT Wave4 DualLane/ParallelAiRuntime 经统一 PerfRuntime） | `src/perf/galaxy/parallel/PerfRuntime.java:67-115,130-176`；`agentsrc/io/combatturbo/agent/ai/CombatWorkerPool.java:38-68`；CT 0.9.5 源码合入后 `DualLaneGate`/`ParallelAiRuntime`（当前 `vendor/combat-turbo-agent.jar` 仅 `.class`，反编译审查显示准入点） | 在 DualLaneGate 准入/ParallelAiRuntime.Batch 前应用冻结策略：`ParallelPolicy` 的 allow/deny/mainThreadOnly、`listenerPolicy` 合并（星核 + CT 内置 + adapter）；拒绝项回主线程；`CombatWorkerPool.run` 只接受已裁决 actors；`yields` 命中时关闭 CT 并行（其余 CT 补丁可保留） | CT 0.9.5 源码未合入；Wave4 真实战斗未实机验证 |
| `render.genir-batch` | Genir 立即模式 GL 合批 | `src/perf/galaxy/agent/GalaxyAgent.java:44-46`；`src/perf/galaxy/agent/GenirBatchTransformer.java:54-71,73-112,215-290`；`src/perf/galaxy/render/GenirCommandBatcher.java:16-61,89-97` | 启动冻结期：`yields` 或 `RenderPolicy.yieldFeatures` 命中 → 不注册 GenirBatchTransformer（等价 `-Dstarsector.galaxy.genirBatch=false`）；`denyBatchClasses` 命中 → `GenirCommandBatcher.append` 直接 flush+rawAdd；仍只合批内置 5 个 GL11 类 | 第三方 GLCommand 不开放；Kinds 解析失败安全退化并记 `GENIR_BATCH_DISABLED`。**C4 实际**：`denyBatchClasses` 的 flush+rawAdd 落在 `GenirBatchTransformer` 包装字节码（render/ 不在写集），仅 ASM 级验证分支存在，未在真实渲染线程执行 |
| `render.frame-probe` | 帧/渲染诊断探针 | `src/perf/galaxy/agent/GalaxyAgent.java:36-43`；`src/perf/galaxy/agent/RenderProbeTransformer.java:25-41` | `yields`/`render.yieldFeatures` 命中 → 不注册对应 transformer；**绝不因 adapter 声明自动启用诊断探针**（0.70.0 不默认开探针） | 探针默认关闭属 W4 决策，接口不改变 |
| `agent.instrument` / `probe.manager` | 星核 agent 索引/探针类 transformer | `src/perf/galaxy/agent/GalaxyAgent.java:32-139`（固定注册约 50 个 transformer）；`src/perf/galaxy/agent/ManagerProbeTransformer.java:17-69` | 中央 `CompatTransformerRegistry` 按 transformerId + feature id 映射；yield/disable 则跳过注册；`PatchPolicy.disableTransforms` 按 transformer 名过滤；类级 `PatchHook` 只允许在主线程/加载期调用并缓存；transformer 仍 catch Throwable 并增加结构化日志/计数 | 不改变已有 transformer 的默认安装（除被 yield/disable） |
| `converter.market` / `converter.collision-grid` 等 converter 补丁 id | 转换器对 `starfarer_obf.jar` 的补丁 | `src/perf/galaxy/convert/GalaxyJarConverter.java:44-47,72-105,107-138,140-166,172-220,223-245,254-300,320-355` | converter 在 check/patch 前加载同一 json + `ServiceLoader`，应用 `PatchPolicy`：`disablePatches` 命中跳过该 transform 并写 marker `yielded.<id>=<modId>`；`TARGETS` 的 required 判定改为「被 yield 不算 MISMATCH」；check 输出 `YIELDED_TO_MOD`；adapter 只返回决策，不执行写盘 | 离线转换绝不执行 adapter 以外的任意写盘；回滚脚本需按新分母复跑 |

**有效状态定义**：`featureState(id)` / `CompatReport` 必须反映“当前实际会生效的路径”，不是只读原始系统属性。例：`-Dstarsector.galaxy.frameBatch=false` 目前只决定是否注册 `FrameBatchTransformer`（`GalaxyAgent.java:108-110`），而 `Aggressive*Batch` 仍直接调用 `FrameBatch`（如 `AggressiveFactionBatch.java:60-61`、`AggressiveMarketBatch.java:60,84`）→ 不能仅凭该属性报告 `DISABLED`；实现需在 `FrameBatch.addWork` 等单点短路并把状态写入快照/报告。

**加载时序（agent 侧）**：`CompatManager` 在任何 `ClassFileTransformer` 注册前初始化：读 `-Dstarsector.galaxy.compat=off|safe|strict|default`（默认 `default`；`off` 不读任何声明/适配器；`default` 标准校验；`safe` 仍应用 JSON 声明但绝不加载 adapter 代码；`strict` 任意声明 warning/error 整份停用；未知模式→`default`；C4 已实测）→ 扫描 mods 根目录 `galaxy-compat.json`（不加载第三方代码）→ 校验 schema/apiVersion → 加载 `adapterJar` 的 `ServiceLoader` → 解析 `FeatureRegistry` → 冻结不可变 `CompatSnapshot` → 之后 transformer 注册只读快照；失败/异常写 `galaxy-agent.log` 兼容段并继续原流程。`GalaxyCombinedAgent.premain` 当前顺序为 CT `CombatTurboPremain.premain`（own-bundle 守卫） → `GalaxyAgent.premain` → `GalaxyBvhGuard.install`（`agentsrc/perf/galaxy/agent/GalaxyCombinedAgent.java:11-27`）；CT 0.9.5 已把入口迁至 `CombatTurboPremain` 且带冲突锁，合并时需把兼容初始化放在最前并调整调用（未证/待实现）。

**加载时序（converter 侧）**：`GalaxyJarConverter` 在 `check`/`patch` 开始前加载同一 json + `ServiceLoader`（独立 `URLClassLoader` 亦可），把 `PatchPolicy` 传给 patch 决策；输出 `CHECK ... YIELDED_TO_MOD ...`/`WARN` 行；不影响 `--help`/参数解析。

**运行期只读查询**：游戏 Mod 可在 `ModPlugin.onApplicationLoad/afterGameStateGained` 通过 `GalaxyHost` 只读查询 `host.features().isEnabled("campaign.parallel")`、`host.compat().report()`；运行期不能修改已冻结策略（需重启）；热注册（未来版本）用 `GalaxyApi.registerInGame(adapter)` 且只影响尚未决策的钩子（v1.0 不承诺）。

## 6. SPI 契约（`perf.galaxy.api`）

```java
package perf.galaxy.api;

public interface GalaxyCompatAdapter {
    String id();                       // 唯一 id，须与 galaxy-compat.json 的 id 一致
    String version();                  // 语义版本，如 1.2.0
    String apiVersion();               // 实现 API 版本，如 1.0
    default java.util.List<String> yields() { return java.util.List.of(); }
    default java.util.List<ModRef> requires() { return java.util.List.of(); }
    default java.util.List<Conflict> conflicts() { return java.util.List.of(); }
    default ParallelPolicy parallelPolicy() { return ParallelPolicy.EMPTY; }
    default BatchPolicy batchPolicy() { return BatchPolicy.EMPTY; }
    default RenderPolicy renderPolicy() { return RenderPolicy.EMPTY; }
    default PatchPolicy patchPolicy() { return PatchPolicy.EMPTY; }
    default void onRegister(GalaxyHost host) { }
    default void onGameSessionStart(GalaxyHost host) { }
    default void onUnregister(GalaxyHost host) { }
}
```

声明对象（不可变，全部位于 `perf.galaxy.api`；字段名/顺序以实现时的 API jar 为准）：

| 类 | 字段/方法 | 语义 |
|---|---|---|
| `GalaxyApi` | `VERSION = "1.0"`；注册入口（未来热注册，v1 可选） | 版本单一真源 |
| `FeatureIds` | 常量字符串（见 §5） | 稳定功能 id |
| `ModRef` | `id`、`minVersion`（可空）、`maxVersion`（可空） | 依赖/冲突 Mod 的 id + 版本范围 |
| `Conflict` | `ModRef other`、`Action action`、`reason` | `Action`：`DISABLE_SELF`、`WARN`、`DISABLE_OTHER`、`HALT`；执行边界见 §4 |
| `ParallelPolicy` | `allowClasses`、`denyClasses`、`mainThreadOnly`、`listenerPolicy`、`maxLanes`；`EMPTY` | `ListenerPolicy`：`ALLOW_KNOWN`、`DENY_UNKNOWN`、`DEFAULT`；消费点见 §5 |
| `BatchPolicy` | `denyStages`、`denyPhases`、`mainThreadClasses`、`mergeMarketPhases`（可选建议）；`EMPTY` | 阶段/相位让渡；宿主最终裁决 |
| `RenderPolicy` | `yieldFeatures`、`denyBatchClasses`、`allowBatchClasses`；`EMPTY` | v1 只允许让渡/拒绝，不开放第三方 GLCommand |
| `PatchPolicy` | `disablePatches`、`yieldPatches`、`disableTransforms`、`verifiedBy`；`EMPTY` | converter patch id / agent transformer id 让渡 |
| `GalaxyHost` | `features().isEnabled(featureId)`、`compat().report()`、`hooks()`、日志方法 | 只读能力查询 + 可选 hook 注册；运行期不可改冻结策略 |
| `CompatReport` | `registered`、`active`、`disabled`、`failed`、`conflicts`、`yields`、`featureState` | 供启动器/控制台/环境事务展示与执行 |

可选逐次回调（默认不启用；优先冻结策略/缓存）：

```java
public interface ParallelAdmissionHook { Verdict admit(String phase, Object item, String className); }
public interface BatchAdmissionHook { Verdict admit(String stage, String phase, java.util.List<?> items); }
public interface RenderCommandHook { Verdict allow(String commandClassName); }
public interface PatchHook { Verdict allow(String surface, String patchOrTransformerId, String className); }
public enum Verdict { ALLOW, DENY, DEFAULT }
```

- 入口：adapter 通过 `GalaxyHost.hooks()` 注册（每个 adapter 每类最多 1 个）；宿主仅在 activeHookMask 非 0 时进入调用路径；无 adapter/hook 时热路径只多一个静态/volatile 快照检查。
- 线程约束：只在主线程决策点调用 adapter 代码（`FrameBatch.addWork/preAdvance`、`Aggressive*Batch.enabled`、`CombatWorkerPool` 启动前、`GenirCommandBatcher` 初始化、converter 离线、agent premain）；**禁止在 `PerfRuntime` worker 线程执行 adapter 代码**（worker 只消费已冻结的不可变策略/类名集）。
- 方法必须纯、非阻塞、快速（目标 <2ms；超过仅告警，无法安全终止第三方代码）；每类/每功能只调用一次并缓存；可能跨线程被调用时实现需线程安全。
- `onRegister` 只调用一次；生命周期回调 `onRegister(GalaxyHost)`、`onGameSessionStart(GalaxyHost)`、`onUnregister(GalaxyHost)` 均可选（**C4 实际仅调用 `onRegister`；`onGameSessionStart`/`onUnregister` 尚未接入，无 v1 热加载**，见 §13）。
- JSON 与 adapter 同时声明时取**更保守并集**（yield/deny 取并集；conflict action 取严重级；`DISABLE_OTHER`/`HALT` 仍受 §4 限制）。

## 7. 加载、隔离与生命周期

- **位置**：`<mods>/<mod>/galaxy-compat.json`（或 `-Dstarsector.galaxy.modsDir` 指定）；只扫描已启用 Mod（`enabled_mods.json` 精确匹配，见 `docs/MOD-MANAGER.md:61-76`）；停用/未安装 Mod 的声明与适配器不加载。
- **enabled_mods 不可用**：缺失或 JSON 无效 → 跳过全部适配器/声明并告警，星核优化按自身配置继续（fail-open）；游戏按官方规则处理。
- **适配器类加载**：每个 Mod 一个独立 `URLClassLoader`，parent 为宿主 API/system loader（使 `GalaxyCompatAdapter` 与游戏类可见，适配器类仅从该 jar 及其 manifest `Class-Path` 加载）；`ServiceLoader.load(GalaxyCompatAdapter.class, loader)`；设计上一个 jar 多个 provider 都加载，**C4 实际仅实例化首个 provider、其余告警忽略**（未完成项，见 §13）；`id` 必须与 json `id` 一致，重复 → `DUPLICATE_ID`（后者跳过）；`adapterJar` 必须在 Mod 目录内。
- **JSON-only**：不写 Java 的 Mod 可用纯 JSON 声明（`yields`/`conflicts`/`parallel` deny 等）；不执行任何 Mod 代码。
- **隔离不是安全边界**：独立 loader 只避免类路径污染，不阻止反射访问同 JVM 类；适配器/Mod 拥有与游戏相同 JVM 权限。
- **限制（设计默认值 vs C4 实际）**：设计：单文件 ≤256 KiB、单 Mod 声明条目 ≤4096、类名/枚举长度 ≤256、最多 256 份清单/64 个适配器、单适配器 jar ≤8 MB、类规则缓存 ≤65536 条；**C4 实际已实现**：单文件 ≤256 KiB、数组/列表 ≤4096、嵌套 ≤16、类规则缓存 ≤65536；**未实现显式 cap**：≤256 清单/≤64 adapter/单 adapter jar ≤8 MB；超限跳过/告警，不影响游戏。
- **总开关**：`-Dstarsector.galaxy.compat=off` 关闭全部声明与适配器（排障用）；星核内置功能与自身配置继续按 W4 配置运行。`strict` 模式下任何声明/版本错误整份停用并显式告警；`safe` 模式应用 JSON 声明但绝不加载 adapter 代码（C4 已实测）；未知模式→`default`。
- **不写入**：适配器与声明不写游戏配置/存档/Mod 文件；无持久化副作用（`CompatReport` 只读输出到日志/状态）。

## 8. 异常隔离与失败策略

| 情形 | 行为 | 对游戏/优化的影响 | 日志/原因码 |
|---|---|---|---|
| 无 `galaxy-compat.json` | 跳过，不作为错误 | 无 | 不刷日志（可选 info 统计） |
| 声明 JSON 解析失败/重复 key/深层嵌套/超大/缺必填/schemaVersion 非 1 | 该 Mod 目录整份跳过 | 无 | `INVALID_DECLARATION` / `UNSUPPORTED_SCHEMA` |
| `id` 与 `mod_info` 不一致/格式非法/重复 | 整份跳过（重复时后者跳过） | 无 | `INVALID_DECLARATION` / `DUPLICATE_ID` |
| `apiVersion` 缺失/非法/主版本不符/次版本过高/与 adapter 不一致 | 整份跳过 | 无 | `UNSUPPORTED_API_VERSION` / `INVALID_DECLARATION` |
| 单条规则值非法（未知功能/类模式非法/未知枚举） | 只跳过该条并告警 | 其余规则继续 | 规则级告警（含字段/原因） |
| 适配器 jar 缺失/越界/类不存在/SPI 文件坏/非实现类/provider 缺失 | `ADAPTER_MISSING` / 跳过适配器；JSON-only 声明仍生效 | 按声明式；否则默认 | `ADAPTER_MISSING` / `SERVICE_NOT_FOUND` / `COMPAT_SKIPPED` |
| 依赖缺失（`requires` 未安装） | 该 adapter 不启用 | JSON-only 声明仍可按宿主规则生效 | `MISSING_REQUIRED_MOD` |
| adapter 任一方法抛 `RuntimeException`/`Error`/`Throwable`（含构造器） | 记 1 次错误；累计 3 次自动禁用该 adapter；决策按**保守回退**：并行拒绝/回主线程、批次跳过该阶段、渲染退化为不合批、补丁不应用 | 不崩游戏；不影响其他 adapter；已缓存决策保留 | `COMPAT_ADAPTER_ERROR id method errorClass`（含栈顶，每错误一次）、`ADAPTER_DISABLED_AFTER_ERRORS` |
| adapter 阻塞/死循环/超 2ms | 仅告警，无法安全抢占（Java 无强制超时） | 可能拖慢决策点 | 契约禁止；超时仅日志（未证/无法完全防护） |
| 静态 deny/mainThreadOnly 命中 | 强制生效，任何 adapter 不可覆盖（保守并集） | 该类不进入并行 worker/只在主线程 | 调试级 `AI_CLASS_RULE` |
| `compat=off` | 不加载任何清单/适配器 | 优化按引擎自身配置运行 | `COMPAT_DISABLED` |

安全边界：JSON 声明不执行代码；adapterJar 是玩家自愿安装的 Mod 代码，等同 Mod 权限；本 API 只做异常隔离/禁用/日志，不提供沙箱。

## 9. 与星核环境配置、清理及自有注册表的关系

- **不写 `enabled_mods.json`**：本接口输出 `CompatReport`（registered/active/disabled/failed/conflicts/yields/featureState）供星核环境/安装/首次启动事务使用；自动关闭重叠 Mod 的写操作由环境事务执行（备份→写→校验→回滚）。
- **自有注册表**：重叠优化 Mod 的自动关闭由星核自有注册表决定（随包分发的声明式文件，覆盖 0.70.0 最新盘点：独立 Combat Turbo、SSOptimizer、StarsectorParallel、MixinFR/MixinLib、active-stats 等；GraphicsLib/BoxUtil/Particle Engine/AITweaks/SpeedUp/Clean_Sector 只告警）。**0.71 七轮恢复 FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 运行态（旧安装/备份文件由启动器按存在加载，安装器不再自动移除；仍不在自动关闭名单，不随包分发/不下载/无组件工坊入口；六轮彻底移除与自动迁移为历史）；Mikohime 自 0.70.0 已移除**。Mod 清单的 `conflicts` 只补充信息。
- **被禁用 Mod 不加载适配器**：注册表禁用某 Mod 后，其 `galaxy-compat.json` 与适配器不再被读取/执行。
- **与 converter/agent 的关系**：适配器只在 agent 兼容注册表与 converter 的 patch 决策加载点被读取/执行；v1.0 支持 `PatchPolicy` 让渡 converter 补丁/transformer（`disablePatches`/`yieldPatches`/`disableTransforms`），但不允许 adapter 执行任意写盘；修改转换器语义需新 API 主版本。
- **与探针默认值**：接口不改变 W4 的探针/合批默认值；`render.frame-probe` 只支持让渡，不因声明自动开启探针。

## 10. 示例适配器

```java
package com.example.myoptimizer;

import java.util.List;
import perf.galaxy.api.*;

public final class MyCompatAdapter implements GalaxyCompatAdapter {
    @Override public String id() { return "com.example.myoptimizer"; }
    @Override public String version() { return "1.4.2"; }
    @Override public String apiVersion() { return "1.0"; }
    @Override public List<String> yields() { return List.of(FeatureIds.RENDER_GENIR_BATCH); }
    @Override public ParallelPolicy parallelPolicy() {
        return new ParallelPolicy(List.of(), List.of("com.example.myoptimizer.unsafe.*"),
                List.of("com.example.myoptimizer.BossAI"), ListenerPolicy.DENY_UNKNOWN, 2);
    }
    @Override public PatchPolicy patchPolicy() {
        return new PatchPolicy(List.of("campaign-market-fastpath"), List.of(), List.of(), "com.example.myoptimizer");
    }
}
```

`META-INF/services/perf.galaxy.api.GalaxyCompatAdapter`：

```text
com.example.myoptimizer.MyCompatAdapter
```

构建（占位符以实际游戏根/星核包路径替换；不要打包 API 类）：

```text
javac -cp <星核包>/mods/galaxy-kernel/api/galaxy-api-1.0.0.jar -d build/classes MyCompatAdapter.java
jar --create --file <mod-root>/jars/myoptimizer-compat.jar -C build/classes . -C <resources> META-INF
```

## 11. 测试计划与实测结果（C4 交付 + B7 补全；计划 45 项全部覆盖，实测 55/55）

**C4 实测（0.70.0 历史快照；B7 补全，2026-12-23；最新 Zulu25 全量构建）**：`EXIT=0`；`TESTS passed=224 failed=0`（既有 151 + C4 55 + W4 12 + CT 6）；`TEST_COMPILE_OK sources=76`；6 项 AgentSmoke 全 OK（`AGENT_SMOKE_OK`/`AGENT_INDEX_SMOKE_OK`/`AGENT_FASTPATH_SMOKE_OK`/`AGENT_SCHEDULE_SMOKE_OK`/`AGENT_COMBINED_SMOKE_OK`/`AGENT_CT095_SMOKE_OK`）；`PATCH_DUMP_OK`；API jar 17 源/21 class、major 61、dist 与 mod 副本 SHA256 相同 `9bdb684a1510e486197df796f31263e7e6c15a2c7baed5d04ca6a765f73a76d8`（以最终构建为准）；JDK17 本轮未单独复跑 B7（此前 CT095 阶段绿）。**按组实际通过**：T1 10、T2 13、T3 6、T4 4 个测试覆盖 5 项、T5 6、T6 5、T7 4、T8 5、T9 1（离线微基准 `9.88 ns/op`）= **55/55**；45 项计划全部覆盖（T5/T6/T7/T9 缺口关闭）。**未证**：真实游戏 E2E、真实渲染线程 GL 输出、CT 实机战斗、性能 A/B；T9 实机热路径未测；`onGameSessionStart` 仅在宿主初始化期调用（非真实游戏事件点）；v1.0 无 `onReload`/热加载；真实游戏/Mod 生态未跑。结果待维护者独立复跑。

| 组 | 计划项 | 实际通过 | 覆盖点与期望 |
|---|---:|---:|---|
| T1 解析/校验 | 8 | 10 | 合法 JSON；缺字段；重复 key；未知 schema；非法 apiVersion；`../` 路径逃逸；超大文件/深层嵌套；未知枚举/未知字段告警忽略且不中断；`enabled_mods`/strict 等 |
| T2 版本/加载/ServiceLoader | 7 | 13 | `1.0`/`1.1` 接受、`2.0`/空/错格式/不一致拒绝并日志；provider 缺失 `SERVICE_NOT_FOUND`；重复 id `DUPLICATE_ID`；`adapterJar` 缺失仍保留 JSON-only；停用 Mod 不加载；converter 侧同 json 加载；**多 provider 全加载/确定性顺序/版本协商/隔离；≤256 清单/≤64 adapter/≤8MiB jar 拒绝；生命周期与异常隔离** |
| T3 异常隔离/熔断 | 6 | 6 | 各接口方法抛 `RuntimeException`/`Error`；构造器抛错；连续 4 次抛错累计 3 次 disable；ServiceLoader 坏文件；每次错误写结构化日志；其他 adapter 仍工作；`onRegister` 异常、worker 线程 hook 隔离 |
| T4 优先级/快照/模式 | 5 | 4（覆盖 5 项） | JSON+adapter 同时声明取保守并集；多 adapter 同 id；yield 与 disable 交集；`off`/`strict`/`default` 行为；快照不可变、运行期不可改（`conservativeUnion`/`conflictSelf`/`conflictDowngraded`/`modes`） |
| T5 并行消费 | 6 | 6 | `ParallelPolicy` deny/mainThreadOnly/allowClasses 逐 item 过滤 6 个 Aggressive*Batch（被拒 item 留主线、hook 仅主线程）；CT `DualLaneGate`/`ParallelAiRuntime` 逐 item 准入；`combat.ai.parallel`/`campaign.parallel` yield 不提交；`PerfRuntime.workers=1/嵌套` 既有覆盖；无规则默认允许 |
| T6 批次消费 | 5 | 5 | `denyStages`/`denyPhases` 后 gate/pending/outcome 一致；`FrameBatch` 入口短路；`mergeMarketPhases` 仅建议不覆盖宿主安全默认；既有批次回归；`campaign.parallel` yield 时 stage 不提交 |
| T7 渲染消费 | 4 | 4 | yield `render.genir-batch` 后 Frame/Executor/VertexInterceptor 字节码不变；deny 命中时真实 Frame 执行先 flush+rawAdd；Kinds 加载失败子 JVM 日志；`render.frame-probe` yield 不注册探针且不自动开探针；真实 premain yield 不注册 |
| T8 converter/agent | 3 | 5 | converter check/patch 对 fixture jar 的 yield/disable：marker 写 `yielded.<id>`、required 判定不误报、输出 `YIELDED_TO_MOD`；agent 按 feature/transformerId 跳过注册 + 结构化日志；回滚脚本 4 类用例仍 PASS |
| T9 性能/端到端 | 1 | 1（离线）+ 实机未证 | 空 mods/无 json/无 adapter：`hasHooks=false`、无 contributions；离线微基准 `COMPAT_T9_HOTPATH_NS_PER_OP=9.88`（1,000,000 次 × 4 路查询，阈值 <500 ns/op）；真实游戏 E2E 未跑 |
| **合计** | **45** | **55/55 PASS** | C4 55/55（T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1）；45 项计划全部覆盖；真实游戏 E2E/T9 实机未证 |

实现阶段附加要求：无 adapter 时热路径零接口调用；worker 线程 adapter 调用计数=0；JDK25 strict CFLH 下不引入点号名；独立副本实机验证（0.62 未实机）。【0.70.0 历史快照】以上 55 条为当时实测分母（含 B7 新增），真实游戏 E2E 不得记为通过；待维护者确认/独立复跑。
## 12. 弃用与兼容策略

- 1.x：只增不改；新字段可选；新功能 id/能力查询追加；旧清单无需修改。
- 弃用：先在文档与日志标注 `@Deprecated`/`DEPRECATED`（WARN 级别、每 Mod 一次），至少保留 1 个 minor；事件/字段在 2.0 移除。
- 2.0：主版本不兼容时旧清单整份跳过（不猜测语义）；引擎可并行保留旧 API/新 API 加载器一个过渡版本（由发布说明决定）。
- 功能 id 退役：状态 `RETIRED`，`yields` 无效果并记录原因；不得复用该 id 表示其他功能。
- `schemaVersion` 变更遵循与 `apiVersion` 相同规则。

## 13. 未证与限制

1. 【0.70.0 历史快照】本 API 已在 0.70.0（C4）实现并交付；B7 补全后 **C4 55/55**（计划 45 项全覆盖；T5/T6/T7/T9 缺口关闭），在最新 Zulu25 `TESTS 224/0` 内；API jar 17 源/21 class、仅 `perf/galaxy/api`、major 61、dist 与 mod 副本 SHA256 相同 `9bdb684a…76d8`（以最终构建为准）。**未实机（0.70.1 已发布）**；真实游戏 E2E、T9 实机热路径、真实渲染线程 GL、CT 实机战斗、性能 A/B 未证；JDK17 未单独复跑 B7；逐类字节码语义等价未证。
2. 分项 API 设计已对齐本文；实现阶段已编译并落地（API 17 源文件、jar 已产出），最终签名/构造器顺序以 `api/perf/galaxy/api` 源码为准；`safe` 语义已定（应用 JSON 声明但不加载 adapter 代码）并测试；热注册 API 未实现（v1.0 不承诺）。
3. CT 0.9.5 已近全量源码并入；`DualLaneGate`/`ParallelAiRuntime` 为源码审校树文件，B7 已接逐 item 准入（`combat.ai.parallel` yield + actor/AI 两类过滤）；CT 入口迁至 `CombatTurboPremain`（own-bundle 守卫）；真实战斗分帧/实机未跑。
4. 离线测试已覆盖 ServiceLoader 加载（含多 provider）、safe 模式不加载 adapter、异常隔离/fail-open、`enabled_mods.json` 无效 fail-open、`onRegister`/初始化期 `onGameSessionStart`/`onUnregister`；适配器类加载器（parent 选择、游戏 ModClassLoader 双份类）、`premain` 阶段读取 `enabled_mods.json` 的时机/权限、converter 侧独立加载器行为**仍未在真实游戏 JVM/Mod 目录实测**。
5. `FrameBatch` 入口短路 + `Aggressive*Batch`/CT 逐 item `ParallelPolicy` 已接线并由 B7 测试；`-Dstarsector.galaxy.frameBatch=false` 真关由 W4 单测覆盖；T9 空 mods 热路径为离线微基准 `9.88 ns/op`（本机单次观测），真实游戏热路径未测。
6. 回调阻塞/超 2ms 仅告警、无法抢占；多 adapter 冲突（`conflicts` 仅双方启用生效、DISABLE_OTHER/HALT 降级告警已测）、Mod 升级/禁用后重启行为、hook 热注册均未实测；多 provider 全实例化/校验，同 id 后续按 `DUPLICATE_ID` 跳过；v1.0 无 `onReload`/热加载，重载=旧快照 `onUnregister` + 新快照 `onRegister/onGameSessionStart`。
7. 安全边界：适配器不是沙箱；Mod 代码拥有与游戏相同 JVM 权限；本 API 不提供权限隔离保证。
8. 与官方启动器/游戏的 Mod 加载、依赖检查、`enabled_mods.json` 回写交互未实测（C4 写操作 grep 仅读 `enabled_mods`）；清单 `conflicts`/`requires` 仅策略提示，不替代官方逻辑。
9. 真实 92 Mod/旧存档/战斗场景兼容性未验证；Wave4 并行 AI 实机未验证；`-Dstarsector.galaxy.compat` 已由系统属性读取并测试模式语义，但未写入 launcher/config 界面。
10. 第三方 GLCommand 合批扩展未开放（需单独安全评审）；`patch` 让渡的 requiredOk 分母扣减已离线 CLI 实测（required 不计被 yield 项；真实原版 starfarer_obf.jar compat check `requiredOk=0/0`、临时副本 marker 写入），真实 Mod/回滚脚本 4 类端到端未测。
11. **B7 后残余**：真实游戏 E2E/渲染线程 GL/CT 实机战斗/性能 A/B；真实游戏空 mods 热路径开销；`onGameSessionStart` 为宿主初始化期调用而非游戏事件点；v1.0 无 `onReload`/热加载；同 id 多 provider 跳过语义；JDK17 未单独复跑；逐类字节码语义等价未证；Wave4 required guard 已于七轮最终认证 16/16（真实游戏实机仍未验证；用户报告 18/7/16/32 等外部参考未复跑）。
## 14. 参考与证据（仓库相对路径）

- API 消费点与行为：`src/perf/galaxy/agent/GalaxyAgent.java:32-46,108-139`、`src/perf/galaxy/agent/GenirBatchTransformer.java:54-71,73-112,215-290`、`src/perf/galaxy/render/GenirCommandBatcher.java:16-61,89-97`、`src/perf/galaxy/batch/FrameBatch.java:30-73,96-112`、`src/perf/galaxy/campaign/Aggressive*Batch.java`（`enabled/preAdvance` 与 `FrameBatch` 调用点）、`src/perf/galaxy/parallel/PerfRuntime.java:67-115,130-176`、`agentsrc/io/combatturbo/agent/ai/CombatWorkerPool.java:38-68`、`agentsrc/perf/galaxy/agent/GalaxyCombinedAgent.java:11-27`、`src/perf/galaxy/convert/GalaxyJarConverter.java:44-47,72-105,107-138,140-166,172-220,223-245,254-300,320-355`。
- 配置与状态：`config/galaxy-kernel.properties:37-38,83,87-92`、`mod/galaxy-kernel/config/combat_turbo.properties:37-38,83,87-92`、`core/RuntimeReportService.cs:94`。
- 公开文档：[MOD-MANAGER.md](archive/MOD-MANAGER.md)（`enabled_mods.json` 语义）、[FLAGS.md](FLAGS.md)（功能开关/默认值/已知冲突）、[PARALLEL-DESIGN.md](archive/PARALLEL-DESIGN.md)（统一 PerfRuntime 与战斗池适配）、[DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md)（W6 总设计/清理/环境边界）。
- C4 实现/验证证据（仓库相对路径）：`build/_b7_build.log`（`TESTS passed=224 failed=0`、C4 55/55、`TEST_COMPILE_OK sources=76`、6 项 AgentSmoke、`PATCH_DUMP_OK`；初版 `build/_compat_build.log` 的 190/39 已由 B7 取代）、`api/perf/galaxy/api/`（17 源）、`src/perf/galaxy/compat/`（9）、`test/perf/galaxy/compat/`（4 文件、55 条）、`src/perf/galaxy/agent/CompatTransformerPolicy.java`、`src/perf/galaxy/convert/ConverterCompat.java`；构建/测试/API 制品证据与残余未证详见 [DESIGN-0.70.0-COMPAT.md](archive/DESIGN-0.70.0-COMPAT.md) §2.4/§6/§7。
- 上游公开说明：Combat Turbo 0.9.5 `README.md:12,117,146-148,221-223`（硬冲突、Wave4 认证、退役实验补丁、strict CFLH 限制；上游自报，未由我方复跑）。
