# 已知限制与坑 · 0.60 历史记录（归档）

> Stale: 2026-12-21 已归档复核 ｜ 归档说明：本页为 0.60 开发期已知限制/踩坑记录（2026-12-21 自 [../LIMITATIONS.md](../LIMITATIONS.md) 原文移入，内容未改）；仅作历史追溯，不作 0.62 现状依据。当前限制见 [../LIMITATIONS.md](../LIMITATIONS.md)，总入口 [../README.md](../README.md)。
> 单一源入口：[INDEX.md](../../INDEX.md)

## Miko 启动参数自动回退与假成功防护（0.60，待发布）

- **JDK28 旧参数**：`vmparams` 可能含 `-noverify`/`-Xverify:none`；下一版本的启动器会运行期过滤、回退生成也会过滤；当前 live 若遇到 `Unrecognized option: -noverify`，先手动从 `Miko_Simple.txt` 删除该选项再启动。
- **自动回退（新增）**：安装器在游戏根目录没有任何 Miko 启动参数（`Miko_Simple.txt` / `Miko_Lite.txt` / 含 `StarfarerLauncher` 的 `Miko_*.txt`）时，若存在 `vmparams`，会由 `vmparams` 生成 `Miko_Simple.txt`（首行 `# Galaxy Kernel generated Miko fallback`）并生成 `Miko_Rouge.bat`（`scripts/Install-GalaxyKernel.ps1:55-89,114-119,209-220`）；`Miko_Rouge.bat` 优先调用 `GalaxyKernelLauncher.exe --game-root`，无启动器时才直连 `jdk-28+13\bin\java.exe @..\Miko_Simple.txt`。
- **前置失败条件**：没有任何 Miko 启动参数且 `vmparams` 也不存在时，才在写入前失败并提示 `Miko launch parameters missing and vmparams not found`（`Install-GalaxyKernel.ps1:116-119`）；控制台 `ValidateInstallPrerequisites` 同步改为仅在缺 Miko 且缺 `vmparams` 时阻止（`core/UI/ConsoleShell.Actions.cs:34-41`）。
- **假成功防护保留**：控制台 `RunInstall` 在安装器成功后仍用 `HasMikoArgFile` 复核；若仍缺失，`log.Warn` + 抛出「安装文件已写入，但缺少 Miko 启动参数…」，不再打印“任务完成”（`Actions.cs:25-30`）；启动/优先启动前仍检查 Miko 参数（`Actions.cs:79,95`）。
- **组件页边界（未变）**：组件页「Miko / Mikohime + JDK 28」只安装 Mikohime 配置/原生 DLL（`ComponentManager.InstallMikoZip:259-272`）并确保 JDK28，**不生成 Miko 启动参数**；只有一键安装/修复会生成回退文件。若用户只运行组件页且没有 `Miko_Simple.txt`，`ComponentManager.EnsureAgent` 对 FR/Hypernova 的 agent 行会静默 no-op（`ComponentManager.cs:361-371`）。
- **Miko 组件 + 内置包**：`mikohime.zip` 不包含 JDK 28；无 `jdk-28+13\bin\java.exe` 时 Miko 步骤仍先下载 Adoptium JDK（`ConsoleShell.Bake.cs:154`）；`EnsureJdk28` 现在解压后先 `VerifyJava28`（java -version 校验 28），旧 `jdk-28+13` 改名 `.bak-galaxykernel-<stamp>` 再替换、移动失败恢复旧目录，finally 清理 zip/extract（`ComponentManager.cs:293-330`）；下载仍无独立离线哈希/签名校验；离线无 JDK 仍失败。
- **卸载清理标记**：`-RemoveGeneratedMiko` 只删除首行含 `Galaxy Kernel generated` 的 `Miko_Simple.txt` 与含 `Galaxy Kernel Launcher` 的 `Miko_Rouge.bat`；用户自备文件输出 `SKIP_USER_MIKO` 保留（`scripts/Uninstall-GalaxyKernel.ps1:108-118`）。
- 未证：上述 0.60 新行为仅做源码只读核对 + 维护者 报告的临时夹具结果；未在真实游戏目录/真实游戏进程实机验证，未构建复跑本审计（0.60 验收记录，历史）。

## 0.60 UI/版本/4K 当前限制（2026-12-20，待发布）

