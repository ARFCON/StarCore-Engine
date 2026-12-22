# 已知限制与坑（0.70.0 两件套发布版 / 0.62.0 基线 / 历史规则）

> Stale: 2026-12-23 已复核 ｜ 当前状态/最终 hash 口径见 [INDEX.md](../INDEX.md) 与发布记录；验证/契约/未完成见 [TESTING.md](TESTING.md)、[DESIGN-0.63.md](DESIGN-0.63.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)。
> 单一源入口：[INDEX.md](../INDEX.md)

## 0.70.0 当前状态与限制（两件套发布版；本地 live 保持 0.62.0 未部署；启动验证由用户最后自做，我方未实机启动）

- **状态**：0.70.0 两件套发布版；公开包 = `final.zip`（内嵌 FR/FRRC/Hypernova/VramOptimizer 组件 15 文件）+ `mod.zip`，不再有 `bundled.7z`；JDK25 首次安装在线下载；版本号统一到 0.70.0（`mod_info.json`、`config/engine-version.txt`）；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live/package 保持 0.62.0 未部署。
- **启动/实机口径（必须遵守）**：**启动验证由用户最后自做；我方未实机启动**。未跑完整游戏启动/读档/92 Mod/旧存档/战斗/GPU 帧时/GC/4K/截图/独立副本 A/B；未跑真实安装器/卸载/自更新端到端、旧存档 XML 深度回归、WinForms 全页实点；W1-2 硬化 259 PASS/0 FAIL 为本地套件结果（旧 184 基线已被取代），W1-4 Shenandoah 仅真实 JVM `@argfile` + launcher `--check-argfile`，均未启动游戏。
- **W1 JDK25 / JDK28 残留**：真实 Zulu25 本地实测 strict CFLH=true、XML 深度 300、`Miko_Simple`/`fr.vmparams` 可净化/解析；**W1-2 硬化 259 PASS/0 FAIL**（12 组、RUN_EXIT=0；非安装器 186 = 旧 184 + real-jdk25 1 + live-readonly 1；parser 16、full-compile 2、live-readonly 1）；**W1-4** 真实 Zulu25 接受用户 `-XX:+UseShenandoahGC -Xms512m -Xmx1024m` @argfile（exit 0、25.0.5.1）；`ShenandoahGCMode=iu/aggressive/adaptive/compact/bogus` 被拒绝、`satb/passive` 合法；净化器 removed=2 保留用户 GC/堆；launcher `--check-argfile` exit 0 `ARG_OK`、`PROFILE_ARGS jdk25-v1 keptUser=5 addedDefaults=22 heapMb=1024 heapSource=user gcSource=user`。**JDK28 审计**：非备份残留 52 文件/170 行，**生产版本判断 0**（迁移规则 7/18、旧归档清理/打包卫生 2/8、夹具/审计工具 5/19、历史文档/注释 36/123、生成运行产物 2/2；备份 220 不计）；`runtime/generated/Start-Galaxy{Aggressive,Shadow}.bat` 仍指 jdk-28+13、`tools/audit/` 部分默认路径仍含 jdk-28+13（不在公开包，尚未清理/重生成）；历史文档/注释中的 jdk-28 仅历史/迁移说明。**`CompilerDirectivesFile` 探针缺陷已修复**：`shared/JvmArgumentSanitizer.cs` 的 `FileOptions` 已加入 `CompilerDirectivesFile`（探针跳过该相对路径文件）；修复后维护者最终复跑通过（EXIT=0、failures=0）；此前 W1-2 259/0 以 cwd 适配夹具运行，未掩盖早期问题；真实游戏启动仍由用户最后自做。
- **CT 0.9.5 边界**：近全量源码并入（92/93 源 + 1 adapter = 93/93 覆盖；CFR/Vine 回退 0）；**仅 shaded ASM 9.9.1（143 类）保留 vendor 二进制（BSD-3 许可保留）**；Vineflower 24 个文件做人工类型/泛型/局部修正，已编译+测试但未逐类证明字节码语义等价；上游源码仓库/commit 未取得。Zulu 25 下 CT 19 类 `SKIPPED_STRUCTURAL` 完整清单/损失、35 项补丁实际生效数、Wave4 `required_ok=16/16` 实机认证未证（`required_ok=16/16` 仅 `Ct095GuardTest` seam 单测）；20 个安全类 smoke 的 `SKIPPED_STRUCTURAL=0` 不代表完整启动；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑。`CampaignFleet` 在无 agent 的 Zulu 25 上也会因点号方法名 `class.String` 抛 ClassFormatError（已记录，不归因于补丁，smoke 排除）。
- **组件/打包**：0.70.0 两件套（公开 `final.zip` 内嵌 `bundled/` 15 文件：FR 1.0.10 + FRRC 0.6.1、Hypernova 1.9.11、VramOptimizer 1.0.51、manifest 5 条目、NOTICE、LICENSES 10；**不含 `jdk25.zip`、无 `bundled.7z`**；`mod.zip` 14 条目）。JDK25 25.0.5.1 首次安装在线下载（env-manifest 2 URL、upstreamSha256 `01C1C4CF…20845E`；Azul HEAD 200/230,212,748B、Adoptium 302→GitHub）；离线夹具 Plan `ensure-jdk=online(2 URL)` + 3 组件、Apply（`file://` 原始 zulu zip、`-SkipJarPatch`）EXIT=0 actions=15、`jdk-25/java.exe` 25.0.5.1、`fr.jar`/`fr.exe`/`FR_SS.ico`/`fr.noterminal.bat`、Hypernova/VramOptimizer markers 落地、`jdk-28+13` 迁移均通过；修复 Verify FR 附加文件白名单与 BundledArchiveService 内嵌组件短路；C# 新 `GalaxyKernelCore.exe` SHA256 `2324fa2831491072d956bb1c87343e432c7a448e475ffb845f5636d9b331f17d`（以最终构建为准）；**真实整包 HTTPS 下载未跑**；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）。Mikohime 已移除（0.62 已发布 `bundled.7z` 仍含 `mikohime.zip` 的 NOASSERTION 风险未处置；旧包不重分发/不擅自下架）；**FRRC 0.6.1 + FR 1.0.10/JDK25 组合运行时兼容未验**；FRRC agent 行需在 `-javaagent:fr.jar` 之前（仅打包未改 launcher/core，顺序风险未验）；`fr-resource-cache/resources.pack` 0B 根因未证；Hypernova 1.9.11 `textures.lazy.enabled` 默认 false 且未在游戏内实测；FR/HN 旧兼容附加文件非上游 v1.0.10 内容。
- **W3 免烘焙**：仅设计（BATCH-063-BAKING）；R1 零烘焙/资源包/缓存 hook、BC7 可选默认关、G0/B00–B07 实测均未做；**收益不承诺**；所有收益数字为第三方自述/他人基准，我方 0 次复跑。
- **W4 探针/合批**：诊断默认关、5 个退役键删除、`--safe-mode` 13 项、`hotspotProbe` 行为/诊断拆分、`frameBatch=false` 真关等已实现并离线测试；**实机 on/off A/B、帧时/崩溃回归未跑**；WinForms 安全模式仅 csc 编译未 GUI 实点；RuntimeReportService 退役行未运行态截图核对；`allowRetiredExperimental` 仅从启动 argfile 剥离（CT 配置未写该键）；`frameBatch=false` 时 `AggressiveMarketBatch.preAdvanceEntitiesAuto` 仍可能走 `CommodityBatch` 旧直通路径（未全链路跑）。
- **W6**：C4 已补全（B7：**55/55**，T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45 项计划全覆；在最新 224/0 内；最新 Zulu25 全量构建 EXIT=0、TEST_COMPILE_OK sources=76）；**C1–C3 已实现**（w6b + B1–B7：离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；基线 PS5.1 145.8s / pwsh7 ≥190s；B2–B7 已完成）、6 模块 408/464/89/405/141/358 行、26 条清理/迁移规则（20 执行型+4 映射+2 只报告）、`-Strict`/`--strict`、`-Consent/-Confirm`、退出码 0/2/3/10/11/12/20/21/22、stale txn 恢复、`-AfterSelfUpdate` 自更新联动、在线 JDK `file://` 夹具、FirstRun 同步闭环含 patch-jar、动作 before/after/diff/不变量、只读启动链告警+vmparams 去重；C# 编译 0 错 0 警；ProfileHarness failures=0；用户配置/游戏参数逐键逐字节保留；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除；托管 agent 统一顺序 galaxy→hypernova→fr-resource-cache→fr；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；**未实机、真实安装器/真实自更新端到端未跑**）。**W6 残余未证**：真实游戏新 agent 顺序（FR/Hypernova/CT）、WinForms GUI/ComponentManager 运行时 GUI 安装、真实 http(s) 在线 JDK 下载/重试/代理/超时、真实 TTY 交互 consent（仅 `-TestConsentAnswer` 模拟；Silent/无 TTY 已测）、`Apply-SelfUpdate` 真实包替换/重启、`-PurgeUserConfig` 后手工恢复、C1–C3 原设计分母 19/8/16 与 26 条规则/夹具逐项映射复核、独立副本实机 A/B；C4 真实游戏 E2E/T9 实机热路径未跑；JDK17 未单独复跑 B7；详见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5。
- **W7 全面优化推迟**：按用户 2026-12-23 指令推迟到 0.70.0 之后；W7 代码审计 P0/P1/P2 优化项未全部实施；发布卫生/两件套打包脚本调整已完成：`New-ReleasePackage.ps1` dry-run **99/99 PASS**（dry-run final.zip 98 条目/66,464,189 B 仅参考，非最终包尺寸/哈希；最终以发布记录与 `SHA256SUMS.txt` 为准）。
- **公开文档/发布**：公开文档已按发布口径去敏；仅公开子集随包，历史/非公开资料不随公开包；公开文档子集见 [README.md](README.md)；0.70.0 两件套发布版；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署；最终全量构建/版本一致性复核与两件套后全量快速验证已通过（见发布记录）。

