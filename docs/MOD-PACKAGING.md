# Galaxy Kernel Mod 与第三方优化整合

> Stale: 2026-12-19 已复核

## 范围

把用户提供的第三方优化 Mod `<上游 Combat Turbo 源码>`（Starsector Combat Turbo v0.9.3，MIT，作者 yaoshi / Starsector Combat Turbo Contributors）**代码合并进 Galaxy Kernel 自有 JAR 构建**，不再在 `mods/galaxy-kernel` 中单独挂载上游 mod/agent JAR。

- 上游原始二进制仅作本地构建输入：`vendor/combat-turbo-agent.jar`（ASM 9.11.1 已替换）、`vendor/combat-turbo-mod.jar`；原始参考另存 `reference/combat-turbo-0.9.3`（不随公开包分发）。
- 合并后 Mod 只加载 `jars/galaxy-kernel-mod.jar`（含上游 `io.combatturbo.mod.*` + 我们的前端）；agent 只加载 `agent/galaxy-kernel-agent.jar`（含上游 `io.combatturbo.agent.*` + 我们的 `perf.galaxy.agent.*`，统一入口 `GalaxyCombinedAgent`）。
- 许可：保留 MIT LICENSE、ASM 3-Clause 与上游 README/CHANGELOG；上游作者署名保留。

## 为什么修改 agent 的 ASM

用户当前游戏由 Miko/JDK28 启动；其他 javaagent（fr.jar）会把 class 版本升级到 major 72。上游 agent 内嵌的 ASM 9.7.1 最高只支持 major 68，导致 24 项补丁 `FAILED_VERIFY: Unsupported class file major version 72`。

处理：

- 使用 OW2 ASM 9.11.1（asm/asm-tree/asm-commons/asm-analysis/asm-util）重新定位到上游使用的 `io.combatturbo.shaded.org.objectweb.asm` 包；
- 只替换 agent jar 中的 shaded ASM 类；保留原 Manifest 与全部 `io.combatturbo.agent.*` 类；
- 哈希：上游 agent `586A6E10…`；替换后 `1FA9A11D…`；
- 许可：ASM BSD 3-Clause，随包保留 `THIRD-PARTY-ASM.txt` 与 MIT 许可；
- 工具：`tools/AsmRelocate.java`（本地构建器，不参与运行时）。

## Mod 结构

```text
mod/galaxy-kernel/
  mod_info.json                 # id=galaxy_kernel, 只指向 galaxy-kernel-mod.jar
  jars/galaxy-kernel-mod.jar    # 上游 io.combatturbo.mod.* + 我们的混合前端
  agent/galaxy-kernel-agent.jar # 上游 agent（含 ASM 9.11.1）+ 我们的 agent 类 + GalaxyCombinedAgent
  config/combat_turbo.properties
  LICENSE-COMBAT-TURBO-MIT.txt
  THIRD-PARTY-ASM.txt
  README-UPSTREAM.md / CHANGELOG-UPSTREAM.md
  README.md
```

- 统一 agent `manifest`: `Premain-Class: perf.galaxy.agent.GalaxyCombinedAgent`；它先调用 `io.combatturbo.agent.AgentMain.premain`，再调用我们的 `perf.galaxy.agent.GalaxyAgent.premain`。
- 统一 Mod 插件 `modPlugin: perf.galaxy.mod.GalaxyKernelModPlugin`；内部委托同 jar 中的上游 `TurboModPlugin`。
- 构建：`build.ps1` 从 `vendor/` 提取上游类并合并；输出 `MOD_FRONTEND_JAR_OK`、`COMBINED_AGENT_JAR_OK`。

## 安装与回滚

```powershell
# 统一安装：复制 Mod、给启动文件加 agent、启用 Mod、检查/应用 JAR 转换
pwsh -NoProfile -File scripts\Install-GalaxyKernel.ps1 -GameRoot <游戏根>

# 卸载 agent 与 Mod 启用项（默认保留 Mod 文件夹）
pwsh -NoProfile -File scripts\Uninstall-GalaxyKernel.ps1 -GameRoot <游戏根> -RemoveModFolder
# 如需同时还原游戏 JAR：在卸载命令追加 -RestoreJar
```

