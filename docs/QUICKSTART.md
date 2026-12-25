<p align="right"><a href="QUICKSTART.md">简体中文</a> | <a href="en/QUICKSTART.md">English</a></p>

# 快速开始（0.71 开发版文档）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：`main` 开发版 **0.71.0（占位）**；**0.71 开发版已实现并通过本地离线/场景验收**；Release 未发布、最新正式版仍为 **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**；真机/用户环境/真实网络未全证；不自动发布。

## 你需要准备
- Windows 10/11（64 位）。
- Starsector **0.98a-RC8** 游戏根目录（包含 `starsector-core` 文件夹）。
- 任意厂商的 **Java 17+**（JRE 或 JDK）。星核不下载、不安装、不捆绑 Java。
- 如需可选组件（FR / Hypernova / VramOptimizer），需能访问 GitHub。

## 三步完成
1. **获取程序**：从 [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1) 下载 `StarCore-Engine-v0.70.1-final.zip` 和/或 `mod.zip`，校验 SHA256 后解压到任意目录（不要解压到游戏 `starsector-core` 内）。0.71 开发版 Release 未发布，无发布包与下载链接。
2. **选择游戏目录并安装**：运行 `GalaxyKernelCore.exe`，点击「选择 / 识别目录」定位到含 `starsector-core` 的游戏根；确认本机有 Java 17+ 后点击「一键安装 / 更新」。安装/修复前会备份，失败会回滚。
3. **启动游戏**：点击「启动游戏」（或高级里的「优先启动」）。启动器会自行构造参数并保留 4 个校验关闭标志与 `useLegacyMergeSort`；启动前只读兼容检查写入 `COMPAT_OK`/`COMPAT_WARN` 日志，提醒但不阻塞。

## 0.71 开发版体验变化（已实现；Release 未发布）
- **Java 自动检测/切换**：后台扫描本机 Java 并缓存结果，低版本（<17）给出提示/标记不可用；主页显示当前 Java，弹窗列出候选（版本/厂商/路径），可切换并保存 `javaPath`、恢复自动、重新检测或浏览 `java.exe`；所选失效会回退自动顺序；不下载、不安装 Java。
- **主页整合**：总览 3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（游戏目录/Java/可选组件）+ 6 个常用磁贴（Java 管理器/组件工坊/Mod 管理器/游戏配置/功能与优化/备份与回滚）；1280×920 不滚动、1000×680 可滚动、无重叠；低频/危险操作收进更多/高级。
- 0.71 开发版已实现并通过本地离线/场景验收；Release 未发布、最新正式版 v0.70.1；真机/用户环境/真实网络未全证。已实现内容与未证边界见根 [README](../README.md) 与 [LIMITATIONS.md](LIMITATIONS.md)。

## 组件（可选）
- FR / Hypernova / VramOptimizer 默认都不安装、不强制；不要为了启动游戏而安装它们。
- 需要时在「组件工坊」手动勾选，由星核从 GitHub 官方 Releases 渠道下载；VramOptimizer 按当前游戏版本匹配兼容发行版（0.71 开发版真实网络 Resolve 3/3，限额余 36；真机/更多版本未全证），其 DDS 转换仍需手动运行自带的 `DDSCreator.exe`。

## 备份与回滚
- 安装/更新/修复/兼容修复均先备份；失败自动回滚；不会删除 `saves` 与用户配置。
- 星核自身的配置在 `mods/galaxy-kernel/config/`，修改前可先备份；不要把旧 `Miko_Simple.txt`/`vmparams` 当作星核 0.70.1+ 的启动参数。

## 常见问题
- 启动提示找不到 Java/版本低于 17、启动失败、Moci 崩溃说明等：见 [FAQ.md](FAQ.md) 与 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)。
- 安装/卸载细节：见 [INSTALL.md](INSTALL.md)；许可与限制：见 [COMPLIANCE.md](COMPLIANCE.md)、[LIMITATIONS.md](LIMITATIONS.md)。

