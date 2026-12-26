# Combat Turbo 0.9.5 — Galaxy Kernel 源码内化记录

本目录是 Galaxy Kernel（星核引擎）对上游 **Starsector Combat Turbo 0.9.5**（MIT）的源码内化/审校树；运行时组合 agent 中 CT 自身类全部来自本目录源码 + `agentsrc` adapter，仅 shaded ASM 9.9.1 从 `vendor/combat-turbo-agent.jar` 二进制中提取。

## 1. 参考输入
- 参考包：上游 Combat Turbo 0.9.5 发行包（无 `.java` 源码）。
- 上游 agent jar：`vendor/combat-turbo-agent.jar`，929,447 B，SHA256 `e1d07846db453d6b1e77a062baed61f3b8fbc8be2854584b29587d75fd60ce31`（构建必需：提取 shaded ASM 9.9.1）。
  - 380 classes = 237 CT 自身类 + 143 shaded ASM 9.9.1 类（`io/combatturbo/shaded/**`）。
  - manifest：`Implementation-Version: 0.9.5`、`Premain-Class: io.combatturbo.agent.CombatTurboPremain`、`Can-Redefine-Classes/Can-Retransform-Classes: true`。
- 上游 mod 前端已由 `mod-src/` 源码重建（8 个 class），不再使用上游 mod jar 二进制。
- 反编译/参考工具：CFR 0.152、Vineflower 11.1.1（仅作反编译来源参考，不随本仓库分发）。

## 2. 源码树与编译数字
- `src/` 93 个 `.java`（237 个 CT 自身类）；`mod-src/` 4 个 `.java`（8 个 mod 前端类）。
- 源码编译：**92/93** agent 源文件 → **236 个 class**（`SOURCE-COMPILE.txt`）；
- adapter 覆盖：**1/93**（`io/combatturbo/agent/ai/CombatWorkerPool.java` 由 `agentsrc/` 适配 `PerfRuntime` 源码编译，覆盖上游同名类）；
- 反编译回退：**0/93**（`CFR_UNCOMPILABLE.txt` 为空列表）；93 个源文件在树中均有源码；
- 最终组合 agent 中 CT 自身类 **238** = 236 source（92 文件）+ 1 adapter + 1 新增 `GalaxyBvhGuard`；`vendor/combat-turbo-agent.jar` 的 CT 自身类未编译进组合 agent（已核对 `unsourced_ct_classes=0`）；vendor 提供 shaded ASM 9.9.1 **143 类**；unshaded ASM 9.11.1 **78 类**；`perf/galaxy` 308 类。
- mod 源码：4/4 编译通过 → 8 个 class（100% 源码构建）。
- 首轮 CFR 0.152 中 46/93 源文件可编译；Vineflower 11.1.1 对剩余 46 个反编译产物，其中 22 个直接编译通过、24 个经小类型/泛型/局部变量修正后全部通过；逐文件说明见 `src/` 与 [README.md](README.md)。

## 3. 手工修改的上游源码（fork 部分）
1. `src/io/combatturbo/agent/CombatTurboPremain.java`：CFR 类型修复；新增 `ownBundle()`；own-bundle 避免与星核自身路径冲突，保留 SSOptimizer/外部 CT/duplicate 检测；`findPropertyToken` 白名单 `starsector.galaxy.*`/`starsector.starcore.*` 并改包内可见。
2. `src/io/combatturbo/agent/TurboRuntime.java`：CFR 泛型修复；`WAVE4_REQUIRED_IDS` 改为可变 `ArrayList`；新增 `replaceWave4RequiredId(oldId, newId)` seam。
3. `mod-src/io/combatturbo/mod/TurboControlDialogPlugin.java`：`object.setEnabled` → `ButtonAPI toggleButton` 类型修复。
4. 其余来源与许可：上游 Combat Turbo 0.9.5 为 MIT（见 `LICENSE`）；shaded ASM 9.9.1 与 unshaded ASM 9.11.1 为 BSD-3-Clause（见 `THIRD-PARTY-ASM.txt`）；上游原始 README/CHANGELOG 保留在 [README.md](README.md)、[CHANGELOG.md](CHANGELOG.md) 与 `mod/galaxy-kernel/README-UPSTREAM.md`。

## 4. 许可与边界
- 本目录源码/修改随星核引擎以 MIT 分发；上游 Combat Turbo 0.9.5 版权归其作者（yaoshi / Starsector Combat Turbo Contributors）。
- `vendor/combat-turbo-agent.jar` 为上游 MIT 二进制参考输入（仅用于提取 shaded ASM 9.9.1，随构建使用，不随最终 Mod 包以该文件名分发）。
- 不包含游戏本体类文件、完整游戏 JAR 或商业资源；请自备正版游戏。
