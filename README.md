# 星核引擎 · StarCore Engine

> Stale: 2026-12-24 已复核
> 单一源入口：[INDEX.md](INDEX.md)

星核引擎是面向 Starsector 0.98a-RC8（Windows）的终端风格可视化性能控制台：Mod/启动器安装更新、JAR 转换、Java agent/ASM 优化、Mod 管理、游戏设置、备份回滚与可选组件工坊，都在一个深色窗口里用鼠标完成。

当前仓库版本为 **0.70.1**（已发布 GitHub Release v0.70.1；本地验证、本地打包并已部署本机 live 与本地发布区；上一发布版 v0.70.0 为历史）。已用新启动器在全新 0.98a-RC8 安装（D）实机启动到 Starsector 主菜单并截图确认中文正常；C 更新后同样实机进入游戏（用户确认正常，未再截图验证文字）；完整游戏流程由用户自行验证。

## 0.70.1 主要变化

- **Java 17+ 由用户自备**：不捆绑、不下载、不安装任何 Java；任意厂商 JRE/JDK 均可。选择顺序：命令行 `--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；低于 Java 17 会阻止启动并提示。
- **启动参数由星核启动器自建并直传**：classpath、主类、`--add-opens`、agents、`--safe-mode`、内存参数（读写 `galaxy-kernel.properties` 的 `memoryMinMb`/`memoryMaxMb`）全部由启动器直接传入 Java 命令行；不再读取或生成 `Miko_Simple.txt` / `Miko_Lite.txt` / `Miko_Info.txt` / `vmparams` / `fr.vmparams` / argfile，也不再捆绑或在线下载 JDK。
- **启动参数保留校验关闭与旧排序（新装修复）**：自建参数此前漏掉原版 `starsector.bat` 的 `-noverify` 与 `-XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationLocal -XX:-BytecodeVerificationRemote`，导致全新 0.98a-RC8 安装启动时在 `StarfarerLauncher` 上报 `ClassFormatError: Illegal method name "new.super"`；同时漏掉 `-Djava.util.Arrays.useLegacyMergeSort=true`，导致启动器界面初始化时 `DisplayManager.detectResolutions` 报 `Comparison method violates its general contract!`。现均已补齐并验证顺序（unlock 在诊断选项之前）。`vmparams` 仍不由星核读取；如为原版 `starsector.exe` 使用，可另行修复为原版单行内容。
- **旧 `Miko_Rouge.bat` 自动备份改写**：安装/修复时若检测到旧版 `Miko_Rouge.bat`（含 `jdk-25`/`Miko_Simple` 等旧调用），先备份为 `Miko_Rouge.bat.bak-galaxykernel-<时间戳>`，再改写为调用 `GalaxyKernelLauncher.exe`；其它旧启动文件不读取、不改写、不删除。
- **组件包不再提供**：发布包不再包含 `bundled/` 组件包，仓库也不再提供组件预置打包脚本。FR / Fast Rendering、Hypernova、VramOptimizer 三个组件均为**可选、默认不勾选、不强制安装**；星核只保留官方最新版下载渠道（GitHub Releases API）与提示，只有在组件工坊手动勾选后才会下载安装。
- **VIC 兼容修复**：`id=vic` 且缺少 `alcoholism` 时，自动备份并删除 `special_items.csv` 中 `AlcoholItemPlugin` 行，重复运行幂等。
- **控制台崩溃修复**：修复「功能与优化」页 `ConsoleShell.ButtonRowTo` 的 `IndexOutOfRangeException`（循环闭包共享索引导致点击时越界）。
- **占用误判修复**：环境安装/更新与核心 UI 的「游戏运行中」检测不再把星核自身程序（`GalaxyKernelCore.exe`、`GalaxyKernelLauncher*.exe`）或转换器 Java 误判为游戏进程；只在实际游戏进程运行时阻止安装/更新/改配置。
- **LunaLib `frfix` 自动修复（0.70.1 维护增量）**：当已安装的 LunaLib 加载器引用 `frfix.CsvFix` 而 `starsector-core/starfarer_obf.jar` 缺该类时，安装/修复/更新会先备份核心 JAR 与状态，再注入项目自带的 `frfix/CsvFix.class`（4006 B，SHA256 `CBE3FC017246FD3F1B8B246AE8C54D8D4FFE5C93264172A7E6220DBCC0C96C60`）；不修改原版 `LunaLib.jar`，支持幂等、回滚与状态哈希校验；启动前只读检查并提醒，但允许继续启动、不改文件。
- **字体 DDS 缓存自动清理（0.70.1 维护增量）**：当 `mods/DDSCache` 字体元数据与 `starsector-core/graphics/fonts` 源 PNG 可判定时，校验 DDS 是否存在且尺寸与源 PNG 一致；过期/缺失条目先备份，再把过期 DDS 移到备份目录并从元数据移除，让游戏按当前字体重建缓存，避免字体 DDS 过多/过期或仅删 DDS 留下元数据导致的 `java.exe c0000005`。Hypernova `fontHd` 首次转 HD 字体后出现的过期字体条目同样会被自动清理；无法判定的缺失源条目不误删。
- **状态报告与启动前只读提醒**：`GalaxyKernelCore.exe --dump-ui` 增加 `FEATURE 兼容修复 = 正常/异常` 与对应 TODO；启动器在启动前写 `COMPAT_OK` / `COMPAT_WARN` 日志，异常时提醒但继续启动、不改游戏文件；已用健康 C/D 与双故障夹具验证。
- **其它清理**：删除旧 JDK25 安装/配置与旧 Miko/vmparams 依赖；`jcmd.exe` 线程绑定仅在 Java 同目录存在 `jcmd.exe` 时启用，否则日志记录跳过。

## 快速开始
1. 解压 `StarCore-Engine-v0.70.1-final.zip`（不再包含组件包）到任意目录；Mod 包可单独解压到游戏 `mods/`。
2. 运行 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根目录；确认本机已安装任意 Java 17+（JRE 或 JDK）。
3. 点「一键安装 / 更新」：安装/升级 Starsector Mod 与启动器，并在需要时自动执行兼容修复（LunaLib frfix 注入核心 JAR、清理过期字体 DDS 缓存；均先备份、支持回滚）；不会安装任何组件，组件均为可选项，需要时在「组件工坊」手动勾选，通过官方最新版渠道下载。
4. 在「设置」可填写 Java 路径（留空自动探测）；完成后用「启动游戏」或「优先启动」。启动前只读检查会写 COMPAT_OK/COMPAT_WARN 日志，异常时提醒但不阻止启动、不改文件。启动验证请自行完成。

## 文档入口
- **单一源索引**：[INDEX.md](INDEX.md)（当前状态、验证与全部公开专题文档入口）
- 文档总目录：[docs/README.md](docs/README.md)
- 人话更新：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md) ｜ 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md)
- 下载：[GitHub Releases v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)（历史版本见 [Releases](https://github.com/ARFCON/StarCore-Engine/releases)）
- 许可与来源：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)（自有代码 MIT）｜ 已知限制：[docs/LIMITATIONS.md](docs/LIMITATIONS.md) ｜ 未完成/缺口：[docs/UNFINISHED-0.70.md](docs/UNFINISHED-0.70.md)

**完全免费！** 详细版本状态、验证数字与未证边界见 [INDEX.md](INDEX.md) 指向的专题文档。
