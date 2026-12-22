# 0.70.0 未完成 / 验证缺口（UNFINISHED-0.70）

> Stale: 2026-12-23 已复核 ｜ 状态：0.70.0 两件套发布版（0.63 开发线特性归入 0.70.0；final.zip 内嵌组件 + mod.zip，JDK25 首次安装在线下载；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署；启动验证由用户最后自做；我方未实机启动）；本页只列未完成/未证/验证缺口，不把设计或未测写成通过。
> 单一源入口：[INDEX.md](../INDEX.md) ｜ 依据：[DESIGN-0.63.md](DESIGN-0.63.md)、[DESIGN-0.63-COMPAT.md](DESIGN-0.63-COMPAT.md)、[MOD-COMPAT-API.md](MOD-COMPAT-API.md)、[BAKING.md](BAKING.md)、[COMPLIANCE.md](COMPLIANCE.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)、[TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)。
> 日期：2026-12-23（0.70.0 两件套改版文档口径；W6 C1–C3 已按 w6b + B2–B7 补口写入；W6 测试总数 359/359（PS5.1+pwsh7 各 359/0，合计 718/0）；B2–B7 已完成；两件套改版已写入；两件套后全量快速验证已通过（EXIT=0，359/0×2，107.88s）；最终发布状态以发布页与 `SHA256SUMS.txt` 为准）。

## 0. 一句话状态

- 有本地证据（**不等于发布/实机验收**）：W1 JDK25 换装 + W1-2 硬化 **259 PASS/0 FAIL** + W1-4 真实 Zulu25 Shenandoah @argfile（exit 0/25.0.5.1）+ JDK28 审计（非备份 52 文件/170 行，生产版本判断 0）；W2 去 Mikohime + 自有 JDK25 启动参数 + CT 0.9.5 近全量源码并入（93/93 覆盖）；W3 两件套组件打包（final.zip 内嵌 FR 1.0.10/FRRC 0.6.1/Hypernova 1.9.11/VramOptimizer 1.0.51 共 15 文件；JDK25 25.0.5.1 首次安装在线下载；dry-run 99/99 PASS）；W4 探针/合批修复与安全模式；W6 C4 适配接口 **55/55** + C1–C3 实现（离线夹具 **359**；6 模块；26 条规则；`-Strict`/FirstRun/退出码/恢复/自更新）；W7 发布卫生脚本调整；W5 0.70.0 文档与公开去敏。
- 未完成/未证：见 §1–§6；W6 C1–C3 已实现（离线 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）；B2–B7 已完成）；W6 残余仅真实游戏/真实安装器/GUI/真实网络与 TTY 等未证项；两件套后全量快速验证已通过（EXIT=0，PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；**W7 全面优化推迟到 0.70.0 之后**；实机/独立副本 A/B 见 §6。

## 1. JDK25 / W1

