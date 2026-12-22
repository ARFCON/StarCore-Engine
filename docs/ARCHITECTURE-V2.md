# 星核引擎 0.50 / 0.60 架构（控制台整合版）

> Stale: 2026-12-21 已复核 ｜ 状态：0.50 架构基线；0.60 并行/兼容/指标扩展见 §11–§13（目标与当前实现分列，未验证项不登记为已启用）
> 单一源入口：[INDEX.md](../INDEX.md)

## 1. 产品形态

默认页只保留小白三件事：选择游戏目录、一键安装/修复、启动。烘焙、Mod 管理、游戏配置、性能、备份与诊断全部放在「高级菜单」。UI 采用现代暗色终端风格（可视化 GUI，不是命令行终端）：等宽数字、分栏面板、日志区、按钮/表单/鼠标操作、危险操作二次确认。0.60 保持该形态，并要求默认自动开启、高级菜单可调可回退。

## 2. 分层与单向依赖（2026-12-20 实际目录）

```text
core/
  App/            启动入口与参数（Program 等）
  Infrastructure/ TLS、下载、文件事务、备份、日志、JSON
  Game/           游戏路径、设置、Mod 注册表、兼容性、预设
  Baking/         组件目录、烘焙任务、VramOptimizer 桥（8 个后端文件，尚无 BakeCoordinator）
  UI/             主题、控制台壳、各页面、日志控制台（含组件工坊与选择式卸载对话框）
  （顶层兼容文件：ComponentManager.cs、TlsBootstrap.cs、CpuTopology.cs、PathOptions.cs、GameConfig.cs、CpuStats.cs）
```

当前依赖方向：`UI -> App/Game/Baking -> Infrastructure`；顶层旧组件（`ComponentManager` 等）仍被 UI/核心调用，迁移完成前不新增反向依赖。0.50 文档中规划的 `Runtime/` 目录当前**不存在**；安装器/JAR 状态/启动相关逻辑由 `App`、`scripts/` 与顶层兼容文件承担。禁止循环引用、禁止 UI 直接写文件。

## 3. 核心数据与目录

运行数据放在 `<游戏根>\starcore-data\`，不写入 saves：

```text
starcore-data/
  backups/<timestamp>/manifest.json   备份与回滚清单
  presets/<id>.json                   Mod/配置/性能/烘焙预设
  logs/session-*.log                  运行日志（可导出诊断包）
  transaction.lock                    单写者锁
