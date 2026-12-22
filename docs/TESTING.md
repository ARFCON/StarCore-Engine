# 测试与验证（0.70.0 两件套发布版 / 0.62.0 基线 / 历史）

> Stale: 2026-12-23 已复核 ｜ **0.70.0 两件套发布版**；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署；启动验证由用户最后自做（我方未实机启动）；0.62.0 历史见文末。
> 单一源入口：[INDEX.md](../INDEX.md)

## 0. 0.70.0 验证状态（2026-12-23 两件套发布版；启动验证由用户最后自做，我方未实机启动）

### 0.1 已执行/通过（本地构建与离线测试）

| 项目 | 结果 | 说明 |
|---|---|---|
| 全量构建（Zulu 25，最新） | **通过（EXIT=0）** | 最新全量日志：`API_JAR_OK sources=17`、`MAIN_COMPILE_OK sources=171`、`AGENT_JAR_OK bytes=695125`、`CT_AGENT_SOURCE_COMPILE_OK sources=92 classes=236`、`CT_MOD_SOURCE_COMPILE_OK sources=4 classes=8`、`COMBINED_AGENT_JAR_OK bytes=1648521`、`TEST_COMPILE_OK sources=76`、`TESTS passed=224 failed=0`、6 项 agent smoke 全 OK（`AGENT_SMOKE_OK`/`AGENT_INDEX_SMOKE_OK`/`AGENT_FASTPATH_SMOKE_OK`/`AGENT_SCHEDULE_SMOKE_OK`/`AGENT_COMBINED_SMOKE_OK`/`AGENT_CT095_SMOKE_OK`）、`PATCH_DUMP_OK bytes=34419 commodityBytes=13058 campaignEngineBytes=47386`、8 项 behavior/shadow OK；最新一轮仅 Zulu 25（两件套改版后主树 Zulu25 构建 EXIT=0、TESTS 224/0；JDK17 本轮未单独复跑，此前 CT095 阶段 JDK17 绿） |
| 测试分母 | **224/0** | 既有 151 + C4 **55** + W4 12 + CT 6 = 224；C4 55/55（T1 10/T2 13/T3 6/T4 4 个测试覆盖 5 项/T5 6/T6 5/T7 4/T8 5/T9 1 离线）；W4 新增 3 套 12 项（`W4BatchDefectTest` 6、`W4SwitchSplitTest` 5、`W4FrameBatchCampaignTest` 1）；`Ct095GuardTest` 6 项 PASS（含 `required_ok=16/16` seam） |
| C4 Mod 适配接口（B7 补全） | **55/55（在 224 内）** | `galaxy-api-1.0.0.jar` 当前 17 源/21 class、仅 `perf/galaxy/api`、major 61；dist 与 mod 副本 SHA256 相同 `9bdb684a1510e486197df796f31263e7e6c15a2c7baed5d04ca6a765f73a76d8`（B7 Zulu25 构建；以最终构建为准）；45 项计划全部覆盖（T5 6/6、T6 5/5、T7 4/4、T8 5/5、T9 1/1 离线 9.88 ns/op；多 provider 全加载/256 清单/64 adapter/8MiB jar 上限/生命周期；逐 item ParallelPolicy；`mergeMarketSuggestion` 仅建议；真实 Frame 字节码/premain yield 测试）；真实游戏 E2E、T9 实机热路径未证 |
| CT 0.9.5 源码编译/产物 | **93/93 覆盖；92/93 源 + 1 adapter；0 回退** | 上游 92/93 源→236 class；1/93 adapter（`CombatWorkerPool`）；CFR/Vine 回退 0/93；mod 4/4→8 class；最终 CT 自身类 238（236 source+1 adapter+1 `GalaxyBvhGuard`）；shaded ASM 9.9.1 143 类二进制 + unshaded ASM 9.11.1 78 类；perf/galaxy 308 类；agent 812 entries；agent jar 1,648,521 B SHA256 `65e690616878390ecc20551b59af7b5ba52d071d0fc36d11e2aab270eb3ddb53`；mod jar 25,265 B SHA256 `8a036f8add9c158327b99486b805c86401b1c52ca09783fc3d9f9a345f1e8f8c`；dist agent jar 695,125 B SHA256 `d5af2eeb5306130a8623acfc589136c50eb03672e75ba924ac66d2e6e6a42409`；Vineflower 1.11.1 接手 46 个原 CFR 文件（24 个人工小修正） |
| CT smoke（Zulu 25，20 个安全目标类） | **APPLIED=11 / DISABLED=11 / WAITING=31 / SKIPPED_STRUCTURAL=0 / FAILED_VERIFY=0** | `CflhNameVerifierProbe: strict=true java=25 vendor=Azul Systems, Inc.`；`Startup summary: Combat Turbo 0.9.5`；入口日志 `version=0.9.5`；`BVH_GUARD certified marker=galaxy-bvh-ai-readonly`；**不是完整游戏启动** |
| JDK25 / 启动配置 | **通过（本地）** | 真实 Zulu 25.0.5.1 strict CFLH=true、`-Djdk.xml.maxElementDepth=300`、`Miko_Simple` 2 项非法参数可剔除、`fr.vmparams` 50 项可解析；ASM 9.11.1 内嵌 78/78、无 9.7.1；安全模式 harness `lines=44 safe=True safeProps=13`、SUMMARY failures=0；launcher CLI/config 安全模式、真实 Zulu 25 接受参数；csc launcher/core 0 错 0 警；**`CompilerDirectivesFile` 探针缺陷已修复**：`shared/JvmArgumentSanitizer.cs` 的 `FileOptions` 已加入 `CompilerDirectivesFile`（探针跳过该相对路径文件）；修复后维护者最终复跑通过（EXIT=0、failures=0）；此前 W1-2 259/0 以 cwd 适配夹具通过 |
| 组件打包（W3，两件套改版） | **通过（本地 dry-run + 离线夹具）** | 公开 `final.zip` 内嵌 `bundled/` 15 文件（fr.zip、hypernova.zip、vramoptimizer.zip、manifest.json 5 条目、NOTICE.txt、LICENSES/ 10；不含 `jdk25.zip`）；`mod.zip` 14 条目；不再生成 `bundled.7z`。`New-ReleasePackage.ps1` dry-run **99/99 PASS**（dry-run final.zip 98 条目/66,464,189 B 仅参考，非最终包尺寸/哈希）。首次安装在线 JDK25（env-manifest.runtime.online 2 URL、upstreamSha256 `01C1C4CF…20845E`；Azul HEAD 200/230,212,748B、Adoptium 302→GitHub）：Plan `ensure-jdk=online(2 URL)` + 3 组件；Apply（`file://` 原始 zulu zip、`-SkipJarPatch`）EXIT=0 actions=15，`jdk-25/java.exe` 25.0.5.1、`fr.jar`/`fr.exe`/`FR_SS.ico`/`fr.noterminal.bat`、Hypernova/VramOptimizer markers 落地、`jdk-28+13` 已迁移；修复 Verify FR 附加文件白名单与 BundledArchiveService 内嵌组件短路；C# 新 `dist/GalaxyKernelCore.exe` SHA256 `2324fa2831491072d956bb1c87343e432c7a448e475ffb845f5636d9b331f17d`（以最终构建为准）；上游 FR/FRRC/Hypernova 三资产按 GitHub Release API digest 校验 3/3；离线校验 78/78 PASS；两脚本 Parser PS5.1/PS7 0 error；`bundled/manifest.json` 5 条目（fr v1.0.10、frResourceCache 0.6.1、hypernova 1.9.11、vramoptimizer 1.0.51、jdk25 25.0.5.1）；无 Mikohime；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；**真实整包 HTTPS 下载未跑** |
| W6 C1–C3 离线夹具 | **359/359（每 Shell；合计 718/0）** | 维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带）：PS5.1 359 pass/0 fail + pwsh7 359 pass/0 fail；**B2–B7 已完成（含测试）**：B2 FirstRun 同步闭环、B3 动作 schema/不变量、B4 清理规则、B5 启动链只读告警 + `-Strict`、B6 模拟 TTY/Legacy e2e、B7 只读 modAdapters hints；**6 模块**：Plan 408 / Apply 464 / Verify 89 / Transforms 405 / Compat 141 / Common 358 行（旧 Engine 已移除）；**26 条迁移/清理规则**（20 执行型 + 4 等价映射 + 2 只报告）；`-Strict`/`--strict`（有告警→exit 10 `STRICT_WARNINGS`，零写入）；`-Consent/-Confirm`（默认 exit 22；`-TestConsentAnswer` 模拟 TTY）；退出码 2/3/10/11/12/20/21/22；stale txn journal/自动恢复/`-RecoverStaleTxn`（失败 exit 12）；`-AfterSelfUpdate` 自更新联动/失败回滚/旧 `jdk28.zip` 清理；FirstRun 同步闭环（含 patch-jar，不再 `FIRSTRUN_DEFERRED`，失败回滚/重试）；在线 JDK `file://` 夹具；只读启动链告警 + vmparams 去重；DryRun JSON `schemaVersion/actionSchemaVersion=1`、动作 `before/after/diff/requiresConsent/backup`、全局不变量 `starsector-core-allowlist-only`/`starcore-data-no-loss`/`no-probe-files`、`modHints`；C# `csc` launcher 7 源/core 88 源 0 错 0 警；ProfileHarness 8 场景 36 项 failures=0（w6b 未重跑 RefHarness）；用户配置/游戏参数逐键逐字节保留；卸载默认保留配置、`-PurgeUserConfig` 显式清除；托管 agent 顺序统一 galaxy→hypernova→fr-resource-cache→fr；详见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5 |
| W6 快速验证入口 | **通过（PS5.1 359/0 + pwsh7 359/0 = 718/0）** | 维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5，`-Full -Shards 6`，6 分片 × 2 Shell）：PS5.1 359 pass/0 fail（93.95s）、pwsh7 359 pass/0 fail（90.64s），总墙钟 **95.21s**；基线 PS5.1 145.8s、pwsh7 ≥190s；12 分片全部 exit=0/exitMarker=True/summaryOk=True；B2–B7 已全部完成 |
| 两件套后全量快速验证 | **通过（PS5.1 359/0 + pwsh7 359/0 = 718/0）** | 维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带）；两件套改版后 Full FastVerify EXIT=0、totalWall **107.88s**（PS5.1 106.38s、pwsh7 106.12s；run 20261223-015120；6 分片×2 Shell 全部 exit=0）；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移） |
| W1-2 JDK25 硬化套件 | **259 PASS / 0 FAIL；RUN_EXIT=0** | 真实 Zulu 25.0.5.1；12 个 runner 分组：real-jdk25 1、parser 16（PS5.1/pwsh 各 0 error，动态覆盖 8 脚本）、compile-fakes 10、sanitizer-harness 41（子套件 39）、component-harness 36（33）、launcher-suite 28（27）、installer-hardening 26（25）、installer-regression 21（20）、installer-forward 10（9）、feedback-regression 67（66）、full-compile 2、live-readonly 1（live 只读 3 文件 hash 不变）；旧 0.62 基线 184→259；非安装器部分 186 = 旧 184 + real-jdk25 1 + live-readonly 1；未改生产代码；发现的 1 项生产问题已修复（见 §0.1 JDK25/启动配置行） |
| W1-4 真实 Zulu25 Shenandoah + JDK28 审计 | **通过（本地 JVM/静态审计）** | 真实 Zulu25 @argfile 带 `-XX:+UseShenandoahGC -Xms512m -Xmx1024m -version` → **exit 0、25.0.5.1**（加 unlock 同样 exit 0）；`ShenandoahGCMode=iu` 被 Zulu25 拒绝（预期）；净化器 removed=2 保留用户 GC/堆；launcher `--check-argfile` exit 0 `ARG_OK`，`PROFILE_ARGS jdk25-v1 keptUser=5 addedDefaults=22 heapMb=1024 heapSource=user gcSource=user`；**JDK28 非备份残留 52 文件/170 行，生产版本判断 0**（迁移规则 7/18、旧归档清理/打包卫生 2/8、测试夹具/审计工具 5/19、历史文档/注释 36/123、生成运行产物 2/2；备份 220 个不计）；`runtime/generated/Start-Galaxy{Aggressive,Shadow}.bat` 仍指 jdk-28+13（不在公开包，尚未清理/重生成）；审计工具默认路径仍含 jdk-28+13；详见 [LIMITATIONS.md](LIMITATIONS.md) |
| 0.62.0 基线 | 历史已发布 | 本地部署 15 项校验 PASS、build-final7 151 PASS、部署回滚路径实测；详见下方历史节 |

