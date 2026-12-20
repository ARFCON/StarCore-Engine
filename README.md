# 星核引擎 · StarCore Engine

**版本：0.61.5** ｜ 内部代号 Galaxy Kernel ｜ 面向 Starsector 0.98a-RC8 Windows

[![版本](https://img.shields.io/badge/版本-0.61.5-7AA2F7?style=flat-square)](#)
[![更新进程](https://img.shields.io/badge/更新进程-查看人话版更新日志-2F81F7?style=for-the-badge)](docs/CHANGELOG-HUMAN.md)
[![下载](https://img.shields.io/badge/下载-最新完整包-2F81F7?style=for-the-badge)](https://github.com/ARFCON/StarCore-Engine/releases/latest)
[![平台](https://img.shields.io/badge/平台-Windows-6E7681?style=flat-square)](#)
[![许可](https://img.shields.io/badge/许可-MIT-3FB950?style=flat-square)](docs/COMPLIANCE.md)

> 点上面的蓝色 **更新进程** 按钮，可以直接看【人话版更新日志】。

## 这是什么

星核引擎是一个面向 Starsector 0.98a-RC8 的**终端风格可视化性能控制台**。它不是命令行工具：所有操作都在一个深色窗口里用鼠标完成，同时保留终端风格的日志、等宽字体和分层玻璃界面。

它把原来分散的安装器、JAR 转换器、Java agent/ASM 优化、Combat Turbo、Fleet/市场/存档优化，以及 Mod 管理、游戏设置、备份回滚，集中到一个 exe 里。

## 更新进程

想快速看每个版本改了什么，不用啃技术 changelog：

**[→ 点这里查看人话版更新日志](docs/CHANGELOG-HUMAN.md)**

- [完整技术变更记录](docs/CHANGELOG.md)
- [0.50 验收报告](docs/ACCEPTANCE-0.50.md)
- [GitHub Releases](https://github.com/ARFCON/StarCore-Engine/releases)

## 界面与交互

- 终端风格 GUI：深色背景、日志控制台、等宽数字、清晰的中文正文。
- 无边框窗口：右上角自绘最小化、全屏、默认、退出按钮；拖动顶栏移动窗口，拖动四边/四角调整大小。
- DPI 感知：Windows 缩放 125%/150% 时字体清晰。
- 多层玻璃：页面、侧栏、顶栏、日志区和 Mod 卡片使用圆角、半透明渐变、高光描边和淡网格。
- 弹性按钮：悬停发光、按下缩放下沉、松开回弹、点击涟漪；纯视觉反馈，不带音效。
- 配色：Tokyo Night 深蓝紫；主色 #7AA2F7，背景 #0E1017。

## 最近更新

- **0.61.5**：总览新增「更新软件」按钮：GitHub 最新 Release 多源测速后多线程/镜像下载，自动解压、退出旧控制台后应用更新并重启新版；激进并行（实验）默认开启；游戏异常退出自动弹窗提醒并给出日志路径；
- **0.61.4**：极端情况保底——动态探测本机 JDK 28 支持的 JVM 参数并净化旧/未知选项（`UseXMMForArrayCopy`/`UseVectorStubs`/`ParallelRefProcEnabled` 等）；控制台启动先生成净化 argfile、直接调用并自动修复旧版 Launcher（绕过旧 Miko_Rouge.bat）；安装器对 exe 做 SHA256 校验并提示旧 bat；激进并行按阶段自动回退主线程 60 秒并自动恢复，保留功能；总览状态行读取 GitHub 最新版本，落后时提示发现新版本；回退时弹窗提醒。
- **0.61.3**：修复激进并行（实验）异常崩溃并保留功能（worker/主线程重试失败隔离跳过，写入 `starsector-core/aggressive-errors.log`）；扩展 JDK 28 旧 JVM 参数过滤（`UseXMMForArrayCopy`、`UseVectorStubs`、`UseXMMForArrayCopyStub`、`AlwaysCompileLoopMethods`、`UseCompressedClassPointers`），修复 `Unrecognized VM option 'UseXMMForArrayCopy'`。
- **0.61.2（补包）**：完整包补回内置组件（FR / Hypernova / Mikohime / VramOptimizer）与内置 JDK 28（`bundled/jdk28.zip`），首次安装可离线完成；修复 0.61.1 完整包漏打 `bundled/` 的问题。为把完整包压到 200MB 以内，内置 JDK 28 去除了 `lib/src.zip` 与多余 CDS 存档（`classes_*.jsa`），保留完整运行时、`java`、`javac` 与默认 `classes.jsa`。
- **0.61.1**：UI 重排、组件工坊更名、窗口大小记忆、`-noverify` 兼容。

## 功能一览

### 1. 总览 / 一键安装、更新与选择性卸载

- 自动定位游戏目录、Java 28、Live JAR 和 agent。
- 显示 CPU 拓扑与推荐策略。
- 新手只需要：选游戏目录 → 一键安装（已有旧版用一键更新）→ 启动游戏 → 优先启动。
- 需要清理时点总览页「一键卸载」，打开选择性卸载对话框，可勾选星核引擎本体、恢复游戏 JAR 原始备份、删除星核生成的 Miko 文件、FR、Hypernova、Mikohime / JDK 28、VramOptimizer；默认保留 saves 与 starcore-data 备份，用户自己的 Miko 文件不会被删除。
- 启动参数优先级：`Miko_Simple.txt` → `Miko_Lite.txt` → 其他含 `StarfarerLauncher` 的 `Miko_*.txt`；若游戏根目录没有任何 Miko 参数文件，会明确提示先安装 Miko 前置，不会只报 `argfile not found`。
- 缺少 Miko 启动参数但存在 `vmparams` 时，安装器会尝试自动生成 `Miko_Simple.txt` / `Miko_Rouge.bat`；也可以在组件页安装 Miko/JDK28。
- 不要直接运行 `starsector.exe`，否则不会加载 JDK28/Miko、agent 和转换后的 JAR。

### 2. 组件工坊

- 组件：FR、Hypernova、Miko/JDK28、VramOptimizer；**完整包内置 `bundled/`（四个组件 zip + `jdk28.zip`）**，首次安装可离线使用。
- 检查最新版本、安装选中组件、刷新状态；运行时显示进度条、阶段日志、取消/重试。
- 进度条、阶段日志、取消、重试；失败或取消时恢复启动配置和 `enabled_mods.json`。
- 组件二进制本身不自动回滚；需要时使用组件自带的备份或重新安装。
- VramOptimizer 的 DDS 转换仍通过官方 `DDSCreator.exe` 界面执行，exe 内只提供启动入口。

### 3. Mod 管理与预设

- 左侧 Mod 列表：勾选启用/禁用，自定义绘制 `[x] / [ ]`。
- 右侧 Mod 详情：ID、名称、版本、Game 版本、作者、描述、依赖、冲突、Jars、Plugin、启用状态。
- 右侧兼容性提示：游戏版本、缺失依赖、依赖未启用、冲突声明、重复 ID；错误/警告确认后可继续。
- 下方全局兼容性卡片：列出当前启用集合的问题。
- 保存前备份 `enabled_mods.json`，并按官方规则按名称排序。
- 预设：新建、重命名、删除、应用；应用预设恢复启用列表、性能配置和游戏设置安全快照。
- 应用预设会运行安装器；如果安装器失败，各步骤仍有各自备份可手动恢复。

### 4. 游戏配置与按键

- 全部 17 个 `gameplaySettings` 键：战场规模、自动保存、音量、难度、提示延迟、伤害飘字、自动转向、平移锁定、暂停设置、加速开关等。
- 显示设置：分辨率、全屏、UI 缩放、抗锯齿。
- 按键：完整 `controls1` / `controls2` JSON，保留未知动作和字段。
- 修改前生成 diff 预览；应用前备份 Java Preferences；失败自动回滚；可恢复历史备份。
- 写入前会检测游戏/启动器是否在运行。

### 5. 备份与回滚

- 文件/状态备份：列出带 `manifest.json` 的备份，一键恢复。
- 偏好备份：Java Preferences 历史备份恢复。
- 游戏 JAR 恢复：调用转换器 `restore`，把 live JAR 恢复为备份。
- 恢复前都会确认；不会静默覆盖。

### 6. 性能优化

- 默认稳定档：`profile=all`、`marketDivisor=4`、`maxWorkers=24`、`minParallelItems=256`、`parallelThreads=auto`（60% 逻辑核、保留 2 核、上限 24）、并行粒度 8。
- 市场商品循环、星系调度、Fleet 缓存等并行路径交给 worker 池。
- 战斗/舰队：碰撞查询 BVH、碰撞冲量 NaN/Inf 钳制、FleetData 成员版本、UpdateCounts/TravelSpeed、Fleet Strength、HullVariant/DModManager 缓存、TacticalModuleStrengthCache、ObjectRepositoryBatch、LayeredRendererIndex、CombatEngineFastMembership。
- 存档/数学：FastUtf8XmlReader/Writer、FastMath、normalizeAngle 快速路径。
- 已合并 Combat Turbo 0.9.3（MIT，yaoshi / Starsector Combat Turbo Contributors）到自有 Mod/agent/JAR，无需单独安装旧 Combat Turbo。
- 借鉴并移植 SSOptimizer（MIT，KasumiNova）的部分纯 Java 优化。
- 高级菜单可以调整性能和内存参数；如果出现卡顿或异常，恢复默认稳定档。

## 下载与安装

### 下载

- [GitHub Releases](https://github.com/ARFCON/StarCore-Engine/releases)
- 最新完整包（推荐）：[StarCore-Engine-v0.61.5-final.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.61.5/StarCore-Engine-v0.61.5-final.zip)
- 仅 Mod 包：[StarCore-Engine-v0.61.5-mod.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.61.5/StarCore-Engine-v0.61.5-mod.zip)

### 安装步骤

1. 解压完整包到任意目录（完整包含内部 `bundled/`：四个组件 zip + 内置 JDK 28；约 141MB）。
2. 运行 `GalaxyKernelCore.exe`。
3. 选择包含 `starsector-core` 的游戏根目录。
4. 首次使用点「一键安装」；已有旧版本点「一键更新」。
5. 安装完成后点「启动游戏」或「优先启动（高优先级）」。
6. 需要清理时点「一键卸载」并勾选要清理的项目。

安装器会完整替换 `mods\galaxy-kernel`、写入 agent、必要时执行 `restore → patch` 更新 live JAR；游戏根缺少 Java 时优先解压 `bundled/jdk28.zip` 到 `jdk-28+13`，再继续安装。

## 首次使用建议

1. 先看「总览」确认游戏目录、Java 28 和 Live JAR 状态。
2. 点「一键安装」；已有旧版本点「一键更新」。
3. 想启用/禁用 Mod，进「Mod 管理器」，保存前确认兼容性提示。
4. 改了显示/音量/按键，先在「游戏配置」生成 diff，再应用；不满意可以在「备份与回滚」恢复。
5. 想换性能参数，在「高级」里改；记得先关闭游戏。

## 验证与限制

- 本地离线测试：Java 151 PASS / 0 FAIL（TEST 61）；UI 全页冒烟 0；AGENT_*_SMOKE_OK。
- 临时游戏副本验证：fresh patch → 覆盖安装（restore→patch）→ restore，恢复哈希一致。
- 尚未完成 92 个启用 Mod、旧存档、800 规模生涯战斗、4K/截图像素等价与真实硬件性能全量实机回归；未在真实 AMD 硬件、旧 .NET、受限代理环境做实机验证。
- 内置预置包中的 Mikohime 在 GitHub 上许可为 NOASSERTION（未声明）；公开再分发内置副本前请复核并取得许可，否则只提供外链或本地自用。完整包含 Adoptium OpenJDK 28（`jdk28.zip`，GPLv2 + Classpath Exception，随包保留 `legal/` 与 NOTICE）。
- 未执行真实注册表写入后由游戏读取的端到端验证。
- 组件二进制文件不自动回滚；VramOptimizer 无公开无头 CLI。
- 官方启动器对部分 Mod 的自动移除行为只做说明；本工具警告后允许继续。
- 发布包不包含游戏本体 JAR、反编译源码或游戏资源；需要自备正版游戏。

## 常见问题

**需要单独安装旧 Combat Turbo 吗？** 不需要，已合并进自有 Mod/agent/JAR。

**能用命令行吗？** 这是终端风格 GUI，不是命令行替代；日常操作全部用窗口按钮完成。

**改坏了怎么恢复？** 游戏配置有自动备份和回滚；Mod/烘焙保存前会备份；JAR 可在备份与回滚页恢复。

**为什么 Mod 写保存后顺序变了？** 写入按官方规则按名称排序；官方启动器也可能重建顺序。

## 更多文档

- [人话版更新日志](docs/CHANGELOG-HUMAN.md)
- [完整技术变更记录](docs/CHANGELOG.md)
- [0.50 验收报告](docs/ACCEPTANCE-0.50.md)
- [架构设计](docs/ARCHITECTURE-V2.md)
- [实现索引](docs/IMPLEMENTATION-INDEX.md)
- [优化总索引](docs/OPTIMIZATION-INDEX.md)
- [测试与验证缺口](docs/TESTING.md)
- [已知限制](docs/LIMITATIONS.md)
- [合规与第三方许可](docs/COMPLIANCE.md)

## 支持作者

**本项目完全免费！**

下面为请我喝一瓶可乐的方式：

| 支付宝 | 微信支付 |
|:---:|:---:|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |

## 许可与来源

- 自有代码 MIT，Copyright (c) 2026 ARFCON。
- 借鉴/并入的 SSOptimizer 优化保留 MIT 署名（KasumiNova, 2026），见 `docs/LICENSE-SSOPTIMIZER-MIT.txt`。
- Combat Turbo 0.9.3 按 MIT 合并，见 `mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`。
- ASM 9.11.1 声明随 Mod 分发。
- 发布包不包含游戏 JAR、反编译源码或第三方原始 JAR；详见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。
