# 星核引擎 · StarCore Engine 0.61.5

内部代号 **Galaxy Kernel**。面向 Starsector 0.98a-RC8 Windows 的终端风格可视化性能控制台与优化整合包。

本项目完全免费；GitHub README 提供请作者喝一瓶饮料的方式。

## 安装 / 更新 / 卸载

1. 解压完整包到一个任意目录（完整包含 `bundled/` 目录，请勿单独删除；首次安装可离线使用内置 JDK 28 与组件），运行 `GalaxyKernelCore.exe`。
2. 在「总览」选择包含 `starsector-core` 的游戏根目录。
3. 首次使用点击「一键安装」；已有旧版本点击「一键更新」。
4. 完成后点击「启动游戏」或「优先启动（高优先级）」，也可以运行游戏根目录的 `GalaxyKernelLauncher.exe`。
5. 需要清理时在总览页点击「一键卸载」，打开选择性卸载对话框，勾选要清理的项目（星核引擎本体、恢复游戏 JAR 原始备份、删除星核生成的 Miko 文件、FR、Hypernova、Mikohime + JDK 28、VramOptimizer）。默认保留 `saves` 与 `starcore-data` 备份，用户自己的 Miko 文件不会被删除。

## 下载

- 完整包（内置 JDK 28 + 四个组件，约 141MB）：[StarCore-Engine-v0.61.5-final.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.61.5/StarCore-Engine-v0.61.5-final.zip)
- 仅 Mod 包（不含 Java/组件，约 1.3MB）：[StarCore-Engine-v0.61.5-mod.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.61.5/StarCore-Engine-v0.61.5-mod.zip)

不要直接运行 `starsector.exe`；它不会加载 JDK28/Miko 参数、agent 和转换后的 live JAR。安装/更新前请关闭游戏与启动器。

## 0.61.5 主要变化（极端情况保底 + 自动回退 + 防漏更新）

