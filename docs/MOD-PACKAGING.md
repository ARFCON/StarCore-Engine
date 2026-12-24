# Mod、安装与组件整合（0.70.1）

> Stale: 2026-12-23 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[BAKING.md](BAKING.md)、[GAME-CONFIG.md](GAME-CONFIG.md)、[COMPLIANCE.md](COMPLIANCE.md)

## 1. Mod 包结构

- `mod/galaxy-kernel/`：`mod_info.json`、`engine-version.txt`（0.70.1）、`agent/galaxy-kernel-agent.jar`、`jars/galaxy-kernel-mod.jar`、`config/galaxy-kernel.properties`、`config/combat_turbo.properties`、README/许可/THIRD-PARTY-ASM。
- 发布 `mod.zip` 根前缀 `galaxy-kernel/`；由 `New-ReleasePackage.ps1` 打包并校验条目。
- Mod 启用 ID 为 `galaxy_kernel`；安装/修复时确保在 `mods/enabled_mods.json` 中启用；重复安装 `ENV_NOOP`。

## 2. 一键安装 / 更新（0.70.1 默认只装 Mod 与启动器）

- Core「一键安装 / 更新」调用环境统一入口 `Configure-GalaxyEnv.ps1`（安装包装器转发）。
- 安装/修复内容：同步 `mods/galaxy-kernel`、更新 `mods/enabled_mods.json`（自动处理重叠 Mod，可用 `-NoAutoDisable` 关闭）、按迁移规则清理旧属性键/重复键/临时文件、按需处理旧 `Miko_Rouge.bat`（备份后改写为调用 `GalaxyKernelLauncher.exe`）。
- **不安装任何 Java**、不下载 JDK、不生成 `Miko_Simple.txt` / `Miko_Lite.txt` / `vmparams` / `fr.vmparams`、不编辑旧启动文件中的 agent 行。
- **不安装组件包**：FR / Hypernova / VramOptimizer 默认不勾选、不强制；环境脚本无 `-InstallComponents`，env manifest 无 `components`。需要时在 Core「组件工坊」手动勾选，由 Core 通过官方最新版渠道下载安装。

## 3. 启动器与 Java

- 启动参数由 `GalaxyKernelLauncher` 自建并直传：classpath、主类、`--add-opens`（14 条）、agents（galaxy-kernel → hypernova → fr-resource-cache → fr，仅存在时加入）、`--enable-native-access`、`-Djdk.xml.maxElementDepth=300`、内存参数（`memoryMinMb`/`memoryMaxMb`）、safe-mode。
- Java 解析顺序：`--java` → 星核配置 `javaPath` → 游戏根 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`；最低 Java 17，低版本阻止启动并提示；不下载/不安装。
- `jcmd.exe` 线程绑定仅在 Java 同目录存在时启用，否则日志记录跳过。

## 4. 迁移规则（18 条）

- 执行型：`DEP-CT-RETIRED-5KEYS`、`DEP-CT-DIAG-KEYS`、`HARM-STALE-NEW`、`HARM-BROKEN-TMP`、`HARM-DUP-PROP-KEYS`、`UNN-BACKUP-RETENTION`、`UNN-BAKE-BACKUP-RETENTION`、`UNN-MOD-BACKUP-DIRS`、`UNN-ORPHAN-DDSCACHE`、`UNN-OUR-LOGS`、`UNN-STALE-CACHE-GENS`、`DEP-LEGACY-MIKO-BAT`；映射/报告/警告型：`DEP-OLD-PACKAGE-DIR`、`DEP-OLD-CONFIG-KEYS`、`HARM-ORPHAN-MOD-ENABLE`、`HARM-CONFLICT-MOD`、`UNN-OLD-DOWNLOAD-ZIP`、`UNN-TEMP-UPDATE-DIRS`。
- 已移除 `UNN-OLD-BUNDLED-ARCHIVE` 与所有 JDK/旧启动文件迁移规则；`DEP-LEGACY-MIKO-BAT` 仅处理旧 `Miko_Rouge.bat`，其它旧启动文件不触碰。
- 默认保留用户配置、未知键与 saves；`-PurgeUserConfig` 只在卸载时显式清除。

