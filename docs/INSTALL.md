<p align="right"><a href="INSTALL.md">简体中文</a> | <a href="en/INSTALL.md">English</a></p>

# 安装、升级与卸载（0.80.4 修复版文档）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：**0.80.4 修复版（当前，2026-12-26）**：修复 0.80.3 实机打开 Refit 面板闪退（并行脚本预分类新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；实际策略覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）。0.80.4 本地验证：构建 exit 0、`TESTS passed=321 failed=0`、C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；详见 [TESTING.md](TESTING.md) §2。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.2 为更早历史。** Vulkan B 仍为实验方案；完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未全证（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 1. 系统与前置条件
- Windows 64 位；Starsector 0.98a-RC8；游戏根目录含 `starsector-core`。
- 自备 Java 17+（JRE/JDK，任意厂商）。星核不下载/不安装/不捆绑 Java；低于 17 会阻止启动。
- 安装/更新前请关闭游戏与官方启动器；确保对游戏根目录有写权限（或按需使用管理员启动）。

## 2. 安装位置
- **控制台/启动器程序**：把 `StarCore-Engine-v0.80.4-final.zip` 解压到任意独立目录（例如游戏目录之外的文件夹）。这是程序包目录（`PackageRoot`），请保留它，后续更新软件使用。
- **Mod 包**：`StarCore-Engine-v0.80.4-mod.zip` 可单独解压到游戏 `mods/galaxy-kernel/`，供手动安装或 Mod 管理器使用。
- **游戏目录**：包含 `starsector-core`；控制台安装/更新会在其中写入星核 Mod、启动器副本与配置（先备份）。

## 3. 从旧版本升级（0.62/0.70.x → 当前）
- 先备份整个游戏目录与 `mods/galaxy-kernel/config`；保留旧 `Miko_Rouge.bat.bak-galaxykernel-*` 等备份文件。
- 从 GitHub Release `v0.80.4`（SHA256 见 GitHub Release 资产与 `SHA256SUMS.txt`） 获取正式版包（SHA256 见 GitHub Release 资产页与仓库 `SHA256SUMS.txt`），解压新程序包后运行 `GalaxyKernelCore.exe`，选择游戏根并执行「一键安装/更新」。
- 0.70.1 已移除 bundled 组件包与 Java 分发；旧组件（FR/Hypernova/VramOptimizer）不会自动删除，可按需在组件工坊手动安装/更新；VramOptimizer 会选择与当前游戏版本兼容的官方发行版。
- 0.70.1 旧的 properties → JSON JAR 状态首次升级曾出现 `patch-jar` 失败并自动回滚（回滚后二次安装成功）；升级前备份、失败后重试即可；如失败请保留日志。
- 升级不会删除 `saves`、用户配置与已装组件；`Miko_Rouge.bat` 若被星核改写会保留备份；其他旧启动文件不读取、不改写。
- 0.80.2 起提供 Vulkan B（Mesa Zink，实验；0.80.4 保留）选择与游戏内 5 步引导：首次选择后保存进度并完全退出，再用星核启动器重启；本地 Mesa Zink 载荷不随包分发。
- 0.80.2 起配置键共 79 个（0.80.4 保留）：`opaquePresent=true`（Vulkan B 透明守卫，设 false 会重新半透明，仅诊断用）、`genirBatch=true`（FR 命令合批），位于 `mods/galaxy-kernel/config/galaxy-kernel.properties`，修改后需重启游戏。
- 0.80.2 起保留 FR 可选组件与配置（0.80.4 保留）：A/B 实测临时移除 `fr.jar` 明显更卡，不建议删除；组件工坊支持 GitHub 官方 Releases 手动下载或本地 zip 导入；已有组件不会被安装/修复自动移除。
- 自研 Vulkan B 署名与借鉴要求见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)；星核非官方项目，不包含游戏本体。

## 4. Java 运行时
- 0.70.1 选择顺序：`--java` → 星核配置 `javaPath` → 游戏 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH`。
- **0.80.2 起已提供（0.80.4 保留；本地离线/场景验收通过）**：本机 Java 自动发现与切换——后台扫描 `JAVA_HOME`/`PATH`/游戏 `jre`/注册表/常见安装目录/用户 toolchain 与 `.jdks` 等并缓存结果，显示版本/厂商/路径并去重；低于 17 给出低版本提示/标记不可用；主页显示当前 Java，可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`；失效时回退自动顺序；不下载、不安装 Java；C# 夹具 17/17、263/0 含相关用例；真机/用户环境/真实多 Java 未全证。