- **0.61.5**：总览新增「更新软件」按钮——读取 GitHub 最新 Release，对 GitHub 直连与 8 个国内镜像并行 4MB 探测测速（校验 ZIP 响应、9 秒总超时），使用最快源多线程分块下载（最多 6 线程、失败自动切换源、校验大小/SHA256/ZIP 内容），下载后自动解压并由 `Apply-SelfUpdate.ps1` 在旧控制台退出后更新 package/游戏安装（保留用户配置）并重启新版控制台；激进并行（实验）默认改为开启（旧配置自动迁移为 true，仍可在总览页取消）；游戏异常退出（exit≠0）时 Launcher 自动弹出闪退提醒，包含 exit code、主日志与 `aggressive-errors.log` 路径；
- **0.61.4**：极端情况保底加固——① Launcher 与 Core 共享动态 JVM 参数净化：启动前探测本机 JDK 28 的 `-XX:+PrintFlagsFinal`，自动移除任何不支持的旧/未知 `-XX` 参数（覆盖 `UseXMMForArrayCopy`、`UseVectorStubs`、`ParallelRefProcEnabled`、`AlwaysAtomicAccesses` 及未来删除项），探测失败时回退静态列表；② 控制台启动游戏时先生成净化 argfile 并通过 `--argfile` 传给启动器，优先直接调用 `GalaxyKernelLauncher.exe`（绕过旧 `Miko_Rouge.bat` 直接调 Java），并在发现游戏根目录启动器与包内不一致时自动替换/使用包内新版，覆盖更新不完整或旧文件残留；③ 安装器对三个 exe 做安装后 SHA256 校验，检测旧版 `Miko_Rouge.bat` 并提示；④ 激进并行增加按阶段自动回退（worker/主线程重试失败后该阶段 60 秒内走原版主线程，自动恢复，记录 `aggressive-errors.log`），保留激进并行功能；⑤ 总览状态行读取 GitHub Releases 最新版本（GitHub latest），落后时提示发现新版本；⑥ 激进并行阶段回退、或控制台检测到旧 JVM 参数/旧启动器回退时弹出提醒窗口。
- **0.61.3**：修复激进并行（实验）在新开档/切换战役时的异常崩溃风险：worker 或主线程重试失败不再穿透到 `CombatMain`，失败项本帧跳过并写入 `starsector-core/aggressive-errors.log`，**保留激进并行功能**；同时扩展 JDK 28 旧 JVM 参数过滤，自动移除 `-XX:+UseXMMForArrayCopy`、`-XX:+UseVectorStubs`、`-XX:+UseXMMForArrayCopyStub`、`-XX:+AlwaysCompileLoopMethods`、`-XX:+UseCompressedClassPointers`，修复 `Unrecognized VM option 'UseXMMForArrayCopy'`。
- **0.61.2**：完整包补全内置预置组件（FR / Hypernova / Mikohime / VramOptimizer）和内置 **JDK 28**（`bundled/jdk28.zip`，Adoptium `jdk-28+13`）；安装器与组件工坊优先离线解压内置 JDK 28/组件，缺失时才联网下载。完整包约 **141MB**（内置 JDK 28 为减小体积去除了 `lib/src.zip` 与多余 CDS 存档，保留完整运行时、`java`、`javac` 与默认 `classes.jsa`），这是内置 Java 28 与组件后的正常大小。
- **0.61.1**：控制台 UI 重排（修复标题/卡片/状态区遮挡与按钮截断）；「烘焙工作台」更名为「组件工坊」，组件状态改为完整多行卡片并移除重复安装按钮；新增窗口大小/最大化记忆；Launcher 启动前自动过滤 JDK28 不支持的 `-noverify` / `-Xverify:none`，安装器生成回退 Miko 参数时同步过滤；高级页提示修正为 `logical-1`。
- 总览页新增「一键安装」「一键更新」「一键卸载」；一键卸载为选择性清理，Bake 页不再保留重复卸载入口。
- 安装/更新更稳：缺少 Miko 启动参数但存在 `vmparams` 时自动生成 `Miko_Simple.txt` / `Miko_Rouge.bat`；启动器被占用时使用 `.new` 暂存并排队替换；重复安装的 JAR 哈希稳定；JDK 28 安装前校验；安装/卸载/组件工坊加操作锁；配置写入失败自动回滚。
- 控制台 UI 重设计并适配高 DPI/4K；组件工坊专注组件安装/校验；Mod 管理器、游戏配置与备份回滚保留。
- 性能层继续保留 Combat Turbo 0.9.3、SSOptimizer 部分纯 Java 优化、碰撞查询 BVH、Fleet/容器缓存、FastXml/FastMath、normalizeAngle 等。
- 本次还包含 `LocationEntityMap` 的 `cacheUsed` 优化与清缓存时释放 stale 引用。

## 默认性能配置

```text
profile=all
marketDivisor=4
maxWorkers=24
minParallelItems=256
parallelThreads=auto（当前实现按逻辑核数 − 1、上限 24）
```

高级页可调整；默认保持保守档。遇到卡顿或异常请恢复默认并关闭总览页的「激进并行（实验）」开关。

## 验证与限制

- 离线 Java 测试：151 PASS / 0 FAIL（TEST 61）；AGENT_*_SMOKE_OK；UI smoke exit=0。
- 尚未完成 92 个启用 Mod、旧存档、800 规模生涯战斗、4K/截图等价与真实硬件性能全量实机回归；请先备份存档。
- 组件二进制文件删除后不自动回滚；VramOptimizer 无公开无头 CLI；旧独立 Combat Turbo 请勿同时启用。
- MixinFR 1.2.5 未合并；FR 0.9.5 与当前 FR 1.0.8/VramOptimizer 存在冲突风险，不建议同时启用；SSOptimizer 未做同装验证。
- 内置预置包中的 Mikohime 在 GitHub 上的许可为 NOASSERTION（未声明）；公开再分发内置副本前请先复核并取得许可，否则只提供外链或本地自用。
- 发布包不含游戏本体 JAR、反编译源码或游戏资源；请自备正版游戏。

## 来源与许可

- GitHub: https://github.com/ARFCON/StarCore-Engine
- 自有代码 MIT，Copyright (c) 2026 ARFCON
- Starsector Combat Turbo 0.9.3：MIT（yaoshi / Starsector Combat Turbo Contributors）
- SSOptimizer：MIT（KasumiNova）
- ASM 9.11.1 声明随 Mod 分发

## 支持作者

**本项目完全免费！** 下面为请我喝一瓶可乐的方式：

| 支付宝 | 微信支付 |
|:---:|:---:|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |
