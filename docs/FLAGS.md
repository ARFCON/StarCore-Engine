# 功能开关与默认值（0.80.4 修复版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 唯一手工源：`config/galaxy-kernel.properties`（模板；Mod 副本由构建同步，当前 79 键）

## 0. 当前口径（0.80.4 修复版，2026-12-26）

- **发布状态**：0.80.4 修复版（2026-12-26，修复 0.80.3 的 Refit 面板闪退）；正式下载/Release 链接/tag commit/最终资产大小与 SHA256 以 GitHub Release `v0.80.4` 与 `SHA256SUMS.txt` 为准（维护侧发布后回填）；0.80.3 为上一正式版（2026-12-26 已发布并部署 D/A，历史）。D/A live 当前仍为已部署的 0.80.3（repatch 完成；D live 探针 niko 6/6=true、qolp_clock/BUtil=true、No101_Voyager=false；配置 62 true/六项并行 true/safeMode=false；render-backend restart-required；用户 0.80.4 完整发布包实机复测待完成）。模板/Mod 配置 79 键、62 个优化布尔 true、六项并行 true、`safeMode=false`。0.80.4 构建 EXIT=0、Java 321/0、C# 18 夹具 334/0（`UiMotionTests` 71/0、warnings=0）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。用户实机 2026-12-26 21:37-21:39 短时验证 Vulkan `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、无 `configure failed`（0.80.3 修复前序热修证据）；0.80.4 Refit 修复由 Java 321/0、真实 D 类探针与独立复核确认；长跑/帧耗实机与多屏动效、0.80.4 发布/部署/完整包实机复测未证。
- **repatch 铁律**：任何 perf helper 改动必须同步 repatch `starfarer_obf.jar`（还原原始基线→重新 patch→注入 `frfix`）并验证 state/jar 新类/类加载探针，不能只替换 agent jar；旧 perf 类会遮蔽新 agent。

