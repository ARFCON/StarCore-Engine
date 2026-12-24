# 测试与验证（0.70.1）

> Stale: 2026-12-24 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页只记录 0.70.1 的本地可复现验证事实与未证边界；0.70.0 及更早历史见 [CHANGELOG.md](CHANGELOG.md) 与归档。

## 1. 构建与单测

- 命令（本地构建环境使用构建期 JDK，不进入产品逻辑）：`build.ps1 -JdkHome <构建期 JDK> -GameRoot <游戏根只读>`。
- 结果（2026-12-24 自动兼容修复最终构建）：`EXIT=0`；`FRFIX_CLASS_OK bytes=4006 sha256=CBE3FC017246FD3F1B8B246AE8C54D8D4FFE5C93264172A7E6220DBCC0C96C60`；`LAUNCHER_EXE_OK`（`GalaxyKernelLauncher.exe` SHA256 `7D60CE4A81FA98427E38683D0560FE76C79259BBC66648B1E93650B391B12C0A` / `GalaxyKernelLauncherSilent.exe` `3BA9FC4EF9875C2A526567CCAB10B75B836A95F9F63C4C235726C4C36FA0EBF7`）、`CORE_EXE_OK bytes=367104`（SHA256 `1C4C690DE94FE4C4D1BED52BD04EA2DC32FF566E69D222CB5607D96D67C958E8`）、`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`；agent smoke 与 `PATCH_DUMP_OK`、behavior/shadow 检查通过。
- 构建不依赖任何产品内置 Java；发行产物不包含 JDK/Java 运行时、不包含组件包。

## 2. 环境/安装/卸载离线夹具（Test-GalaxyEnv）

- 入口：`tools/acceptance/Test-GalaxyEnv.ps1`；夹具：`tools/acceptance/New-GalaxyEnvFixture.ps1`。
- 全量结果：**374 PASS / 0 FAIL**（含 pwsh7 段），输出 `TEST_GALAXY_ENV_OK`；新增 27 条自动兼容修复断言（frfix 13 + 字体 DDS 14），夹具支持 `-WithFrfix` / `-WithStaleFontDds`。
- 覆盖要点：DryRun 零写入与 JSON 契约；干净安装/幂等/备份恢复；缺 `enabled_mods.json` 与缺游戏根预检；失败回滚（早期/中期）；JAR 转换器与外部回滚；升级 properties 合并保留用户键/未知键；旧启动文件（`Miko_Simple.txt`、`Miko_Lite.txt`、`vmparams`、`fr.vmparams`）不被读取或改写；旧 `Miko_Rouge.bat` 备份并改写为调用启动器且重复运行不重复备份；卸载保留/清除用户配置；stale txn 崩溃恢复；只读/占用预检 exit 21 与 silent consent exit 22；`-Strict` 零写入；迁移规则 18 条（含 `DEP-LEGACY-MIKO-BAT`）；`Miko_Rouge.bat` 改写动作 schema；自定义 .bat 与 Mod 备份目录不动；`Apply-SelfUpdate` 失败回滚；包装器转发；`FirstRun`；JavaRuntime 解析与启动器 `--print-args`（真实 JRE17 与 Zulu25 只读实测；伪造 Java 11/21 验证拒绝与选择；`--java` 目录/文件）；VIC 修复（备份并删除 `AlcoholItemPlugin` 行，幂等）；Java 17+ 启动参数静态契约、4 个校验关闭标志顺序（`-noverify` → `-XX:+UnlockDiagnosticVMOptions` → `-XX:-BytecodeVerificationLocal` → `-XX:-BytecodeVerificationRemote`）与 `-Djava.util.Arrays.useLegacyMergeSort=true`；进程占用检测不把星核自身 exe 当作游戏进程；自动兼容修复（inject-frfix / repair-font-dds）的 dry-run/apply/回滚/幂等/Verify 与双故障夹具。
- 运行方式：`powershell -NoProfile -ExecutionPolicy Bypass -File tools/acceptance/Test-GalaxyEnv.ps1`。

## 3. 快速验证（Run-FastVerify）

- 入口：`tools/acceptance/Run-FastVerify.ps1 -Full -Shards 6`（默认 `MinPass=342`，实际 346 条/平台）。
- 结果（2026-12-24 自动兼容修复最终复跑，日志 `内部记录`）：**FASTVERIFY_OK**，`ps51=374/0`、`pwsh7=374/0`（合计 **748/0**），`totalWall=51.59s`（run `20261224-214005`）；夹具模板预建 6 个变体（base / MissingEnabled / Upgrade / Legacy / Frfix / StaleFontDds）。

## 4. 安装/启动器/卸载场景验收

- 入口：`tools/acceptance/Run-InstallerLauncherAcceptance.ps1`；结果：**15/15 PASS**（2026-12-24 最终构建，日志 `内部记录`；INPUT launcher `7D60CE4A…`、coreExe `1C4C690D…`）。
- 覆盖：PS5.1 与 pwsh7 下安装包装器；缺 enabled/无效游戏根预检且零写入；旧版 `Miko_Rouge.bat` 备份改写且旧启动文件保留；重复安装 `ENV_NOOP`；中文/空格路径下安装与启动器 `--print-args`（fake17、参数含 4 个校验关闭标志、`useLegacyMergeSort` 与 14 条 `--add-opens`、无旧启动文件）；Java 11 被拒；无游戏根失败；嵌套目录自动定位游戏根；卸载 DryRun 零写入、选择性卸载保留用户配置、用户文件与旧 JDK 目录不被触碰；无组件包/无内置组件安装/仅保留官方最新版提示。

## 5. 文档与格式

- 文档门禁：`node <docs-maintenance> --root <project> --check` 结果 `docs=40|missingStale=0|older90=0|unregistered=0`。
- 本地打包（`New-ReleasePackage.ps1 -Version 0.70.1 -OutDir <本地发布根> -ReportDir 内部记录`）：`RP|PACKAGE_OK version=0.70.1 sourceVersion=0.70.1 mainEntries=82 modEntries=14`，退出码 0；`final.zip` 82 条目、`mod.zip` 14 条目；无 `bundled/` 组件包、无 Java/JDK 归档、无旧 Mikohime/JDK28 条目；公开文档白名单匹配、卫生/路径扫描通过。具体字节与 SHA256 见本地 `package-report.md`/`package-report.json`、C 发布根 `SHA256SUMS.txt` 与 `内部记录`。
- PowerShell Parser（PS5.1）对运行脚本与测试脚本 0 错误。

## 6. 本地部署验证（2026-12-23）

