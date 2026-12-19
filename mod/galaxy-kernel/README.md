# Galaxy Kernel 多核无损性能优化

本目录是 **Galaxy Kernel** 的 Starsector Mod 前端，整合两部分：

1. **Galaxy Kernel 战役 JAR 补丁**：由我们的 `galaxy-converter` 在游戏启动前写入 `starfarer_obf.jar`，默认 `profile=all`，包含索引、fastpath、Economy 市场调度、Market 商品白名单并行、CampaignEngine 星系 60 槽调度与 eMod 输入缓存。
2. **已合并的上游 Combat Turbo 0.9.3 代码（MIT）**：`jars/galaxy-kernel-mod.jar` 内同时包含 `io.combatturbo.mod.*` 与我们的前端类；`agent/galaxy-kernel-agent.jar` 内同时包含上游 `io.combatturbo.agent.*`（含 ASM 9.11.1）与我们的 `perf.galaxy.*` agent 类，统一入口为 `perf.galaxy.agent.GalaxyCombinedAgent`。不再单独加载上游 JAR；保留 `Ctrl+Shift+F7` 游戏内状态面板。
3. **Galaxy Kernel 前端**：`perf.galaxy.mod.GalaxyKernelModPlugin` 委托同一 jar 内的上游插件启用热键，并在应用加载/进入存档时向日志与大地图消息输出自动分核 worker 数/逻辑核数、converter profile、商品并行、星系调度与 eMod 缓存状态；JAR 未转换时显示 `未转换` 并安全降级。

## 版权与许可

- `jars/galaxy-kernel-mod.jar` 与 `agent/galaxy-kernel-agent.jar` 中包含 **Starsector Combat Turbo v0.9.3** 的类（`io.combatturbo.*`），作者 **yaoshi / Starsector Combat Turbo Contributors**；上游 README/CHANGELOG 与 `config/combat_turbo.properties` 一并保留；
- 上游采用 **MIT License**，见 `LICENSE-COMBAT-TURBO-MIT.txt`；
- 上游内嵌重定位 OW2 ASM 9.11.1，见 `THIRD-PARTY-ASM.txt`；
- 本目录修改了 Mod 元数据、目录组织、构建合并、统一 agent 入口与安装整合；上游类被并入我们的 JAR。
- 为兼容 JDK28 运行时（class file major 72），已将上游内嵌的 ASM 9.7.1 替换为 9.11.1（包名仍为 `io.combatturbo.shaded.org.objectweb.asm`）；升级前原件哈希 `586A6E10…`，升级后 `1FA9A11D…`；原始上游 JAR 保存在本地 `vendor/`/reference，不随公开包分发。

## 启用方式

必须同时满足：

1. 游戏本体 JAR 已由 `galaxy-converter` 处理（默认 `profile=all`）；
2. 游戏启动参数已加载 `agent/galaxy-kernel-agent.jar`（`-javaagent`），且本 Mod 在启动器中勾选启用。

使用配套安装器（在 Galaxy Kernel 交付包根目录）：

```powershell
pwsh -NoProfile -File scripts\Install-GalaxyKernel.ps1 -GameRoot <游戏根>
```

安装器会：
- 将本 Mod 复制到 `mods\galaxy-kernel`；
- 给现有启动文件（`vmparams`、`Miko_Simple.txt` 等）追加/迁移 `-javaagent` 到合并 agent，并保留备份；
- 确认/应用战斗 JAR 补丁；
- 在 `mods\enabled_mods.json` 中启用 `galaxy_kernel`（带备份）。

也可手动添加启动参数（启动工作目录通常为 `starsector-core`）：

```text
-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties
```

## 游戏内控制面板

大地图按 `Ctrl + Shift + F7` 打开上游原生风格状态面板，可查看 Agent/补丁状态、暂停/恢复多核 AI、保存开关。用户设置位于 `saves/common/combat_turbo_user.properties.data`。

## 验证记录（2026-12-19）

- 修复 JDK28/fr.jar 导致的 `Unsupported class file major version 72` 后，`campaign-market-fastpath`、`wave4-ai-guard-mutable-stat`、`BaseCampaignEntity`、`Memory` 等目标在探测中 `APPLIED`。
- 使用安装后的 `Miko_Simple.txt` 启动 45 秒：进程存活；新日志无 `VerifyError` / `ClassFormatError` / `NoClassDefFoundError`；多数补丁 `APPLIED`。
- `tesselator-bounds-cache` 因 incoming transformation drift 自动 `SKIPPED_STRUCTURAL`；实验性渲染项按配置仍为 `DISABLED`。
- 验证缺口：尚未在合装后进入完整生涯/战斗进行 A/B；Ctrl+Shift+F7 面板与全部上游补丁未逐项实测。

## 边界

- 上游 Agent 不改写任何第三方 Mod 类或 JAR；遇到未知结构自动回退原样。
- 上游实验性渲染合批等可选开关默认关闭；不会修改画面/显卡设置。
- 已知不兼容：`StarsectorParallel`、`SSOptimizer`；与 `BoxUtil`、`AITweaks` 等的组合按上游文档执行。
- 完整说明（上游）：`README-UPSTREAM.md`、`CHANGELOG-UPSTREAM.md`。

