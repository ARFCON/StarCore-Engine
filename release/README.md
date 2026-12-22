# 星核引擎 · StarCore Engine 0.70.0

内部代号 **Galaxy Kernel**。面向 Starsector 0.98a-RC8 Windows 的终端风格可视化性能控制台与优化整合包。

本项目完全免费；GitHub README 提供请作者喝一瓶饮料的方式。

## 安装 / 更新 / 卸载（0.70.0 两件套）

1. 解压 `StarCore-Engine-v0.70.0-final.zip` 到任意目录（主程序 + 内嵌组件已在包内 `bundled/`，无需再解压组件包）；运行 `GalaxyKernelCore.exe`。
2. 在「总览」选择包含 `starsector-core` 的游戏根目录；首次点「一键安装 / 更新」，已有旧版本点「一键更新」。
3. 首次安装时软件自动在线下载并校验 Azul Zulu JDK 25（约 230 MB）到游戏根目录 `jdk-25/`；也可手动把 `jdk25.zip` 放到主程序包根 `bundled/` 后离线安装。
4. 内置组件：FR v1.0.10 + FR Resource Cache v0.6.1、Hypernova 1.9.11、VramOptimizer v1.0.51（`bundled/` 内 15 文件含许可/NOTICE/manifest）；**不再有独立 bundled.7z**。
5. 完成后点「启动游戏」或「优先启动」，也可运行游戏根目录的 `GalaxyKernelLauncher.exe`（按 `jdk25-v1` 参数启动；保留用户已有 `-Xms/-Xmx`/GC/自定义 `-D`/`--add-opens`）。
6. 升级/清理：自动迁移旧 JDK/Mikohime 残留与退役键，用户文件/未知键/未知 agent 保留；26 条规则见 `config/migrations.json`；`--strict` 有告警即停不写盘；卸载默认保留 `saves`、`settings.json`、`DDSCache` 等，仅 `-PurgeUserConfig` 显式清除。

## 下载

- 主程序 + 内嵌组件（final.zip，约 63.4 MiB）：[StarCore-Engine-v0.70.0-final.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.70.0/StarCore-Engine-v0.70.0-final.zip)
- 仅 Mod 包（不含 Java/组件，约 1.5 MiB）：[StarCore-Engine-v0.70.0-mod.zip](https://github.com/ARFCON/StarCore-Engine/releases/download/v0.70.0/StarCore-Engine-v0.70.0-mod.zip)

不要直接运行 `starsector.exe`；它不会加载星核的 JDK 25 参数、agent 链与转换后的 live JAR。安装/更新前请关闭游戏与启动器。

## 0.70.0 主要变化

- **Java 25**：内置运行时换装 Azul Zulu OpenJDK 25.0.5.1（GPLv2+CE）；移除 Mikohime；启动参数 `jdk25-v1` 保留用户内存/GC/自定义参数，托管 agent 顺序：`galaxy-kernel-agent.jar` → `hypernova.agent.jar` → `fr-resource-cache-agent.jar` → `fr.jar`。
- **组件与两件套**：FR 1.0.10 + FRRC 0.6.1、Hypernova 1.9.11（lazy 默认 false）、VramOptimizer 1.0.51 全部内嵌在 `final.zip` 的 `bundled/`；JDK 25 由软件首次安装在线下载（独立于核心包）。
- **Combat Turbo 0.9.5**：近全量源码并入（92/93 源编译 + 1 adapter = 93/93 覆盖；CFR 回退 0；仅 shaded ASM 9.9.1 保留二进制）。
- **W6 强兼容**：统一环境入口（`Configure-GalaxyEnv.ps1`，Auto/Install/Upgrade/Repair/FirstRun/Uninstall，事务/备份/回滚/幂等/DryRun/JSON/`--strict`/consent）；重叠 Mod 自动关闭/恢复；升级清理 26 条规则；公开 Mod 适配 API v1.0（`galaxy-api-1.0.0.jar`）与 C4 55/55 离线测试。
- **W4 修复**：诊断指标默认关、退役键清理、`--safe-mode` 13 项保护；合批/探针回归修复。
- **验证（本地离线）**：Zulu25 与 JDK17 全量构建均 TESTS 224/0、6 项 agent smoke、CT 93/93；W6 离线夹具 **359/359（PS5.1 + pwsh7 各 359/0，合计 718/0）**；W1-2 硬化 259/0；W1-4 真实 Zulu25 Shenandoah @argfile exit 0；两件套夹具 Apply 成功（JDK 25.0.5.1 + FR/HN/Vram）。
- **未证/限制**：真实整包 HTTPS 在线 JDK 下载、真实游戏启动/读档/92 Mod/战斗/GPU 帧时未由开发方实机验证（启动由用户本地最后验证）；W3 免烘焙仅设计；W7 全面优化推迟到 0.70.0 之后。详见 `docs/LIMITATIONS.md`、`docs/UNFINISHED-0.70.md`。

## 文档与许可

- 文档入口：[README](https://github.com/ARFCON/StarCore-Engine/blob/main/README.md) ｜ [INDEX](https://github.com/ARFCON/StarCore-Engine/blob/main/INDEX.md) ｜ [docs/README](https://github.com/ARFCON/StarCore-Engine/blob/main/docs/README.md)
- 更新与限制：[CHANGELOG](https://github.com/ARFCON/StarCore-Engine/blob/main/docs/CHANGELOG.md) ｜ [LIMITATIONS](https://github.com/ARFCON/StarCore-Engine/blob/main/docs/LIMITATIONS.md) ｜ [UNFINISHED-0.70](https://github.com/ARFCON/StarCore-Engine/blob/main/docs/UNFINISHED-0.70.md) ｜ [TESTING](https://github.com/ARFCON/StarCore-Engine/blob/main/docs/TESTING.md)
- 本项目自有代码 MIT；Combat Turbo 0.9.5 MIT；ASM BSD-3-Clause；FR/FRRC Unlicense；Hypernova Apache-2.0；VramOptimizer MIT；Zulu JDK 25 GPLv2+CE（`legal/` 随包）。详见 `docs/COMPLIANCE.md` 与 `docs/0.63-LICENSE-INVENTORY.md`。
- 上游原文/许可保留；不包含游戏本体类文件、修改后的完整游戏 JAR 或游戏本体反编译源码。
