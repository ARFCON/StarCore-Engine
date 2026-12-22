# Combat Turbo 0.9.5 — Galaxy Kernel 源码内化记录（CT095-063-IMPL / CT095-063-SRC-VINE）

本目录是 Galaxy Kernel 0.63 对上游 **Starsector Combat Turbo 0.9.5** 的源码内化/审校树；运行时组合 agent 中 CT 自身类全部来自本目录源码 + `agentsrc` adapter（不再解包 vendor 的 CT 自身类；仅 shaded ASM 9.9.1 从 vendor 二进制提取）。

## 1. 参考输入与工具哈希
- 参考包：上游 Combat Turbo 0.9.5 发行包（用户提供；无 `.java` 源码）
- 上游 agent jar：`vendor/combat-turbo-agent.jar`（原参考 `agent/combat-turbo-agent.jar`），929,447 B，SHA256 `e1d07846db453d6b1e77a062baed61f3b8fbc8be2854584b29587d75fd60ce31`
  - 380 classes = 237 CT 自身类 + 143 shaded ASM 9.9.1 类（`io/combatturbo/shaded/**`）
  - manifest：`Implementation-Version: 0.9.5`，`Premain-Class: io.combatturbo.agent.CombatTurboPremain`，`Can-Redefine-Classes/Can-Retransform-Classes: true`
- 上游 mod jar：`vendor/combat-turbo-mod.jar`，21,780 B，SHA256 `7eecd52436ea36132af98550b43b4cf4110719fd10b7f33b900a13aad94ccda6`，8 classes
- CFR 0.152：CFR 0.152，2,162,315 B，SHA256 `f686e8f3ded377d7bc87d216a90e9e9512df4156e75b06c655a16648ae8765b2`
- Vineflower 1.11.1：Vineflower 1.11.1，1,847,869 B，SHA256 `a615d07ddbbcd489369674f40e42df639c32be95410890b38f173d5c1e2ea39c`（Maven Central `org/vineflower/vineflower/1.11.1/vineflower-1.11.1.jar`）
- 参考包实测报告：上游 0.9.5 兼容性与基准测试报告 等（用户提供；未改写）。

## 2. 源码树与编译数字（最终）
- `src/` 93 个 `.java`（237 个 CT 自身类）；`mod-src/` 4 个 `.java`（8 个 mod 前端类）。
- CFR 0.152 首轮：46/93 源文件可编译（81 类），46/93 因 CFR 产物不可编译。
- Vineflower 1.11.1 追加：对 vendor 0.9.5 agent jar 的 CT 自身类（排除 shaded）反编译到 临时工作目录（93 个 `.java`；shaded 输出已删除），替换 CFR 的 46 个文件：
  - 22 个文件 Vineflower 产物直接编译通过。
  - 24 个文件仅做小类型/泛型/局部变量修正后全部编译通过；明细：`AiThreatEvalFastloopPatch`、`AttackAIFastpathPatch`、`BytecodeChecks`、`CollisionGridPatch`、`CombatEngineFogCachePatch`、`DamageColorCachePatch`、`EntitiesANoBoxingPatch`、`FleetManagerDeployedIndexPatch`、`FogOfWarRevealPatch`、`GameSymbols`、`RandomAccessLoop`、`TessShape`、`TessTemplate`、`ai/BehaviorCommitPatch`、`ai/CollectionGuardPatch`、`ai/ParallelAiLoopPatch`、`ai/ParallelAiRuntime`、`ai/SharedStatePatches`、`ai/ThreatShipSnapshot`、`campaign/FleetBroadphase`、`campaign/ModProfilerRuntime`、`campaign/ReachCachePatch`、`render/SpriteScopePatch`、`render/Wave5Render`。
  - 其中非平凡但等价的局部改写：`TessTemplate`（unconditional pattern → 类型化 null 检查）、`SpriteScopePatch`（循环变量复用 LabelNode → 独立 `LabelNode var20`，保留 try/catch 范围起点）、`BytecodeChecks`（int 布尔 → `!= 0`）、`ParallelAiRuntime`（多 catch 公共类型 → `Throwable`）；`FastGridState`（Vineflower 产物自带 `$VF` finally semaphore 注释）已人工审阅：异常/正常路径清理语义保留，未改源码。
  - 逐文件编译结果：结果表（首轮 22 OK/24 FAIL；24 个 FAIL 均已手工修后单独编译通过）。
