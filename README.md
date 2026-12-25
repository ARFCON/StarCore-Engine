<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# 星核引擎 · StarCore Engine

![Release](https://img.shields.io/badge/release-v0.70.1%20stable-blue) ![Main](https://img.shields.io/badge/main-0.71.0--dev-orange) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange) ![License](https://img.shields.io/badge/license-MIT-green) ![Docs](https://img.shields.io/badge/docs-%E4%B8%AD%20%2F%20EN-blue)

> **版本与发布状态**：本页对应 `main` 开发版 **0.71.0（版本号占位）**；**0.71 开发版已实现并通过本地离线/场景验收；GitHub Release 未发布，最新正式版仍为 [v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)；真机/用户环境/真实网络未全证**，不构成超出验证范围的承诺；**不自动发布 Release、不自动部署**。
> **0.71 开发版最新本地验证**：最终全量构建（JDK17）exit 0、`MAIN sources=170` / `API=17` / `test sources=77`、`TESTS 218/0`、`AGENT`/`CORE`/`LAUNCHER` OK、`AGENT_*SMOKE_OK`、`PATCH_DUMP_OK`；C# 夹具 8/74/0；`Test-GalaxyEnv -SkipPwsh 431/0`；`FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`；UI verify 15/15；VO Resolve 3/3（真实网络，限额余 36）；Moci guard 离线 TestMain 218/0 含 2 新测。详见 [docs/TESTING.md](docs/TESTING.md) §1。
> 完全免费、开源（MIT）；非 Fractal Softworks 官方项目；不包含 Starsector 游戏本体或任何 Java 运行时。

星核引擎（StarCore Engine）是面向 **Starsector 0.98a-RC8（Windows）** 的可视化性能与兼容控制台：把安装/更新、Java 17+ 选择、启动参数构造、JAR 与运行时优化、兼容修复、Mod 管理、游戏设置、备份回滚和可选组件工坊集中在一个窗口里。

## 核心特性

| 状态 | 能力 | 说明 |
|---|---|---|
| 0.70.1 已发布 | Java 17+ 由用户自备 | 不捆绑、不下载、不安装 Java；按 `--java` → 配置 `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 解析，低于 17 阻止启动。 |
| 0.70.1 已发布 | 启动参数自建 | 启动器自行构造 classpath、主类、`--add-opens`、agents、safe-mode、内存参数；保留 4 个校验关闭标志与 `useLegacyMergeSort`；不读取/生成旧 Miko 与 `vmparams` 启动参数。 |
| 0.70.1 已发布 | 兼容修复与回滚 | 自动处理 LunaLib `frfix` 类注入与过期字体 DDS 缓存，先备份、支持回滚；旧 `Miko_Rouge.bat` 备份后改写；VIC 兼容修复。 |
| 0.70.1 已发布 | 可选组件工坊 | FR、Hypernova、VramOptimizer 均可选、默认不勾选、不强制安装；仅在手动勾选后从官方 Releases 渠道下载。 |
| 0.71 开发版已实现（Release 未发布） | Java 自动检测与切换 | 后台扫描本机 Java 并缓存结果（含低版本提示），显示版本/厂商/路径；主页显示当前 Java 并可切换/重新检测/浏览 `java.exe`；所选失效自动回退；不下载不安装；C# 夹具 8/74/0 含相关用例。 |
| 0.71 开发版已实现（Release 未发布） | 主页与菜单整合 | 3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（游戏目录/Java/可选组件）+ 6 个常用磁贴；1280×920 不滚动、1000×680 可滚动、无重叠；UI verify 15/15；低频/危险操作收进更多/高级。 |
| 0.71 开发版已实现（Release 未发布） | FleetCounts 安全回退 | fail-open：空成员/空 stats/预期异常时失效并回退原版逻辑，不崩溃、不复用旧缓存；`fleetCacheMetrics`（默认 false）控制观测计数与限频失败日志；同类缓存一并加固。 |
| 0.71 开发版已实现（Release 未发布） | VO 版本匹配 | 按当前游戏版本选择兼容官方 VramOptimizer 发行版；无兼容版明确报错；真实网络 Resolve 3/3（限额余 36）；DDS 转换仍需手动 `DDSCreator.exe`；更多版本/网络未全证。 |
| 0.71 开发版已实现（Release 未发布） | Moci RenderGuard | 仅对 `SparkRenderer` 的 `render`/`cleanup`/`deleteGpu` 兜底：首次异常后禁用并只记一次日志，可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；不修渲染根因、不改 Mod；用户环境未实机；离线 TestMain 含 2 新测。 |

## 架构图

```mermaid
flowchart LR
  U[用户] --> C[GalaxyKernelCore 控制台]
  C --> E[Configure-GalaxyEnv 环境安装/修复/卸载]
  C --> J[JavaDiscovery / JavaRuntime]
  J --> L[GalaxyKernelLauncher]
  E --> R[游戏根 / mods / 配置 / 备份与回滚]
  L --> G[Starsector 0.98a-RC8]
  L --> A[Galaxy Agent: ASM / Compat / 并行与缓存]
  A --> G
  A -. 缓存不可计算时回退原版 .-> G
  C -. 手动可选 .-> W[组件工坊: FR / Hypernova / VramOptimizer]
  W -. GitHub 官方 Releases 下载 .-> G
```

## 0.71 开发版已实现（本地离线/场景验收通过；Release 未发布）

**0.71 开发版已实现并通过本地离线/场景验收**；GitHub Release 未发布、最新正式版仍为 **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**；真机/用户环境/真实网络未全证，不构成超出验证范围的承诺。最新本地验证：最终全量构建（JDK17）exit 0、`MAIN sources=170`/`API=17`/`test sources=77`、`TESTS 218/0`、`AGENT`/`CORE`/`LAUNCHER` OK、`AGENT_*SMOKE_OK`、`PATCH_DUMP_OK`、C# 夹具 8/74/0、`Test-GalaxyEnv -SkipPwsh 431/0`、`FastVerify ps51 434/0 + pwsh7 434/0 = 868/0`、UI verify 15/15、VO Resolve 3/3（真实网络，限额余 36）、Moci guard 离线 TestMain 218/0 含 2 新测；详见 [docs/TESTING.md](docs/TESTING.md) §1。

### 1. Java 自动检测与切换
- 已实现：扫描来源 `JAVA_HOME`、`PATH`、游戏根 `jre`、注册表（JavaSoft / Adoptium / Microsoft / Zulu / BellSoft / Corretto 等）、常见安装目录与用户 toolchain/`.jdks` 目录。
- 后台扫描并缓存结果；列出候选 Java 的版本、厂商、路径并去重；低于 17 的候选给出低版本提示并标记不可用；**不下载、不安装 Java**。
- 主页显示当前 Java（版本/来源/路径/数量）与「更换 Java」入口；弹窗支持选择并保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`/JDK 目录。
- 所选 Java 失效时给出提示并回退自动选择顺序；C# 夹具 8/74/0 含 JavaDiscovery/JavaPreferences 用例；真实多 Java 环境/用户环境未全证。

### 2. 主页与菜单整合
- 已实现：总览 3 个主操作：**一键安装/更新、启动游戏、选择/识别目录**。
- 3 张状态卡：**GAME 游戏目录、JAVA 启动环境、COMPONENTS 可选组件**；6 个常用磁贴：**Java 管理器、组件工坊、Mod 管理器、游戏配置、功能与优化、备份与回滚**。
- 管理员启动、优先启动、更新软件、卸载、激进并行等入口收纳到「更多/高级」；左侧导航分「开始/游戏/工具/高级」组，保留全部入口；三步引导：选目录 → 安装 → 启动。
- 布局已验证：1280×920 不滚动、1000×680 可滚动、无重叠；UI verify 15/15（smoke-pages/uninstall/java、两种分辨率 dump 与截图）；真机/人工全页点击未全证。

### 3. FleetCounts 安全回退
- 已实现：缓存计算遇到空成员、空 `stats`、空成员列表或预期数据异常时 fail-open（标记不可用/签名不可用并回退原版 `CampaignFleet.updateCounts()`），不崩溃、不复用旧 base 值。
- `fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；观测不破坏 fail-open 路径。
- 同类运行时缓存（FleetStrength、TacticalModuleStrength、advance 钩子等）一并加固；TestMain 218/0 通过；0.70.1 不包含该修复；真机/用户环境未全证。

### 4. VO（VramOptimizer）版本匹配
- 已实现：读取当前游戏版本，从官方 GitHub Releases 选择兼容的 `win-x64-sc.zip` 发行版；过滤 draft/prerelease，并按目标游戏版本匹配。
- 真实网络 Resolve **3/3 通过**：`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36。
- 无兼容版或网络失败时给出明确错误并保留现有可用组件，不静默装错版本；VramOptimizer 的 DDS/BC7 转换仍需外部 `DDSCreator.exe` 手动执行；C# 夹具 8/74/0 含 VramVersionSelection 用例；真机/更多游戏版本/网络条件未全证。

### 5. Moci RenderGuard（仅兜底，不宣称修复渲染根因）
- **已确认事实**：用户反馈 Moci Hi-V 光剑命中风险矿业余晖纳米疫群护盾时触发 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常，最终 `CombatMain` 退出码 1。Moci 公开仓库 `erenamochizuki/Moci-ShipPack` 的 `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` 中，`SparkRenderer.render` 直接使用 LWJGL；`initGpu` 捕获了异常，但 `render` 的 `finally` 仍调用 `ARBVertexArrayObject.glBindVertexArray(oldVao)`（用户日志栈第 757 行），无上下文时异常会逃出并导致整局退出。
- 是否由 FR 渲染线程触发仍在排查中，尚未定论。
- **0.71 开发版已实现（本地离线验证）**：Moci RenderGuard 仅对 `Moci_MeleeHitEffects$SparkRenderer` 的 `render` / `cleanup` / `deleteGpu` 方法做 fail-open 兜底；首次 `Throwable` 捕获后禁用该渲染器并仅记录一次日志（`MOCI_RENDER_GUARD disabled=true ...`），后续 `render` 直接返回；不修改用户 Mod、不修改其它类/方法、**不修复渲染根因**；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 218/0 含 2 项新测。
- **用户环境未实机验证**；不保证所有用户环境，不把此兜底当作渲染问题已修复的承诺。

### 6. 卸载修复（S10）
- 已实现并通过本地离线/场景验收：`-RemoveFr` 移除 9 个 FR 活动文件（`fr.jar`、`fr-resource-cache-agent.jar`、`fr.version.txt`、`fr.exe`、`fr.bat`、`fr.noterminal.bat`、`fr.readme.txt`、`fr.vmparams`、`FR_SS.ico`；备份与 `fr-resource-cache` 保留，仅 `-PurgeUserConfig` 清缓存）。
- `-RemoveModFolder` 仅删除 `mods/galaxy-kernel` 与 enabled id；`-RemoveEngine` 完整清理并在当前 `Miko_Rouge.bat` 为星核改写签名且存在备份时恢复最新 `Miko_Rouge.bat`（动作 `restore-miko-bat`、规则 `UNINSTALL-MIKO-BAT`，纳入事务与回滚）；无备份/签名不符/仅 `-RemoveModFolder` 不改动 bat。
- UI 卸载对话框的「同时恢复游戏 JAR 原始备份」与引擎勾选联动（不勾选时保留星核 JAR 补丁并提示）；本地 `Test-GalaxyEnv -SkipPwsh` 431/0、FastVerify 434/0×2、UI verify 15/15 通过；真机端到端未全证、Release 未发布。

## 0.70.1 稳定版要点
- **Java 17+ 自备**：不打包、不下载、不安装 Java；任意厂商 JRE/JDK 17+ 均可用（用户自备运行时适用其自身许可）。
- **启动参数保留校验关闭与旧排序**：`-noverify`、`-XX:+UnlockDiagnosticVMOptions`、`-XX:-BytecodeVerificationLocal`、`-XX:-BytecodeVerificationRemote` 与 `-Djava.util.Arrays.useLegacyMergeSort=true`；用于兼容 0.98a-RC8 的 `StarfarerLauncher` 与 `DisplayManager`。
- **不提供组件包**：FR / Hypernova / VramOptimizer 为可选组件，默认不勾选、不强制安装；仅从官方 Releases 渠道手动获取。
- **兼容修复**：LunaLib `frfix` 注入与过期字体 DDS 缓存清理（备份、幂等、可回滚）；VIC 兼容修复；旧 `Miko_Rouge.bat` 备份改写。
- **已发布验证（0.70.1）**：`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、Test-GalaxyEnv `374/0`、FastVerify `ps51 374/0 + pwsh7 374/0`（合计 `748/0`）、安装/启动器/卸载场景 `15/15`；完整游戏流程、真实卸载/自更新端到端与组件网络下载仍有未证边界，详见 [docs/TESTING.md](docs/TESTING.md) 与 [docs/UNFINISHED-0.70.1.md](docs/UNFINISHED-0.70.1.md)。

## 下载与校验
- **最新正式版**：[GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)（资产：`final.zip` 与 `mod.zip`；不包含 Java 或组件包）。
- **0.71 开发版**：**Release 未发布，无下载链接**；请勿从非官方渠道下载所谓 0.71 包。
- 校验：以 Release 资产页/仓库 `SHA256SUMS.txt` 为准，下载后计算 SHA256 并比对；例如 PowerShell：`Get-FileHash .\StarCore-Engine-v0.70.1-final.zip -Algorithm SHA256`。
- 系统要求：Windows、Starsector 0.98a-RC8、自备 Java 17+；可选组件需能访问 GitHub。

## 快速开始
1. 解压正式版 `StarCore-Engine-v0.70.1-final.zip` 到任意目录（Mod 包可单独解压到游戏 `mods/`）。
2. 运行 `GalaxyKernelCore.exe`，选择或自动识别包含 `starsector-core` 的游戏根目录。
3. 确认本机有 Java 17+，点击「一键安装/更新」，完成后用「启动游戏」启动；更多步骤见 [QUICKSTART](docs/QUICKSTART.md) 与 [INSTALL](docs/INSTALL.md)。

## 兼容与回退保证
- **配置与存档优先**：安装/更新/修复先备份；不删除 `saves` 与用户配置；失败回滚；`-PurgeUserConfig` 才清理用户配置（卸载选项详见文档）。
- **缓存回退（0.71 开发版已实现）**：运行时缓存无法安全计算时 fail-open 回退原版逻辑，不以吞异常换稳定，不复用失效缓存；`fleetCacheMetrics`（默认 false）控制观测计数与限频日志。
- **可回退的启动**：保留 `--java` 与 `javaPath` 解析；启动前只读兼容检查写入 `COMPAT_OK`/`COMPAT_WARN`，提醒不阻塞；旧启动文件仅在明确匹配时备份改写；0.71 开发版 `-RemoveEngine` 卸载时按签名+备份恢复 Miko bat。
- **诚实边界**：0.71 开发版已实现并通过本地离线/场景验收；Release 未发布、最新正式版 v0.70.1；真机/用户环境/真实网络未全证；完整游戏/读档/战斗/真实 Mod 组合/性能 A/B 与用户环境需用户侧验证，详见 [LIMITATIONS](docs/LIMITATIONS.md) 与 [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)。

## 组件工坊
- FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 均为**可选**，默认不安装、不强制；星核不内置组件包。
- 仅在组件工坊手动勾选并从 GitHub 官方 Releases 下载；VramOptimizer 按当前游戏版本选择兼容发行版（0.71 开发版已实现真实网络 Resolve 3/3，限额余 36；真机/更多版本未全证），DDS 转换需其自带 `DDSCreator.exe` 手动执行。
- 组件版权归各自作者，适用各自许可；详见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。

## 文档导航
- 状态/导航：[INDEX.md](INDEX.md) ｜ [INDEX.en.md](INDEX.en.md)
- 文档索引：[docs/README.md](docs/README.md) ｜ [docs/README.en.md](docs/README.en.md)
- 用户文档：[快速开始](docs/QUICKSTART.md) ｜ [安装](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [故障排查](docs/TROUBLESHOOTING.md) ｜ English: [Quick Start](docs/en/QUICKSTART.md), [Install](docs/en/INSTALL.md), [FAQ](docs/en/FAQ.md), [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 合规与限制：[COMPLIANCE](docs/COMPLIANCE.md) ｜ [LIMITATIONS](docs/LIMITATIONS.md) ｜ 变更日志：[CHANGELOG-HUMAN](docs/CHANGELOG-HUMAN.md) / [CHANGELOG](docs/CHANGELOG.md) ｜ 功能开关：[FLAGS](docs/FLAGS.md)

## 支持与捐献

<p align="center"><strong>星核引擎完全免费；赞助自愿，不影响任何功能。</strong></p>
<p align="center">
  <img src="docs/assets/donate-alipay.jpg" width="240" alt="支付宝赞赏码">
  &nbsp;&nbsp;
  <img src="docs/assets/donate-wechat.png" width="240" alt="微信赞赏码">
</p>
<p align="center"><sub>支付宝 / 微信赞赏码 — 感谢支持！/ Alipay / WeChat donation QR codes. Thank you!</sub></p>

## 许可与声明
- 星核自有代码采用 **MIT** 许可；随 Mod 分发的 Combat Turbo 0.9.5（MIT）及内嵌 ASM（BSD-3-Clause）等第三方声明见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md) 与 Mod 目录内许可文件。
- **非 Fractal Softworks 官方项目**，与 Starsector 官方及第三方组件作者无隶属关系；不包含或重新分发游戏本体与商业资源。
- Java 运行时、可选组件均由用户自行准备/从官方渠道获取，适用其各自许可。