## 0.62.0 历史状态与限制（本地已部署；已发布 GitHub v0.62.0、未实机）

- **状态**：版本 0.62.0 已本地部署——`游戏安装目录` live 与 `发布区 GalaxyKernel 包目录` 已更新到 0.62.0（15 项校验 PASS；备份 `发布区归档目录/backup-pre-0.62.0-20261221-231641`；回滚路径实测生效）；**已发布 GitHub v0.62.0（最新发布=0.61.5）、未实机启动游戏**。最终大小/SHA256 以 `发布记录` 与 `SHA256SUMS.txt` 为准（维护者 最终重打后写入，本页不写死）。CORE_EXE=364,032 B。三个 0.62.0 包位于 `发布区` 根目录；目录整理见 [UNFINISHED-0.62.md](UNFINISHED-0.62.md)。
- **口径纠正（必须遵守）**：① 默认显示器最高刷新率=**控制台程序自己的刷新率上限**（`UiFrameClock`/`UiSettings`，30–500Hz，默认 `DisplayCapabilities` 最高刷新率），**不是游戏 FPS**；游戏 `ScreenValues.Fps` 默认仍 360；同屏其它应用全屏/最大化只暂停自动动效，程序刷新率与游戏 FPS 均不变。② 内存推荐动态计算（8G 够用/推荐上限约 12G；8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调）；**修改不设硬上限**（无 12G 硬上限、无 128G 上限），超过 12G 仅弹确认/警告提示，不阻止写入——写入前 `ConsoleDialog` 确认，取消则不写、确认则写并 `log.Warn`；界面数值范围已放大（int MB 安全值内），≥512MB 保留；UI 默认 G、圆形单位按钮 G→MB→KB→G；内存不足退出时启动器弹窗提示；高级页「采用推荐内存并应用」。
- **0.62 已测/未证**：已测——build-final7 BUILD_EXIT=0（sources=159、CORE_EXE=364032、151 PASS、TEST 61、5 项 agent smoke、PATCH_DUMP_OK）、真实 JDK28 removed=4、UI smoke 带/无连接器 exit 0、单实例/任务栏；本地部署 15 项校验 PASS 且回滚路径实测生效；JDK28 强化 184 PASS/0 FAIL（Run-Jdk28Hardening -IncludeInstaller failures=0）；最坏安装模拟 33/33 PASS（GAP 0/FAIL 0）、verify-packaging 87/87 PASS（main=88/mod=13/bundled=13）、Parser PS5.1/PS7 0 错；连接器/按键 220 键=110 动作+genir 125/125/动态内存（MemoryAdvisorHarness 51/51、CoreCpu 33/33、LauncherCpu 28/28、2560 组合法）/组件/目录/SystemInfoService 只读 harness；SystemInfoService 重复 CPU 文案与 CPU 状态判定已修。**未证/待补**：未实机启动游戏/92 Mod/旧存档/战斗 A/B；UAC 未实际授权；真实闪退/OOM 未触发（合成崩溃缓存）；自更新 0.61.5→0.62.0 真实大包未端到端；GPU 渲染优化无游戏内 A/B；同屏全屏暂停动效、全页人工截图、折叠/复制日志未逐项记录。
- **0.61.5 遗留未证（仍有效）**：D7 目标（FPS/1% low≥2x、CPU 有效利用率≥50%）未达/未验；实机 FPS/GC、P3 截图等价、92 Mod、旧存档、800 生涯战斗、4K、P5 未做；Launcher 闪退弹窗未实机触发；真实 141MB 更新下载因网络未端到端；Mikohime `NOASSERTION` 未解决；`GalaxyKernelModPlugin` 反射失败回退仍按 logical-2（仅显示兜底，未对齐 logical-1）。