- 已做且有证据：主选 **Azul Zulu OpenJDK 25.0.5.1**（CA；本地/离线输入 `bundled/jdk25.zip` 161,440,488 B/568 条目；公开 final.zip 不内嵌，首次安装在线下载；GPLv2+CE）；真实 Zulu 25 实测 strict CFLH=true、`-Djdk.xml.maxElementDepth=300`、`Miko_Simple` 2 项非法参数可自动剔除、`fr.vmparams` 50 项可解析；ASM 9.11.1 内嵌 78/78、无 9.7.1 残留；星核自有 `shared/Jdk25LaunchProfile.cs`（`jdk25-v1`）。最新 Zulu 25 全量构建 EXIT=0（`CT_AGENT_SOURCE_COMPILE_OK sources=92 classes=236`、`COMBINED_AGENT_JAR_OK bytes=1648521`、`TESTS passed=224 failed=0`、`TEST_COMPILE_OK sources=76`、6 项 agent smoke、`PATCH_DUMP_OK`；JDK17 本轮未单独复跑）；W1-2 硬化套件真实 Zulu25 复跑 **259 PASS/0 FAIL**（RUN_EXIT=0，12 组）；W1-4 真实 Zulu25 接受用户 `-XX:+UseShenandoahGC -Xms512m -Xmx1024m` @argfile（exit 0、25.0.5.1；净化器 removed=2 保留用户 GC/堆；launcher `--check-argfile` `ARG_OK`、`PROFILE_ARGS jdk25-v1 keptUser=5 addedDefaults=22 heapMb=1024 heapSource=user gcSource=user`）；JDK28 非备份残留 **52 文件/170 行**、生产版本判断 **0**（分类见 TESTING §0.1）。
- **未完成/未证**：
  - **启动验证由用户最后自做；我方未实机启动**：agent smoke 只加载代表性类，不是完整游戏启动；未加载全部 CT 点号命名成员类，CT 0.9.5 在 Zulu 25 下 19 类 `SKIPPED_STRUCTURAL` 的完整清单/损失未在完整游戏复现。
  - 完整游戏下 35 项 CT 补丁实际生效数、Wave4 `required_ok=16/16` 是否成立未证；`required_ok=16/16` 仅由 `Ct095GuardTest` seam 单测验证；星核约 50 个 ASM transformer 在 Java 25 strict CFLH 下的跳过/ClassFormatError 风险未在完整游戏验证（`CampaignFleet` 在无 agent 的 Zulu 25 上也会因点号方法名 `class.String` 抛 ClassFormatError，已记录，不归因于补丁）。
  - 安装器/卸载/自更新端到端、旧存档 XML 深度运行时回归未在 0.70.0 复跑；WinForms GUI 未实际点击；新装（无 Mikohime 目录）下启动/加载 Mod 未实机验证；W1-2 259/0 硬化与 W1-4 Shenandoah/JDK28 审计为本地/静态结果（W1-2 旧 184 基线已由 259 取代）。
  - **`CompilerDirectivesFile` 探针缺陷已修复**：`shared/JvmArgumentSanitizer.cs` 的 `FileOptions` 已加入 `CompilerDirectivesFile`（探针跳过该相对路径文件）；修复后维护者最终复跑通过（EXIT=0、failures=0）；此前 W1-2 259/0 以 cwd=临时 `starsector-core` 适配通过；真实游戏启动仍由用户最后自做。
  - 用户报告的 `v095_ct_j25_nobench` 18/7/16/32、R3 19 skipped、0.98.5a `certified=true workers=6 required_ok=16/16` 为外部参考，未复跑。

## 2. W2（环境内化 + Combat Turbo 0.9.5）