- 部署前备份 `_archive\backup-pre-0.70.1-20261223-231957`（live mod/配置/旧文件/exe、核心管理器包 386 文件、0.70.0 本地发布包与 README/SHA、JAR 原文件与状态，必需项 13/13 校验存在；备份清单 BACKUP-MANIFEST.txt）。
- 安装结果：`Configure-GalaxyEnv.ps1 -Mode Auto` 从 0.62.0 升级到 0.70.1，`ENV_OK actions=5`；第二次运行 `ENV_NOOP`；dry-run 在修复配置后 exit 3（actions=[]、PATCH-JAR ALREADY_PATCHED）。
- 产物校验：`mods/galaxy-kernel/engine-version.txt`=0.70.1、`mod_info.json` version=0.70.1；核心管理器包 81 文件且无 `bundled/`；live 根 `GalaxyKernelCore.exe`/`GalaxyKernelLauncher.exe`/`GalaxyKernelLauncherSilent.exe` 与包内 exe SHA256 一致。
- JAR：`starfarer_obf.jar` SHA256 `A03A2EBBE642408C54932F1E9FABEF84BDD2830B9C450E062B58A66A7AE90452`；状态 JSON `engineVersion=0.70.1` 且 `jarSha256` 与 JAR 哈希一致；原始备份 `starfarer_obf.jar.galaxy-kernel.bak` 存在（原始 SHA256 `3B8B6A7A…`）。首次安装因旧 properties 状态被转换器拒绝并自动回滚（`ENV_ROLLBACK_OK`），回滚恢复原始 JAR 与旧版本后第二次安装成功。
- 旧启动文件：`Miko_Rouge.bat` 备份为 `Miko_Rouge.bat.bak-galaxykernel-20261223-232139-fd445b` 并改写为调用 `GalaxyKernelLauncher.exe`；重复安装后备份数仍 1；`Miko_Simple.txt`、`Miko_Info.txt`、`vmparams`、`Launch_Silently.bat` 与 `mods/enabled_mods.json` 的 SHA256 与备份前一致。
- 配置与组件：live 配置为 0.70.1 默认（7 个退休键已无、`parallelMetrics=false`、`fleetCacheMetrics=false`、`patch.campaign-market-fastpath=false`、`patch.campaign-memory-empty-guard=false`、`patch.fighter-ai-target-wing-fastpath=true`、`safeMode=false`），并写入 `memoryMinMb=10240`、`memoryMaxMb=10240`（来自旧 `Miko_Simple.txt` 的 `-Xms10240m/-Xmx10240m`）；`mods/VramOptimizer`、`mods/hypernova_infinite_engine`、`mikohime`、`fr-resource-cache` 存在且未被删除/改写；无 `.new`、无残留 `.galaxy-kernel-tmp`。
- 启动器只读验证：launchfix 最终构建 `GalaxyKernelLauncher.exe --print-args` 选择游戏根 `jre\bin\java.exe`（17.0.10），输出 **38 个启动参数**、4 个 agents、`-Xms10240m -Xmx10240m`；D 新装（无 FR 组件，2 个 agents）输出 **36 个启动参数**、`heapMb=8192-12288`。
- 发布区：本地发布根放入 0.70.1 两件套（final 82 条目、mod 14 条目，无 bundled、无 Java 归档）、新 README 与 SHA256SUMS；0.70.0 本地发布包、README、SHA 已归档到备份目录；0.70.1 已发布 GitHub Release v0.70.1（tag v0.70.1，final/mod 资产与本地一致）。
- 控制台状态兼容修复后重新构建 `build.ps1 EXIT=0`、`TESTS passed=224 failed=0`、`CORE_EXE_OK bytes=360960`；重新打包校验与最终字节/SHA 见本地打包报告。
- 过程记录：部署校验中旧版 `GalaxyKernelLauncher.exe --print-args` 不被旧版识别而短暂启动一次游戏启动器界面后自行退出；未进入存档/战斗，`saves` 无新写入，旧文件哈希未变；随后已同步新版启动器并用新版只读验证。
- launchfix / D 新装修复（2026-12-23 晚）：D 新装 0.98a-RC8 启动失败原因为 0.70.1 启动器初版漏掉原版 `-noverify -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationLocal -XX:-BytecodeVerificationRemote`（`StarfarerLauncher` 报 `ClassFormatError: Illegal method name "new.super"`）以及 `-Djava.util.Arrays.useLegacyMergeSort=true`（`GLLauncher.createUI → DisplayManager.detectResolutions` 报 `IllegalArgumentException: Comparison method violates its general contract!`）；补齐后 `build7` EXIT=0、TESTS 224/0、`TEST_COMPILE_OK sources=76`；FastVerify ps51 346/0 + pwsh7 346/0 = 692/0；JVM 参数在 JDK 17.0.13 与 Zulu25 25.0.5.1 上通过 `java -version` 实测接受；D 的真实游戏 JRE 17.0.10 用新启动器实机启动到 Starsector 启动器主界面（窗口标题 `Starsector 0.98a-RC8`，日志 23:42:39 更新，纹理加载无 ERROR/异常；14s 后结束进程，未进入存档/战斗，残留进程 0）。
- D `vmparams` 修复：备份 `<D 游戏根>\vmparams.bak-galaxykernel-20261223-234029`（3,381 B，SHA256 `C989CA2B…`，首行 `-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar`）；按 D `<D 游戏根>\starsector-core\starsector.bat` 首行把 `..\jre\bin\java.exe` 替换为 `java.exe` 写回单行原版内容（3,305 B，SHA256 `A4B19CDF8EBAF3C020C162050F7134F60254DED9DA9018D5FF79DDE684500E01`，CRLF 1 行，无 `-javaagent`、含 4 个校验关闭标志、`useLegacyMergeSort`、`-Xmx2048m -Xms2048m -Xss4m`）；该文件供原版 `starsector.exe` 使用，星核启动器不读取。
- launchfix 重新打包与 C/D 重部署（含 C 根 exe/包/发布区与 D 的 `A` 包/启动器；保留 C/D 用户配置）的最终哈希与校验见 `内部记录`。

## 7. 未证边界（禁止写成通过）

- 已实机启动到 Starsector 启动器主界面并关闭（未进入存档/战斗）；未实机进入游戏/读档，未实机验证真实 GPU/帧时/GC/CPU 占用/92 Mod/旧存档/800 生涯战斗/4K 截图。
- 真实安装器/卸载/自更新端到端、真实整包 HTTPS 下载、真实 TTY 交互 consent、WinForms 全页人工点击未验；本次修复的 `ButtonRowTo` 崩溃仅通过源码修复与编译验证，未做人工点击复现。
- 进程占用修复通过离线夹具中的星核同名伪造进程与源码静态断言验证；未在真实运行的游戏与星核进程并发下实测。
- VIC 修复的单元/夹具验证使用合成 `special_items.csv`；未在真实游戏存档/Mod 环境中端到端运行 VIC。
- 启动器 Java 解析使用真实 JRE17/Zulu25 做 `--print-args`；校验关闭与 `useLegacyMergeSort` 参数在真实游戏 JRE 17.0.10 上以 D 启动到启动器主界面验证，未进入游戏/读档；Zulu25 仅以 `java -version` 验证参数接受。
- 本地打包产物校验结果见本地发布报告；打包不代表实机验收通过。
## 7. 自动兼容修复（2026-12-24，版本仍 0.70.1）

