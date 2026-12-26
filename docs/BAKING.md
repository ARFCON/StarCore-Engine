# 组件工坊与可选组件（0.70.1 / 0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[COMPLIANCE.md](COMPLIANCE.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)、[LIMITATIONS.md](LIMITATIONS.md)、[TESTING.md](TESTING.md)

## 1. 0.80.0（原 0.71 八轮）现状（2026-12-26）：组件工坊回归 + 手动可选组件

- **恢复组件工坊/组件安装**：撤销六轮 W2 的组件入口删除，恢复 `ComponentManager`、`core/Baking/*`、组件工坊 UI（总览页组件卡、星核链路组件状态与动态布局）及下载/检测/安装/本地 zip 导入/清空缓存入口；下载器与续传缓存恢复为五轮方案 A 的实现。**烘焙/画质重编码仍不做**（VramOptimizer 的 DDS/BC7 转换继续由用户手动运行外部 `DDSCreator.exe`，不是星核内置自动化）。
- **三个可选组件**：FR / Fast Rendering（含 FR Resource Cache）、Hypernova Infinite Engine、VramOptimizer 均为**可选、默认不勾选、不强制安装**；安装/更新/修复/启动流程都不会自动安装组件，只有用户在组件工坊**手动勾选**并点击下载安装，或显式使用「从本地 zip 导入」时才写入对应文件。安装失败不阻止已安装的星核/游戏流程。
- **官方最新版渠道**：组件工坊通过 GitHub Releases API 查询官方最新版；「检查官方最新版（仅提示）」只记录版本；手动下载仅使用官方 Releases（含镜像回退/重试/TLS 校验）。星核不随包分发、不内置组件二进制或组件 zip。
- **保留七轮规则**：已有 FR / Hypernova / VramOptimizer 文件由启动器按存在加载；安装/更新/修复/卸载不自动移除旧组件或去掉 `enabled_mods.json` 启用项，组件自动迁移仍是六轮历史。启动器 `GameLaunchSpec.AgentDefs` 按 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（文件存在才加）挂载；FR 存在时设置 `-Dstarsector.galaxy.frPresent=true`。
- **VOpt 误判 FR 启动崩溃修复（八轮）**：FR 存在时启动器把 `fr.jar` 置于 classpath 首位（与历史启动方式一致）；VramOptimizer 1.0.48 通过 `java.class.path.contains("fr.jar")` 识别 FR，缺少该条目会走旧 DDS 路径并在现代 FR/Java 17 下于 Mod 初始化阶段崩溃。该修复不改变三 agent 顺序，也不在缺少 `fr.jar` 时添加 classpath 条目。

## 2. 组件来源（用户手动选择的官方渠道）