```

公开设置项仍以 `config/galaxy-kernel.properties` 为唯一手工源；运行时副本只由构建/安装器生成，禁止双写。

## 4. 写入模型（可替换更新）

所有写操作统一走 `FileTransaction`：

1. 检测游戏是否运行；禁止在游戏运行时改 JAR、Mod 列表、配置。
2. 获取 `transaction.lock`；单写者。
3. `BackupStore` 备份目标文件，写 `manifest.json`。
4. 写入同目录临时文件，校验后原子替换。
5. 失败自动回滚；成功后保留备份，供用户手动回滚。

安装/覆盖更新继续走 `Install-GalaxyKernel.ps1`：已有 JAR state 时 `restore -> patch`，Mod 目录完整替换，确保新版本转换器/配置/helper 生效。0.60 的构建/部署/live 修改须先记录 [CHANGELOG.md](CHANGELOG.md) 并取得用户同意。

## 5. Mod 管理与兼容性

- `ModRegistry` 只负责扫描 `mods/`、读取 `mod_info.json`、读取/写 `enabled_mods.json`（官方 JSON 方言与 id 精确匹配规则见 [MOD-MANAGER.md](MOD-MANAGER.md)）；
- `CompatibilityChecker` 只读规则：游戏版本不符、依赖缺失/未启用、冲突声明、重复 ID；返回红/黄级别；允许用户确认继续；
- `PresetStore` 只做快照：启用列表+顺序、Mod 设置、游戏设置、性能/烘焙配置；支持新增/删除/重命名/导入导出；
- 0.60 兼容口径：官方 API + 当前 **92 个启用 Mod 全量硬验收**（Nexerelin/LunaLib/MagicLib 等）；Mod 回调/GL/存档/UI 必须主线程；旧存档必须可加载、增改存档数据前先备份可回滚。风险矩阵与回归用例见 0.60 兼容矩阵（历史记录）。

## 6. 烘焙与组件

- `core/Baking/` 当前 8 个后端文件：`ComponentCatalog`（FR、Hypernova、Miko/JDK28、VramOptimizer 元数据/版本探测）、`ComponentSpec`、`BakeProfile`、`VramOptimizerBridge`、`BakeEvents`、`BakeJob`、`BakeStep`、`BakeJobRunner`（步骤重试/取消/进度/失败回滚）；审计与边界见 [BAKING.md](BAKING.md)。
- 控制台组件工坊（`core/UI/ConsoleShell.Bake.cs`）把步骤接到 `ComponentManager`：组件缺失时先装交付包 `bundled/` 内置预置（`Prepare-BundledComponents.ps1` 生成，`InstallBundled*`），随后 `autoLatestBox` 检查官方最新，网络失败保留内置/现有版本；组件二进制无自动回滚（外层 `BackupStore` 仅恢复启动配置/启用列表）；Miko 步骤不含 Miko 启动参数生成（由一键安装回退生成）。`bundled/mikohime.zip` 许可未声明（NOASSERTION），公开再分发前需复核（见 COMPLIANCE）。
- 选择式卸载：总览页「一键卸载」（选择性卸载对话框）→ `ConsoleShell.Uninstall.cs` → `scripts/Uninstall-GalaxyKernel.ps1`（`-RemoveEngine/-RestoreJar/-RemoveGeneratedMiko/-RemoveFr/-RemoveHypernova/-RemoveMiko/-RemoveVram/-DryRun`）；保留 `saves`/`starcore-data`；只删除带生成标记的 Miko 文件；组件目录删除无备份（见 LIMITATIONS）。
- `VramOptimizerBridge`：真实入口 `mods/VramOptimizer/bin/DDSCreator.exe` 为交互式 GUI（无公开无头/CLI 契约），桥标注 `ExternalInteractiveGui`、`IsBuiltIn=false`、`SupportsAutomatedBake=false`，不伪装内置；不自动启动。
- 0.50 Round3 计划的 `BakeCoordinator` 编排后端**尚未交付**（当前无 `core/Baking/BakeCoordinator.cs`）；UI 仍通过 `ComponentManager` 安装/检查，迁移到统一 Baking/事务路径（`FileTransaction`/`BackupStore`）待后续接线。
- 下载复用 `TlsBootstrap`（TLS1.2、运行时保护 TLS1.3、镜像测速/回退、超时/重试、`.part`、Content-Length 校验、可读中文错误；不绕过证书校验）；安装/写入须遵守 §4 与备份回滚。
- 一键安装自动回退与启动器自动替换：缺 Miko 启动参数且存在 `vmparams` 时，安装器生成 `Miko_Simple.txt`（首行 `# Galaxy Kernel generated Miko fallback`）与 `Miko_Rouge.bat`；缺 `vmparams` 才在写入前失败；启动器/控制台被占用写 `.new` 并排队隐藏 PowerShell helper 重试替换（日志 `galaxy-kernel-launcher-update.log`）。注意 `PathLayout.LockFile`/`transaction.lock` 仍未接线，游戏运行检测仅为窗口标题启发式（详见 0.60 验收记录）。

### 6.1 版本显示与 0.60 UI 重设计（待发布）

- **引擎版本单一源**：`config/engine-version.txt`=0.60.0；`core/EngineVersion.cs` 读取包版本（`<PackageRoot>/config|mod/galaxy-kernel/engine-version.txt`）与已安装版本（`<GameRoot>/mods/galaxy-kernel/engine-version.txt`），生成总览状态行；窗口标题/头部显示版本，未安装/旧版/无标记时提示点击一键安装/修复更新。总览不显示发布包目录，包目录仅在环境检查日志输出。`build.ps1` 同步版本文件到 `mod/galaxy-kernel/`；安装器后置校验要求 `mods/galaxy-kernel/engine-version.txt`；`PathOptions.FindPackageRoot` 支持 `dist` 上一级包根。
- **UI**：`AutoScaleDimensions=96`+`AutoScaleMode=Dpi`、窗口按 `GetDpi` 缩放、头部/侧栏/日志/内容双缓冲、总览玻璃卡片与流式按钮、两列响应式提示卡、页面淡入、彩色日志、头部 60fps 脉冲+局部重绘、静态背景 Bitmap 缓存、失活暂停动画。维护者 报告 2560x1440 全屏无重叠、20 逻辑核空闲总 CPU 约 1.76%→约 0.16%（30fps 约 0.06% 记录但保留 60fps）；**真实 3840x2160 未验**；本轮改动后 UI smoke/验收/Java 结果待重跑。

## 7. 游戏配置与按键

覆盖显示、音频、玩法、按键、Mod 设置。读取 -> 内存修改 -> diff 预览 -> 用户点应用 -> 备份 -> 原子写入 -> 需要时提示重启。未知字段保留原样。只写游戏支持的键，不碰显卡驱动/系统显示设置。

## 8. 异步与日志

安装、下载、扫描、烘焙、配置应用都在后台任务执行；UI 只订阅进度/日志事件。日志控制台限行、可暂停自动滚动、可复制/导出。任务失败必须给出中文原因和下一步。

## 9. 测试策略（0.60）