- **版本显示**：引擎版本单一源 `config/engine-version.txt`（当前 `0.60.0`），`build.ps1:75-77` 同步到 `mod/galaxy-kernel/engine-version.txt`；安装器后置校验要求 `mods/galaxy-kernel/engine-version.txt`（`Install-GalaxyKernel.ps1:255-262`）。旧包/手工部署缺该文件时总览显示「已安装旧版（无版本标记）」并提示更新；`Packaged` 找不到版本文件返回「未知」；`PathOptions.FindPackageRoot` 支持 `dist` 上一级包根（`PathOptions.cs:65-80`），非常规目录布局未实测。
- **UI 重设计/4K**：`AutoScaleDimensions=96` + `AutoScaleMode=Dpi`、按 `GetDpi` 缩放、双缓冲/玻璃卡片/淡入/彩色日志/头部 60fps 脉冲/静态背景缓存/失活暂停已写入源码（`ConsoleShell.cs`、`ConsoleBufferedPanel.cs`、`ConsoleFadeOverlay.cs`、`ConsoleLogView.cs`、`Pages.cs`）。维护者 报告 2560x1440 全屏无重叠、20 逻辑核空闲总 CPU 约 1.76%→0.16%（30fps 曾测 0.06%，保留 60fps）；**真实 3840x2160 未验**；其它 DPI/多显示器/远程桌面/低配机未验。
- **本轮数字**：隔离验收 22/22 PASS、Java 测试 120 PASS、UI smoke=0 是**上一轮**（UI/版本改动之前）结果；**本轮 UI/版本/动画/工具改动后的验收/Java/UI smoke 待重跑**，不得写成已通过。
- **Mikohime 许可**：GitHub API `NOASSERTION` 仍未解决；公开再分发前必须复核/取得许可。

## 0.60 工具新增能力的限制（待发布，未实机验证）

- **内置预置组件包**：`ComponentManager.InstallBundled*` 从 `<PackageRoot>/bundled/{fr,hypernova,mikohime,vramoptimizer}.zip` 读取（`ComponentManager.cs:94-100,193-199,220-226,251-257`）；当前工程工作区未见 `bundled/` 目录（由 `scripts/Prepare-BundledComponents.ps1` 从本机已装组件生成，输出 `<OutDir>/bundled`）。包内 JDK 不在其中；`mikohime.zip` 的许可在 GitHub API 为 `NOASSERTION`（未声明）——**公开再分发前必须复核许可，未确认前不得公开分发含 Mikohime 的预置包**（另见 [COMPLIANCE.md](../COMPLIANCE.md)）。`Prepare-BundledComponents.ps1` 仅在本地生成 FR/Hypernova/VramOptimizer 的部分许可文本，Hypernova LICENSE 抓取失败会静默跳过。
- **内置包安装细节**：组件步骤只在 `Installed* == null` 时安装内置包（`ConsoleShell.Bake.cs:89-91,121-123,155-157,186-188`），随后 `autoLatestBox` 打开（默认 true）仍访问 GitHub API；官方更新失败且已装内置/现有版本时只记录日志保留（`:110-114,142-146,175-179,207-211`）；若两者都无则步骤失败。`EnsureAgent` 现在遍历全部 `Miko_*.txt`（`MikoArgFiles`，`ComponentManager.cs:388-429`），无任何 Miko 参数文件时不写 agent；`EnsureEnabledMod` 改用 `EnabledModsStore.Load/Save` JSON 解析（`:431-440`）；组件步骤完成判定只查 `Installed* != null`（FR 不查 agent 行），`Status` 当前仍无调用者。
- **启动器占用自动替换 helper**：被占用时安装器写 `<launcher>.new` 并启动隐藏 PowerShell helper 轮询 `Move-Item`（每 500ms，最多 28800 次≈4 小时）；成功写 `applied <dst>`，4h 后 `.new` 仍在则写 `timed out waiting for <dst>`（`scripts/Install-GalaxyKernel.ps1:90-103`）；但 helper 进程被杀/权限变化/`.new` 被卸载删除时仍可能无记录；安装器不等待 helper，仍输出 `WARN_LAUNCHER_UPDATE_PENDING` 且后置校验接受 `.new` 存在（`:186-192,280-284`）；helper 结果不进 UI 状态。
- **选择式卸载**：`ConsoleShell.Uninstall.cs:12-53` 对话框默认勾选星核引擎本体、恢复 JAR、删除生成的 Miko 文件；组件目录（`mods/galaxy-kernel`、`mods/hypernova_infinite_engine`、`mods/VramOptimizer`、`mikohime`、`jdk-28+13`、FR 文件）**直接删除无备份**；仅 agent 行与 `enabled_mods.json` 写 `.bak-galaxykernel-<stamp>`（`Uninstall-GalaxyKernel.ps1:64-98`）。勾选只卸载某组件时按需移除对应 agent/启用项，保留 `galaxy_kernel` 自身 agent/enabled（维护者 报告已测）；`-RemoveMiko` 会连 `jdk-28+13` 一起删除（即使保留星核引擎，UI 提示需重装 Java，`:126-129`）；不勾选恢复 JAR 时 live JAR 保持已 patch 状态。脚本仅在 `-RestoreJar` 时检查 JAR 文件占用（`:48`），不做进程检测；非 JAR 文件被占用/权限不足会在中途失败且无回滚；`saves`、`starcore-data` 不删除（脚本无相关引用）。UI 调用超时 120s（`ConsoleShell.Uninstall.cs:81`）。
- **验收报告版本**：最新 本地验证记录（12:24）为 **22 PASS / 0 FAIL**（旧 16 项 + G1 Miko 回退/H1 staged replace/U1–U3 选择式卸载/J1 内置组件；`Install-GalaxyKernel.ps1` hash `0AD0B4…`、`Uninstall-GalaxyKernel.ps1` hash `2ABB17…`），覆盖隔离临时副本，**未实机**；旧 16/16 报告已被取代。仍未在真实游戏目录/真实游戏进程/旧存档/92 Mod 上验证。

