# 星核引擎 0.50 架构（控制台整合版）

> Stale: 2026-12-19 已复核 ｜ 状态：设计冻结，实施中

## 1. 产品形态

默认页只保留小白三件事：选择游戏目录、一键安装/修复、启动。烘焙、Mod 管理、游戏配置、性能、备份与诊断全部放在「高级菜单」。UI 采用现代暗色终端风格（可视化 GUI，不是命令行终端）：等宽数字、分栏面板、日志区、按钮/表单/鼠标操作、危险操作二次确认。

## 2. 分层与单向依赖

```text
core/
  App/             Program、参数、全局异常、启动引导
  Infrastructure/  TLS、下载、进程、JSON、文件事务、备份、日志
  Game/            游戏路径、设置、按键、Mod 注册表、兼容性、预设
  Baking/          组件目录、下载安装、烘焙任务、VramOptimizer 桥
  Runtime/         安装器桥、JAR 状态、Java 配置、启动服务
  UI/              主题、主壳、首页、高级页、日志控制台
```

依赖方向固定为：`UI -> Game/Baking/Runtime -> Infrastructure`。禁止反向引用、禁止循环、禁止 UI 直接写文件。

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

安装/覆盖更新继续走 `Install-GalaxyKernel.ps1`：已有 JAR state 时 `restore -> patch`，Mod 目录完整替换，确保新版本转换器/配置/helper 生效。

## 5. Mod 管理与兼容性

- `ModRegistry` 只负责扫描 `mods/`、读取 `mod_info.json`、读取/写 `enabled_mods.json`；
- `CompatibilityChecker` 只读规则：游戏版本不符、依赖缺失/未启用、冲突声明、重复 ID；返回红/黄级别；允许用户确认继续；
- `PresetStore` 只做快照：启用列表+顺序、Mod 设置、游戏设置、性能/烘焙配置；支持新增/删除/重命名/导入导出；
- 官方启动器行为先只读审计，再对齐；不能完全复刻的部分标注差异。

## 6. 烘焙与组件

- `ComponentCatalog`：FR、Hypernova、Miko/JDK28、VramOptimizer 的元数据、下载源、版本检测；
- 下载统一走 `TlsBootstrap`/HttpDownloader：镜像回退、超时、重试、`.part`、原子替换、错误可读；
- `BakeJobRunner`：质量档、目标范围、进度、取消/重试、日志、失败回滚；
- `VramOptimizerBridge`：先审计其真实 CLI/Mod 入口，能直接调用则编排，不能则走官方入口并明确提示，不伪装内置。

## 7. 游戏配置与按键

覆盖显示、音频、玩法、按键、Mod 设置。读取 -> 内存修改 -> diff 预览 -> 用户点应用 -> 备份 -> 原子写入 -> 需要时提示重启。未知字段保留原样。只写游戏支持的键，不碰显卡驱动/系统显示设置。

## 8. 异步与日志

安装、下载、扫描、烘焙、配置应用都在后台任务执行；UI 只订阅进度/日志事件。日志控制台限行、可暂停自动滚动、可复制/导出。任务失败必须给出中文原因和下一步。

## 9. 测试策略

- 既有 Java 离线测试 115 项保持通过；
- 新增 C# 纯逻辑测试：ModInfo 解析、兼容性规则、预设校验与序列化、配置 diff、备份清单、事务回滚；
- 安装覆盖更新：用测试副本验证 restore -> patch 与 Mod 完整替换；
- 真实游戏配置写入只在测试副本验证；不自动启动游戏。

## 10. 非目标

- 不自动修改显卡驱动/系统显示设置；
- 不自动删除 Mod、存档、舰队；
- 不在未经用户确认时构建、部署或发布新版本；
- 不把内部审计、团队配置写入公开仓库/发布包。