## 0.61.5 GitHub 历史发布（当时 GitHub 为 0.61.5；本地 live 已升级 0.62.0）

- **0.61.5 发布时 live（历史；当前本地 live 已是 0.62.0）**：core=`4E3D72907165473DB1B2CE610F772DDABE00B2BF0FBBB452CA44CF27B0990EEA` / agent=`F7496A3D4B0BD5516E9D8FA29FAD39A8179BFCDB27ED7B644C514DFCA728DA67` / launcher=`A61C222F13A9A6A86F9FA1143BF84C9C3511CF352BA6E1A204A6AD83B32EB601`；mod_info=`0.61.5`；备份 `package-0.61-live-158x`；测试 **151 PASS / TEST 61 / UI smoke 0 / preflight 12 PASS**。
- **GitHub 发布**：latest=`v0.61.5`；public commit=`890b4fa`；tag=`v0.61.5`；旧 `v0.61.4` 已删除；Release 正文/README 含默认激进并行与闪退弹窗说明。final zip=`148204563 bytes` SHA256=`577074D6600562BB8BA61283DC6EBED94C645AC780CF2EEEA471F67F7CD6327E`；mod zip=`1392193 bytes` SHA256=`A104946A506D45068B9C2670BCDB5F1FA9635C1292CC29F48EA4649ECBF12C16`。
- **默认激进并行**：`aggressiveCampaignParallel=true`（0.61.5 默认：`GameConfig`/模板 config/`AggressiveFleetBatch.enabled()`；安装器旧配置迁移 true；UI「激进并行（实验）」可取消勾选）；异常阶段自动回退并弹窗，错误写 `starsector-core/aggressive-errors.log`。
- **Launcher 闪退弹窗**：游戏 `exit != 0` 时 `MessageBoxW` 置顶弹窗（`MB_ICONERROR|MB_TOPMOST|MB_SETFOREGROUND`），显示 exit code、`starsector.log`、`aggressive-errors.log` 路径；**未实机触发验证**（需游戏异常退出）。
- **总览「更新软件」**：`EngineUpdater` 读取 GitHub Release 最新 final.zip；GitHub 直连 + 8 个国内镜像并行 4MB Range 测速（ZIP 魔数、9s 超时）选最快源；最多 6 线程 Range 分块下载、失败切源、大小/SHA256/ZIP 校验；解压后 `scripts/Apply-SelfUpdate.ps1` 旧控制台退出后更新并重启。本地 Range fixture 与 Apply-SelfUpdate fixture 通过；**真实 141MB 下载因当前环境直连慢/镜像 DNS 受限未端到端完成（验证缺口）**。
- **已部署（0.61.5）**：FrameBatch People/Economy（Commodity+Market）/Faction/Entity/Fleet；EveryFrameScript 并行保持关闭（`aggressiveScriptParallel=false`）；`mergeMarketPhases=false`（FrameBatch 内 Economy 双 commit）；PerfRuntime main-helping/CallState/ChunkTask 池；GenirBatch/ContrailScratch；CollisionGrid scratch；Fleet counts/strength 零命中修复；ManagerProbe 修复；缓存/探针减开销等。
- **发布纪律**：0.61.5 已按用户批准复发布；后续仍不自动构建/部署/发布，先离线测试并等待用户批准，部署前备份并记 CHANGELOG。
- **未证/未达**：D7（FPS≥2x、1% low≥2x、CPU effective≥50%）、0.61.5 实机 FPS/GC、P3 截图等价、92 Mod、旧存档、800 生涯战斗、4K、P5 均未完成；闪退弹窗与真实 141MB 更新下载未实机端到端。
- **不可行**：JDK28 下任何对 `BaseCampaignEntity` 的 ASM 重写都会触发 `ClassFormatError: Illegal method name "while.super"`，相关 `runScripts` scratch 尝试已回退。