## 5. 可选组件（不进安装包）
- FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 均为可选、默认不勾选、不强制安装；星核不提供 `bundled/` 组件包。
- 仅在你于组件工坊手动勾选后，从 GitHub 官方 Releases 下载安装；失败不阻止游戏安装流程；组件运行时兼容性未实机验证。
- 0.80.2 起已提供（0.80.4 保留）VramOptimizer 按游戏版本匹配（过滤 draft/prerelease，无兼容版本时明确报错），并完成真实网络 Resolve **3/3**（`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36）；C# 夹具 17/17、263/0 含 VramVersionSelection 用例；真机/更多版本/网络条件未全证。

## 6. 卸载
- 通过游戏根内的卸载入口或控制台卸载界面操作；支持 `-DryRun` 预演与按项选择（是否移除引擎、组件、Mod 目录、恢复 JAR、清除用户配置等）。
- 默认保留用户配置、`saves` 与 `starcore-data` 备份；只有显式 `-PurgeUserConfig` 才清除用户配置。程序包目录（`PackageRoot`，例如独立解压的 `GalaxyKernel` 目录）默认保留，可在确认后手动删除。
- 0.80.2 起已包含（0.80.4 保留）卸载修复 S10（本地离线/场景验收通过）：`-RemoveFr` 移除 9 个 FR 活动文件（`fr.jar`、`fr-resource-cache-agent.jar`、`fr.version.txt`、`fr.exe`、`fr.bat`、`fr.noterminal.bat`、`fr.readme.txt`、`fr.vmparams`、`FR_SS.ico`；备份与 `fr-resource-cache` 保留，仅 `-PurgeUserConfig` 清缓存）；`-RemoveModFolder` 只删除 `mods/galaxy-kernel` 与 enabled id；`-RemoveEngine` 完整清理引擎/启动器/日志并在当前 `Miko_Rouge.bat` 为星核改写签名且存在备份时恢复最新 `Miko_Rouge.bat`（动作 `restore-miko-bat`、规则 `UNINSTALL-MIKO-BAT`，纳入事务与回滚）；无备份/签名不符/仅 `-RemoveModFolder` 不改动 bat；UI 恢复 JAR 联动与文案已更新。`Test-GalaxyEnv -SkipPwsh` 497/0、`FastVerify` 500/0 × 2、UI verify 35/35 通过；真机端到端未全证。
- 卸载前请关闭游戏与启动器；卸载后如原版游戏 JAR 被修改过，按卸载选项决定是否恢复备份（0.80.2 起 UI 已提供恢复 JAR 与引擎勾选的联动逻辑与文案（0.80.4 保留），并通过 UI verify 35/35 的 smoke/布局 dump 与截图；人工实机点击全流程未全证）。

- 0.80.2 历史验证：构建 exit 0 / `TESTS passed=313 failed=0`、C# 夹具 17/17 与 263/0、`Test-GalaxyEnv -SkipPwsh` 497/0、安装/启动器/卸载 15/15、UI 35/35、`FastVerify ps51 500/0 + pwsh7 500/0`（72.44s）、打包校验全部通过（历史）。0.80.4 当前验证：构建 exit 0 / `TESTS passed=321 failed=0`、`TEST_COMPILE 100`、C# 夹具 18/18 与 334/0（`UiMotionTests` 71/0、warnings=0）、`FastVerify ps51 500/0 + pwsh7 500/0`（65.32s）；详见 [TESTING.md](TESTING.md) §2；0.80.4 已发布并部署 D/A；用户实机复测待完成。

## 7. 校验与故障处理
- 下载后以 Release 资产页/SHA256SUMS 校验 SHA256；不要从非官方渠道下载。
- 安装失败/启动失败：保留 `starcore-data` 备份与日志，按 [TROUBLESHOOTING.md](TROUBLESHOOTING.md) 排查；找不到 Java 或版本过低见 [FAQ.md](FAQ.md)。