- **Vulkan B 修复**：0.80.2 将 `BattleModePromptScript` 标为 `MainThreadScript` 并由 `AggressiveScriptBatch` 跳过；`DesktopModeDialog` 不在 Swing EDT 探测 GL/应用预设，选择经 `PendingModeChoice` 队列由主线程脚本排空。0.80.3 再增加：`OpaqueSwapGuard.forceOpaque()` 在渲染线程先调用 `ZinkProbe.captureRenderThreadGl()`，`ZinkProbe` 缓存不可变 GL 快照；Zink 启动始终注册捕获钩子；日志 `ZINK_GL_CAPTURE`、`OPAQUE_PRESENT ... glcapture=REGISTERED|SKIPPED`。2026-12-26 21:37-21:39 用户实机短时验证：`OPAQUE_PRESENT switch=true glcapture=REGISTERED`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok`（Mesa zink Vulkan 1.4 / Mesa 26.3.3）、`render-backend` `status=applied/reason=mesa-zink-verified`、battle-mode `applied=vulkan`，无 `configure failed`；长跑/多屏动效仍未证。
- **动效判定 D62-23（0.80.3 引入，0.80.4 保留）**：`UiMotionPolicy` 每 400ms 仅 `GetForegroundWindow()` 前台快照，无 `EnumWindows`；仅其它应用全屏/过扫描或最大化覆盖工作区才暂停；自家/壳层/隐藏/最小化/无句柄/零面积/own form 最小化不触发；滚动进行中遇 ReducedMotion 立即到目标并停 Timer；程序刷新率与游戏 FPS 未改。
- **并行与回退（0.80.3 + 0.80.4）**：六项并行默认 true；`ScriptThreadPolicy` 提交 worker 前排除 `MainThreadScript`、类文件引用 GL/渲染/图形/UI/Swing 与 API UI/Input/CampaignUI 类型的脚本、自身/父类链/接口引用脚本列表修改 API（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）的脚本，以及同代码源直接 helper 引用主线程类的脚本（0.80.4 新增 UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同源 helper 扫描；Refit 修复）；niko 基类+5 个具体子类 6/6 判 main（0.80.3 修复 CME），`CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin` 判 main（0.80.4）；实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）；`AggressiveScriptBatch` 单脚本失败按类 quarantine（不写 `FALLBACK`、不触发 SCRIPT 会话回退、其它脚本继续并行），其它阶段仍保留 `BatchDiagnostics.trip` 会话回退。
- **Vulkan B 性能 A/B**：`opaquePresent=true`（Vulkan B 下每帧 swap 前把默认帧缓冲 alpha 清为 1；关闭后启动器/UI 会重新半透明，仅诊断用）与 `genirBatch=true`（FR 命令合批；关闭可 A/B）已写入模板（79 键）。用户实机 A/B：关 `opaquePresent` 无明显差异；关 `genirBatch` 差不多/主观略顺（未证明，不默认关闭）；临时移除 `fr.jar` 明显更卡 → 保留 FR。Vulkan B 仍为实验方案。
- **Java 选择**：`--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；最低 Java 17，低版本阻止启动并提示；不下载、不安装 Java。
- **内存配置**：`memoryMinMb` / `memoryMaxMb` 由启动器读取并直接生成 `-Xms` / `-Xmx`；推荐值按系统内存与可用内存动态计算（一般 8G 够用，尽量不超过 12G；修改不设硬上限，超过 12G 仅提示/确认）。
- **启动参数与 agents**：由 `GalaxyKernelLauncher` 自建并直传；agents 按 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（文件存在才加入），FR 存在时加 `-Dstarsector.galaxy.frPresent=true` 且 `fr.jar` 置于 classpath 首位（修复 VramOptimizer 误判 FR 启动崩溃）；保留 `-noverify`、诊断选项顺序与 `-Djava.util.Arrays.useLegacyMergeSort=true`。
- **安全模式**：`safeMode=false`（默认）；`--safe-mode` 或配置 `safeMode=true` 时注入关闭开关的 `-D...=false`（仍保留安全扫描；安全模式保持 3 agents 与对应启动参数）；启动器直接追加参数，不修改任何旧启动文件。
- **组件（0.80.2 起，0.80.3/0.80.4 保留）**：FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 可选、默认不勾选、不强制安装；安装/更新/修复/启动不自动安装组件；只有用户手动勾选后从官方 Releases 渠道下载（可配置镜像前缀回退）或本地 zip 导入时才安装；组件工坊提供最新版查询/仅提示、手动下载、本地 zip 导入、清空下载缓存；不随包分发、不内置组件二进制。
- **HUD**：内置 FPS 显示为 `FPS: %3d, AllCore Idle: %3d%%`；`FpsDisplayPatcher` 将第 2 个整数注入为 `AllCoreLoad.remainingPercent()`（整机全核 CPU 空闲率 0..100，缓存 500ms）；不显示 `1%Low`；`FrameProbe.low1Fps()` 仅供内部探针。
- **战斗渲染模式**：`starsector.galaxy.renderFabric.enabled` 默认按环境决定：FR 存在或 Vulkan B 启动时为 `false`，否则为 `true`；启用时 `renderFabric.mode=observer`（默认安全观察）或 `batch`（可选），`maxPendingDraws=256`。`BattleModePromptScript` 通过游戏内 `InteractionDialog` 推荐 Vulkan B 并提供 5 步；临时存档策略由 `FleetSaveCrewSupport` 等控制（普通遭遇保存/读回、战役任务/直接战斗/模拟战跳过临时存档）。
- **Vulkan B / Mesa Zink**：只有 B 模式才由启动器设置 `GALLIUM_DRIVER=zink`、`MESA_LOADER_DRIVER_OVERRIDE=zink`、`-Dstarsector.galaxy.renderBackend=vulkan`，并通过 `ZinkDriverCli stage` 暂存 `opengl32.dll`/`libgallium_wgl.dll`（备份在 `starcore-data/vulkan` 或配置位置，退出恢复）；Mesa 不随仓库/发布包分发。
- **W1 JAR 重打补丁**：state 仍含 `sourceFingerprint`；`engineVersion`/`jarSha256`/`sourceFingerprint` 都匹配才跳过 patch，否则 `repatch-jar`（restore→patch→写状态）；备份缺失 `REPATCH_BACKUP_MISSING` 告警跳过；`-SkipJarPatch`/`-RestoreJar` 回退。
- **W3 `sound.C` NPE 防护**：`starsector.galaxy.soundStoreGuard=true`（默认）；`-Dstarsector.galaxy.soundStoreGuard=false` 关闭；只跳过 `sound.C.public()` 空条目并记一次 `SOUND_STORE_GUARD skipped=null-entry`。
- **UI/报告口径**：保留折叠小球并移除窗口 `TopMost`（与主程序同层）；启动即折叠时 `OnHandleCreated` 调用 `ApplyCollapsedGeometry()` 修复图形/尺寸；`FeatureSummary()` 跳过“已退役”项；精灵/火焰合批（CT 0.9.5 已退役）在报告/UI 标“已退役”，不参与未启用统计。
- **旧启动文件**：`Miko_Rouge.bat` 备份为 `.bak-galaxykernel-<时间戳>` 后改写为调用 `GalaxyKernelLauncher.exe`；`Miko_Simple/Lite/Info.txt`、`vmparams`、`fr.vmparams` 不读取、不改写、不删除。
- **VIC 兼容修复**：`id=vic` 缺少 `alcoholism` 时，备份并删除 `special_items.csv` 中 `AlcoholItemPlugin` 行（幂等）；未在真实 VIC 环境端到端验证。
- **占用检测**：不把 `GalaxyKernel*` 自身程序或转换器 Java 计为游戏进程；只读文件或真实游戏进程运行时会阻止安装/更新/写配置。