## JDK28：禁止用 agent 改写 BaseCampaignEntity

在 JDK28 下，只要 `ClassFileTransformer` 对 `com.fs.starfarer.campaign.BaseCampaignEntity` 返回非空字节，加载该类就会触发：

```text
ClassFormatError: Illegal method name "while.super"
```

原因：该类引用 StarfarerSettings 的非法方法名，原类靠关闭验证的加载路径才能加载。后果：

- 不能改写 `BaseCampaignEntity`，也不能对其 `addTag/removeTag/clearTags` 挂钩。
- `TagIndex` 只能做帧级缓存：`CampaignEngine.advance` 入口 `beginFrame()` 清空 + 对象增删时失效 + shadow 对照。
- 同帧内绕过 hooks 的 tag 变更不会立即生效；默认只在下一帧正确，`index.shadow=true` 时可发现失配。

## 钩子里不能调用 CampaignEngine.getInstance()

`CampaignEngine.getInstance()` 在实例为空时会懒构造 `CampaignEngine` 并调用 `Global.setSector`。BaseLocation 的增删钩子可能发生在引擎初始化之前，因此 [CampaignEntityIdMap](../src/perf/galaxy/index/CampaignEntityIdMap.java) 通过反射读取静态 `instance` 字段；为空或 `idToEntity` 为空时跳过。不要改回 `getInstance()`。

