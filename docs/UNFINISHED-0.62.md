# 0.62 未完成 / 已部署状态 / 验证缺口

> Stale: 2026-12-21 已复核 ｜ 0.62.0 已本地部署（live/package，15 项校验 PASS）；已发布 GitHub v0.62.0、未实机启动游戏；最终大小/SHA256 以 本地验证记录 与 `SHA256SUMS.txt` 为准（维护者 最终重打后写入，文档不写死）。
> 单一源入口：[INDEX.md](../INDEX.md)

## 0.62.0 本地部署与最终验证（维护者 实测）

- **部署**：`游戏安装目录` live 与 `发布区 GalaxyKernel 包目录` 已更新到 **0.62.0**（**15 项校验 PASS**）：live 版本=0.62.0、`mod_info=0.62.0`、JAR state `profile=all`/哈希 `F78AD4228E2CA6F9CBFBC1C352CA56C81AED39436BF632097C216F3053A65425`、backup `.bak` 存在、`-Xms10240m/-Xmx10240m` 保留、用户 72 键配置合并保留、`enabled_mods` 含 `galaxy_kernel`、无 `.new`、package 自带 bundled 13 文件保留；备份 `发布区归档目录/backup-pre-0.62.0-20261221-231641`；部署脚本 本地验证记录；部署中两次自动回滚恢复 0.61.5、第三次修复后 PASS——回滚路径实测生效。
- **包位置/目录**：`发布区/StarCore-Engine-v0.62.0-final.zip`、`-mod.zip`、`-bundled.7z` 直接在 `发布区` 根目录（先按批次包部署；维护者 最终重打后写 本地验证记录 与 `SHA256SUMS.txt`）；`Reference`→`_archive\reference\CombatTurbo-0.9.3`；`StarCore-Engine` 0.61.5 快照→`_archive\StarCore-Engine-0.61.5`；根目录只保留 `Starsector`、`GalaxyKernel`、`_archive`、`README.md`、三个 0.62.0 发布包；旧 0.61.4 包、`package\PACKAGE-README`、`package\build` 已清；`_archive\backup-pre-0.60...` 1.77GB 保留可手删；`发布区 README.md` 为唯一目录入口并指向 INDEX.md。GitHub 最新发布为 v0.62.0（tag v0.62.0 / commit aeed73a）（`v0.61.5`/commit `890b4fa`）；**已发布 GitHub v0.62.0、未实机启动游戏**。
- **构建（build-final7）**：`BUILD_EXIT=0`：MAIN_COMPILE_OK sources=159、LAUNCHER_EXE_OK、CORE_EXE_OK **bytes=364032**、TESTS 151/151 PASS、TEST_COMPILE_OK sources=61、5 项 agent smoke PASS、PATCH_DUMP_OK；UI smoke 带/无连接器 exit 0；单实例/任务栏通过；真实 JDK28 `--check-argfile` exit 0、ARG_SANITIZED removed=4。
- **JDK28 强化**：净化器全量候选实测，Unknown/Unrecognized/Improperly/非-XX 逐轮移除、GC 冲突保最后、旧 Java 8/17/28 探测、有序签名缓存、`ValidateJvmArguments`；launcher 启动前扫描 `Miko_*/vmparams/fr.vmparams` 安全预检与中文拒绝；真实 JDK28 测试 `iu/aggressive/adaptive/compact/bogus` 移除、`satb/passive` 保留，legacy removed=11、非-XX removed=10、GC 冲突 removed=2、Miko removed=0、vmparams removed=8；综合 **184 PASS / 0 FAIL**（净化器 39/解压 33/启动器 27/旧回归 62）；`Run-Jdk28Hardening.ps1 -IncludeInstaller` failures=0（H1–H8、I1–I3、旧回归 20/20）。
- **最坏安装模拟/打包**：**33/33 PASS、GAP 0、FAIL 0**（33 场景 + 33 before/after manifest：fresh/升级/幂等/DryRun/缺 `enabled_mods`/缺 Miko+vmparams/JAR 占用/备份缺失/agent 占用/备份 hash 坏/converter restore+patch 失败/恢复等）；`verify-packaging` **87/87 PASS**（main=88/mod=13/bundled=13 条）；Parser PS5.1/PS7 0 错；修复安装器安全事务（配置合并、预检、失败回滚、`.new` 超时、旧 JDK 备份恢复、DryRun 保持 JDK 夹具行为）。
- **perf 遗留闭环**：MemoryAdvisor 公式化（8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调；MemoryAdvisorHarness 51/51、CoreCpu 33/33、LauncherCpu 28/28、2560 组合法）；SystemInfoService 重复 CPU 文案与 CPU 状态判定已修；**内存硬上限已取消**（推荐上限约 12G；修改不设硬上限，超过 12G 仅提示，写入前 ConsoleDialog 确认——取消不写、确认写入并 `log.Warn`；界面范围放大到 int MB 安全值、≥512MB 保留、无 128G 上限）。
- **星核链路面板/按键/组件**：连接器 TopMost 常驻、原生拖动/缩放、星芒球折叠、记忆位置/大小/折叠（`uplink-state.txt` v=2）；按键 220 绑定键=110 动作、genir 125/125；动态内存/组件/目录/系统兼容 harness 通过。