- 已做：Mikohime 已从组件目录/启动器/UI/脚本/配置/bundled 移除（`manifest.json` 无 mikohime、`bundled/mikohime.zip`/`Mikohime-SOURCE-NOTE.txt` 不在包内）；`shared/Jdk25LaunchProfile.cs` 自有启动参数；Miko_Simple/Miko_Lite 不再改写；本地 csc/ProfileHarness/真实 Zulu 25 参数接受/launcher 安全模式 CLI+config/vmparams 回退通过。
- CT 0.9.5（`upstream/combat-turbo-0.9.5/PROVENANCE.md`）：**近全量源码并入**——上游源码编译 **92/93**（236 class）+ **1/93 adapter 覆盖**（`CombatWorkerPool`）= **93/93 覆盖**；CFR/Vine 回退 **0/93**（`CFR_UNCOMPILABLE.txt` 清空）；Vineflower 1.11.1 接手 46 个原 CFR 文件（24 个做小类型/泛型/局部修正）；mod 4/4→8 class；最终 CT 自身类 238（236 source + 1 adapter + 1 新增 `GalaxyBvhGuard`）；vendor CT 自身类未变 0 类；**仅 shaded ASM 9.9.1（143 类）保留二进制（BSD-3，许可证保留）**；unshaded ASM 9.11.1 78 类；组合 agent 812 entries；最终产物（B7 Zulu25 最新）agent jar 1,648,521 B SHA256 `65e690616878390ecc20551b59af7b5ba52d071d0fc36d11e2aab270eb3ddb53`、mod jar 25,265 B SHA256 `8a036f8add9c158327b99486b805c86401b1c52ca09783fc3d9f9a345f1e8f8c`、dist agent jar 695,125 B SHA256 `d5af2eeb5306130a8623acfc589136c50eb03672e75ba924ac66d2e6e6a42409`、API jar 17,446 B SHA256 `9bdb684a1510e486197df796f31263e7e6c15a2c7baed5d04ca6a765f73a76d8`（以最终构建为准）；manifest `Implementation-Version: 0.9.5`/`Premain-Class: perf.galaxy.agent.GalaxyCombinedAgent`；MIT 更新至 0.9.5、`THIRD-PARTY-ASM.txt` 双声明入 jar；own-bundle 守卫仅跳过自身 StarCore token（保留外部 CT/SSOptimizer/重复加载拒绝）；`GalaxyBvhGuard` 改用 `TurboRuntime.replaceWave4RequiredId`（marker `galaxy-bvh-ai-readonly`，不伪造 collision-grid）。
- **未完成/未证**：
  - **46 个 Vineflower 替换文件中有 24 个做人工类型/泛型/局部变量修正**；已编译 + 224 项测试 + smoke，**未逐类证明字节码语义等价**（关键路径审阅仅覆盖 `TessTemplate`/`SpriteScopePatch`/`BytecodeChecks`/`ParallelAiRuntime`/`FastGridState` 等）；`CombatWorkerPool.java` 上游文件保留但由 adapter 覆盖（口径为 92/93 + 1 adapter，不是 93/93 上游源文件直接编译）。
  - shaded ASM 9.9.1（143 类）仍为 vendor 二进制（BSD-3 许可保留）；上游源码仓库/commit 未取得，来源为 CFR 0.152 + Vineflower 1.11.1 反编译审校树 + vendor 0.9.5 哈希。
  - 未跑 live/真实战斗/性能 A/B；20 个安全目标类的 CT smoke `SKIPPED_STRUCTURAL=0` 不代表完整游戏启动；完整游戏 Zulu 25 下 19 类 `SKIPPED_STRUCTURAL` 清单/损失未复现；`required_ok=16/16` 仅 seam 单测；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑。
  - 新装（无 Mikohime 目录）启动、旧 Mikohime 目录兼容、WinForms GUI 实点未验。
  - 0.62 已发布 `bundled.7z` 仍含 `mikohime.zip` 的 NOASSERTION 合规风险未处置（旧包不重分发/不擅自下架）；0.70.0 bundled 已无 Mikohime。

## 3. W3（组件打包 + 免烘焙设计）

