<p align="right"><a href="LIMITATIONS.md">简体中文</a> | <a href="en/LIMITATIONS.md">English</a></p>

# 已知限制与验证缺口（0.71 开发版文档）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 验证见 [TESTING.md](TESTING.md) ｜ 未完成见 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)
> 版本说明：`main` 开发版 **0.71.0（占位）**；**0.71 开发版已实现并通过本地离线/场景验收**；Release 未发布、最新正式版 **v0.70.1**；真机/用户环境/真实网络未全证，以下不把未全证项写成已通过。

## A. 0.70.1 当前已发布限制
- **Java 由用户自备**：不捆绑、不下载、不安装 Java；需自备任意厂商 Java 17+（JRE/JDK）。低于 17 阻止启动；找不到 Java 仅提示并阻止启动，不自动修复。0.71 开发版已实现本机 Java 检测/切换界面（后台扫描、缓存、低版本提示），但仍不下载、不安装 Java。
- **启动参数自建**：启动器自行构造 classpath、主类、`--add-opens`、agents、safe mode 与内存参数；不再读取/生成 `Miko_Simple.txt`、`Miko_Lite.txt`、`Miko_Info.txt`、`vmparams`、`fr.vmparams` 或 argfile。
- **旧启动文件**：仅旧 `Miko_Rouge.bat` 会备份为 `.bak-galaxykernel-<时间戳>` 并改写为调用 `GalaxyKernelLauncher.exe`；其它旧启动文件不读取/不改写/不删除；旧 JDK 目录不自动清理。
- **通用组件不随包**：不提供 `bundled/`；FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制；仅在组件工坊手动勾选后从 GitHub 官方 Releases 下载；组件运行时兼容性未实机验证。
- **VIC 兼容修复**：`id=vic` 且缺 `alcoholism` 时备份并删除 `special_items.csv` 中的 `AlcoholItemPlugin` 行（幂等）；未在真实 VIC 环境端到端验证。
- **占用检测**：安装/更新/配置写入前检测游戏进程与只读文件；星核自身 exe 与转换器 Java 不计为游戏进程；真实并发场景未实测。
- **未实机边界**：完整游戏流程/92 Mod/旧存档/战斗/GPU 帧时/GC/4K/性能 A/B 未验；真实安装器/卸载/自更新端到端未验；WinForms 全页人工点击未验；组件真实网络下载与运行时兼容未验。

## B. 0.71 开发版已实现项与未证边界（本地离线/场景验收通过；Release 未发布）
- **Java 自动检测/切换**：已实现——后台扫描本机已有 Java 并缓存结果，候选去重、低于 17 给出低版本提示/标记不可用；主页显示当前 Java，可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`，失效时回退自动顺序；不下载不安装。C# 夹具 8/74/0 含 JavaDiscovery/JavaPreferences 用例；真实多 Java 环境/用户环境未全证。
- **主页与菜单整合**：已实现——3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（游戏目录/Java/可选组件）+ 6 个常用磁贴（Java 管理器/组件工坊/Mod 管理器/游戏配置/功能与优化/备份与回滚）；更多/高级收纳与左侧导航分组；1280×920 不滚动、1000×680 可滚动、无重叠；UI verify 19/19（`smoke-pages`/`uninstall`/`java`、两种分辨率 dump 与截图）；真机/人工全页点击未全证。
- **FleetCounts 及同类缓存回退**：已实现 fail-open——无法安全计算（空成员/空 `stats`/空成员列表/预期数据异常）时失效并回退原版、不复用旧值；`fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；同类缓存（FleetStrength/TacticalModuleStrength/advance 钩子等）一并加固；TestMain 218/0 通过；0.70.1 不包含此修复；真机/用户环境未全证。
- **VO 版本匹配**：已实现按游戏版本匹配官方 VramOptimizer 发行版并完成真实网络 Resolve 3/3（`0.98a-RC8 → v1.0.48`、`0.98.5a-RC3 → v1.0.51`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36）；C# 夹具 8/74/0 含 VramVersionSelection 用例；无兼容版明确报错；真机/更多版本/网络条件未全证；DDS 转换仍需手动 `DDSCreator.exe`。
- **Moci RenderGuard**：已实现（本地离线验证）——仅对已确认的 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常涉及的 `render`/`cleanup`/`deleteGpu` 做 fail-open 兜底；首次 `Throwable` 捕获后禁用该渲染器并仅记录一次日志，后续 `render` 直接返回；不修复渲染根因、不修改用户 Mod、不修改其它类/方法；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 218/0 含 2 项新测；是否由 FR 线程触发仍待确认；用户环境未实机验证，不保证所有用户环境。详见 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)。
- **卸载改动（S10，0.71 开发版）**：已实现并通过本地离线/场景验收——`-RemoveFr` 移除 9 个 FR 活动文件（备份与 `fr-resource-cache` 保留，仅 `-PurgeUserConfig` 清缓存）；`-RemoveModFolder` 仅删 `mods/galaxy-kernel` 与 enabled id；`-RemoveEngine` 完整清理并在星核改写签名+备份存在时恢复最新 `Miko_Rouge.bat`（`restore-miko-bat`/`UNINSTALL-MIKO-BAT`，事务+回滚）；UI 恢复 JAR 联动与文案更新；`Test-GalaxyEnv -SkipPwsh` 431/0、FastVerify 434/0×2 = 868/0、UI verify 19/19 通过；真机端到端未全证。
- **发布边界**：0.71 开发版已实现并通过本地离线/场景验收；Release 未发布、最新正式版仍为 v0.70.1；真机/用户环境/真实网络未全证；0.71 不自动创建 GitHub Release、不自动部署；版本号 0.71.0 为占位。

## C. 底层不变式与历史坑
- **不可改写 `BaseCampaignEntity`**：其字节码含非法方法名，代理改写会触发 `ClassFormatError`；`TagIndex` 只做帧级缓存并保留 shadow 对照。
- **钩子不调用 `CampaignEngine.getInstance()`**：可能触发懒构造；`CampaignEntityIdMap` 通过反射读取静态字段，为空时跳过。
- **绕过 hooks 的写入**：直接改内部集合可能让 ID/tag 缓存短暂过期；新增路径必须有 shadow/重建与回归。
- 历史 0.50–0.62 限制与踩坑原文见 [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md)（仅追溯）。

