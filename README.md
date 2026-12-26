<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# 星核引擎 · StarCore Engine

![Release](https://img.shields.io/badge/release-v0.80.4%20fix-blue) ![Main](https://img.shields.io/badge/main-0.80.4-blue) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange) ![License](https://img.shields.io/badge/license-MIT-green) ![Docs](https://img.shields.io/badge/docs-%E4%B8%AD%20%2F%20EN-blue)

> **版本与发布状态**：本页对应 **0.80.4 修复版**（2026-12-26，修复 0.80.3 实机打开舰队/装配（Refit）面板闪退）。根因是 0.80.3 的 `AggressiveScriptBatch` 将 Refit UI Plus 的 `CampaignRefitObserver` 提交 worker 后，在工作线程构造 `UiTreeRuntime`，主线程渲染触发 `IllegalStateException: ui_tree_wrong_thread`（`CombatMain` ERROR、exit=1；`render-backend` 的 `fallback=zink-exit-1` 是退出收尾记录，不是 Vulkan 回退）。修复：`ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`；并行覆盖 848 脚本 = 771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；两资产 final 5,163,036B / mod 1,794,803B，SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成。** 0.80.3 为上一正式版（2026-12-26 已发布并部署 D/A，历史）；0.80.3 完整包实机未单独宣称通过（打开 Refit 面板闪退由 0.80.4 修复），长跑/多屏动效未证，详见 [docs/LIMITATIONS.md](docs/LIMITATIONS.md)。
> **0.80.4 本地验证**：构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=321 failed=0`、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B；C# 夹具 18/18、334/0、`compileWarnings=0`（`UiMotionTests` 71/0）；D live 探针：`CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 基类+5 个具体子类共 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，65.32s）；0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；两资产 final 5,163,036B / mod 1,794,803B，SHA256 见 `SHA256SUMS.txt`；详见 [docs/TESTING.md](docs/TESTING.md) §2。
> 完全免费、开源（MIT）；非 Fractal Softworks 官方项目；不包含 Starsector 游戏本体或任何 Java 运行时。

星核引擎（StarCore Engine）是面向 **Starsector 0.98a-RC8（Windows）** 的可视化性能与兼容控制台：把安装/更新、Java 17+ 选择、启动参数构造、JAR 与运行时优化、兼容修复、Mod 管理、游戏设置、备份回滚、可选组件工坊与实验性 **Vulkan B（Mesa Zink）** 渲染切换集中在一个窗口里。

## 核心特性

| 状态 | 能力 | 说明 |
|---|---|---|
| 0.80.4 修复版（当前） | Refit 闪退修复 + 并行预分类/同源 helper 扫描 | `ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、qolp/BUtil=true、No101_Voyager=false、No101_Derelict=true；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。 |
| 0.80.4 修复版（当前） | 构建/验证/发布状态 | build EXIT=0、Java 321/0、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B；C# 18 夹具 334/0（`UiMotionTests` 71/0、warnings=0）；FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；两资产 final 5,163,036B / mod 1,794,803B，SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整包实机复测待完成。 |
| 0.80.3 已发布（历史） | Vulkan B 二次根因与 repatch 铁律 | 渲染线程 `ZinkProbe.captureRenderThreadGl()` 缓存不可变 GL 快照，`OpaqueSwapGuard.forceOpaque()` 在渲染线程触发；日志 `ZINK_GL_CAPTURE`/`OPAQUE_PRESENT glcapture=...`；用户实机 2026-12-26 21:37-21:39 确认 `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、无 `configure failed`。用户环境 `starfarer_obf.jar` 旧 perf 类会遮蔽新 agent，**任何 perf helper 改动必须同步 repatch `starfarer_obf.jar` 并验证，不能只替换 agent jar**。 |
| 0.80.3 已发布（历史） | 脚本并行自身+继承链预分类 + niko_MPC CME 修复 + EntityLookup 并发 | `ScriptThreadPolicy` 扫描 `MainThreadScript`、GL/渲染/图形/UI/Swing 引用及自身+父类链/接口的脚本列表修改类（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）；niko 基类+5 个具体子类共 6/6 回主线程，不再在 worker 触发 `CampaignEngine.removeScript` CME；单脚本失败按类隔离不写 `FALLBACK`；`EntityLookup`/Map/Patch 并发加固；真实 D 类探针：niko 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证）。 |
| 0.80.3 已发布（历史） | 动效判定 D62-23 | 每 400ms 仅 `GetForegroundWindow()` 前台快照、无 `EnumWindows`；仅其它应用全屏/过扫描/最大化覆盖工作区暂停；`UiMotionTests` 71/0；真实多屏/DPI/前台切换未证。 |
| 0.70.1 / 0.80.2 保留 | Java 17+ 由用户自备 | 不捆绑、不下载、不安装 Java；按 `--java` → 配置 `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 解析，低于 17 阻止启动。 |
| 0.70.1 / 0.80.2 保留 | 启动参数自建 | 启动器自行构造 classpath、主类、`--add-opens`、agents、safe-mode、内存参数；保留 4 个校验关闭标志与 `useLegacyMergeSort`；不读取/生成旧 Miko 与 `vmparams` 启动参数。 |
| 0.70.1 / 0.80.2 保留 | 兼容修复与回滚 | 自动处理 LunaLib `frfix` 类注入与过期字体 DDS 缓存清理，先备份、支持回滚；旧 `Miko_Rouge.bat` 备份后改写；VIC 兼容修复。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | 可选组件工坊 | FR、Hypernova、VramOptimizer 均可选、默认不勾选、不强制安装；通过 GitHub 官方 Releases 手动下载或本地 zip 导入；不随包分发组件二进制。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | Java 自动检测与切换 | 后台扫描本机 Java 并缓存结果（含低版本提示），显示版本/厂商/路径；主页显示当前 Java 并可切换/重新检测/浏览 `java.exe`；所选失效自动回退；不下载不安装。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | 主页、菜单与折叠小球 | 3 个主操作 + 3 张状态卡 + 6 个常用磁贴；折叠小球只移除窗口置顶（`TopMost=false`/Owner），保留小球且修复启动即折叠图形；外置置顶 Swing 渲染模式对话框（r11）与游戏内 `InteractionDialog` 推荐。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | FleetCounts 安全回退 | fail-open：空成员/空 stats/预期异常时失效并回退原版逻辑，不崩溃、不复用旧缓存；`fleetCacheMetrics`（默认 false）控制观测计数与限频失败日志；同类缓存一并加固。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | VO 版本匹配 | 按当前游戏版本选择兼容官方 VramOptimizer 发行版；无兼容版明确报错；真实网络 Resolve 3/3（限额余 36）；DDS 转换仍需手动 `DDSCreator.exe`；更多版本/网络未全证。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | Moci RenderGuard | 仅对 `SparkRenderer` 的 `render`/`cleanup`/`deleteGpu` 兜底：首次异常后禁用并只记一次日志，可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；不修渲染根因、不改 Mod。 |
| 0.80.2 起（0.80.3/0.80.4 保留；Vulkan B 仍实验） | Vulkan B（Mesa Zink）与透明修复 | 启动器/游戏内提供 Vulkan B 推荐与 5 步引导；`OpaqueSwapGuard` 在 Zink 下修复启动器与游戏 UI 半透明；`opaquePresent=true`、`genirBatch=true` 可 A/B；A/B 实测保留 FR、守卫与默认优化。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | 激进并行默认开启与安全回退 | 六项激进并行默认开启，`ParallelLocks` 按依赖 owner 分区、会话级回退与旧回退日志归档；异常时仍可回退原版路径。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | 玩家舰船参战修复与 HUD | 玩家舰船 `crewComposition` 保留修复可参战；HUD 显示 `FPS + AllCore Idle`；`RENDER_FABRIC` 在 FR 存在或 Vulkan B 时默认关闭。 |
| 0.80.2 起（0.80.3/0.80.4 保留） | 自研 Vulkan B 署名与借鉴要求 | 14 个自研 Vulkan B 相关 Java 文件头加入署名；新增 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)：借鉴/复制/改写/再分发须保留 StarCore Engine / ARFCON 署名与来源链接并遵守 MIT。 |

## 架构图

```mermaid
flowchart LR
  U[用户] --> C[GalaxyKernelCore 控制台]
  C --> E[Configure-GalaxyEnv 环境安装/修复/卸载]
  C --> J[JavaDiscovery / JavaRuntime]
  J --> L[GalaxyKernelLauncher]
  L --> R[渲染模式: GL / Vulkan B 实验]
  E --> D[游戏根 / mods / 配置 / 备份与回滚]
  L --> G[Starsector 0.98a-RC8]
  L --> A[Galaxy Agent: ASM / Compat / 并行与缓存]
  A --> G
  A -. 缓存不可计算时回退原版 .-> G
  R -. Vulkan B: Mesa Zink 本地载荷 + OpaqueSwapGuard .-> G
  C -. 手动可选 .-> W[组件工坊: FR / Hypernova / VramOptimizer]
  W -. GitHub 官方 Releases 或本地 zip .-> G
```

## 0.80.4 修复版更新（2026-12-26）

- **Refit 闪退修复**：0.80.3 的 `AggressiveScriptBatch` 将 Refit UI Plus 的 `CampaignRefitObserver` 提交 worker；`advance → RefitLoop.tick → HullModUI.modify` 在工作线程构造 `UiTreeRuntime`，主线程渲染触发 `IllegalStateException: ui_tree_wrong_thread`（`CombatMain` ERROR、exit=1；`render-backend` 的 `fallback=zink-exit-1` 是退出收尾记录，不是 Vulkan 回退）。`ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`（UI API、Input API、同源 UI helper 判主线程；普通 helper/普通脚本保持可并行）。
- **同轮并列风险**：0.80.3 实机 `aggressive-errors.log` 另有 `UW_MarketRiggerScript` NPE、`PortsideBarData` CME、`HypernovaCombatPlugin` display-thread 异常（单脚本隔离）；0.80.4 覆盖 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`，其它间接/并发风险仍待长跑。
- **并行覆盖代价**：实际策略覆盖 848 脚本 = 771 main（90.9%）/ 77 parallel（9.1%）；0.80.3 为 479/369（43.5%）；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证。
- **验证与发布**：构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=321 failed=0`、`TEST_COMPILE 100`、agent 891271 B、combined 1845598 B；C# 18 夹具 334/0（`UiMotionTests` 71/0、compileWarnings=0）；FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；独立只读复核复跑编译后的 TestMain 321 PASS/0 FAIL（含新用例）与策略探针 848/771/77 一致。0.80.4 已发布、公开仓库已同步并部署 D/A（2026-12-26 22:46，stamp 20261226-224646-f92681）；未启动游戏，用户 0.80.4 完整发布包实机复测待完成；正式下载见 GitHub Release `v0.80.4`，SHA256 见 `SHA256SUMS.txt`。

## 0.80.3 正式版更新（历史；0.80.2 后累计修复；继承 0.80.2/0.80.1 特性）

- **Vulkan B 二次根因**：Genir 渲染线程持有 GL 上下文；`OpaqueSwapGuard.forceOpaque()` 在渲染线程调用 `ZinkProbe.captureRenderThreadGl()` 缓存不可变 GL 快照，探测取不到时读取快照；Zink 启动始终注册捕获钩子；日志新增 `ZINK_GL_CAPTURE`、`OPAQUE_PRESENT glcapture=REGISTERED|SKIPPED`。2026-12-26 21:37-21:39 用户实机短时验证：`OPAQUE_PRESENT switch=true glcapture=REGISTERED`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok`（Mesa zink Vulkan 1.4 / Mesa 26.3.3）、`render-backend` `applied/reason=mesa-zink-verified`、battle-mode `applied=vulkan`，无 `configure failed`/新 `NoSuchMethodError`。**长跑/多屏动效仍未证**。
- **repatch 根因/铁律**：只更新 agent jar 时，用户环境 `starfarer_obf.jar` 内旧 perf 类会遮蔽新 agent（旧 `OpaqueSwapGuard`/`ZinkProbe`/`AggressiveScriptBatch`）；必须备份后 repatch `starfarer_obf.jar`（还原原始基线→重新 patch→注入 `frfix`），核对 state 的 jar 摘要/sourceFingerprint、jar 新类与独立类加载探针；**任何 perf helper 改动必须同步 repatch，不能只替换 agent jar**。
- **脚本并行自身+继承链预分类 + niko_MPC CME 修复 + EntityLookup 并发**：预分类主线程脚本、GL/渲染/图形/UI/Swing 引用，并递归扫描自身+父类链/接口的脚本列表修改类（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`；niko 基类+5 个具体子类共 6/6 回主线程，不再在 worker 调用 `CampaignEngine.removeScript` 引发 CME）；单脚本失败按类隔离（`aggressive-script-isolated`、不写 `FALLBACK`、SCRIPT 不 trip、其它脚本继续并行）；`EntityLookup`/Map/Patch 并发加固。真实 D 类探针：niko 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证）；2026-12-26 21:37-21:39 实机（修复前序）新 run 仅 1 条 `aggressive-script-isolated`（niko_MPC CME）、无 `FALLBACK`。**其它脚本/间接引用长期表现未证**。
- **动效判定 D62-23**：每 400ms 仅 `GetForegroundWindow()` 前台快照，不再扫描所有窗口；仅其它应用全屏/过扫描或最大化覆盖工作区才暂停；进行中滚动遇 ReducedMotion 立即完成并停 Timer；程序刷新率与游戏 FPS 未改；真实多屏/DPI/前台切换未证。
- **版本统一与验证**：0.80.3 已统一到配置/Mod/引擎/安装器/验收文件；本地构建 exit 0、`MAIN_COMPILE_OK sources=239`、`TESTS passed=320 failed=0`、agent 888939 B、combined 1843266 B；C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）。FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，66.36s）；打包与最终资产大小/SHA 由维护侧发布前并行完成，以 Release 与发布说明为准。

**0.80.3 已发布（历史，2026-12-26）**；GitHub Release [v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3) 提供 `final.zip` 与 `-mod.zip`；最终大小/SHA256 以 Release 资产与仓库 `SHA256SUMS.txt` 为准；0.80.3 已部署 D/A（repatch/探针/配置通过）。0.80.2 为更早正式版历史。0.80.3 完整发布包实机未单独宣称通过（打开 Refit 面板闪退由 0.80.4 修复）；长跑/多屏动效未证，详见 [docs/TESTING.md](docs/TESTING.md) 与 [docs/LIMITATIONS.md](docs/LIMITATIONS.md)。

### 1. Java 自动检测与切换
- 扫描来源 `JAVA_HOME`、`PATH`、游戏根 `jre`、注册表（JavaSoft / Adoptium / Microsoft / Zulu / BellSoft / Corretto 等）、常见安装目录与用户 toolchain/`.jdks` 目录。
- 后台扫描并缓存结果；列出候选 Java 的版本、厂商、路径并去重；低于 17 的候选给出低版本提示并标记不可用；**不下载、不安装 Java**。
- 主页显示当前 Java（版本/来源/路径/数量）与「更换 Java」入口；弹窗支持选择并保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`/JDK 目录。
- 所选 Java 失效时给出提示并回退自动选择顺序；C# 夹具 18/18、334/0 含 JavaDiscovery/JavaPreferences 用例；真实多 Java 环境/用户环境未全证。

### 2. 主页、菜单与折叠小球
- 3 个主操作：**一键安装/更新、启动游戏、选择/识别目录**；3 张状态卡：**GAME 游戏目录、JAVA 启动环境、COMPONENTS 可选组件**；6 个常用磁贴：**Java 管理器、组件工坊、Mod 管理器、游戏配置、功能与优化、备份与回滚**。
- 管理员启动、优先启动、更新软件、卸载、激进并行等入口收纳到「更多/高级」；左侧导航分「开始/游戏/工具/高级」组，保留全部入口；三步引导：选目录 → 安装 → 启动。
- **折叠小球去置顶**：只移除窗口置顶属性（`TopMost=false`/Owner），保留折叠小球本身并修复启动即折叠的图形问题；`uplink-no-topmost` UI 检查按 `TopMost=false`/无 `TopMost=true` 规则核对。
- 布局已验证：1280×920 不滚动、1000×680 可滚动、无重叠；UI 35/35（`-SkipScreenshots`，核对 `TopMost` 与页面文案）；真机/人工全页点击未全证。

### 3. FleetCounts 安全回退
- 缓存计算遇到空成员、空 `stats`、空成员列表或预期数据异常时 fail-open（标记不可用/签名不可用并回退原版 `CampaignFleet.updateCounts()`），不崩溃、不复用旧 base 值。
- `fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；观测不破坏 fail-open 路径。
- 同类运行时缓存（FleetStrength、TacticalModuleStrength、advance 钩子等）一并加固；Java 测试 320/0 通过；真机/用户环境未全证。

### 4. VO（VramOptimizer）版本匹配
- 读取当前游戏版本，从官方 GitHub Releases 选择兼容的 `win-x64-sc.zip` 发行版；过滤 draft/prerelease，并按目标游戏版本匹配。
- 真实网络 Resolve **3/3 通过**：`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36。
- 无兼容版或网络失败时给出明确错误并保留现有可用组件，不静默装错版本；VramOptimizer 的 DDS/BC7 转换仍需外部 `DDSCreator.exe` 手动执行；真机/更多游戏版本/网络条件未全证。

### 5. Moci RenderGuard（仅兜底，不宣称修复渲染根因）
- **已确认事实**：用户反馈 Moci Hi-V 光剑命中风险矿业余晖纳米疫群护盾时触发 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常，最终 `CombatMain` 退出码 1。Moci 公开仓库 `erenamochizuki/Moci-ShipPack` 的 `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` 中，`SparkRenderer.render` 直接使用 LWJGL；`initGpu` 捕获了异常，但 `render` 的 `finally` 仍调用 `ARBVertexArrayObject.glBindVertexArray(oldVao)`（用户日志栈第 757 行），无上下文时异常会逃出并导致整局退出。是否由 FR 渲染线程触发仍在排查中，尚未定论。
- **0.80.2 已包含**：Moci RenderGuard 仅对 `Moci_MeleeHitEffects$SparkRenderer` 的 `render` / `cleanup` / `deleteGpu` 方法做 fail-open 兜底；首次 `Throwable` 捕获后禁用该渲染器并只记录一次日志（`MOCI_RENDER_GUARD disabled=true ...`），后续 `render` 直接返回；不修改用户 Mod、不修改其它类/方法、**不修复渲染根因**；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；本地测试 320/0 含相关新测。
- **用户环境未实机全量验证**；不保证所有用户环境，不把此兜底当作渲染问题已修复的承诺。

### 6. 卸载修复（S10）
- `-RemoveFr` 移除 9 个 FR 活动文件（`fr.jar`、`fr-resource-cache-agent.jar`、`fr.version.txt`、`fr.exe`、`fr.bat`、`fr.noterminal.bat`、`fr.readme.txt`、`fr.vmparams`、`FR_SS.ico`；备份与 `fr-resource-cache` 保留，仅 `-PurgeUserConfig` 清缓存）。
- `-RemoveModFolder` 仅删除 `mods/galaxy-kernel` 与 enabled id；`-RemoveEngine` 完整清理并在当前 `Miko_Rouge.bat` 为星核改写签名且存在备份时恢复最新 `Miko_Rouge.bat`（动作 `restore-miko-bat`、规则 `UNINSTALL-MIKO-BAT`，纳入事务与回滚）；无备份/签名不符/仅 `-RemoveModFolder` 不改动 bat。
- UI 卸载对话框的「同时恢复游戏 JAR 原始备份」与引擎勾选联动（不勾选时保留星核 JAR 补丁并提示）；本地 `Test-GalaxyEnv -SkipPwsh` 497/0（0.80.2 基线）、FastVerify 已通过（0.80.4：PS5.1 500/0 + pwsh7 500/0，65.32s；0.80.3 历史 66.36s；0.80.2 基线 72.44s）、UI 35/35 通过；真机端到端未全证。

### 7. Vulkan B（Mesa Zink，实验）与透明修复 / 战斗性能 A/B
- **Vulkan B 是实验性渲染后端**：在控制台/启动器选择后通过本地 Mesa Zink 载荷（Mesa 26.3.3，不随仓库/发布包分发）把 GL 调用翻译到 Vulkan；首次选择后需保存进度并完全退出，再用星核启动器重启。
- **透明修复（`OpaqueSwapGuard`，保留）**：仅 Zink 启动时注册，在 `ContextGL.swapBuffers()` 前仅把默认帧缓冲 alpha 清为 1.0（RGB 不变、恢复裁剪/颜色掩码/FBO），修复启动器与游戏 UI 半透明；普通 GL 启动不注册，不影响原路径。独立探针测得约 **3–6µs/帧**，整帧与 baseline 差异在噪声内；RGBA 正确性验证 `64,127,191,127 → 64,127,191,255`（RGB 不变）。
- **新增配置键（79 键）**：`opaquePresent=true`（Vulkan B 透明守卫；设 `false` 会重新半透明，仅诊断用）、`genirBatch=true`（FR 命令合批）；文件为 `mods/galaxy-kernel/config/galaxy-kernel.properties`，改动后需重启游戏。
- **战斗性能 A/B（2026-12-26，用户实机验证）**：A 关 `opaquePresent` 与之前差不多（UI 变半透明为预期）；B 关 `genirBatch` 也差不多/主观顺一丢丢（未证明）；C 临时移除 `fr.jar` 后**明显更卡** → **保留 FR、透明守卫与默认优化（`opaquePresent=true`、`genirBatch=true`）**，不删除组件。剩余轻微卡顿/CPU 上升更可能来自 Zink GL→Vulkan 翻译与管线开销；Vulkan B 仍为实验方案，尚无真实游戏 GPU 帧时/CPU 量化基准。
- **游戏内推荐与临时存档策略**：`InteractionDialog` 推荐 Vulkan B 并给出 5 步引导；普通遭遇使用固定临时档 `save_StarCoreBattleTemp`，战役任务/直接战斗/模拟战跳过；不覆盖用户进度档。
- **自研 Vulkan B 署名**：见下文第 11 节与 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)。