### 0.2 0.70.0 验证缺口（全部未证，禁止写成通过）

- **启动验证由用户最后自做；我方未实机启动**；本地 live 保持 0.62.0 未部署（未改 live）；未跑完整游戏启动/读档/92 Mod/旧存档/战斗/GPU 帧时/GC/4K/截图/独立副本 A/B；CT 19 类 `SKIPPED_STRUCTURAL` 完整清单与 35 项补丁实际生效数、Wave4 `required_ok=16/16` 实机认证未复现（`required_ok=16/16` 仅 seam 单测）；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑。
- C4：真实游戏 E2E 未跑；T9 仅离线快照 + 微基准 `9.88 ns/op`（本机单次）；`onGameSessionStart` 在宿主初始化期调用、非真实游戏事件点；v1.0 无 `onReload`/热加载；多 provider 同 id 后续按 `DUPLICATE_ID` 跳过；JDK17 未单独复跑 B7（此前 CT095 阶段绿）；逐类字节码语义等价未证。
- W1-2 边界：未启动游戏（launcher 仅 `--probe`/`--check-argfile`/拒绝分支，不实际 Start）；未测真实 bundled `jdk25.zip` 在旧安装器全量实装（H4b 用合成 dummy zip）；未测下载分支；安装器 H1–H7 为 mini 包 legacy fallback、H8/I3 为 `-Legacy` 全量包；默认 W6 入口仅 dry-run 转发 smoke；未测多进程并发、UI/ConsoleShell 调用、Windows 服务/受限权限、安装包实机安装/卸载/自更新；未测非 0.70 版本；适配层针对当前快照，W6 冻结后需按维护者通知重跑。
- W1-4 边界：未启动游戏（不验证游戏内 Shenandoah 行为/帧率）；仅真实 Zulu25 JVM @argfile/净化/launcher `--check-argfile`；用户 `ShenandoahGCMode=satb/passive` + launcher 全链路未验；JDK28 审计为静态文本检索 + 人工分类快照，备份 220 个未逐条列；历史文档/注释与迁移规则中的 jdk-28 为兼容/历史用途，不是版本门禁；`runtime/generated/*.bat` 旧运行产物与审计工具默认路径的建议清理未执行。
- W6 离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s；维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；基线 PS5.1 145.8s / pwsh7 ≥190s）；**B2–B7 已完成**（FirstRun 闭环、动作 schema/不变量、清理规则、启动链/`-Strict`、模拟 TTY 与 Legacy e2e、只读 modAdapters hints 等）。W6 未验证项：真实游戏新 agent 顺序（FR/Hypernova/CT）、WinForms GUI 点击/ComponentManager 运行时 GUI 安装、真实 http(s) 在线 JDK 下载/重试/代理/超时、`Apply-SelfUpdate` 真实包替换与重启、真实 TTY 交互 consent（仅 `-TestConsentAnswer` 模拟；Silent/无 TTY 已测）、`-PurgeUserConfig` 后手工恢复、C1–C3 原设计分母 19/8/16 与当前 26 条规则/B1–B7 夹具的逐项映射复核；`-Strict`/`--strict` 只验证告警→exit 10 与干净→exit 0 两类场景。
- 真实安装器/卸载/自更新端到端未跑（W6 离线夹具 + Legacy e2e 已跑）、旧 184 项 hardening 已由 W1-2 259 项替代；旧存档 XML 深度回归、WinForms 全页实点未跑；W3 FRRC 0.6.1 + FR 1.0.10/JDK25 运行时兼容与 agent 行顺序未验；`resources.pack` 0B 根因未证；W3 G0/B00–B07 未跑、R1/BC7 未实现；W7 全面优化推迟到 0.70.0 之后。
- 0.70.0 两件套发布版；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）；**真实整包 HTTPS 在线 JDK 下载未跑**（仅 Azul HEAD 200/230,212,748B、Adoptium 302→GitHub 与 `file://` 原始 zulu zip 夹具）；最终全量构建（Zulu25 EXIT=0/TESTS 224/0）与版本一致性复核通过；以发布页与发布记录为准。
## 0.62.0 历史验证状态（2026-12-21；0.70.0 见文首）

| 验收项 | 状态 | 说明 |
|---|---|---|
| 0.62.0 发布/部署 | **本地已部署；已发布 GitHub v0.62.0、未实机** | 版本 0.62.0；`游戏安装目录` live 与 `发布区 GalaxyKernel 包目录` 已更新到 0.62.0，**15 项校验 PASS**（live/mod_info=0.62.0、JAR state profile=all/哈希 F78AD422…、backup .bak、-Xms/-Xmx10240m 保留、用户 72 键配置合并、enabled_mods 含 galaxy_kernel、无 .new、package bundled 13 文件保留）；备份 `_archive\backup-pre-0.62.0-20261221-231641`；部署脚本 本地验证记录；两次自动回滚恢复 0.61.5 后第三次修复 PASS（回滚路径实测生效）；GitHub 未发布（最新 v0.61.5/commit 890b4fa）。 |
| 0.62.0 本地包 | 已生成并部署（`发布区/` 根目录） | `StarCore-Engine-v0.62.0-final.zip`、`-mod.zip`、`-bundled.7z` 直接在 `发布区` 根（先按批次包部署；维护者 最终重打后写 本地验证记录 与 `SHA256SUMS.txt`）；**最终大小/SHA256 以该两处为准，文档不写死**。 |
| 构建/测试/冒烟（build-final7） | **全部通过（维护者 实测）** | `BUILD_EXIT=0`：MAIN_COMPILE_OK sources=159、LAUNCHER_EXE_OK、CORE_EXE_OK **bytes=364032**、TESTS 151/151 PASS、TEST_COMPILE_OK sources=61、5 项 agent smoke PASS、PATCH_DUMP_OK；UI smoke 带/无连接器 exit 0；单实例/任务栏通过。 |
| JDK28 强化（0.62 历史基线；0.70.0 当前见 §0 W1-2 = 259/0） | **184 PASS / 0 FAIL（历史）** | 净化器全量候选/Unknown/Unrecognized/Improperly/非-XX 逐轮移除、GC 冲突保最后、旧 Java 8/17/28 探测、有序签名缓存、`ValidateJvmArguments`；launcher 启动前扫描 Miko/vmparams/fr.vmparams 安全预检与中文拒绝；真实 JDK28 测试 iu/aggressive/adaptive/compact/bogus 移除、satb/passive 保留，legacy removed=11、非-XX removed=10、GC 冲突 removed=2、Miko removed=0、vmparams removed=8（净化器39/解压33/启动器27/旧回归62）；`Run-Jdk28Hardening.ps1 -IncludeInstaller` failures=0（H1–H8、I1–I3、旧回归 20/20）；正式 `--check-argfile` exit 0、removed=4。 |
| 连接器/按键/内存/组件包/系统兼容 harness | PASS（维护者 实测） | 连接器 TopMost 常驻/原生拖动缩放/星芒球折叠/记忆（`uplink-state.txt` v=2）；按键 220 绑定键=110 动作、genir 125/125、双列纯中文独立页截图；MemoryAdvisor 公式化（8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调；MemoryAdvisorHarness 51/51、CoreCpu 33/33、LauncherCpu 28/28、2560 组合法）；组件/目录 harness HARNESS_FAIL=0；SystemInfoService 只读检查「正常」（重复 CPU 文案与 CPU 状态判定已修；不改系统/驱动/注册表）。 |
| 安装器/打包 | **33/33 PASS / 87/87 PASS** | 最坏安装模拟 33/33 PASS、GAP 0、FAIL 0（33 场景+33 before/after manifest：fresh/升级/幂等/DryRun/缺 enabled_mods/缺 Miko+vmparams/JAR 占用/备份缺失/agent 占用/备份 hash 坏/converter restore+patch 失败/恢复等）；verify-packaging 87/87 PASS（main=88/mod=13/bundled=13 条）；Parser PS5.1/PS7 0 错；修复安装器安全事务（配置合并、预检、失败回滚、`.new` 超时、旧 JDK 备份恢复、DryRun 保持 JDK 夹具行为）。 |
| 0.62 验证缺口 | **未证** | 未实机启动游戏；92 Mod/旧存档/战斗实机 A/B 未测；UAC 管理员启动未实际授权；真实闪退/OOM 未触发（合成崩溃缓存夹具）；自更新 0.61.5→0.62.0 真实大包下载/覆盖未端到端；GPU 渲染优化无真实 GPU 游戏内帧率 A/B；同屏全屏暂停动效、UI 全页人工截图、折叠/复制日志未逐项记录。 |
| 口径 | 已锁定 | 默认显示器最高刷新率=**程序刷新率上限**（30–500Hz），非游戏 FPS（游戏默认 360）；内存推荐动态（8G 够用/推荐上限约 12G）；**修改不设硬上限**（无 12G/128G 上限），超过 12G 仅弹确认/警告、不阻止写入（取消不写、确认写并 `log.Warn`），界面范围放大到 int MB 安全值、≥512MB 保留；UI 默认 G、单位按钮 G→MB→KB→G；高级页「采用推荐内存并应用」。 |

## 0. 0.61 历史验证记录（2026-12-20 早期构建 155 源；当前 live 为 0.61.5 159 源/151 PASS，见 [RELEASE-READY-0.61.md](RELEASE-READY-0.61.md)）

| 验收项 | 状态 | 说明/证据 |
|---|---|---|
| 0.61 早期构建（155 源，历史） | 已部署（当时），已被 0.61.5 取代 | 155 源全量构建：MAIN_COMPILE_OK sources=155 / Java 120 PASS / TEST 49 / AGENT_*_SMOKE_OK / 离线类加载 LOAD_OK（ImportantPeople/CampaignEngine/BaseLocation/Economy/Faction/Market/StarSystem/ContrailEngineV2）；当时 core=`4E3D7290…` / agent=`F7496A3D…`；当前 live 0.61.5 为 159 源/151 PASS，见上。**无该构建实机帧率/GC/兼容数据** |
| 0.61 P0 基线（非当前构建） | 已采 | campaign P0 稳态 avg 227.8–253 FPS / 1% low 91.5–127 / p99 7.3–8.9ms（attempt2，本地验证记录）；mission 战斗 P0 avg 65–120 / p99 13–20ms / 1% low 22–95（attempt3，`baseline-attempt3-combat`）；**非 125% 旧存档 + 800 规模生涯战斗**，用户口述 200+/250 未按正式场景复测 |
| 0.61 P1/P2/P4 合并构建实测（已回退） | 无收益/部分回退 | final-combined-run（16:15–16:19）：campaign avg 213.8（较 P0 -6.1%）/1% low 80.6（-11.9%）；combat avg 92.6（-6.5%）/1% low 55.4（+17.6%）/p99 15.16ms；19 worker，总 effective 13.7–14.2%；已回退 P0，后改 lean→全量（当前构建未实机） |
| 0.61 已实现（源码/已部署） | 部分完成 | P1 main-helping/静态 CallState/ChunkTask 池；P2 FrameBatch 接管 People/Faction/Entity/Fleet（Market/Economy 已迁移并随 155 源构建部署；`aggressiveScriptParallel=false`）；P3 GenirBatch（离线 61 PASS）+ ContrailScratch；P4 Faction/StarSystemId/ObjectRepo/Fleet 缓存修复/CollisionGrid scratch/ManagerProbe 修复/CommodityBatch 线程安全+热路径 |
| 0.61 审计脚本 | 本审计已运行 PASS | `analyze-baseline.mjs --self-test` **12** 项 PASS（已兼容 phase `effective=` 带/不带 `%`）；`mod-compat-matrix.mjs --self-test` 6 项 PASS；`manager-probe-audit.mjs --self-test`、`--lab --strict` PASS；`jfr-hotspot-audit.mjs --self-test`、`--dir 本地验证记录/0.60/jfr --top 10 --strict` PASS（5 文件）；`lean-perf-audit.mjs --self-test`、`--work 本地验证记录/0.61 --strict` PASS（5 目录）；`p0-probe-summary.mjs --self-test` PASS |
| 0.61 未证 | 未做 | D7 目标（FPS/1% low ≥2x、CPU 有效利用率 ≥50%）未达/未验；当前全量构建实机 FPS/GC/GC 暂停/占用；wave4 真实战斗（repo-getlist-cache 修复后）；旧存档读档；92 Mod 逐项回归；800 生涯战斗；截图/画质等价；4K 实机；P5 发布回归 |

## 1. 0.60 已确认验收口径

- P0 + P1 必交；P2 按实测选做。
- 重负载有效占用 ≥80–90% 硬目标；空闲允许降载不空转；冲突时有效占用优先、帧时间允许小幅波动。
- 星域 + 战斗统一并行底座；Intel/AMD 与不同核数自动适配；本机 Intel 实测、AMD 6C12T 用日志/受限模拟；游戏由用户自行启动。
- AI 语义不要求与 0.50.5/官方逐帧等价；可改 AI 逻辑，但玩法合理、无明显退化。
- 旧存档**必须可加载**；允许增改存档数据但先备份可回滚。
- Mod 兼容 = 官方 API + 当前 **92 个启用 Mod 全量硬验收**；Mod 回调/GL/存档/UI 必须主线程。
- 默认自动开启、高级菜单可调可回退；时间分片按收益实验、默认谨慎可回退。
- 构建/部署/live 修改须先写 [CHANGELOG.md](CHANGELOG.md) 并取得用户同意；发布/部署前不得自动连续进行。

## 2. 当前验证状态（2026-12-20 审计快照）

| 验收项 | 状态 | 说明/证据 |
|---|---|---|
| 0.60 源码静态审计 | 已做（只读） | 核对 `PerfRuntime`/`ParallelMetrics`/`CpuTopology`/`GalaxyParallel`、`CommodityBatch`/`MarketBatch`/`StarSystemSchedule`、`GalaxyAgent`、`GalaxyKernelModPlugin`、config（含新增 `parallelMetrics`/`wave4BvhCertified`）、`GalaxyBvhGuard`（12:28）、`GalaxyJarConverter` 固定 entry time（12:30）、`OperationLock`（12:26）、`ComponentManager` JDK/EnsureAgent/EnsureEnabledMod（12:31）、验收脚本（12:22–12:23）；发现见 LIMITATIONS/0.60 验收记录 |
| Java 构建与单测（含 `GalaxyParallelTest`、`CollisionGridBvhTest`） | **0.61 构建 120 PASS（维护者/CHANGELOG）；本审计未复跑** | 0.61/0.61.5 断言 20→19/12→11/8→7/4→3/3→2/1→1/64→24（`RESERVED_CORES=1`）；0.60 的 20→18 已过时；`TEST 49`、`AGENT_*_SMOKE_OK`、离线类加载 LOAD_OK 见 CHANGELOG 末尾；**当前全量构建未实机** |
| C# 构建与夹具（`test/core/*.cs` 6 文件） | **未构建/未运行** | 历史 0.50 记录 C# 夹具通过（如 51 PASS）仅作历史；0.60 未重跑 |
| 转换器 check / patch / restore / 回滚（`Test-ConverterRollback.ps1`） | **0.60 未运行** | 历史 0.49/0.50 有记录；0.60 配置/源码改动后的结果未验证 |
| 0.60 工具新增（Miko 自动回退、内置预置包、helper 自动替换、选择式卸载） | **上一轮隔离验收 22/22 PASS（维护者报告/落盘）；本轮改动后待重跑；未实机** | 本地验证记录（12:24）22 PASS / 0 FAIL：A–F 16 项 + G1 Miko 回退/H1 staged replace/U1–U3 选择式卸载/J1 内置组件；脚本快照隔离、真实游戏目录只读；`GalaxyJarConverter` 固定 ZIP entry time `1609459200000L` → 重复安装 `patchedHashChanged=False`；本审计未复跑、未实机；Mikohime 许可 `NOASSERTION` 未解决 |
| 92 Mod 兼容回归 | **未验收（0/92）** | 仅完成静态盘点矩阵（0.60 兼容矩阵（历史记录）：高 12/中 75/低 5，92 全列，状态全部未验收）；无一 Mod 做 0.60 实机回归 |
| 旧存档可加载/可回滚 | **未验证** | 0.60 要求旧存档必须可加载；当前未用备份旧存档做 0.60 实机验证；改存档数据前必须先备份 |
| 有效占用 ≥80–90% / 空闲降载 / 帧时间 P95-P99 | **无实测数据** | 指标定义与步骤已落地 0.60 指标口径（历史记录）；脚本自测 PASS；`parallelMetrics=true` 每 5s 写 `logs/galaxy-parallel-metrics.log`（仅 PerfRuntime 窗口；维护者报告 120 PASS BVH 测试），仍无逐帧/整机有效占用数据与真实基线 |
| 统一并行底座 / 空闲降载 / 自适应时间分片 | **统一池代码已接；空闲降载/自适应分片未实现** | 战斗 Wave4 经 `CombatWorkerPool` 适配器共用 PerfRuntime（不再独立 6 线程池）；Wave4 通过 `GalaxyBvhGuard` 以 `galaxy-bvh-ai-readonly` 认证（`wave4BvhCertified=true`），不伪造 collision-grid；**wave4 实机并发未验证**；空闲降载/动态缩池未做；marketDivisor=4 为固定分帧非自适应 |
| 指标分析脚本自测 | 已运行 PASS（**12 项断言**） | `node tools/audit/analyze-baseline.mjs --self-test` → `GK-AUDIT-BASELINE-060 SELFTEST_OK checks=12`（phase `effective=` 兼容 `%?`） |
| Mod 矩阵脚本自测与生成 | 已运行 PASS（6 项断言；92/92 解析） | `node tools/audit/mod-compat-matrix.mjs --self-test`；`--game-root <游戏根> --strict` 生成 92 行（enabled=92/unique=92/resolved=92，hash `4c815dd88fc7006d`） |
| 文档门禁 | 交付前运行 | `node <docs-maintenance> --root <工程根> --check` 须 0 unregistered/missingStale；见本次交付结果 |
| 0.60 UI/版本/4K/动画 | **历史状态（0.60 轮次）** | 当时记录：UI smoke=0、维护者报告 2560x1440 无重叠/UI 空闲 CPU 1.76%→0.16%；3840x2160 未验；0.61 全量构建的 UI smoke 结果未单独列于 CHANGELOG，按未复测处理 |
| 游戏内 0.60 验收（启动/战斗/星域/92 Mod/长时） | **未做** | 由用户自行启动；维护者/用户按本文与 METRICS 步骤补数据，审计不启动游戏 |

## 3. 0.60 必验清单与通过条件（给 维护者/构建方）

1. **构建**：授权后在本地构建，Java `javac --release 17 -Xlint:all -Werror` 0 错 0 警；C# .NET Framework 4.0 csc 0 错 0 警（历史命令：`pwsh -NoProfile -File <交付包>\build.ps1`，可用 `-JdkHome <游戏根>\jdk-28+13`；以 `build.ps1` 实际参数为准）。
2. **单测/夹具**：`build.ps1` 内测试入口（历史 `perf.galaxy.test.TestMain` 与 `test/core` 夹具）全部通过；记录实际 PASS/FAIL 数与源码版本；不得引用旧数字替代。
3. **92 Mod 全量硬验收**：按 0.60 兼容矩阵（历史记录） §4 对全部 92 项逐项执行并更新状态；重点 Nexerelin/LunaLib/MagicLib/GraphicsLib/LazyLib/BoxUtil/Particle Engine/DetailedCombatResults/Ship Mastery System/Hypernova/VramOptimizer/galaxy_kernel。
4. **旧存档**：先备份（含存档与配置），用 0.60 变更前的旧存档进入生涯并重载；若增改存档数据，验证可回滚；记录存档/备份位置（不写个人路径到公开文档）。
5. **性能指标**：按 0.60 指标口径（历史记录） 采集重负载/战斗/空闲窗口；用 `tools/audit/analyze-baseline.mjs --input <日志> --json --strict`（默认门槛：帧样本 ≥1000、有效占用 ≥80%；P95/P99 与 worker 占比门槛由 维护者/用户确认后传入）；无数据不通过。
6. **回滚演练**：converter restore（`.bak`/`.state`）、配置回退（`marketDivisor=1`/关闭并行/Wave4 关闭）、存档备份恢复；记录结果。
7. **日志扫描**：无 `ClassFormatError`/`VerifyError`/`NoClassDefFoundError`/`ExceptionInInitializerError`、无 `perf.galaxy` 新增异常；92 项 Mod 相关异常按矩阵记录。
8. **发布纪律**：任何构建/部署/发布前先写 CHANGELOG、取得用户同意并备份；不自动连续构建/发布。

## 4. 测试清单（源码位置，不在本审计运行）

- Java：`test/perf/galaxy/test/GalaxyParallelTest.java`（5 项：worker 策略/拓扑/结果一致/小任务/指标）、`test/perf/galaxy/parallel/CommodityBatchTest.java`、`test/perf/galaxy/schedule/StarSystemScheduleTest.java`、`test/perf/galaxy/config/GalaxySettingsTest.java`、`test/perf/galaxy/test/TestMain.java` 其余历史套件（索引/BVH/XML/Fleet/Stat/Agent 等）。
- C#：`test/core/CoreInfraTests.cs`、`GameSettingsTests.cs`、`GameSettingsServiceTests.cs`、`JavaPreferencesTests.cs`、`ModBackendTests.cs`、`ModManagerServiceTests.cs`。
- 历史结果与 0.43–0.49 各版本 live/agent 哈希、JFR/Shadow 记录见 [archive/TESTING-0.50.md](archive/TESTING-0.50.md)、[archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md) 与 [CHANGELOG.md](CHANGELOG.md)。

## 5. 验证缺口（全部未证，禁止写成通过）

- 0.60 源码改动后未构建、未运行 Java/C# 测试；`GalaxyParallelTest` 新断言没有本轮执行证据。
- 无 0.60 实机启动/新存档/旧存档/Battle/Campaign 数据；无 92 Mod 逐项回归数据（0/92）；0.60 新工具功能（Miko 回退/内置包/helper/卸载）未在真实游戏目录/进程验证。
- 内置预置包许可待复核：`mikohime.zip` 的 GitHub API license=`NOASSERTION`；`bundled/` 当前不在工程工作区，`LICENSES/` 完整性未审；Hypernova LICENSE 在线抓取可能静默失败（详见 COMPLIANCE）。
- 无有效占用、worker 有效工作占比、空闲降载、帧时间 P50/P95/P99 实测；无同场景基线对照；帧时间容忍阈值未确认。
- 统一并行底座、空闲降载、自适应时间分片未实现；AMD 6C12T 无真机；Intel P/E 权重未实现。
- PerfRuntime/Combat Wave4 并发边界仅做静态审计；Wave4 与第三方监听器（MagicLib/Ship Mastery System 等）实机回归未做。
- old-save 数据兼容与回滚未验证；存档 XML 读写/CompactStatMap 对旧存档的实际加载未验证。
- `metricsSummary` 已有周期日志（`parallelMetrics=true`，5s → `logs/galaxy-parallel-metrics.log`），但仅覆盖 PerfRuntime 窗口；仍无逐帧 `frame_ms=`/整机有效占用采集；0.60 无真实基线数据。
- 0.60 上一轮隔离验收 22/22 PASS、Java 测试 120 PASS、UI smoke=0 均为 维护者/落盘报告结果（本审计未复跑）；**本轮 UI/版本/动画/工具改动后验收/Java/UI smoke 待重跑**；真实 3840x2160、wave4 实机、旧存档、92 Mod、真实游戏 GUI 仍未验证；Mikohime 许可 `NOASSERTION` 未解决。

## 0.61 live preflight

部署/启动前静态核对（不启动游戏）：

```powershell
node tools/audit/live-preflight.mjs --self-test
node tools/audit/live-preflight.mjs
```

离线开发期间 workspace 可领先 live：使用 `node tools/audit/live-preflight.mjs --offline`，只要求 live hash/回退包存在/配置/发布清单一致，不强制 workspace src 与回退包哈希相等；部署前仍必须运行默认严格模式。

当前期望输出 `PREFLIGHT PASS checks=12 failed=0`；检查 live hash 与 CHANGELOG、158 源数量、最新回退包（当前 `package-0.61-live-158x`）的 src 哈希镜像、稳定档配置与 FLAGS 登记。

## 0.61 离线回归测试（2026-12-20）

- 构建/测试：`build.ps1` 自动跑 TestMain；当前 **151 PASS / 0 FAIL**，TEST 源文件 **61**，AGENT_*_SMOKE_OK；
- 新增 P3 覆盖：GenirBatchRegressionTest（Frame/Executor/Vertex 补丁幂等、Frame sink、BatchCommand）、ContrailScratchRegressionTest（patch 幂等/zero-copy）、GenirCommandBatcherRegressionTest（合批/flush/非合批顺序）；
- 新增 P4/批次覆盖：BatchReuseTest（BatchPartition 复用/池完整性、WorkOutcome 快照、FrameState gate/work 复用与身份跳过、BatchWork 失败停止）、BatchMetricsRegressionTest、ParallelMetricsRegressionTest、CollisionGridBvhBuildTest（无交点/单 cutter/多 cutter）、FleetViewBatchRegressionTest（begin 外直跑、反射验证 begin/enqueue 队列生命周期；并行 advance 需 LWJGL/实机）、StringCaseCacheTest、FleetCacheMetricsRegressionTest；
- 全量 audit `--self-test`：live-preflight、mod-compat-matrix、manager-probe-audit、jfr-hotspot-audit、lean-perf-audit、p0-probe-summary 全部 exit=0；
- 未实机：D7、日志/GC、截图等价、92 Mod、旧存档、800 生涯战斗仍为验证缺口；当前 live 158m 冻结，等待用户批准启动/部署。