## 待验证缺口（未证）

- [ ] 未实机启动游戏；92 Mod、旧存档、战斗实机 A/B 未测。
- [ ] UAC 管理员启动确认/取消未实际授权执行。
- [ ] 真实游戏闪退/OOM 未触发（仅合成崩溃缓存与真实 bundled 7z 夹具验证读取/解压路径）；自更新 0.61.5→0.62.0 真实大包下载/覆盖未端到端。
- [ ] GPU 渲染优化（合批/精灵/火焰/VramOptimizer）未在真实 GPU 游戏内做帧率 A/B；只读驱动版本已显示。
- [ ] 同屏其它应用全屏/最大化暂停自动动效、UI 全页人工截图、折叠/复制日志内容未逐项记录。
- [x] 本地 0.62.0 部署（15 项校验 PASS、回滚路径实测生效）、目录整理、文档/README/索引/记忆最终回填完成；最终包重打与 `SHA256SUMS.txt` 由 维护者 写入（文档不写死 hash）。

## 历史任务状态

| 任务树 | 状态 | 说明 |
|---|---|---|
| 0.62 加固、文档核验与本地更新 | 完成 | 文档核验/单一源/最终回填与本地更新 |
| 0.62 控制台与保底加固 | 完成（本地部署） | 0.62.0 live/package 已部署；已发布 GitHub v0.62.0 |
| 0.61 全栈性能重写 | 未完成（历史） | 实机回归/92 Mod/旧存档/截图等价未验 |
| 0.61 收尾优化与回归准备 | 未完成（历史） | 保留历史备注 |
| 0.60 精确并行 | 未完成（历史） | 0.61 已取代 |

## 0.62 新增文件索引（详见 [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md)）

- 核心/服务：`core/GameRootLocator.cs`、`core/BundledArchiveService.cs`、`core/CpuAutoTune.cs`、`core/DisplayCapabilities.cs`、`core/RuntimeReportService.cs`、`core/SystemInfoService.cs`、`shared/MemoryAdvisor.cs`、`shared/StarCoreAlert.cs`、`shared/CrashCache.cs`。
- 控制台/UI：`core/UI/ConsoleDialog.cs`、`ConsoleUplinkPanel.cs`、`ConsoleUplinkWindow.cs`、`CableOverlay.cs`、`UiMotion.cs`、`UiFrameClock.cs`、`UiSettings.cs`、`ConsoleFolderDialog.cs`、`ConsoleKeybindEditor.cs`、`ConsoleCheckBox.cs`、`ConsoleShell.Keybinds.cs`。
- 游戏/发布：`core/Game/KeybindChineseNames.cs`、`core/Game/KeyCodeMap.cs`、`scripts/New-ReleasePackage.ps1`（已含 INDEX.md + docs/**，除 `本地验证记录`；生成 README 顶行链 INDEX）。
- 历史归档：[archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)、[archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md)。