# 0.50 实施索引

> Stale: 2026-12-19 已复核 ｜ 更新时间：2026-12-19

## 任务树

| 任务 | 内容 | 负责轨 | 状态 | 写集 |
|---|---|---|---|---|
| design-index | 设计冻结、架构、索引、变更记录 | 集成 | 已完成 | docs/ |
| arch-console | 基础设施、分层、终端风 UI 壳、首页/日志 | 集成 + 基础设施 | 已完成：新壳为默认入口，性能/屏幕/内存/组件页已迁移；旧 UI 已删除，唯一入口 ConsoleShell | core/App, core/Infrastructure, core/UI, build.ps1 |
| bake-workbench | 组件目录/下载/安装、烘焙任务/日志/回滚、VramOptimizer 桥 | 基础设施轨 | 待开始 | core/Baking |
| mod-manager | Mod 注册表、启停/排序、兼容性、预设 CRUD/快照 | 游戏逻辑轨 | UI 已接入：启停/预设增删改名/应用/兼容性确认；应用恢复启用列表+性能+游戏设置 | core/Game, core/UI/ConsoleShell.Mods.cs |
| game-settings | 显示/音频/玩法/按键/Mod 设置、diff/备份/回滚 | 游戏逻辑轨 | UI 已接入：可编辑/预览/备份/应用/回滚；未覆盖全部 17 键与真实写入实机验证 | core/Game, core/UI/ConsoleShell.GameConfig.cs |
| perf-docs | C#/Java 性能与结构、文档精简、隐私扫描 | 集成 | 待开始 | src/, docs/, 根文档 |
| verify | 编译/测试/覆盖更新/备份回滚/隐私/文档门禁 | 集成 | 进行中：备份中心已完成，待全链路验收 | test/, scripts/ |

## 当前文件索引

| 文件/目录 | 职责 |
|---|---|
| `docs/ARCHITECTURE-V2.md` | 0.50 架构、数据流、写入模型 |
| `docs/IMPLEMENTATION-INDEX.md` | 本索引 |
| `core/TlsBootstrap.cs` | TLS/下载/重试/镜像/原子写入 |
| `core/CpuTopology.cs` | AMD/Intel 拓扑、统一架构/混合核 |
| `core/GalaxyKernelLauncher.cs` | 启动、低负载逻辑核选择、probe |
| `scripts/Install-GalaxyKernel.ps1` | 安装/修复/覆盖更新（restore→patch） |
| `core/Infrastructure/Json.cs` | JSON 序列化/反序列化（System.Web.Extensions） |
| `core/Infrastructure/FileTransaction.cs` | 原子写入/哈希/复制 |
| `core/Infrastructure/BackupStore.cs` | 备份清单、恢复、失败回滚基础 |
| `core/Infrastructure/JobLog.cs` | 线程安全日志与文件导出 |
| `core/Infrastructure/PathLayout.cs` | `starcore-data` 目录布局 |
| `core/UI/ConsoleTheme.cs` | 现代暗色控制台配色/字体 |
| `core/UI/ConsoleShell.Settings.cs` | 高级页性能/屏幕/内存控件 + 烘焙页组件选择/安装/更新 |
| `core/UI/ConsoleShell.cs` | 无边框窗口 + 自定义最小化/全屏/默认/退出、拖拽和边缘缩放 |
| `core/App/Program.cs` | 0.50 唯一入口；旧 MainForm/UiTheme/ComponentTab 已删除 |
| `core/UI/ConsoleShell*.cs` | 0.50 控制台主壳：侧栏导航、总览/安装/烘焙/Mod/配置/高级页、终端日志（`--shell` 开发入口，默认入口暂未切换） |
| `test/core/CoreInfraTests.cs` | C# 基础设施测试（6 PASS） |
| `docs/CHANGELOG.md` | 本地变更记录，更新前先写 |

## 已确认口径

- 小白一键 + 高级菜单；现代暗色控制台 UI；
- 烘焙 A+B+C：一键托管、完整烘焙工作台、Mod 列表管理；
- 预设保存：启用列表+顺序、Mod 设置、游戏设置、性能/烘焙配置，可增删改名；
- 游戏配置覆盖：显示/音频/玩法/按键/Mod；
- 兼容性：本地规则、红黄警告、允许确认继续，尽量对齐官方启动器；
- 写入：用户点应用、先备份、可回滚；
- 默认性能档保持原档：`profile=all`、`marketDivisor=4`、`maxWorkers=24`、`minParallelItems=256`、`parallelThreads=auto`（60% / 保留 2 / 上限 24）、粒度 8；
- 更新纪律：先写本地变更记录，经用户同意后再构建/部署/发布。

## 开工前待审计事实

1. 官方启动器在 0.98a-RC8 的兼容性提示规则与字段；
2. VramOptimizer 是否提供可被 exe 直接调用的烘焙入口；
3. 游戏设置与键位文件的实际路径/格式（0.98a-RC8）。

## 验证与发布

- 本地离线验证：编译 0 错 0 警、既有 115 测试、新增 C# 逻辑夹具、覆盖更新/备份回滚/隐私/文档门禁。
- 未经用户同意：不改 live、不部署、不发布 Release。