## 0.60 并行/调度的当前限制（2026-12-20 只读审计）

- **策略口径（0.61 已定）**：`PerfRuntime.RESERVED_CORES=1`，`autoWorkers = clamp(logical-1, 1, 24)`（20→19 worker）；0.60 的 logical-2、工作项旧 60%/保留 2、旧上限 8 均为过时记录（0.61 生效，见 `src/perf/galaxy/parallel/PerfRuntime.java:19,54-56` 与 `GalaxyParallelTest`）。
- **已修复/已对齐（不再作为限制）**：`OperationLock` 已接入控制台安装/卸载/烘焙（`Actions.cs:46`、`Uninstall.cs:62`、`Bake.cs:38`，锁冲突中文提示；直接跑脚本仍绕过该锁）；`WritePerformance` 失败回滚已写文件（`GameConfig.cs:70-106`）；`BackupStore` 恢复前全量 SHA256 校验、校验不过不改 live；`RestoreJarBackup` 超时抛错；`GameRunning` 按游戏根进程路径（java/javaw/starsector/Launcher，MainModule 路径前缀）+ 窗口标题兜底（`Settings.cs:106-122`）；Mod 保存保留未注册旧 id；`GalaxyJarConverter` 固定 entry time `1609459200000L`（重复安装 hash 稳定）；`GalaxyBvhGuard` 为 Wave4 做 BVH 只读认证；JDK 安装校验 28 并备份旧 JDK；`EnsureAgent` 覆盖全部 Miko_*.txt；`EnsureEnabledMod` 用 JSON 解析。以上来自 12:21–12:31 并发改动，本审计为只读核对。
- **统一底座（代码已接）**：星域 `PerfRuntime` 与 Combat Turbo Wave 4 已通过 `CombatWorkerPool` 适配器共用 PerfRuntime（不再有独立 6 线程池；`configuredWorkers()`=PerfRuntime.workers()）；Wave4 需 `GalaxyBvhGuard` 以 `galaxy-bvh-ai-readonly` 认证；**wave4 真实战斗仍未实机验证**。
- **无空闲降载/自适应时间分片**：`PerfRuntime` 为静态池，无空闲缩池、无自适应时间分片；现有 `marketDivisor=4` 只是市场分帧，可回退 `1`。
- **调度语义变化**：`MarketBatch` 每 N 帧推进一次并传累计时间，`StarSystemSchedule` 直接按 `starSystems` 当前列表索引 `(i+1)%60 == frame%60` 取到期项，**没有调度环/版本 token/列表增删重建**；列表插入删除会改变槽位归属。改变的推进时序可能影响 Mod 事件、工业/条件插件与旧存档，必须做 92 Mod 全量回归。
- **静态状态主线程假设**：`CommodityBatch.PRECOMPUTED`、`MarketBatch` 的 `frame/totalAmount/lastTotals`、`StarSystemSchedule.STATES` 无并发保护；只能由主线程调用，禁止 worker 直接进入。
- **错误语义**：`PerfRuntime.forEach` 不吞异常；阶段异常向上传播，不自动回滚已写入的部分结果；调用方必须保证单阶段不产生半提交或切回串行重算。
- **指标采集边界**：`parallelMetrics=true`（默认）时 `PerfRuntime` 每 5s 把 `metricsSummary()` 追加到 `logs/galaxy-parallel-metrics.log` 并重置窗口计数（`PerfRuntime.java:29-31,146-168`）；仅覆盖 PerfRuntime 并行调用窗口；仍无逐帧 `frame_ms=` 与整机有效占用采集；0.60 基线无实测数据（见 0.60 指标口径 §5）。
- **状态行回退（遗留不一致）**：`GalaxyKernelModPlugin` 反射不到 `GalaxyParallel` 时仍按 `min(maxWorkers, logical-2)` 估算；0.61 实际为 `logical-1`（20→19），该兜底少 1 且不参与调度，待 维护者 对齐。
- **本地配置与上游说明冲突**：`config/galaxy-kernel.properties` 里 `render-sprite-batch`、`render-engine-flame-batch`、`campaign-reach-economy-cache`、`campaign-fleet-broadphase`、`campaign-pattern-cache` 为 `true`，而 `README-UPSTREAM`/`COMPLIANCE` 称实验/场景项默认关闭；0.60 未验证其与 GraphicsLib/92 Mod 的安全性，发布默认值待 维护者 确认。
- **AMD/多核适配**：`CpuTopology` 仅用于描述与 logical 输入；Intel P/E、AMD 无不同策略；AMD 6C12T 仅受限/合成测试，无真机数据；核数不足/单核退化仅由公式保障。

## 0.60 验证缺口（未实测，不得写成已通过）