| 组件 | 官方仓库 | 版本/安装检测 | 安装说明 |
|---|---|---|---|
| FR / Fast Rendering + FR Resource Cache | `Halke1986/starsector-render`（`.zip`） | `starsector-core/fr.version.txt` | 解压并复制 FR 文件到 `starsector-core`；启动器只挂载三 agent，不加载 `fr-resource-cache-agent.jar`；FR Resource Cache 文件/目录随包保留，兼容性未实机验证 |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine`（`.zip`） | `mods/hypernova_infinite_engine/mod_info.json` | 旧目录改名备份、保留用户配置、启用 `hypernova_infinite_engine` |
| VramOptimizer | `DeCEll-1/VramOptimizer`（`win-x64-sc.zip`） | `mods/VramOptimizer/galaxy-kernel-component-version.txt` 或 `mod_info.json` | 旧目录改名备份、启用 `VramOptimizer`；不调用 `DDSCreator` |

- 状态/版本检测由 `core/Baking/ComponentCatalog.cs` 与 `core/ComponentManager.cs` 提供；下载走 `TlsBootstrap` 与官方/镜像回退；不随包分发任何组件二进制。

## 3. 下载、续传缓存与本地导入（方案 A）

- **分段/多源**：大文件最多 16 路 Range 分段，小文件自动减少段数；多源并发探测测速并过滤慢源，每段最多 4 次尝试并切换源，保留官方直连回退；合并后校验 SHA256 digest、文件大小与 zip 可读性，不符拒绝并回退直连；下载中取消立即停止并保留分段。
- **续传缓存**：`%LOCALAPPDATA%/GalaxyKernel/downloads`（按 digest/URL 哈希保存分段、`state.txt`、已校验 `package.zip`；默认上限 512MB，自动清理）；缓存命中直接复用已校验包；组件工坊提供「清空下载缓存」。
- **本地 zip 导入**：保留用户原 zip，校验 zip 后复用 FR / Hypernova / VramOptimizer 安装器；不要求联网下载。
- **镜像配置**：`GALAXYKERNEL_DOWNLOAD_MIRRORS` 环境变量或 `%LOCALAPPDATA%/GalaxyKernel/download-mirrors.txt`（HTTPS 镜像）；默认官方渠道直连回退。

## 4. 卸载 / 清理边界（八轮未改变）

- 卸载由 `Uninstall-GalaxyKernel.ps1` / `Configure-GalaxyEnv.ps1 -Mode Uninstall` 与 UI 卸载弹窗提供；`-RemoveModFolder` 仅移除 `mods/galaxy-kernel` 及 enabled 项，`-RemoveEngine` 清理星核本体并恢复旧 Miko bat；**不自动移除旧组件**，也没有组件专用卸载开关（`-RemoveFr`/`-RemoveHypernova`/`-RemoveVram` 不恢复）。用户可手动清理或用旧备份回滚。
- 默认保留用户配置；`-PurgeUserConfig` 才清除；saves、`starcore-data` 备份与第三方 Mod 不动；二次卸载 `ENOOP`。

## 5. 验证与未证（第八轮）

- **最终构建、单测、夹具、场景/UI 与 D 更新已验收（版本号统一 0.80.0）**：`build.ps1` EXIT=0（`TESTS 282/0`、`CORE_EXE_OK bytes=438272`）；C# 15 夹具 226/0（`ComponentDownloader 52/0`、`ComponentImport 11/0`、`ComponentLaunch 15/0`、`ComponentReport 10/0`、`ComponentSurface 8/0`、`VramVersionSelection 12/0` 等，compileWarnings=0）；`Test-GalaxyEnv` 497/0；FastVerify ps51 500/0 + pwsh7 500/0 = 1000/0（72.29s，run `20261226-150558`）；InstallerLauncher 15/15（J1 `componentsPreserved=true workshopRestored=true`、`mod=0.80.0`）；UI 27/27（`UI_VERIFY_OK`，含 `--smoke-bake` 与 `UPLINK_COMPONENTS=4`）；D 更新到 0.80.0（`ENV_OK mode=Upgrade actions=5`、二次 dry-run `actions=0` exit=3、92 项启用含 Vram/Hypernova、FR 6 文件在、无 `render-backend`）；D 实机启动冒烟 **PASS**：`DeCell.VOpt.VOpt - FR Version: v1.0.10`、`Suitable FR Version found, skipping DDS file handling`，同日志 `FR not enabled`=0、`Failed to set texture float`=0、`ERROR DeCell`=0、`ERROR com.fs.starfarer.combat.CombatMain  - java`=0；`--print-args` classpath 以 `fr.jar;janino.jar;...` 开头；游戏运行至主菜单资源加载阶段约 4 分 20 秒后清理（未进入新开局/战斗），详见 [TESTING.md](TESTING.md) §1。不把五轮/六轮/七轮的历史数字写成八轮通过。
- 未证：真实网络官方最新版下载（三组件/镜像/超时/代理）、组件工坊手动勾选完整安装、本地 zip 导入后的真实安装、镜像长期可用性；WinForms 组件工坊人工点击全流程；VramOptimizer 的 `DDSCreator.exe` 仍需用户手动；旧组件版本/许可/多 Mod 兼容；真实游戏整局/遭遇/战斗提示/性能 A/B。
- 组件不随包分发，适用各自上游许可；详见 [COMPLIANCE.md](COMPLIANCE.md) 与 [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)。

## 6. 历史口径（保留追溯）

- **0.70.1**：发布包已移除 `bundled/` 组件包与 Java；可选组件仅保留官方最新版手动下载入口/提示，不随包分发组件二进制。
- **0.71 二轮**：实现组件下载方案 A、组件工坊、本地 zip 导入、续传缓存与镜像配置。
- **0.71 六轮**：W2 彻底移除三组件与组件工坊/下载/检测/安装/本地 zip 导入/镜像缓存/烘焙入口，并在安装/修复时自动备份移走旧组件；相关 `NoComponent*` 夹具与 1% Low HUD 为历史口径。
- **0.71 七轮**：恢复三组件运行态（启动器三 agents、旧文件保留、不再自动移除），但组件工坊/下载/导入仍保持删除；新增 HUD `FPS/Idle` 回退、战斗提示临时存档、并行默认关闭、音乐守卫、Mesa Zink Vulkan B 与 FR 共存修复。
- **0.71 八轮（2026-12-26）**：恢复组件工坊/下载器/续传缓存/本地 zip 导入/清空缓存与手动可选组件安装；修复 VOpt 因 classpath 无 `fr.jar` 误判 FR 并在启动阶段崩溃的问题；保留七轮不自动移除/不强制安装规则。