- **最终数字**：
  - 源码编译：**92/93** agent 源文件 → **236 个 class**（`SOURCE-COMPILE.txt`，含 Vineflower 46 个）；
  - adapter 覆盖：**1/93**（`io/combatturbo/agent/ai/CombatWorkerPool.java` 由 `agentsrc/` 适配 `PerfRuntime` 源码编译，覆盖 vendor 同名类）；
  - **CFR/Vine 回退：0/93**（`CFR_UNCOMPILABLE.txt` 已清空列表）；
  - 93 个源文件在树中均有源码（46 首轮 + 46 Vine + 1 上游 CombatWorkerPool 文件保留审校）；
  - 最终组合 agent 中 CT 自身类 **238** = 236 source（92 文件）+ 1 adapter（CombatWorkerPool）+ 1 新增 `GalaxyBvhGuard`；**vendor CT 自身类未变 0 类**（已核对 `unsourced_ct_classes=0`）；vendor 仍提供 shaded ASM 9.9.1 **143 类**；unshaded ASM 9.11.1 **78 类**；`perf/galaxy` 308 类。
- mod 源码：4/4 编译通过 → 8 个 class（100% 源码构建，1 处 CFR 类型修复见 §3）。

## 3. 手工修改的上游源码（fork 部分）
1. `src/io/combatturbo/agent/CombatTurboPremain.java`（首轮）：CFR 类型修复；新增 `ownBundle()`；own-bundle 跳过 STARCORE token 检测，保留 SSOptimizer/外部 CT/duplicate 检测；`findPropertyToken` 白名单 `starsector.galaxy.*`/`starsector.starcore.*` 并改包内可见。
2. `src/io/combatturbo/agent/TurboRuntime.java`（首轮）：CFR 泛型修复；`WAVE4_REQUIRED_IDS` 改为可变 `ArrayList`；新增 `replaceWave4RequiredId(oldId, newId)` seam。
3. `mod-src/io/combatturbo/mod/TurboControlDialogPlugin.java`：`object.setEnabled` → `ButtonAPI toggleButton` 类型修复。
4. `src/io/combatturbo/agent/ai/Wave4Ai.java`：未改；`REQUIRED` 与 `TurboRuntime.WAVE4_REQUIRED_IDS` 共享可变列表。
5. Vineflower 46 个替换文件：见 §2 的 24 个类型/泛型/局部变量修正；其余 22 个未改语义/正文（仅保留 Vineflower 输出）。

## 4. 构建整合（`build.ps1`，2026-12-23 Vine 更新）
- CT agent 92 源文件编译到 `build/ct-agent-classes`（236 类）；mod 4 源文件 → 8 类。
- 组合 agent：解包 `dist/galaxy-agent.jar` + `vendor/combat-turbo-agent.jar`；**只复制 vendor 的 `io/combatturbo/shaded`（143 类 ASM 9.9.1）**，不再复制 vendor 的 CT 自身类；随后覆盖 `ct-agent-classes`（236 类）与 `combined-agent-classes`（3 个 adapter 类：`GalaxyCombinedAgent`、`GalaxyBvhGuard`、`CombatWorkerPool`）；保留 `META-INF/THIRD-PARTY-ASM.txt`；manifest `Implementation-Version: 0.9.5`、`Premain-Class: perf.galaxy.agent.GalaxyCombinedAgent`。
- 最终归档（Zulu25 构建）：`mod/galaxy-kernel/agent/galaxy-kernel-agent.jar`，**1,645,175 B**，SHA256 `dbc589821095110a9a4371bf639eb208787967724e5a56ef3165ca204f24f176`；entries 812（CT 自身 238、shaded 143、unshaded ASM 78、`perf/galaxy` 308）；`mod/galaxy-kernel/jars/galaxy-kernel-mod.jar`，25,265 B，SHA256 `aadccdafae1f321242707ec33705f496c8497bcdaddd78dae74c0fd0f6fd4014`。
- 审校备份与历史构建记录不随公开树分发。

## 5. 验证（最终）
- 构建日志：Zulu25 与 Microsoft JDK17 两轮均在本地退出 0（日志不随公开树分发）。
- 两份均：`CT_AGENT_SOURCE_COMPILE_OK sources=92 classes=236`、`CT_MOD_SOURCE_COMPILE_OK sources=4 classes=8`、`TESTS passed=208 failed=0`、`AGENT_SMOKE_OK`/`AGENT_INDEX_SMOKE_OK`/`AGENT_FASTPATH_SMOKE_OK`/`AGENT_SCHEDULE_SMOKE_OK`/`AGENT_COMBINED_SMOKE_OK`/`AGENT_CT095_SMOKE_OK`、`PATCH_DUMP_OK` 与全部 behavior/shadow OK。
- Zulu25 `AGENT_CT095_SMOKE`（20 个安全目标类）：`APPLIED=11 / DISABLED=11 / WAITING=31 / SKIPPED_STRUCTURAL=0 / FAILED_VERIFY=0`；`CflhNameVerifierProbe: strict=true java=25`；`Startup summary: Combat Turbo 0.9.5`；入口日志 `active=true ... version=0.9.5` 与 `BVH_GUARD certified`。
- 未跑真实游戏 live/战斗性能；用户报告 18/7/16/32、19 skipped 等仍为外部参考未复跑；`SKIPPED_STRUCTURAL=0` 仅限 20 类 smoke，不能代表完整启动。