- 旧存档**必须可加载**（0.60 口径；历史“可放弃旧存档”已废止）：当前 0.60 改动后的旧存档进入生涯、Mod 存档数据保留与回滚未验证；改存档数据前必须先备份。
- AI 语义不再要求逐帧等价，但“玩法合理、无明显退化”未由本审计验证；Combat Turbo Wave 4 与 92 Mod 监听器（MagicLib、Ship Mastery System 等）实机回归未做。
- 重负载有效占用 ≥80–90%、空闲降载、帧时间 P50/P95/P99 均无 0.60 实测数据；帧时间门槛尚未由 维护者/用户确认。
- 92 个启用 Mod 仅完成只读静态盘点（0.60 兼容矩阵），全部状态为未验收；静态类名线索不能证明实际线程/回调行为。
- 历史验证（Shadow 0 mismatch、Index-only/Aggressive/Baseline 60 秒 JFR、旧存档在 90+ MOD 下进入生涯等）属 0.50 及以前记录，已归档到 [RUNTIME-TEST.md](RUNTIME-TEST.md) 与 [TESTING.md](../TESTING.md)，**不能作为 0.60 验收依据**。
- 历史记录中基线无 agent 运行曾出现存量 MOD 空指针（`CampaignState.startEncounterInvolvingPlayerFleet` / `com.fs.starfarer.D.return`），来源未定位；0.60 需确认是否仍存在。
- 干净原版 JAR 的 `CommodityOnMarket` fastpath 按设计跳过（原版无旧 `perfHasEMod`/containsKey 形状，转换器仍应用索引补丁）；0.60 转换器/覆盖更新未在本轮验证。

## Mod 管理器滚动与布局（0.60，2026-12-20）

- Mod 管理器页禁用原生页面滚动条；Mod 列表改为自绘 `ConsoleCheckList` + `ConsoleScrollBar`（主题轨道/滑块、鼠标拖动、滚轮、方向键、空格勾选），不再使用系统 `CheckedListBox` 自带滚动条。
- 修补页面卡片/按钮/预设行/状态区布局：列表卡片固定高度，不再按底部锚点向下拉伸覆盖按钮；详情/兼容性卡片与标签重新分配高度；预设下拉框/按钮行位置下移，消除重叠。
- Mod 版本字段支持对象形式 `{major,minor,patch}`，不再显示 `System.Collections.Generic.Dictionary`。
- 1280×880 截图复核通过；旧 `CheckedListBox` 与页面原生滚动条在 Mods 页已移除。
- 0.60 进一步把自定义分页滚动条接入所有页面（`GlassPanel.EnableCustomScroll` + `ConsoleScrollBar`），并替换全局 `ComboBox` 为主题化的 `ConsoleComboBox`；Backup/Advanced 页截图确认只显示自绘滚动条。

## 现代桌面风 UI（0.60，2026-12-20）

- 主题改为深色石墨/深蓝灰：扁平卡片（去掉网格与发光边框）、更大字号、少量蓝色强调；顶部脉冲、侧栏扫光、淡入黑屏过渡与按钮 ripple 已移除，只保留悬停/按下即时反馈。
- 页面切换不再使用 `ConsoleFadeOverlay`/`PlayPageTransition`；目标页先切换可见，数据刷新改为 `BeginInvoke` 异步排队，避免先黑屏/长阻塞。
- 所有页面滚动条与 Mod 列表滚动条均使用自绘 `ConsoleScrollBar`；日志区改为自绘 `ConsoleLogView`（分级着色、自选滚动条、最多 2000 行），不再使用 RichTextBox 原生滚动条。
- 日志区支持底部 `收起/展开` 按钮与 `Splitter` 拖动调整高度（左导航 + 底部可折叠日志）。
- 所有下拉框替换为自绘 `ConsoleSelect` + 深色弹窗列表，不再显示系统白色 ComboBox 边框；`ConsoleComboBox` 已删除。
- 输入框/NumericUpDown 改为深色面板 + 亮色文字。
- 1280×880 截图复核 Dashboard/Mods/Settings/Advanced；构建 120 PASS、UI smoke=0；未实机验证切页耗时、日志拖拽/折叠和下拉弹窗交互。

## 左上角/头部重叠修复（0.60，2026-12-20）

- 头部标题/副标题不再使用自动缩放的 Label 绝对定位（DPI/字体变化会挤压重叠），改为 `header.Paint` 中 `TextRenderer` 直接绘制；标题 y=11、副标题 y=48，头部高度 82。
- 页面标题与副标题间距调整（副标题 y=49）；1280×880 截图确认左上角标题、副标题、侧栏与页面标题不再重叠。
- 最新构建已部署 `游戏安装目录`（core=BFCDF420…）；未启动游戏。

## Mod 详情/兼容性滚动与滚轮路由（0.60，2026-12-20）