## 绕过 hooks 的写入

直接修改 `BaseLocation.objects`、`CampaignEngine.starSystems`、`CampaignEngine.idToEntity` 或 tag 集合不会触发增量维护：

- ID/tag 缓存、全局 `idToEntity` 镜像可能暂时过期（shadow 能发现，fallback 仍存在）。
- 当前选择不接受“为了性能直接改内部字段”的新增路径；若必须，需补 shadow/重建与回归。


## 官方 vmparams / fr.vmparams 不再注入 agent（0.60 起；0.70.0 沿用清理原则）

- 旧版安装器会把 `galaxy-kernel-agent.jar` 写入 `vmparams`（官方 `starsector.exe` 的启动参数文件）和 `fr.vmparams`；当玩家双击原始 `starsector.exe` 时，会以官方 JRE/启动方式加载我们的 agent，容易导致“启动器和原本的都打不开”的二次故障。
- 0.60 起安装器只向 Miko 启动文件（`Miko_Simple.txt`/`Miko_Lite.txt` 等）写 agent 行；对 `vmparams`/`fr.vmparams` 执行反向清理：移除 `galaxy-kernel-agent.jar` 与 `combat-turbo-agent.jar` 行并备份为 `*.bak-galaxykernel-<stamp>`，其余原始参数/其他组件 agent 行保留。
- 生成的 `Miko_Simple.txt` 仍会写入 agent 行，`GalaxyKernelLauncher.exe` 使用 JDK28 + Miko 参数启动引擎；原始 `starsector.exe` 的启动参数恢复原状，但不作为加载星核引擎的受支持入口。隔离验收 22/22 PASS；原始 exe 在本部署验证包下未实机验证。
- 已部署验证包 `游戏安装目录` 已执行清理：`CLEANED_OFFICIAL_ARGS vmparams`、`vm_has_galaxy=False`、`miko_has_galaxy=True`、`vmparams.bak-galaxykernel-*` 备份存在；未启动游戏。


## 历史记录（归档）

- 0.60 开发期各轮 UI/版本/并行/缓存/热修、Miko 回退与验证缺口等历史限制/踩坑已原文归档到 [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md)；其中旧 hash/“待发布”等表述为当时状态，不作现状依据。