- 启动文件备份：`*.bak-galaxykernel-<时间戳>`（`vmparams`、`Miko_Simple.txt` 等）。
- agent 必须位于启动参数中，且 `galaxy_kernel` 需在 `mods\enabled_mods.json` 启用。
- agent 的 `-javaagent` 放在现有 javaagent 前，使用相对路径；配置路径通过 `=...` 显式给出。

## Galaxy Kernel 前端

- `jars/galaxy-kernel-mod.jar` 内同时含 `perf.galaxy.mod.GalaxyKernelModPlugin` 与上游 `io.combatturbo.mod.*`；`modPlugin` 是前端类，它实例化并委托上游 `TurboModPlugin`（保留 Ctrl+Shift+F7 面板），并输出 Galaxy Kernel 状态：
  ```text
  Galaxy Kernel 自动分核：8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true
  ```
- 状态在 `onApplicationLoad`/`onGameLoad` 写日志（`perf.galaxy.mod.GalaxyKernelModPlugin`）、尝试写 `logs/galaxy-kernel-status.txt`，进入存档时调用 `CampaignUI.addMessage`。
- 前端只读 marker 和辅助类；JAR 未转换时显示 `未转换` 并安全降级；不改写存档数据。

## 当前本机安装状态（2026-12-19）

- `mods/galaxy-kernel` 已安装；`mods/enabled_mods.json` 已包含 `galaxy_kernel`；`GalaxyKernelLauncher.exe`/`GalaxyKernelLauncherSilent.exe` 在游戏根，`Miko_Rouge.bat`/`Launch_Silently.bat` 已接入主线程 P-core 亲和（旧 java 启动保留回退）；
- 合并后仅保留 `jars/galaxy-kernel-mod.jar` 与 `agent/galaxy-kernel-agent.jar`；旧 `combat-turbo-mod.jar`/`combat-turbo-agent.jar` 已移除；
- `Miko_Simple.txt` 与 `vmparams` 的 agent 行已迁移到 `agent/galaxy-kernel-agent.jar`；
- live `starfarer_obf.jar` 已升级为 `all` 转换（`28244E0B…`，含 Market 商品并行 + 星系 60 槽调度 + eMod 输入缓存；来自原始备份 `3B8B6A7A…`），备份/状态保留；
- 已用安装后的 `Miko_Simple.txt` 启动并进入新战役：进程存活、无新 VerifyError/ClassFormatError/NoClassDefFoundError；前端状态 `8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`；
- 合并后 `jcmd` 可见 `StarSystemSchedule$State`、`GalaxyParallel` lambda、`GalaxyKernelModPlugin`、`TurboModPlugin`；agent 日志各目标 `APPLIED`（含 Market/MutableStat、BaseCampaignEntity、Memory）；
- `tesselator-bounds-cache` 因 incoming transformation drift 自动 `SKIPPED_STRUCTURAL`（Fail-Open）；
- 当前仅达到“启动/类变换验证”，未在合并安装后进入生涯/战斗做完整 A/B；未做全 MOD 回归；
- 退出测试用的游戏进程后无残留 java。

## 未验证 / 边界

- 合并 JAR 已通过构建、41 单测、真实新战役加载、前端状态/线程/类证据验证；上游战斗 15 项、多核 AI 与 12 项并发守卫、大地图 3 项分配优化的完整战斗 A/B 仍未逐项实测。
- 上游实验性渲染合批、fleet broadphase、reach cache 等仍按其默认关闭；不修改画面/显卡设置。
- 已知互斥：StarsectorParallel、SSOptimizer；用户现有 AITweaks、BoxUtil、hypernova、fr 等组合按运行日志继续观察。
- 用户当前 live JAR 已为 `all`（含 Market 商品白名单并行与 CampaignEngine 星系调度），与上游 agent 的 Market/MutableStat 改造共存；all JAR 启动验证中 agent 多数补丁 APPLIED（含 Market/MutableStat），无新类/栈帧/NPE/初始化错误；临时补丁 JAR 与 all JAR 均已验证。