- Mod 详情卡与兼容性卡改为自绘 `ConsoleTextScrollView`（自动换行、双缓冲、主题滚动条），长文本可滚动；不再裁剪。
- Mod 页整体内容高度收紧到一屏内，页面级滚动条自动隐藏（`GlassPanel` 仅在 contentHeight > viewport+2 时显示滚动条），避免页面移动控件造成闪烁。
- `GlassPanel` 启用 `WS_EX_COMPOSITED`，减少自定义滚动时子控件重绘闪烁。
- 增加全局鼠标滚轮路由（`ConsoleShell.PreFilterMessage`）：滚轮按鼠标所在控件路由到页/列表/详情/兼容性/日志/下拉列表，无需先聚焦。
- 仍保留无边框滚动条拖动；切页/滚动交互需要在实机 UI 中手测（本轮未实机）。

## wave4 认证门控与离线验证（2026-12-20）

- 实机发现 `repo-getlist-cache` 因 `getList size` 被 `SKIPPED_STRUCTURAL`，导致 Wave4Ai.certified 16 项不满足、战斗 AI 全部走主线程；根因是我们的 `ObjectRepositoryBatchTransformer` 先修改了 getList 形态。
- 修复：`GalaxyAgent.premain` 在 wave4 请求（`io.combatturbo.ai.requested=true`）时跳过注册 `ObjectRepositoryBatchTransformer`；离线探针证明原始 getList 可被上游接受、我们的变换后会被拒。
- `CombatWorkerPool` 适配器给 wave4 任务打 `combat-ai` 阶段标签；离线 4000 任务/18 worker 基准有效占用 92.15%。
- 新增 `FactionRelationTransformer`/`FactionRelationCache`（每线程 4 槽 relation 缓存）并移除 4 个弱映射的冗余 synchronizedMap 包装；构建 120 PASS、验收 22/22。
- 仍需重启后真实战斗确认 wave4 运行，旧存档/92 Mod/4K 实机未验。

## 大世界重复更新优化（2026-12-20）

- `BaseLocationEvenIfPausedTransformer` + `BaseLocationFastAdvance`：未暂停时跳过 `BaseLocation.advanceEvenIfPaused` 中与后续 `BaseLocation.advance` 重复的逐实体 light/indicator 循环（JFR 该路径 69/1711 样本≈4%），保留 adds/removes 与 location scripts；暂停时委托原方法。
- 仍需重启实机验证行为与收益；未暂停下仅有 advanceEvenIfPaused 而不 advance 的调用方会有 indicator/light 一帧延后。

## 回调安全的大世界并行阶段（FleetViewBatch，2026-12-20）

- `CampaignFleet.advance` 的 `fleetView.advance` 延迟入队；`BaseLocation.advance` 结束后在 `campaign-view` 阶段并行执行 fleet view / contrail advance（精确 `CampaignFleetView` 类，Mod 子类立即主线程执行）；Mod 模拟回调仍全部主线程。
- 离线探针 `location_patched=true raw=true wrapper=true`、`fleet_patched=true enqueue=true original_call=false`；构建/索引 smoke/验收 22/22 通过。
- `ContrailEngineV2.render` GL 渲染未改写，避免无实机视觉 A/B 的回归；仅并行非 GL advance。

## 激进模式 aggressiveCampaignParallel（实验性，默认 false）

- 开启后 `AggressiveFleetBatch` 在 `BaseLocation.advance` 前用统一 `PerfRuntime` 并行执行所有非玩家 `CampaignFleet.advance`；`CampaignFleet.advance` 包装器在主线程实体循环中跳过已预执行的舰队。
- 因而 ModularFleetAI、hullmod `advanceInCampaign`、舰队 EveryFrameScript 与舰队 super.advance 会在 worker 线程执行；玩家舰队、其他实体、Market/Terrain 插件、SensorContact 监听器、GL/UI 仍在主线程。
- 任务失败时未完成舰队从跳过集合移除，主线程实体循环会重试串行执行（可能已发生部分写入）。
- 这是对 Mod 主线程假设的显式破坏：可能产生数据竞争、UI/GL 异常或存档问题；默认关闭，开启前必须备份，需在 92 Mod 上实测；离线只验证了字节码变换形状与构建。
- 配置读取：`mods/galaxy-kernel/config/galaxy-kernel.properties` 中 `aggressiveCampaignParallel=true/false`（1 秒缓存，可热切换后重启）。

## 启动崩溃修复：禁用上游 campaign-entity-scripts-empty-guard（2026-12-20）

- 现象：13:54:40 启动在类加载阶段退出，stderr/离线探针报 `ClassFormatError: Illegal method name "while.super" in class BaseCampaignEntity`。
- 定位：上游 Combat Turbo `patch.campaign-entity-scripts-empty-guard` 在当前游戏 JAR + JDK28 下生成非法类；该补丁不在 Wave4 认证 REQUIRED 内。
- 修复：单一源配置关闭 `patch.campaign-entity-scripts-empty-guard=false`；上游 agent 独立隔离探针加载 `CampaignFleet`/`CampaignFleetView` 恢复 `LOAD_OK`；其余 wave4/星域优化不受影响。
- 当时部署（历史）core=AC2935F1…、agent=0A133DC0…；aggressiveCampaignParallel 仍为 false，待用户重启游戏验证。

