# 组件工坊与可选组件（0.70.1 / 0.71 开发中）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[COMPLIANCE.md](COMPLIANCE.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)、[LIMITATIONS.md](LIMITATIONS.md)

## 1. 0.70.1 口径（组件包已移除）

- **不提供组件包**：仓库与发布包不再包含 `bundled/` 组件 zip / manifest / NOTICE / LICENSES，也不再提供 `Prepare-BundledComponents.ps1`；环境脚本不再支持 `-InstallComponents`；`config/env-manifest.json` 不再有 `components`。
- **三个可选组件**：FR / Fast Rendering（含 FR Resource Cache）、Hypernova Infinite Engine、VramOptimizer 均为**可选、默认不勾选、不强制安装**；安装/更新/启动流程都不会自动安装它们。
- **只保留官方最新版渠道**：Core 组件工坊通过 GitHub Releases API 查询官方最新版。`检查官方最新版（仅提示）` 只记录最新版本；只有用户手动勾选并点击 `下载并安装选中组件（官方最新版）` 时才下载安装（含镜像回退/重试/TLS 校验）；安装失败不阻止已安装的星核/游戏流程。
- **依赖**：Java 17+ 由用户自备；VramOptimizer 的 DDS/BC7 转换仍需外部交互式 `DDSCreator.exe` 手动执行，不是星核内置自动化。
- **提示位置**：总览页说明、组件工坊页状态卡、安装完成日志、星核链路报告均提示「可选组件、默认不安装、不强制；仅支持官方最新版渠道」。

## 2. 组件来源（官方最新版渠道）

| 组件 | 官方仓库 | 版本/安装检测 | 说明 |
|---|---|---|---|
| FR / Fast Rendering + FR Resource Cache | `Halke1986/starsector-render`（`.zip`） | `starsector-core/fr.version.txt` | 复制 zip 内 `fr.jar` 同目录文件到 `starsector-core`；启动器按顺序追加 `-javaagent:fr-resource-cache-agent.jar` 与 `-javaagent:fr.jar`（仅当文件存在时由启动参数构造逻辑加入） |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine`（`.zip`） | `mods/hypernova_infinite_engine/mod_info.json` | 旧目录改名 `.bak-galaxykernel-<stamp>`；保留用户配置；启用 `hypernova_infinite_engine` |
| VramOptimizer | `DeCEll-1/VramOptimizer`（`win-x64-sc.zip`） | `mods/VramOptimizer/galaxy-kernel-component-version.txt` 或 `mod_info.json` | 旧目录改名 `.bak`；启用 `VramOptimizer`；不调用 DDSCreator |

- 组件状态/版本检测仍由 `core/Baking/ComponentCatalog.cs` 与 `core/ComponentManager.cs` 提供；下载走 `TlsBootstrap` 与 GitHub 镜像回退。
- 组件工坊不再显示「内置预置包」「组件压缩包」等入口；旧 `BundledArchiveService` 已删除。

## 3. 卸载 / 清理（0.70.1 发布口径；0.71 开发中修订）

- 卸载/清理由 `scripts/Uninstall-GalaxyKernel.ps1`（转发到 `Configure-GalaxyEnv.ps1 -Mode Uninstall`）与 `core/UI/ConsoleShell.Uninstall.cs` 提供；支持 `-DryRun`、`-RemoveEngine`、`-RemoveModFolder`、`-RemoveFr`、`-RemoveHypernova`、`-RemoveVram`、`-RestoreJar`、`-PurgeUserConfig`。
- 选项语义（0.71 开发中，未发布）：`-RemoveModFolder` 仅删除 `mods/galaxy-kernel` 与 `mods/enabled_mods.json` 中的 `galaxy_kernel` 启用项；`-RemoveEngine` 为完整引擎清理（`mods/galaxy-kernel`、`GalaxyKernelLauncher*.exe`、`GalaxyKernelCore.exe`、`galaxy-kernel-game-root.txt`、`galaxy-kernel-launcher-update.log`，并恢复旧 `Miko_Rouge.bat`）；`-RemoveFr` 移除 `starsector-core/` 下 9 个 FR 活动文件（`fr.jar`、`fr-resource-cache-agent.jar`、`fr.version.txt`、`fr.exe`、`fr.bat`、`fr.noterminal.bat`、`fr.readme.txt`、`fr.vmparams`、`FR_SS.ico`），`fr-resource-cache/` 仅在 `-PurgeUserConfig` 时一并清理；`*.bak-galaxykernel-*` 备份不匹配任何精确删除路径，保留。
- 旧 `Miko_Rouge.bat`：不再生成或依赖 `Miko_Simple.txt`/`Miko_Rouge.bat`/`jdk-25`/`jdk-28+13`；安装/修复检测到旧版文件时先备份为 `Miko_Rouge.bat.bak-galaxykernel-<时间戳>`，再改写为调用 `GalaxyKernelLauncher.exe`（`DEP-LEGACY-MIKO-BAT`，重复运行不重复备份）。**0.71 开发中（未发布）卸载恢复**：`-RemoveEngine` 若检测到当前 `Miko_Rouge.bat` 为星核改写签名（`@TITLE StarCore Engine Launcher` + 含 `GalaxyKernelLauncher.exe` + 不含旧 JDK/Miko 调用）且存在 `Miko_Rouge.bat.bak-galaxykernel-*` 备份，则恢复最新备份（动作 `restore-miko-bat`、规则 `UNINSTALL-MIKO-BAT`，纳入事务与回滚，不新增 `.bak`）；无备份、签名不符或仅 `-RemoveModFolder` 时不改动 bat，备份文件保留。
- 默认保留用户配置（`mods/galaxy-kernel/config`、`mods/hypernova_infinite_engine/data/config`、`mods/VramOptimizer/data/config`、`fr-resource-cache`）；`-PurgeUserConfig` 才清除。saves、`starcore-data` 备份与第三方 Mod 不动；二次卸载 `ENV_NOOP`。
- UI 卸载弹窗（0.71 开发中）：勾选「星核引擎本体」时按上述条件（星核改写签名+备份存在）恢复旧 Miko 启动 bat；「同时恢复游戏 JAR 原始备份」与引擎勾选联动（不勾选时保留星核 JAR 补丁并提示）；仅经源码/构建检查，未做人工点击验收。

## 4. 验证与未证

- 0.71 开发中当前（2026-12-25）：`Test-GalaxyEnv` **431 PASS / 0 FAIL**（PS5.1，`-SkipPwsh`；日志见 [TESTING.md](TESTING.md) §1），覆盖 FR 9 个活动文件移除/备份布局保留、`-RemoveModFolder` 与 `-RemoveEngine` 语义拆分、Miko 恢复/回滚/无备份/签名不符保持不动；夹具新增 `-WithFrLayout`。
- 0.70.1 发布基线（2026-12-24）：`Test-GalaxyEnv` 374/0 覆盖环境/回滚/卸载/配置保留/旧 Miko_Rouge 改写/无组件包；场景验收 15/15 覆盖无 bundled 包、默认不安装组件、Core 仅保留官方最新版提示与手动下载文案。
- 未证：组件真实网络下载（GitHub 最新版/镜像/超时/代理）与运行时兼容性未实机端到端验证；WinForms 组件工坊与卸载弹窗未人工点击全流程；VramOptimizer 的 DDSCreator 仍需手动运行；0.71 当前树未复跑 pwsh7、FastVerify 与场景验收/真实安装卸载端到端。