- 已做（两件套改版打包；已落入工作区 `bundled/` 并在 final.zip 内嵌 15 文件）：FR **v1.0.10** + FR Resource Cache **v0.6.1**（`fr.zip` 918,343 B，SHA256 `8fb190d6c97e1a64d34ea2be2ac8f5419adc84f7aca38916b97e99b6cd373b39`；9 文件，含 2 个旧兼容附加文件并标注非上游 v1.0.10）、Hypernova **1.9.11**（`hypernova.zip` 11,623,943 B，SHA256 `1512fa2f6b429e47a034461c527f45a59871fe3187e425dbf86ab53eae8a583b`；73 文件）、VramOptimizer **v1.0.51**、JDK25 **25.0.5.1**；`manifest.json` 472 B（SHA256 `4eecffc7c0cc72750997a5709944d746ab54d2c95238493a3fedbb44407ac7ba`）5 个条目（fr/frResourceCache/hypernova/vramoptimizer/jdk25）；`NOTICE.txt` 1,217 B 更新；`LICENSES/` 10 文件（FR/FRRC Unlicense、Hypernova LICENSE+NOTICE、VramOptimizer MIT、Zulu25 SOURCE-NOTE、BUNDLED-SOURCES 等）；无 Mikohime；公开 final.zip 内嵌 bundled/ 15 文件（不含 jdk25.zip），mod.zip 14 条目，不再生成 bundled.7z；上游三资产按 GitHub Release API digest 校验 3/3；独立离线校验 78/78 PASS；两脚本 Parser PS5.1/PS7 0 error；`New-ReleasePackage.ps1` dry-run **99/99 PASS**（dry-run final.zip 98 条目/66,464,189 B 仅参考，非最终包尺寸/哈希）。**在线 JDK25 离线夹具**：Plan `ensure-jdk=online(2 URL)` + 3 组件；Apply（`file://` 原始 zulu zip、`-SkipJarPatch`）EXIT=0 actions=15，`jdk-25/java.exe` 25.0.5.1、`fr.jar`/`fr.exe`/`FR_SS.ico`/`fr.noterminal.bat`、Hypernova/VramOptimizer markers 落地、`jdk-28+13` 已迁移；修复 Verify FR 附加文件白名单与 BundledArchiveService 内嵌组件短路；C# 新 `GalaxyKernelCore.exe` SHA256 `2324fa2831491072d956bb1c87343e432c7a448e475ffb845f5636d9b331f17d`（以最终构建为准）；**真实整包 HTTPS 在线下载未跑**（仅 Azul HEAD 200/230,212,748B、Adoptium 302→GitHub 与 file:// 夹具）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）。
- 已做（设计卡，BATCH-063-BAKING）：R1 零烘焙默认路径 + 持久资源包/索引缓存为主、BC7 可选默认关、G0 先导实测前不承诺收益；**仅设计，未实现**（R1 hook/BC7 worker/缓存策略/开关均未实现）。
- **未完成/未证**：
  - **G0/B00–B07 独立副本实测全部未跑**（FR 1.0.10 + FRRC 0.6.1 + JDK25；`resources.pack` 是否非 0/B、冷/热启动耗时、hook 成功）→ R1 收益与可行性未证；所有收益数字为第三方自述/他人基准，我方 0 次复跑；BC7 默认关、未实现。
  - **FRRC 0.6.1 与 FR 1.0.10 / JDK25 的运行时兼容未验证**；FRRC README 要求 agent 行放在 `-javaagent:fr.jar` 之前，W3 只打包、未改 launcher/core，**顺序风险未验证**；live `fr-resource-cache/resources.pack` 0B 根因未证。
  - Hypernova 1.9.11 `textures.lazy.enabled` 默认 false（发行配置不含 `lazy` 块）；未在游戏内实测；`README-install.txt` 文件头仍写 1.9.10（上游原样）；FRRC 0.6.1 是非官方兼容组件，未识别构建走未测试兼容模式并告警。
  - 完整游戏启动、组件安装/升级/回滚端到端、旧组件（FR 1.0.8/HN 1.9.10/FRRC 0.4.0）升级路径未实机验证；**两件套改版 dry-run 99/99 PASS（dry-run final.zip 98 条目/66,464,189 B 仅参考）；真实整包 HTTPS 在线 JDK 下载未跑；两件套发布版资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）**。

## 4. W4（探针/合批修复）

- 已做（非 Java）：config `parallelMetrics=false`、`fleetCacheMetrics=false`；5 个 CT 0.9.5 退役键改为注释（`render-sprite-batch`、`render-engine-flame-batch`、`campaign-reach-economy-cache`、`campaign-fleet-broadphase`、`campaign-pattern-cache`）；新增 `safeMode=false` 与 `--safe-mode`（临时 argfile 注入 13 项 `-D...=false`；原 argfile 不改；`SAFE_MODE source=... applied=13`）；非安全默认注入 `-Dhypernova.frameProbe=false`，从旧 argfile 剥离旧 `-Dhypernova.frameProbe=*`/`-Dstarsector.galaxy.*`/`-Dcombatturbo.dev.allowRetiredExperimental`；UI 安全模式复选框；精灵/火焰合批恒 false。
- 已做（Java）：`FeatureSwitches` 行为键 `starsector.galaxy.feature.memoryAdvanceFastPath`/`contrailAlphaSkip`/`contrailScratch`/`marketSkipGate` 默认 true；诊断键 `starsector.galaxy.diagnostics.hotspotProbe` 默认 false；旧 `starsector.galaxy.hotspotProbe` 兼容（缺省：行为 true/诊断 false；显式 true：均 true；显式 false：memory/contrailAlpha/contrailScratch 默认 false、诊断 false、`marketSkipGate` 保持 true，修复市场重复 advance；新键优先）；`PerfRuntime.METRICS_LOG` 与 `FleetCacheMetrics.ENABLED` 默认 false；`frameBatch=false` 真关（无 ThreadLocal/pending/gate/action；相关 aggressive 批处理 enabled=false）；main-retry 失败项不再入 gate；worker/串行异常 trip；`FrameState.reset()` 释放 workPool；Genir 状态/版本审计（frVersion=v1.0.10、Kinds READY 5 类）。
- 验证：W4 新增 3 个测试套 12 项；最新全量 Zulu25 构建 EXIT=0、TESTS 224/0（含 C4 55）；安全模式 harness `lines=44 safe=True safeProps=13`、SUMMARY failures=0；launcher CLI/config 安全模式、真实 Zulu 25 接受参数；csc launcher/core 0 错 0 警。
- **未完成/未证**：
  - **实机 on/off A/B、帧时/崩溃回归未跑**；清理默认关诊断的帧时/GC 收益未测；WinForms 安全模式复选框/说明/Apply 写回仅 csc 编译，未 GUI 实点；RuntimeReportService 退役行未运行态截图核对。
  - R9/R10 失败分支（`Kinds` 缺失 `UNRESOLVED`、`skipReason=SHAPE_MISMATCH/UNREADABLE`）仅代码审查 + 单测覆盖 `ALREADY_PATCHED`；fr 版本反射实机加载路径未单独证。
  - `allowRetiredExperimental` 仅从启动 argfile 剥离，CT 配置未写该键；`aggressiveScriptParallel`/`mergeMarketPhases` 默认关；`hotspotProbe` 旧键兼容语义已拆分但实机行为 A/B 未跑。
  - `frameBatch=false` 时 `AggressiveMarketBatch.preAdvanceEntitiesAuto` 仍可能走 `CommodityBatch` 旧直通路径（skip 由 CommodityBatch 自身 precomputed 标记保证，不依赖 Market skip gate），全链路未跑；启动期 JVM 属性语义，无运行中热切换。
  - W7 只读代码审计的 P0/P1/P2 优化项未全部实施（W7 全面优化已推迟到 0.70.0 之后）。