## 控制台总览页激进并行开关（2026-12-20）

- 总览页启动按钮下方新增「激进并行（实验）」复选框及说明；0.61.5 起默认开启（旧配置安装时自动迁移为 true），仍可手动取消。
- 勾选时写入 `mods/galaxy-kernel/config/galaxy-kernel.properties` 的 `aggressiveCampaignParallel=true`（并同步包内配置），启用前弹窗确认实验风险；取消勾选写回 false；下次启动游戏生效。
- 程序内说明：非玩家舰队 Mod AI/脚本回调在 worker 执行；默认开启；异常会按阶段回退主线程并弹窗提醒，可按需关闭。
- 截图复核 1280×880 布局；构建 120 PASS、UI smoke=0。

## FactionRelationTransformer 栈帧修复（2026-12-20）

- 14:10 实机激进启动报 `VerifyError: Expecting a stackmap frame at branch target 14`，位置 `FactionManager.getRelation`；根因是 `FactionRelationTransformer` 的包装方法含 `IFNULL` 分支却用 `COMPUTE_MAXS` 写入，缺少 StackMapTable。
- 修复：改用 `ClassWriter(COMPUTE_FRAMES)`（Object 公共父类回退）；离线探针 `FactionManager LOAD_OK`。
- 已重新部署 core=22946C2D42CCFF44F6F8857D0F4A8AEB98C508E9987C5702490CC62AE61ACED1 / agent=73DB9237FFD2ACD256777D9FCBD6AAC917AE6E82786154B90B9D57EE1106A853；用户之前用总览页写入的 aggressiveCampaignParallel 已恢复为 true（本次验证），待重启。

## 激进/视图并行未生效修复：kernel 模式外注册（2026-12-20）

- 用户旧存档大世界实机：游戏正常加载运行，但 `galaxy-parallel-metrics.log` 只有 commodity-market，无 aggressive-fleet/campaign-view；检查 Java 命令行无 `-Dstarsector.galaxy.kernel`，agent 默认 kernel=off，原注册代码把 FleetViewBatchTransformer/AggressiveFleetBatchTransformer 放在 kernel 分支内，导致从未安装。
- 修复：将 FleetViewBatchTransformer 与 AggressiveFleetBatchTransformer 注册移出 kernel 分支（受各自 system property/配置控制），GalaxyTransformer 仅在 kernelActive 且有 feature 时注册；构建 120 PASS、agent smoke 全过。
- 旧存档大世界已成功加载（用户实机），但激进模式本次未激活；待用户退出后部署新 agent 再测。

## 激进配置路径 / UI 持久化 / 音乐集缺失闪退修复（2026-12-20）

- 14:17 实机闪退堆栈：`CampaignState.startEncounterInvolvingPlayerFleet` → `com.fs.starfarer.D.return` → `D.class.null` NPE（`loading.specs.b.o00000()` because field null），即 Mod/旧存档提供的音乐集 id 在 SpecStore 中找不到；新增 `MusicSpecGuardTransformer` 在 SpecStore 返回 null 时安全跳过音乐切换（类加载 DCLASS_LOAD_OK）。
- 激进模式未生效根因：`AggressiveFleetBatch` 类被 converter 嵌入 live JAR，codeSource 指向 starfarer_obf.jar，原 externalConfigFile 解析到 starsector-core/../config（缺失），退回 jar 内 optimization.properties 的 false；修复：GalaxyAgent 从 `-javaagent` 启动参数解析 mod 配置路径并设置 `starsector.galaxy.modConfig`，AggressiveFleetBatch 优先读取该路径并增加相对路径候选。
- UI 持久化：GameConfig.ReadPerformance 优先读取游戏目录 `mods/galaxy-kernel/config/galaxy-kernel.properties`；WritePerformance 同步包 config/mod config/游戏 config；安装器复制 mod 前保留旧 `aggressiveCampaignParallel` 并在复制后回写（实机安装日志 PRESERVED_AGGRESSIVE true）；控制台重开截图确认复选框保持勾选。
- 最新部署 core=2FE04F7D4074B800F6CC61A2EAA514FD2C4CAE95AF1B001E553C5A05F5F363CF / agent=EF3CAA8681BCA8D2C29895120A201544FA1BFC5B6BB9A9C6A3772817F0CB611F；构建 120 PASS。

## 商品循环取消最小商品数门槛（2026-12-20）

- 用户要求每个市场都接入并行、最小商品数不再阻断。
- `CommodityBatch.advanceMarkets` 把所有到期且白名单的 `Market` 的商品展平，按商品粒度提交 `commodity-market` 并行批次（`minItems=1`，2+ 商品即并行，1 商品逻辑上无法拆分）；`CommodityBatch.advanceList` 直调路径同样移除 256 门槛。
- 安全边界：仅精确 `Market` + 全部 `CommodityOnMarket` 且 `getCommodity` 白名单的集合并行；Mod 自定义子类/非白名单市场保持主线串行；不改 `minParallelItems`（其他阶段阈值仍 256）。