- 背景与根因：D 的 LunaLib 2.0.5 `LunaSettingsLoader` 引用 `frfix/CsvFix`，但 `starfarer_obf.jar` 缺类，导致 LunaLib CSV 加载失败并伴随 CjyToyBox 设置缺失 NPE；Hypernova `fontHd` 把字体 PNG 转成 HD 后，`mods/DDSCache` 字体元数据/旧 DDS 尺寸与源 PNG 不一致（D 12 条，C 首次启动后 11 条），仅删除 DDS 会触发 `java.exe c0000005`。
- 实现：新增 `src/frfix/CsvFix.java`（4006 B）及构建复制 `scripts/lib/frfix/CsvFix.class`；环境 Plan/Apply/Transforms/Verify 新增 `inject-frfix` 与 `repair-font-dds`（备份 + journal + 回滚 + 幂等）；`shared/CompatHealth.cs` 只读检测供 `GalaxyKernelCore --dump-ui` 的 `FEATURE 兼容修复` 与启动器 `COMPAT_OK`/`COMPAT_WARN` 使用；不改原版 `LunaLib.jar`。
- 夹具：`New-GalaxyEnvFixture.ps1` 新增 `-WithFrfix` / `-WithStaleFontDds`；`Test-GalaxyEnv` 374/0、FastVerify 748/0、安装验收 15/15（命令与日志见上）。
- D 故障重放（真实游戏根）：先恢复故障态（核心 jar/state + 12 条字体 DDS/元数据，备份当前健康态），`Configure-GalaxyEnv.ps1 -Mode Repair` dry-run exit=2 且列出 `inject-frfix,repair-font-dds`；apply exit=0（备份 `starcore-data/backups/20261224-213509-1eada9-compat`）；校验 `frfix/CsvFix.class` 条目 SHA256 与资产一致、state `jarSha256` 与 jar 一致（最终 jar SHA256 `B9069A45…`）；字体元数据 stale 0、12 个过期 DDS 已备份；二次 dry-run exit=3（空动作）。
- C 自动修复：C 更新后首次启动 Hypernova `fontHd` 首次转 HD 字体，`mods/DDSCache` 出现 11 条过期字体条目；运行 `Configure-GalaxyEnv.ps1 -Mode Repair` 自动清理（备份 `starcore-data/backups/20261224-214801-5d6dd2-compat`），之后 stale=0、dry-run exit=3；用户确认 C 可正常进入游戏（未再截图验证文字）。
- 状态/提醒：健康 C/D `--dump-ui` 输出 `REPORT features=27 components=4 todos=0`、`FEATURE 兼容修复 = 正常`；`galaxy-launcher.log` 写 `COMPAT_OK`；双故障夹具运行启动器写 3 条 `COMPAT_WARN`（缺 frfix / 过期字体缓存 3 条 / 允许继续启动）并继续给出 `JAVA_VERSION`/`LAUNCH_SPEC`/`LAUNCH_ARGS_COUNT=34`，不阻止启动、不改文件。
- 实机：D 启动到 Starsector 主菜单并截图（`内部记录`，中文显示正常），进程存活至检查结束；`starsector.log`/`.log.1` 无 `Could not find mod CjyToyBox` / `CTBModPlugin.updateLunaSettings` 匹配；2026-12-24 20:53:35 后无新 `java.exe c0000005`；测试进程清理后 java/javaw/launcher 计数 0；C 启动器阶段非缓存存档哈希未变（仅 Hypernova 在 `saves/hypernova` 写缓存）。
- 本地部署：stamp `20261224-213444`（及本最终包重新部署）C 原地更新保留原有 `GalaxyKernel\package` 旧布局，D 更新其 `A` 包根；部署前后 11 个保留项（C/D config、Mod 配置、vmparams、saves 等）哈希一致；备份见 C `_archive\package-*`、`_archive\mod-galaxy-kernel-*`、`_archive\c-game-exes-*`，D `starcore-data\backups\A-*`、`mod-galaxy-kernel-*` 及 `frfix-20261224`、`pre-tool-replay-*`。
- 未证边界：C/D 未进入存档/战斗/完整游戏流程；真实安装器 GUI 全页点击、卸载/自更新端到端、真实组件联网下载未在本轮复跑；DD 完全未动，待用户用发布压缩包自测；后续已发布 GitHub Release v0.70.1。