## 1. 模板与默认快照

- 唯一手工源为 `config/galaxy-kernel.properties`（当前 **79 键**；Mod 副本由构建同步同内容）；默认安全模式 `safeMode=false`。
- **六项并行默认 `true`**：`aggressiveCampaignParallel`、`aggressiveMarketParallel`、`aggressiveManagerParallel`、`aggressiveEntityParallel`、`aggressiveScriptParallel`、`mergeMarketPhases`；Mod 副本与安装配置保留开关；异常时按阶段行为回退（SCRIPT 单脚本失败改为按类隔离，见 [CHANGELOG.md](CHANGELOG.md)）。
- **62 个预期开启的优化布尔键全部为 `true`**（含上述六项并行与战斗/市场/实体/缓存/渲染等优化）；启动器读取模板并做安全模式注入。
- **默认 `false` 的 10 个键（设计如此，不是回归）**：`parallelMetrics`、`fleetCacheMetrics`、`patch.collision-grid.enabled`、`patch.method-timing.enabled`、`telemetry.enabled`、`patch.campaign-market-fastpath`、`patch.campaign-entity-scripts-empty-guard`、`patch.campaign-memory-empty-guard`、`patch.mod-profiler`、`safeMode`。
- 默认值/完整键表以 `config/galaxy-kernel.properties` 唯一手工源为准；模板变更后由构建/安装迁移同步到 Mod 副本与用户配置（用户显式改值与未知键保留策略见 [MOD-PACKAGING.md](MOD-PACKAGING.md)）。

## 2. 环境统一入口与迁移规则

- 安装/更新/修复/卸载统一经 `Configure-GalaxyEnv.ps1`（Core 的「一键安装 / 更新」转发）；迁移规则用于清理旧键/重复键/临时文件与备份保留，不删除用户配置、未知键或 saves；详见 [MOD-PACKAGING.md](MOD-PACKAGING.md) 的迁移规则清单。
- 旧版嵌套配置/历史配置文件不属于当前现状依据；D/A 本次部署已将旧嵌套 config 移入备份，其他环境部署/升级时仍需确认当前 Mod 配置生效（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 3. 并行 worker 与回退

- 普通脚本仍提交并行 worker；主线程脚本、GL/渲染/图形/UI/Swing 引用脚本与 `MainThreadScript` 留在主线程循环（`ScriptThreadPolicy`）；单脚本失败按类 quarantine 且可回主线程重试；其它阶段（市场/实体/战役等）仍保留 `BatchDiagnostics.trip` 会话级回退。
- 开关与默认值以本页 §1 与模板为准；当前累计树构建/测试数字见 [TESTING.md](TESTING.md)，未证边界见 [LIMITATIONS.md](LIMITATIONS.md)。