## 全市场/跨星系聚合并行（2026-12-20）

- 用户要求 Mod 自定义商品/非白名单市场也进并行且性能第一：`CommodityBatch.advanceMarkets` 对所有 `Market` 生成任务；精确 vanilla 市场按商品拆任务；Mod 市场/商品子类每市场一个 worker 任务（保留市场内顺序），用 `PerfRuntime.forEachCatching` 异常兜底未完成任务回主线串行补跑。
- `StarSystemSchedule` 把所有到期星系的非玩家舰队聚合到一次 `AggressiveFleetBatch.preAdvanceDue` 并行调用，`BaseLocation` 包装器在 `CROSS_DUE` 期间跳过重复 preAdvance/end；`finishDue` 在 finally 清理。
- `PerfRuntime.RESERVED_CORES=1`：20 逻辑核 → 19 worker（原 18）。
- 验证：MAIN_COMPILE_OK sources=112、Java 120 PASS/0 FAIL、AGENT_SCHEDULE_SMOKE_OK；已部署 core=9F9C58C5…/agent=3D75F8FF…，aggressive=true 保留；待实机验证 + JFR 新热点。

## 2026-12-20 20:4x 实机发现 commodity-list 回退与热修

- 新全量并行构建实机（19 worker，20 逻辑核）：CPU 20.1% 逻辑20，但出现严重回退：`commodity-list calls=31,733/5s tasks=3,173,300 busyMs=397 wallMs=1784 effective=1.18%`——直接路径 `advanceCommodities` 对每个未命中 PRECOMPUTED 的市场各发一次并行，导致每帧约 100 次小批次屏障，整体 effective 4.9%。
- 同期 `aggressive-fleet`（跨星系聚合）`calls=1042/5s tasks=22,565 busyMs=1248 wallMs=221 effective=29.7%`（原每星系批次 ~20%）；`commodity-market` effective 14.6%。
- 热修（已构建 120 PASS，待退出部署）：直接路径 `advanceCommodities`/`advanceList` 不再逐市场发并行，回退调用线程串行；所有并行只走 `advanceMarkets` 的一帧一批；新增 `commodity-debug.log` 统计 direct/hits/markets/jobs，定位 PRECOMPUTED 未命中根因后再把全部市场接入批处理。
- 结论：跨星系舰队聚合有效；全市场并行当前存在 PRECOMPUTED 未命中问题，先恢复串行避免回退，再修覆盖率。

## 商品 direct 未命中根因：CampaignPlanet 条件市场（2026-12-20）

- 实机热修后 commodity-debug：direct=94k–106k/5s、hits=45k–50k、markets=881–991、jobs=4.5M–5.05M/5s；JFR direct 样本全部来自 `CampaignPlanet.advance → BaseCampaignEntity.advance → Market.advance`（`market.isPlanetConditionMarketOnly()` 分支），不是 Economy 批次，所以 PRECOMPUTED 不命中并逐帧在主线程串行 + `CommodityOnMarket.reapplyEventMod` 占主线程 self 5.2%。
- 修复（已构建 120 PASS，待部署）：`BaseLocation.advance` 包装器先 `CommodityBatch.preAdvanceEntities(location, dt)`；`StarSystemSchedule` 用 `preAdvanceDueLocations(due, dt)` 把所有到期星系的 `CampaignPlanet` 条件市场聚合成一个 commodity-market 批次；独立 `ENTITY_PRECOMPUTED` 映射避免与 Economy 批次互相清空；主线程 `BaseCampaignEntity.advance → Market.advance → advanceCommodities` 命中后跳过。`finishDueEntities` 在调度 finally 清理。
- JFR（allpar 15s，1454 samples）：HashMap.getNode 12.1% self、CommodityOnMarket.reapplyEventMod 5.2%、ContrailEngineV2.render 3.16%、Memory.advance 2.48%、ForkJoinPool.deactivate 2.27%、Genir GL bridge 约 7%；主线程 render 22.8% inclusive、sim 50.9%。
- 下一步：验证 direct misses 归零；继续攻 ContrailEngineV2.render、Memory/HashMap、GL bridge 与主线程条件/工业热点。

## 条件市场并行实机验证与下一轮缓存优化（2026-12-20）

- 实机 commodity-debug：direct=96,961 hits=96,961（5s 窗口），所有市场/星球条件市场均命中，direct miss 归零。CPU 16.05% 逻辑20（较回退版 21.5% 降），aggressive-fleet effective 17–25%、commodity-market effective 9–13%。
- JFR（allpar2 15s，1430 samples）热点：HashMap.getNode 11.0%、StringLatin1.toLowerCase 4.06%（EntityLookup.legacy/LocationEntityMap.findFold/EntityLookup.fastLookup 占 3.3%）、ContrailEngineV2.render 3.71%、ForkJoinPool.deactivate 3.29%、CompactStatModHashMapView.containsKey 2.94%（reapplyEventMod → view allocation）、CommodityBatch.allWhitelisted 2.10%、Memory.advance 1.89%。
- 已构建优化（120 PASS，待部署）：①每 Market 缓存 JobPlan（commodity 列表/分类），消除 10M/5s 的 Job 与 AtomicBoolean 分配；②EntityLookup/LocationEntityMap 快速路径：lowercase 查询直接查、equalsIgnoreCase、无大写快速返回；③CommodityBatch.getEMod/hasEMod 走 CompactStatMapOwner 槽位直读并补丁替换 reapplyEventMod 初始 containsKey，避免每 commodity 构造 CompactStatModHashMapView。