- 历史记录：0.50 及以前 Java 离线测试曾记录 115 PASS / 0 FAIL、C# 基础设施/Mod/配置夹具若干；这些是历史快照，**不是 0.60 当前结果**（0.60 源码/测试已有改动，本审计不构建、不运行）。
- 0.60 必验：见 [TESTING.md](TESTING.md) 与 0.60 指标口径（历史记录）；包括并行单测（当前 `GalaxyParallelTest` 断言 logical-1/上限 24，20→19）、C# 后端夹具、92 Mod 全量回归、旧存档加载
- 真实游戏/构建/部署由 维护者 在用户同意后执行；审计成员不启动游戏、不构建、不发布。

## 10. 非目标

- 不自动修改显卡驱动/系统显示设置；
- 不自动删除 Mod、存档、舰队；
- 不在未经用户确认时构建、部署或发布新版本；不在未备份时改存档数据；
- 不自动启动游戏或修改用户启动配置；
- 不把非公开工作记录、团队配置写入公开仓库/发布包。

## 11. 0.60 并行底座：目标 vs 当前实现

| 项 | 0.60 目标 | 当前实现（2026-12-20 只读审计） |
|---|---|---|
| 底座 | 星域 + 战斗共用统一并行底座 | 星域 `PerfRuntime`（`GalaxyParallel` 门面）与 Combat Turbo Wave 4 已通过 `CombatWorkerPool` 适配器共用 PerfRuntime（无独立 6 线程池；`configuredWorkers()` 返回 PerfRuntime.workers）；Wave4 需 `GalaxyBvhGuard` 以 `galaxy-bvh-ai-readonly` 认证；**0.61 wave4 实机并发未验证** |
| Wave4 认证 | 不伪造 collision-grid，安全认证 BVH 只读路径 | `wave4BvhCertified=true` 时 `GalaxyBvhGuard` 读 live JAR `converter.info` 的 `collisionGridBvh=true` 并把 `Wave4Ai.REQUIRED` 的 `collision-grid` 替换为 `galaxy-bvh-ai-readonly` 报告 `APPLIED`；false/不满足时 no-op（Wave4 门控不并行）；维护者 报告 probe `NEW_GUARD=APPLIED`，wave4 实机未验证 |
| 有效占用 | 重负载 ≥80–90% 硬目标；空闲允许降载不空转；冲突时有效占用优先 | 0.61 P0 基线已有 campaign（avg~228/1% low~92）与 mission 战斗（avg~99）数据；**125% 旧存档/800 规模生涯战斗与目标值未达/未验证**；无自动降载/动态缩池；`parallelMetrics=true` 每 5s 写 `logs/galaxy-parallel-metrics.log`（PerfRuntime/BatchMetrics 窗口；另有 0.61 frame/gc/render/hotspot/manager 探针） |
| 自动分核 | Intel/AMD 与不同核数自动适配 | `PerfRuntime.autoWorkers = clamp(logical-1, 1, 24)`（0.61 `RESERVED_CORES=1`；0.60 的 logical-2 已被取代）；`CpuTopology` 由 launcher 传入并解析；P/E 与 AMD 仍无不同权重；AMD 无真机验证 |
| 默认与回退 | 默认自动开启、高级菜单可调可回退；时间分片按收益实验、默认谨慎可回退 | 单一源 config `profile=all`、`marketDivisor=4` 等；可经 `-Dstarsector.galaxy.*` 或 converter profile 回退；时间分片仅帧分片，无自适应实验 |
| 指标 | 有效占用/worker 有效工作占比/帧时间 P95-P99 可落地 | 口径与基线步骤见 0.60 指标口径（历史记录）；`parallelMetrics=true` 每 5s 写 `logs/galaxy-parallel-metrics.log`（仅 PerfRuntime 窗口）；分析脚本 `tools/audit/analyze-baseline.mjs` 自测 10 项；真实数据/整机占用/逐帧日志仍待补 |

设计细节（线程所有权、阶段屏障、白名单回退、风险）见 [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md)。

## 12. 0.60 旧存档与 AI 语义

- 旧存档**必须可加载**：允许增改存档数据，但必须先备份、可回滚；旧版“可放弃旧存档”口径已废止，仅作为历史记录保留。当前 0.60 改动后的旧存档加载未在本审计验证。
- AI 语义不再要求与 0.50.5/官方逐帧等价，可改 AI 逻辑，但玩法需合理、无明显退化；需实机与 92 Mod 回归证据，当前未验证。

## 13. 文档与审计工具（0.60）

- 指标口径：0.60 指标口径（历史记录）；Mod 兼容矩阵：0.60 兼容矩阵（历史记录）；验证与历史归档：[TESTING.md](TESTING.md)、[archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)。
- 只读审计脚本：`tools/audit/analyze-baseline.mjs`（marker `GK-AUDIT-BASELINE-060`，自测 10 项）、`tools/audit/mod-compat-matrix.mjs`（marker `GK-AUDIT-MODMATRIX-060`，自测 6 项）；不写盘、不启动游戏、不改源码。