## 5. W6 强兼容（环境/重叠 Mod/清理/公开接口）

- **C4 已补全并经 W6-B7 报告 + 最新 Zulu25 全量构建验证：55/55 测试**（T1 10/10、T2 13/13、T3 6/6、T4 4 测试覆盖 5、T5 6/6、T6 5/5、T7 4/4、T8 5/5、T9 1/1 离线 9.88 ns/op；45 项计划全覆盖），在最新 **224/0** 内；`galaxy-api-1.0.0.jar` 17 源/21 class、仅 `perf/galaxy/api`、major 61、dist 与 mod 副本 SHA256 相同（`9bdb684a1510e486197df796f31263e7e6c15a2c7baed5d04ca6a765f73a76d8`，以最终构建为准）；B7 覆盖多 provider 全加载/确定性顺序/重复 id 隔离、≤256 清单/≤64 adapter/≤8MiB adapter jar 上限、`onRegister`/初始化期 `onGameSessionStart`/`onUnregister` 生命周期与异常隔离、逐 item ParallelPolicy（6 个 Aggressive*Batch + CT DualLaneGate/ParallelAiRuntime）、`mergeMarketSuggestion` 仅建议、真实 Frame 字节码 deny→flush+rawAdd、真实 premain yield 不注册、Kinds 未解析日志。
- **C4 残余未证**：真实游戏 E2E/渲染线程 GL/CT 实机战斗/性能 A/B；T9 仅离线快照+微基准（本机单次）；`onGameSessionStart` 在宿主初始化期调用、非真实游戏事件点；v1.0 无 `onReload`/热加载；同 id 多 provider 后续按 `DUPLICATE_ID` 跳过；JDK17 未单独复跑 B7；逐类字节码语义等价未证。
- **C1–C3 已实现（B2–B7 全部完成；w6b + B1–B7 补口；2026-12-23）**：
  - 统一入口 `Configure-GalaxyEnv.ps1` + **6 模块**（Plan 408 / Apply 464 / Verify 89 / Transforms 405 / Compat 141 / Common 358 行；旧 961 行 Engine 已移除）+ `config/env-manifest.json`/`overlap-mod-rules.json`/`migrations.json` + C# 接入（`PathOptions`/`EnabledModsStore`/`ComponentManager`/`ConsoleShell`/launcher）。
  - 离线夹具 **359/359**（维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）：PS5.1 359 pass/0 fail + pwsh7 359 pass/0 fail = 718/0；墙钟 95.21s，基线 PS5.1 145.8s / pwsh7 ≥190s）；**B2 FirstRun 闭环/B3 动作与不变量/B4 清理规则/B5 启动链与 `-Strict`/B6 模拟 TTY 与 Legacy e2e/B7 只读 modAdapters hints 均已完成（含测试）**；C# `csc` launcher 7 源/core 88 源 0 错 0 警；ProfileHarness 8 场景 36 项 failures=0（w6b 未重跑 RefHarness）；真实 Zulu25 `@argfile -version` 3/3。
  - **快速验证入口**：维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5，`-Full -Shards 6`，6 分片 × 2 Shell）：PS5.1 359 pass/0 fail（93.95s）、pwsh7 359 pass/0 fail（90.64s），**合计 718/0**，总墙钟 **95.21s**；基线 PS5.1 145.8s、pwsh7 ≥190s；12 分片全部 exit=0/exitMarker=True/summaryOk=True。
  - **首次运行闭环（B2，已完成）**：FirstRun 同步执行环境动作并 `patch-jar`（不再 `FIRSTRUN_DEFERRED`；成功/失败回滚/重试夹具通过）；缺 JDK/Mod/`enabled_mods` 时 warning 跳过不阻塞。
  - **动作 schema/不变量（B3，已完成）**：DryRun JSON `schemaVersion=1`/`actionSchemaVersion=1`；动作含 `before/after/diff/requiresConsent/backup`（行级 diff）；`invariants`：`starsector-core-allowlist-only`、`starcore-data-no-loss`、`no-probe-files`；`last-apply.json` 含 schema/invariants/modHints/actions。
  - **清理/迁移规则（B1/B4/MG，已完成）**：`config/migrations.json` **26 条**（20 执行型 + 4 等价映射 + 2 只报告）；覆盖旧键清理、Mikohime 标记、`jdk-28+13`/`jdk28.zip`、`HARM-STALE-NEW`（>24h `.new`；新鲜仅告警）、`HARM-BROKEN-TMP`、重复属性键、无效 agent 路径、备份/bake/组件目录保留、旧 bundled 7z、孤儿 DDSCache、我方日志（`starsector.log` 不动）、旧缓存代；未知用户文件/键/agent 保留，移动入 compat 备份；DryRun 输出 `ruleMappings` 与 `modHints`；**旧“仅 7 条规则”缺口已关闭**。
  - **启动链/`--strict`（B5，已完成）**：`fr.bat`/`starsector.bat`/未知 `.bat`/其它 `StarfarerLauncher` `.txt` → `WARN_ONLY_LAUNCH_CHAIN`（不修改）；`Miko_Rouge.bat`/`vmparams` → `WARN_LAUNCH_CHAIN`；`vmparams` 重复托管 agent 行去重且保留用户参数；用户文件 SHA 不变；**`-Strict`/`--strict`**：计划有 warning → exit 10 `STRICT_WARNINGS` 零写入，干净 → exit 0（两场景已测）。
  - **退出码/consent/恢复/自更新/在线 JDK（B6 等，已完成）**：退出码 `0/2/3/10/11/12/20/21/22`；只读/游戏占用预检 exit 21；`-Consent/-Confirm` 接受重叠 Mod 自动禁用，无 consent → exit 22（Silent/无 TTY 同样；`-TestConsentAnswer y|n` 模拟 TTY）；journal 每动作落盘、`STALE_TXN` 自动恢复/`-RecoverStaleTxn`、不可恢复 exit 12；`-AfterSelfUpdate` 联动自更新、环境失败回滚并清理旧 `jdk28.zip`；在线 JDK `file://` 夹具（SHA256 校验）通过；两件套改版 Plan `ensure-jdk=online(2 URL)` + 3 组件、Apply（`file://` 原始 zulu zip、`-SkipJarPatch`）EXIT=0 actions=15 通过；**真实整包 HTTPS 下载/重试/代理/超时未测**。
  - 用户配置/游戏参数保留：9 个用户/存档文件逐字节不变；属性用户键/未知键/用户覆盖保留、仅补缺失默认键、合并前 `.bak-galaxykernel-*` 备份；7 个旧托管键迁移清理；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除；重复卸载 `ENV_NOOP`；托管 agent 顺序统一 galaxy→hypernova→fr-resource-cache→fr，自定义顺序/槽位/用户 fr-cache 参数保留、重复去重、旧错序自动修正并告警。
  - **W6 残余未证（B2–B7 已完成，以下仅真实环境/游戏端到端未证）**：真实游戏新 Agent 顺序（FR/Hypernova/CT）、WinForms GUI/ComponentManager 运行时 GUI 安装、真实 http(s) 在线 JDK、真实 TTY 交互 consent、`Apply-SelfUpdate` 真实包替换与重启、`-PurgeUserConfig` 后手工恢复、C1–C3 原设计分母 19/8/16 与 26 条规则/夹具逐项映射复核、真实安装器/实机与独立副本 A/B；两件套后全量快速验证已通过（359/0×2，107.88s）；最终全量构建（Zulu25 EXIT=0/TESTS 224/0）与版本一致性复核通过（见发布记录）。