## 底层热点改造与探针（2026-12-20）

- 新增 `MemoryAdvanceTransformer`：`Memory.advance` 在 expire 列表与 require 映射均为空时直接返回（恢复逻辑照常），注入 `HotspotProbe.memoryEmpty` 计数；探针证明空 Memory 快路径是否生效。
- 新增 `ContrailRenderTransformer`：`ContrailEngineV2.render` 对 alpha<=0 的轨迹点跳过 Vector2f 分配与 GL 调用（视觉等价），注入 `HotspotProbe.contrailSkip` 与整方法计时；`HotspotProbe.contrailMs` 反映渲染耗时。
- 新增 `MarketAdvanceProbeTransformer`：包装 `Market.advance` 计时（主线程 vs worker 分开统计）并加 `AggressiveMarketBatch.skipIfPreAdvanced` 跳过量。
- 新增 `AggressiveMarketBatch`（`aggressiveMarketParallel` 默认开，受 `aggressiveCampaignParallel=true` 控制）：先让 `CommodityBatch` 预计算所有到期/星球商品；再对精确 `Market` 把 conditions/industries/plugins 的完整 `Market.advance` 放到 `aggressive-market` worker 批次；主线程 Economy/BaseCampaignEntity 调用 `Market.advance` 命中 skip 集合直接返回。Mod 自定义 Market 子类只走商品预计算，条件/工业保留主线程（避免二次推进）。异常未完成任务由主线程按原语义重试。
- `HotspotProbe` 每 5s 写 `logs/hotspot-probes.log`：memoryEmpty、contrailCalls/contrailMs/contrailSkips、marketCalls/marketMs、marketWorkerCalls/marketWorkerMs；`ForkJoinPool.deactivate` 为空闲 worker 自旋（非主线程瓶颈），用 `galaxy-parallel-metrics.log` 的 workerBusy/wall/effective 观察；后续若仍空闲再调池。
- 当时部署（历史）core=3EC27031B2308F55447070EB74CBC823AD449C8CA4E38CB3A6ADE17D670056DA / agent=834C780C2B3D5247FC9B0BD2B876C08ED8D86CCFA946893B899BC51A6110553E；构建 120 PASS；HotLoadProbe Memory/Contrail/Market LOAD_OK；liveHasHotspot=true / liveHasAggressiveMarket=true。

## 探针实机结果与下一轮缓存（2026-12-20）

- hotspot-probes（5s）：memoryEmpty=3.3M–3.5M 命中；contrailCalls=1.6k–4.3k/5s、contrailMs=24–209ms/5s、contrailSkips=4k–72k/5s；主线程 marketCalls≈60k/5s、marketMs≈50ms/5s，worker marketCalls≈57k/5s、marketWorkerMs≈400ms/5s，证明 Market 条件/工业已离开主线程、Contrail alpha 跳过与 Memory 空快路径生效。
- 并行指标：aggressive-fleet 24–26%、aggressive-market 12.6–16%、commodity-market 14–15%，总 effective 18.7–19.9%，CPU≈16.5% 逻辑20，WS 12.35GB，无我们引起的异常。
- JFR allpar3（15s，1454 samples）：HashMap.getNode 14.03%、ForkJoinPool.deactivate 4.54%、LongAdder.add 3.03%（探针 memoryEmpty 每 5s 3.5M 次 LongAdder 开销）、CommodityOnMarket.reapplyEventMod 2.96%、ContrailEngineV2.render 2.68%、CampaignEngine.advance 2.68%、BaseLocation.ssoptimizer$advanceRaw 2.48%；HashMap 调用者：FactionManager.getRelationRaw 32、EntityLookup.fastLookup 25、ObjectRepository.contains 13、getFaction 13 等。
- 已构建（120 PASS，待部署）：①HotspotProbe.memoryEmpty 改普通 long 计数消除 3% LongAdder 开销；②FactionRelationCache 改为 64 槽直接映射（原 4 槽环形，命中率低导致 32 次 raw HashMap.get）；③LocationEntityMap 用 64 槽直接映射 positive/negative lookup 缓存并清空于 put/remove/clear。

---
> 0.62 开发中（未发布/未部署）入口：[UNFINISHED-0.62](../UNFINISHED-0.62.md) ｜ [UPLINK 设计](../DESIGN-0.62-UPLINK.md) ｜ 0.62 新文件索引见 [IMPLEMENTATION-INDEX.md](../IMPLEMENTATION-INDEX.md) ｜ [文档总索引](../README.md)