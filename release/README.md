# 星核引擎 · StarCore Engine 0.49.2

内部代号 **Galaxy Kernel**。面向 Starsector 0.98a-RC8 Windows 的星区模拟、战斗与存档读写性能优化工程。

本目录只保留本 `README.md` 一个 Markdown；压缩包：`StarCore-Engine-v0.49.2-final.zip`。

需要玩家自备正版 Starsector 0.98a-RC8；本包不含游戏本体 JAR、反编译源码或游戏资源。

## 一键安装

1. 运行 `GalaxyKernelCore.exe`。
2. 「状态 / 安装」→「选择游戏目录」，选择包含 `starsector-core` 的 Starsector 根目录（会记住路径）。
3. 点击「一键安装 / 修复」；缺少 JDK 28 时自动从 Adoptium 下载安装，并写入 live JAR、Mod、agent、启动器。
4. 安装完成后点「启动游戏」或「优先启动（高优先级）」；也可直接运行游戏根目录的 `GalaxyKernelLauncher.exe`。

> 不要直接运行 `starsector.exe`：它不会使用 JDK28/Miko 参数、agent 和已转换的 live JAR。

## 本版核心优化

- 碰撞 BVH 与碰撞冲量钳制；战斗容器 `ObjectRepositoryBatch` / `LayeredRendererIndex` / `CombatEngineFastMembership`。
- 舰队与星区缓存：FleetData 成员版本、UpdateCounts/TravelSpeed、Fleet Strength、HullVariant/DModManager 缓存。
- 状态/属性：CompactStatMap、StatMutation 代际、StatIndex 基础设施。
- 存档与数学：FastUtf8XmlReader / FastUtf8XmlWriter、FastMath、Utils/Misc normalizeAngle。
- 单一配置源、统一索引与配置开关。

## 0.49.2 修复

- TLS 下载：统一 TLS1.2 + 重试/超时/镜像回退/原子写入，修复“未能创建 SSL/TLS 安全通道”。
- AMD CPU：新增 CpuTopology，AMD 显示物理核/逻辑核/统一架构，不再套用 Intel P/E；launcher 从全部逻辑核选择低负载核。
- 115 PASS / 0 FAIL；未在真实 AMD 硬件/旧 .NET/受限代理环境实测。

## 0.49.1 默认配置回退

- 恢复原默认：`marketDivisor=4`、`maxWorkers=24`、`minParallelItems=256`。
- `parallelThreads=auto` 使用 60% 逻辑核、保留 2 核、上限 24；并行粒度 8。
- 115 PASS / 0 FAIL。

## 0.48.1 热修复

- 修复 `CampaignFleet.updateCounts` 的 `VerifyError`（stackmap/描述符不一致）。

## 可选组件

在「优化组件 / 烘焙」中按需下载安装：

- FR / Fast Rendering（含资源缓存）
- Hypernova Infinite Engine
- Miko / Mikohime + JDK 28
- VramOptimizer（DDS 贴图烘焙）

烘焙质量可选安全 / 均衡 / 极限（`safe` / `aggressive` / `all`）；「开始烘焙」只安装校验，不启动游戏。

## 常见问题

- **启动报错/进不去**：确认从 `GalaxyKernelLauncher.exe` 或核心管理器启动；把 `starsector.log` 末尾或弹窗文字反馈即可定位。
- **想回滚 live JAR**：使用 `scripts/Convert-GalaxyKernel.ps1 -Action restore` 或核心管理器的修复流程。
- **是否需要单独装 FR/Hypernova**：不需要，按需在「优化组件 / 烘焙」中开启。

## 官方来源

- FR: https://github.com/Halke1986/starsector-render
- Hypernova: https://github.com/f25h-233/Hypernova-Infinite-Engine
- Miko: https://github.com/GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator
- VramOptimizer: https://github.com/DeCEll-1/VramOptimizer
- JDK 28: https://adoptium.net/

## 许可与署名

- 自有代码：星核引擎（StarCore Engine，内部代号 Galaxy Kernel）。
- 借鉴/并入的 SSOptimizer 优化保留 MIT 署名（KasumiNova, 2026）。
- 上游 Combat Turbo 0.9.3 类按 MIT 合并；ASM 9.11.1 重定位声明随 `mod/galaxy-kernel/` 分发。
- FR、Hypernova、Miko、VramOptimizer 为可选外部组件，由用户通过官方来源下载，许可归原作者。
- 发布前请确认遵守 Fractal Softworks 的分发/使用条款；本包不含游戏本体资源。