- **用户配置/参数保留**：W6 离线夹具已验证（9 个用户/存档文件逐字节不变；属性用户键/未知键/覆盖保留、只补缺失默认键、旧托管键迁移备份；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除）；**真实安装器/实机未跑；全量构建与两件套后全量快速验证已通过（359/0×2，107.88s）**。
- **独立副本 A/B/回滚演练**：未跑（离线夹具回滚/恢复已测）。
## 6. 发布、实机与全局缺口

- **0.70.0 两件套发布版**：两件套（final.zip 内嵌 bundled 15 文件 + mod.zip，无 bundled.7z；JDK25 首次安装在线下载）已发布；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live/package 保持 0.62.0 未部署；启动验证由用户最后自做。
- **启动验证由用户最后自做；我方未实机启动**。未跑：独立副本实机 A/B（G0/R1、W4 探针/合批臂、CT 0.9.5 实战）、92 Mod 逐项、旧存档、战斗、GPU 帧时/GC、读档、中文输入、字体视觉、4K/截图；未跑真实安装器/卸载/自更新端到端、旧存档 XML 深度回归、WinForms 全页实点；W1-2 硬化 259 PASS/0 FAIL 为本地夹具结果（旧 184 项已被取代）；W1-4 Shenandoah 仅真实 JVM @argfile + launcher `--check-argfile`，未启动游戏。
- **W7 全面优化推迟到 0.70.0 之后**（用户 2026-12-23 指令）；W7 只读代码审计的 P0/P1/P2 优化项未在本版本实施；两件套打包脚本调整（`New-ReleasePackage.ps1` dry-run 99/99 PASS；dry-run final.zip 98 条目/66,464,189 B 仅参考；正式包尺寸/哈希以发布记录/SHA256SUMS 为准）已完成；两件套发布版资产/SHA 以发布页与 `SHA256SUMS.txt` 为准。
- **版本/发布收尾**：版本一致性已同步 0.70.0（`mod_info.json`、`config/engine-version.txt`、`mod/galaxy-kernel/engine-version.txt`、`config/env-manifest.json`、`shared/EnvContract.cs`、维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带）的断言、`config/migrations.json`、`config/overlap-mod-rules.json`）；最终全量构建（Zulu25 EXIT=0/TESTS 224/0）与两件套后全量快速验证（EXIT=0，359/0×2，107.88s）已通过；0.70.0 两件套发布版；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署。
- **文档/去敏**：0.70.0 公开文档已按发布口径去敏；仅公开子集随包，历史/非公开资料不随公开包；GitHub Release Notes 随发布产出。
- **证据（仓库内，不随公开包）**：`upstream/combat-turbo-0.9.5/{PROVENANCE.md,SOURCE-COMPILE.txt,CFR_UNCOMPILABLE.txt}`；`mod/galaxy-kernel/agent/galaxy-kernel-agent.jar`、`mod/galaxy-kernel/jars/galaxy-kernel-mod.jar`；`bundled/manifest.json`、`bundled/LICENSES/`；`config/galaxy-kernel.properties`、`config/engine-version.txt`、`mod/galaxy-kernel/mod_info.json`；构建/测试日志与本地验证记录由项目本地保留。

## 7. 复命/回滚

- 本页为 0.70.0 汇总文档；改动回滚由维护者本地保留（不随公开包）。
- 本页不替代各实现/交付报告与维护者验收；任何数字不得脱离其原始证据引用。
- **未证**：以上未完成项均未获新的实机/整合验证证据，不得写成已通过；**启动验证由用户最后自做；我方未实机启动**。