### 8. 激进并行默认开启与安全回退
- 六项激进并行默认开启：campaign / market / manager / entity / script / mergeMarketPhases；`ParallelLocks` 按依赖 owner 分区，会话级回退与旧回退日志归档；出现异常时可回退原版路径，不把未证收益写成承诺。
- 并行/缓存类改动均保留原版回退与诊断日志；真机完整流程与 92 Mod 全量回归未测。

### 9. 玩家舰船参战、HUD 与渲染编排
- 玩家舰船 `crewComposition` 保留修复，玩家舰船可参战；修复相关空成员/数据异常路径不影响原版回退。
- HUD 显示 `FPS + AllCore Idle`；`RENDER_FABRIC` 默认在 FR 存在或 Vulkan B 时关闭；外置置顶 Swing `DesktopModeDialog`（r11）与游戏内 `RenderModeSelectDialog`/`BattleModePromptPlugin` 提供渲染模式选择与说明。

### 10. 组件工坊与兼容修复保留
- FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制、不随包分发；仅组件工坊手动从官方 Releases 下载或本地 zip 导入；组件运行时兼容性未实机验证。
- VIC 兼容修复、LunaLib `frfix` 自动修复、字体 DDS 缓存清理与旧 `Miko_Rouge.bat` 改写保留（见 0.70.1 基线）。

### 11. 自研 Vulkan B 模块署名与借鉴要求
- 自研 Vulkan B 相关文件头已加入版权与署名（`StarCore Engine / ARFCON`，Copyright (c) 2026 StarCore Engine Contributors，来源 `https://github.com/ARFCON/StarCore-Engine`，MIT）；覆盖 `src/perf/galaxy/render/{ZinkDriver,ZinkDriverCli,ZinkPreload,ZinkProbe,RenderBackendState,BattleRenderMode,BattleRenderGuidance,RenderModePanel,ModeDialogSurface,OpaqueSwapGuard}.java`、`src/perf/galaxy/agent/OpaquePresentTransformer.java`、`src/perf/galaxy/mod/{DesktopModeDialog,RenderModeSelectDialog,BattleModePromptPlugin}.java`。
- **如需借鉴、引用、复制、改写或再分发星核自研 Vulkan B 模块，请保留署名「StarCore Engine / ARFCON」并注明来源 https://github.com/ARFCON/StarCore-Engine ，同时遵守 MIT 许可**；完整声明见 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)。
- 第三方边界：Mesa 3D / Zink 为第三方 MIT 本地载荷，不随仓库/发布包分发；FR / FR Resource Cache（Unlicense）、Hypernova（Apache-2.0）、VramOptimizer（MIT）为可选第三方组件，不内嵌；Starsector 游戏本体与素材不包含。

## 0.70.1 稳定版基线（0.80.4 保留）
- **Java 17+ 自备**：不打包、不下载、不安装 Java；任意厂商 JRE/JDK 17+ 均可用（用户自备运行时适用其自身许可）。
- **启动参数保留校验关闭与旧排序**：`-noverify`、`-XX:+UnlockDiagnosticVMOptions`、`-XX:-BytecodeVerificationLocal`、`-XX:-BytecodeVerificationRemote` 与 `-Djava.util.Arrays.useLegacyMergeSort=true`；用于兼容 0.98a-RC8 的 `StarfarerLauncher` 与 `DisplayManager`。
- **不提供组件包**：FR / Hypernova / VramOptimizer 为可选组件，默认不勾选、不强制安装；仅从官方 Releases 渠道手动获取或本地 zip 导入。
- **兼容修复**：LunaLib `frfix` 注入与过期字体 DDS 缓存清理（备份、幂等、可回滚）；VIC 兼容修复；旧 `Miko_Rouge.bat` 备份改写。
- **0.70.1 历史验证（作为基线）**：`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、Test-GalaxyEnv `374/0`、FastVerify `ps51 374/0 + pwsh7 374/0`（合计 `748/0`）、安装/启动器/卸载场景 `15/15`；完整游戏流程、真实卸载/自更新端到端与组件网络下载仍有未证边界，详见 [docs/TESTING.md](docs/TESTING.md) 与 [docs/UNFINISHED-0.70.1.md](docs/archive/UNFINISHED-0.70.1.md)。

## 下载与校验
- **最新修复版**：GitHub Release `v0.80.4`（id `498519634`，https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.4；资产：`StarCore-Engine-v0.80.4-final.zip`（5,163,036B）与 `StarCore-Engine-v0.80.4-mod.zip`（1,794,803B）；SHA256 见 Release 与 `SHA256SUMS.txt`；不包含 Java 或组件包）。0.80.3 历史资产 `StarCore-Engine-v0.80.3-final.zip` / `StarCore-Engine-v0.80.3-mod.zip` 保留在 v0.80.3 Release。
- 最终资产（0.80.4）：`StarCore-Engine-v0.80.4-final.zip`（主程序 + 完整公开文档，含 `docs/VULKAN-ATTRIBUTION.md` 与捐献图）与 `StarCore-Engine-v0.80.4-mod.zip`（顶层 `galaxy-kernel/`）；大小见上，SHA256 见 GitHub Release 资产页与仓库 `SHA256SUMS.txt`（下载后请自行计算 SHA256 比对）。0.80.3 历史：final 5,150,615B / mod 1,792,145B。
- 校验：以 Release 资产页/仓库 `SHA256SUMS.txt` 为准，下载后计算 SHA256 并比对；例如 PowerShell：`Get-FileHash .\StarCore-Engine-v0.80.4-final.zip -Algorithm SHA256`。
- 0.80.0/0.71 仅为 0.80.2 之前的历史开发名，**不再单独提供下载**；请勿从非官方渠道下载任何旧开发包。
- 系统要求：Windows 10/11 64 位、Starsector 0.98a-RC8、自备 Java 17+；可选组件需能访问 GitHub。

## 快速开始
1. 解压正式版 `StarCore-Engine-v0.80.4-final.zip` 到任意独立目录（不要解压到游戏 `starsector-core` 内）；只需 Mod 时另下 `-mod.zip`（可解压到游戏 `mods/galaxy-kernel/`）。
2. 运行 `GalaxyKernelCore.exe`，选择或自动识别包含 `starsector-core` 的游戏根目录；确认本机有 Java 17+，点击「一键安装/更新」，完成后用「启动游戏」启动。
3. 需要 Vulkan B 时在启动器/控制台选择并按其 5 步引导操作，保存进度并完全退出后重启；改动 `opaquePresent`/`genirBatch` 后也需重启。更多步骤见 [QUICKSTART](docs/QUICKSTART.md) 与 [INSTALL](docs/INSTALL.md)。

## 兼容与回退保证
- **配置与存档优先**：安装/更新/修复先备份；不删除 `saves` 与用户配置；失败回滚；`-PurgeUserConfig` 才清理用户配置（卸载选项详见文档）。
- **缓存回退**：运行时缓存无法安全计算时 fail-open 回退原版逻辑，不以吞异常换稳定，不复用失效缓存；`fleetCacheMetrics`（默认 false）控制观测计数与限频日志。
- **可回退的启动**：保留 `--java` 与 `javaPath` 解析；启动前只读兼容检查写入 `COMPAT_OK`/`COMPAT_WARN`，提醒不阻塞；旧启动文件仅在明确匹配时备份改写；`-RemoveEngine` 卸载时按签名+备份恢复 Miko bat。
- **并行与渲染回退**：六项激进并行有 owner 分区锁与会话级回退；Vulkan B 可通过切回 GL 或调整 `opaquePresent`/`genirBatch` 做 A/B；**不要删除 FR**（0.80.2 A/B 实测移除后更卡）。
- **诚实边界**：0.80.4 已通过本地构建/离线测试与独立只读复核（编译后 TestMain 321 PASS/0 FAIL 含新用例；策略探针 848/771/77 与 D 目标类一致）；0.80.4 修复 0.80.3 的 Refit 闪退（`ScriptThreadPolicy` 新增 API UI/Input/CampaignUI 前缀、父类/接口引用扫描与同源 helper 扫描；并行覆盖 771 main / 77 parallel，helper 扫描是主要保守代价；长跑/帧耗实机未证）；**D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；未启动游戏，用户 0.80.4 完整发布包实机复测待完成；0.80.3 完整包实机未单独宣称通过**；Refit 修复后长跑、同轮其它并行风险、长跑/多屏动效、完整游戏流程/读档/战斗/真实 Mod 组合/GPU 帧时基准/旧存档全量仍需用户侧验证，详见 [LIMITATIONS](docs/LIMITATIONS.md) 与 [TROUBLESHOOTING](docs/TROUBLESHOOTING.md)。

## 组件工坊
- FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 均为**可选**，默认不安装、不强制；星核不内置组件包。
- 仅在组件工坊手动勾选后从 GitHub 官方 Releases 下载，或使用本地 zip 导入；VramOptimizer 按当前游戏版本选择兼容发行版（真实网络 Resolve 3/3，限额余 36；真机/更多版本未全证），DDS 转换需其自带 `DDSCreator.exe` 手动执行。
- **FR 保留说明**：0.80.2 Vulkan B A/B 实测临时移除 `fr.jar` 后明显更卡，因此保留 FR 作为可选组件，不建议删除；移除/停用组件仍可由用户自行操作（默认不自动移除已有组件）。
- 组件版权归各自作者，适用各自许可；详见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。

## 文档导航
- 状态/导航：[INDEX.md](INDEX.md) ｜ [INDEX.en.md](INDEX.en.md)
- 文档索引：[docs/README.md](docs/README.md) ｜ [docs/README.en.md](docs/README.en.md)
- 用户文档：[快速开始](docs/QUICKSTART.md) ｜ [安装](docs/INSTALL.md) ｜ [FAQ](docs/FAQ.md) ｜ [故障排查](docs/TROUBLESHOOTING.md) ｜ English: [Quick Start](docs/en/QUICKSTART.md), [Install](docs/en/INSTALL.md), [FAQ](docs/en/FAQ.md), [Troubleshooting](docs/en/TROUBLESHOOTING.md)
- 合规与限制：[COMPLIANCE](docs/COMPLIANCE.md) ｜ [LIMITATIONS](docs/LIMITATIONS.md) ｜ **自研 Vulkan B 署名与借鉴要求：[VULKAN-ATTRIBUTION](docs/VULKAN-ATTRIBUTION.md)** ｜ 测试：[TESTING](docs/TESTING.md) ｜ 变更日志：[CHANGELOG-HUMAN](docs/CHANGELOG-HUMAN.md) / [CHANGELOG](docs/CHANGELOG.md) ｜ 功能开关：[FLAGS](docs/FLAGS.md)

## 支持与捐献

<p align="center"><strong>星核引擎完全免费；赞助自愿，不影响任何功能。</strong></p>
<p align="center">
  <img src="docs/assets/donate-alipay.jpg" width="240" alt="支付宝赞赏码">
  &nbsp;&nbsp;
  <img src="docs/assets/donate-wechat.png" width="240" alt="微信赞赏码">
</p>
<p align="center"><sub>支付宝 / 微信赞赏码 — 感谢支持！/ Alipay / WeChat donation QR codes. Thank you!</sub></p>

## 许可与声明
- 星核自有代码采用 **MIT** 许可（版权与署名见 [LICENSE](LICENSE) 与 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)）；随 Mod 分发的 Combat Turbo 0.9.5（MIT）及内嵌 ASM（BSD-3-Clause）等第三方声明见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md) 与 Mod 目录内许可文件。
- **自研 Vulkan B 模块署名与借鉴要求**：星核自研 Vulkan B 代码署名 `StarCore Engine / ARFCON`（ARFCON/StarCore-Engine，Copyright (c) 2026 StarCore Engine Contributors，来源 [github.com/ARFCON/StarCore-Engine](https://github.com/ARFCON/StarCore-Engine)，MIT）。**如需借鉴、引用、复制、改写或再分发，请保留署名与来源链接并遵守 MIT**；详见 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)。Mesa 3D / Zink 为第三方 MIT 本地载荷，不随仓库/发布包分发。
- **非 Fractal Softworks 官方项目**，与 Starsector 官方及第三方组件作者无隶属关系；不包含或重新分发游戏本体与商业资源。
- Java 运行时、可选组件均由用户自行准备/从官方渠道获取，适用其各自许可。
