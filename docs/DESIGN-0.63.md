# 0.70.0 设计契约（原 0.63 开发线）· Java 25 换装 / 组件内化 / 免烘焙启动 / 探针与合批审查

> Stale: 2026-12-23 已复核 ｜ 本文件为 0.70.0/0.63 设计历史原文；**0.70.1 已取代其中涉及强制 JDK25/在线下载 Java/Miko 或 vmparams 旧启动文件/内置组件包 bundled 安装/runtime/agents/launchFiles/components 清单的条款**；0.70.1 现状以 [INDEX.md](../INDEX.md)、[FLAGS.md](FLAGS.md)、[BAKING.md](BAKING.md)、[TESTING.md](TESTING.md) 为准（已发布 GitHub Release v0.70.1；本地验证/打包并已部署本地 live；用户自备 Java 17+；启动参数自建直传；旧 Miko_Rouge.bat 仅备份改写；旧 Miko/vmparams 不读取不生成；组件可选、默认不勾选、不强制；仅保留官方最新版渠道与提示）。
> **0.70.1 取代说明（2026-12-23）**：以下正文保留 0.70.0/0.63 设计历史原文，不再作为 0.70.1 现状依据；凡与 0.70.1 口径冲突处以本说明与 INDEX/TESTING/FLAGS/BAKING 为准。
> 单一源入口：[INDEX.md](../INDEX.md)
> 依据：[DESIGN-0.62-UPLINK.md](DESIGN-0.62-UPLINK.md)、[COMPLIANCE.md](COMPLIANCE.md)、[BAKING.md](BAKING.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)、[DESIGN-0.63-COMPAT.md](DESIGN-0.63-COMPAT.md)

## 1. 用户原话与需求真源（单一真源引用）

- 用户原话（2026-12-22，交接记录:119）：

> “全面换装JAVA25，把所有组件内容融入我们自己的星核引擎，你以后专门当领导，然后烘焙也可以做成不需要烘焙的直接启动优化吗，然后探针和合批好像有副作用，你可以看看别人测试的说明”

- 拆解口径：2026-12-22 用户需求（Java 25 换装、组件内化、免烘焙直接启动、探针/合批副作用审查）；W0–W5 范围与授权边界以本契约与 [COMPLIANCE.md](COMPLIANCE.md) 为准。
- 0.62 基线（历史）：0.62.0 已发布 GitHub v0.62.0（tag/commit `aeed73a`），本地 live/package 为 0.62.0（15 项校验 PASS），未实机启动游戏；当时 bundled 为 JDK28 + FR v1.0.8 / Hypernova 1.9.10 / Mikohime / VramOptimizer v1.0.51。
- 用户新增（2026-12-22）：Combat Turbo 0.9.5（无 `.java` 源码树；MIT；内嵌 ASM 9.9.1 BSD-3-Clause）；要求并入源码、加索引并继续优化；上游 README 标注与 StarCore 硬冲突、Java 25 strict CFLH 会 SKIPPED_STRUCTURAL 19 类，须在整合中处理并如实记录。
- 调研回填：详表见 [0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md) §3.4 与 [COMPLIANCE.md](COMPLIANCE.md)。
  - **JDK25（D63-1/2）**：主选 **Azul Zulu 25.0.5.1**（CA；`bundled/jdk25.zip` 161,440,488 B/568 条目；GPLv2+CE）；真实 Zulu 25 实测 strict CFLH=true、`-Djdk.xml.maxElementDepth=300`、Miko_Simple 2 项非法参数可自动剔除、fr.vmparams 50 项可解析；W1 换装完成（jdk28 移除、manifest/NOTICE/LICENSES 同步）。最新 Zulu25 全量构建 EXIT=0（TESTS 224/0、TEST_COMPILE_OK sources=76；JDK17 本轮未单独复跑；W1 报告阶段口径 190/0）；**W1-2 硬化 259 PASS/0 FAIL**（真实 Zulu25，12 组；旧 184 基线取代）；**W1-4** 真实 Zulu25 Shenandoah @argfile exit 0/25.0.5.1；**JDK28 审计** 非备份 52 文件/170 行、生产版本判断 0（迁移/历史/夹具/旧运行产物，待清理项见 TESTING）；备选 Temurin 25 未随包。**未跑**：完整游戏启动（启动验证由用户最后自做，我方未实机启动）、安装器端到端、旧存档 XML 回归、GUI 实点。**`CompilerDirectivesFile` 探针缺陷已修复**：`FileOptions` 已加入 `CompilerDirectivesFile`（修复后硬化 harness failures=0，待维护者最终复跑确认；详见 LIMITATIONS）。
  - **CT 0.9.5（D63-18）**：**近全量源码并入（2026-12-23）**：上游源码编译 **92/93**（236 class）+ **1 adapter 覆盖**（`CombatWorkerPool`）= **93/93 覆盖**；CFR/Vine 回退 **0/93**；Vineflower 1.11.1 接手 46 个原 CFR 文件（24 个做小类型/泛型/局部修正）；mod 4/4→8 class；最终 CT 自身类 238（236 source + 1 adapter + 1 新增 `GalaxyBvhGuard`），vendor CT 自身类未变 0 类；**仅 shaded ASM 9.9.1（143 类）保留二进制（BSD-3，许可证保留）**；unshaded ASM 9.11.1 78 类；组合 agent 812 entries；最新 Zulu25 B7 构建 agent jar 1,648,521 B SHA256 `65e690616878390ecc20551b59af7b5ba52d071d0fc36d11e2aab270eb3ddb53`、mod jar 25,265 B SHA256 `8a036f8add9c158327b99486b805c86401b1c52ca09783fc3d9f9a345f1e8f8c`；own-bundle 守卫仅跳过自身 StarCore token（保留外部 CT/SSOptimizer/重复加载拒绝）；`GalaxyBvhGuard` 改用 `TurboRuntime.replaceWave4RequiredId`（marker `galaxy-bvh-ai-readonly`，不伪造 collision-grid）；MIT 更新至 0.9.5，ASM 双声明入 jar；Zulu 25/JDK17 全量构建 EXIT=0、`TESTS passed=208 failed=0`、`AGENT_CT095_SMOKE` 11/11/31/0/0（20 安全类）、`Ct095GuardTest` 6 项；**未证**：live/真实战斗/性能 A/B；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑；完整游戏 19 类 SKIPPED_STRUCTURAL 未复现；`CampaignFleet` Zulu25 无 agent ClassFormatError 已记录不归因补丁；Vineflower 24 文件人工修正未逐类证明字节码等价；启动验证由用户最后自做，我方未实机启动。
- **推进状态（2026-12-23；按实据，不虚报）**：
  - **W1**：JDK25 换装与 Zulu 25 实测/全量构建完成；最新 Zulu25 全量构建 EXIT=0、ASM 9.11.1 内嵌 78/78、**TESTS 224/0**（TEST_COMPILE_OK sources=76）、6 项 agent smoke、PATCH_DUMP_OK（JDK17 本轮未单独复跑）；W1-2 硬化 **259 PASS/0 FAIL**（真实 Zulu25，12 组）；W1-4 真实 Zulu25 Shenandoah @argfile exit 0/25.0.5.1；JDK28 非备份残留 52 文件/170 行、生产版本判断 0；W6 离线夹具 359/359（PS5.1+pwsh7 各 359/0 = 718/0；墙钟 95.21s；B2–B7 已完成）；完整游戏启动/安装器端到端/实机未跑（启动验证由用户最后自做，我方未实机启动）；外部 JDK 路径 `CompilerDirectivesFile` 探针缺陷已修复（FileOptions 加入该文件；修复后硬化 harness failures=0 待维护者最终复跑确认；LIMITATIONS）。
  - **W2**：去 Mikohime（bundled 当前 5 条目：FR v1.0.10/FRRC 0.6.1、Hypernova 1.9.11、VramOptimizer 1.0.51、JDK25 25.0.5.1；无 mikohime）+ 自有 `shared/Jdk25LaunchProfile.cs`（`jdk25-v1`）+ **CT 0.9.5 近全量源码并入**（92/93+1 adapter；shaded ASM 9.9.1 二进制；最终哈希/构建/测试见上）；本地 csc/ProfileHarness/真实 Zulu 25 参数接受/launcher 安全模式/vmparams 回退通过；完整游戏/GUI/安装器未验。
  - **W3**：免烘焙设计卡完成（R1 零烘焙默认路径+持久资源包/索引缓存为主、BC7 可选默认关、G0 先导前不承诺收益），**仅设计、未实现/未验证**；组件打包已完成并落入 bundled（FR 1.0.10+FRRC 0.6.1、Hypernova 1.9.11、VramOptimizer 1.0.51、JDK25 25.0.5.1；三上游资产按 GitHub API digest 3/3、离线 78/78、Parser 0 error）；运行时兼容/G0 未验。
  - **W4**：探针/合批审计与修复完成（非 Java + Java）：诊断指标默认关、5 个 CT 退役键删除、`safeMode=false`/`--safe-mode` 13 项、`hotspotProbe` 行为/诊断拆分、`marketSkipGate` 修复、`frameBatch=false` 真关、重试/异常修复、Genir 版本审计；本地 harness/launcher/csc/测试通过；**实机 A/B/帧时回归未跑**（启动验证由用户最后自做，我方未实机启动）。
  - **W6**：C4 已补全（B7：**55/55**；T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45 项计划全覆；最新 Zulu25 TESTS 224/0）；C1–C3 已实现（w6b + B1–B7：统一入口 `Configure-GalaxyEnv.ps1` + **6 模块** Plan 408/Apply 464/Verify 89/Transforms 405/Compat 141/Common 358 行；**26 条迁移/清理规则**（20 执行型+4 映射+2 只报告）；`-Strict`/`--strict`、`-Consent/-Confirm`、退出码 0/2/3/10/11/12/20/21/22、stale txn 崩溃恢复、`-AfterSelfUpdate` 自更新联动、在线 JDK `file://` 夹具、FirstRun 同步闭环含 patch-jar、DryRun 动作/不变量、启动链只读告警+vmparams 去重；离线夹具 **359/359**（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s；B2–B7 已完成）、C# 编译 0 错 0 警、ProfileHarness failures=0；用户配置/参数逐键逐字节保留；卸载默认保留用户配置、`-PurgeUserConfig` 显式清除；托管 agent 统一顺序 galaxy→hypernova→fr-resource-cache→fr；未实机、真实安装器/真实网络/GUI/TTY 未跑；残余见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5；发布前待维护者独立复验）。
  - **W7**：全面优化推迟到 **0.70.0 之后**；发布卫生脚本调整（dry-run 66/66，仅以当时 0.62.0 输入验证）已完成。
  - **W5**：0.70.0 文档/许可/公开去敏进行中；公开文档子集见 [README.md](README.md)；0.70.0 未发布/未部署/未打包/未实机；启动验证由用户最后自做，我方未实机启动。
- 本设计不替代用户最终决策；与用户新指令冲突时以用户最新指令为准。

## 2. D 编号需求（D63-1～D63-17）

| 编号 | W | 需求 | 来源（可追溯） | 交付物 / 可核点 |
|---|---|---|---|---|
| D63-0 | W0 | 基线冻结与 0.70.0 设计：只读复核 交接记录/参考图/SSO 说明/现有 docs；产出 DESIGN-0.63 与 0.63 许可盘点；确认范围/授权；**不碰 live、不改代码/配置/备份** | 交接记录 §3.2 W0（L138）、开发说明 §2（L18-19） | 本文件 + 许可盘点 + 回读证据；写集不重叠 |
| D63-1 | W1 | **Java 25 全面换装**：bundled 运行时由 JDK28（28+13-ea）换为 JDK25 LTS；**选社区评价最好的版本**（需外部推荐证据）；先核许可与可下载源，不猜 | 用户原话「全面换装JAVA25」；交接记录 L139 | 选型记录（版本/许可/官方直链/SHA256/社区依据），未证标注 |
| D63-2 | W1 | JDK25 探测与保底：`ComponentManager.EnsureJdk*` 路径/版本校验、旧 Java 拒绝、`JvmArgumentSanitizer` 用**真实 JDK25** `java -XX:+PrintFlagsFinal`/`@argfile -version` 实测校验（JVM 无 `--check-argfile`；launcher 的 `--check-argfile` 是自身 CLI 开关；不得只改字符串）；launcher 对 `Miko_*/vmparams/fr.vmparams` 预检与中文拒绝 | 交接记录 L139-140 | 真实 JDK25 下 `-version`/`@argfile -version`/净化 0 失败日志（launcher CLI 的 `--check-argfile` 作为自身开关） |
| D63-3 | W1 | 字节码/ASM/agent/converter 兼容 JDK25（class major 69）：ASM 9.11.1 已支持 JDK28 major 72（COMPLIANCE L17），但 JDK25 需**实测**转换/agent/启动 smoke | 交接记录 L140 | TEST 编译、TESTS、agent smoke、PATCH_DUMP 全绿 |
| D63-4 | W1 | 包/清单/安装器/文档同步：`scripts/Prepare-BundledComponents.ps1`、`bundled/`、`manifest.json`、`NOTICE.txt`、`LICENSES/`、launcher/安装器、`Run-Jdk28Hardening` 改名/扩展、卸载脚本与 docs | 交接记录 L139-140 | 新 manifest/NOTICE/LICENSES、打包验证、Parser 0 错 |
| D63-5 | W1 | 回退保留：旧 JDK/失败恢复/回滚演练；Mikohime 的 JDK28 配置作用重新评估（见 D63-6/7） | 交接记录 L139-140 | 回滚演练记录 + 失败恢复测试 |
| D63-6 | W2 | **先逐项许可/能力盘点再定**：FR v1.0.8 / Hypernova 1.9.10 / Mikohime / VramOptimizer v1.0.51（+ MixinFR 排除项）逐项版本、来源、许可、能力、可否合入/再分发；**盘点未完成前不合入** | 用户原话「把所有组件内容融入我们自己的星核引擎」；交接记录 L140、L147-152；开发说明 L17 | [0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)（4/4 组件 + 1/1 MixinFR + JDK25 候选） |
| D63-7 | W2 | **许可红线**：MixinFR 1.2.5 为 **GPL-3.0 组合体**不并入/不拷贝源码；Mikohime 许可 **NOASSERTION** 不能盲目再分发；Hypernova 无源码仅发行包；只合许可允许的代码或做 clean-room/自有实现；保留第三方 notices | 交接记录 L140、L150-152；COMPLIANCE L23-32；探针历史记录 L67-68、L85-89 | 逐项处置表与依据原文行号 |
| D63-8 | W2 | 能力内化目标：FR/Hypernova/Mikohime/VramOptimizer 能力由星核自身/内置模块承担，外部 mod/组件不再必需；逐项结论须为「合入 / 内置可选 / 自有实现 / 剔除」之一；默认关闭不稳定项（Hypernova `textures.lazy.enabled` 默认关）；不破坏 92 Mod/旧存档兼容 | 交接记录 L140、L130；前期设计决策 D3（画质等价）/D8（兼容底线） | 逐项决策 + 开关默认值 + 兼容/回归测试 |
| D63-9 | W2 | 无法合入时说明替代方案与缺口，**不假装已内化**；残留缺口进 UNFINISHED/未证清单 | 交接记录 L140、L222 | 缺口清单（逐项） |
| D63-10 | W3 | **免烘焙直接启动**：把「一键烘焙/组件工坊」从用户必经步骤改为启动自动应用或后台预生成（保留首次自动备份、原子替换、失败回滚、可恢复；后台生成纹理缓存不阻塞/不损坏游戏；首次启动耗时/进度提示；旧安装平滑升级；保留高级手动修复/卸载入口作保底） | 用户原话「烘焙也可以做成不需要烘焙的直接启动优化吗」；交接记录 L141、L144（术语：烘焙=组件工坊/一键烘焙+纹理缓存） | 全新安装→直接启动路径 + 失败回滚模拟 + 二次启动缓存命中 |
| D63-11 | W3 | 免烘焙安全边界：不改变原版配置/存档；离线/安装模拟+构建测试；不能实机时写明验证缺口 | 交接记录 L141 | 验证报告（命令/分母/环境/缺口） |
| D63-12 | W4 | **探针/合批副作用审查**：列出全部探针（FrameProbe/ManagerProbe/HotspotProbe/RenderProbe 等）与合批（GenirBatch/FrameBatch/VertexInterceptor 等）及**默认开关**（对照 docs/FLAGS.md：`hotspotProbe`/`genirBatch`/`frameBatch` 默认 true；`method-timing`/`telemetry`/`patch.mod-profiler` 默认 false） | 用户原话「探针和合批好像有副作用，你可以看看别人测试的说明」；交接记录 L142、L184；FLAGS L50-66、L92 | 探针/合批清单（名称/默认值/作用/风险） |
| D63-13 | W4 | 对照 SSOptimizer 0.3.3 测试说明/参考图脚注：Wave4 并行 AI/脚本覆盖有限（约 **-2.8 ms/帧**，worker 利用率约 **12%–18%**）、渲染与 FR 受主线程/单核限制、Hypernova `textures.lazy.enabled` 默认关闭；做量化差异对照表；**第三方自测不采信为已证** | 交接记录 §3.1（L127-132）、L142、L223（术语 SSO=SSOptimizer 0.3.3） | 对照表 + 来源标注（参考图/原帖待证） |
| D63-14 | W4 | 可复现 on/off A/B 与视觉/逻辑等价测试（含 92 Mod、旧存档、截图/帧时/GC/JIT/日志）；找出副作用（性能反降、渲染差异、状态/顺序/fence、兼容/崩溃）并对风险项默认关闭或修复；**不默认开启诊断探针**；关键项可一键关闭；未实机明确写「未证」 | 交接记录 L142、L52、L184 | 证据报告（命令/分母/环境/未证）+ 开关回退路径 |
| D63-15 | W5 | 整合验收/文档：构建一次、全部测试/门禁/最坏安装/打包复跑；更新 INDEX/README/CHANGELOG/CHANGELOG-HUMAN/TESTING/LIMITATIONS/UNFINISHED/FLAGS/BAKING/COMPLIANCE + 新 DESIGN-0.63；隐私去敏；更新 release report/SHA256SUMS | 交接记录 L143、§4.3（L170-175） | 验收汇总（真实分母）+ 去敏扫描 0 命中 |
| D63-16 | W5 | **发布授权**：仅在用户明确同意后 commit/push/tag/GitHub Release/本地部署；部署前备份/回滚演练；**0.62 发布授权不延展到 0.70.0** | 交接记录 L10、L12、L143；开发说明 L16；记忆 critical 发布流程（2026-12-19） | 用户同意记录 + 备份/回滚演练证据 |
| D63-17 | W0-W5 | 原 W0 只读调研/文档边界；后续 W1/W2/C4/W6 实现卡按 维护者 派单与各自写集推进（改前备份、不覆盖备份）；仍不得改 live、禁止新子智能体/commit/覆盖备份/移动活动路径/删用户文件/打印 token/内部信息进公开物；发布/部署/改 live 需用户明确同意 | 开发说明 L18-19；交接记录 §4.3-4.4；W1 实现报告 `jdk25-impl.md` | W0 只读证据保留；W1 本地换装已做，live 未改 |
| D63-18 | W2（新增） | **Combat Turbo 0.9.5 源码内化**：按用户要求并入 0.9.5 源码（升级现有已合并的 CT 0.9.3 类，COMPLIANCE L19）、加索引（COMPLIANCE/CHANGELOG/README/许可证盘点已按 0.70.0 与 CT 近全量源码并入更新）、继续优化；**先解 StarCore 硬冲突**（CT README L12/L225-232：只能二选一；StarCore-first 报 `CONFLICT_STARCORE_DETECTED` 不生效；CT-first 经共享 `io.combatturbo.agent.AgentMain` latch 双方 halt）与 **Java 25 strict CFLH 限制**（Temurin 25 启动冒烟 `strict=true java=25`、19 条 `SKIPPED_STRUCTURAL`；全部 35 项优化需 Java 17/21/24，README L219-223）；保留 MIT + ASM 9.9.1 BSD-3 声明；**CT 0.9.5 近全量源码并入已完成（92/93 + 1 adapter；shaded ASM 9.9.1 二进制）；COMPLIANCE 据实更新，不宣称完整游戏/live 验收** | 用户新增要求（维护者 补充，2026-12-22）；CT README/CHANGELOG 0.9.5；COMPLIANCE L16-21 | 源码并入 + 冲突/CFLH 方案 + 索引 + 回归证据；许可结论见 [0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md) §3.2 |

## 3. 范围与授权边界

### 3.1 原 W0 只读阶段（历史记录；后续实现由 维护者 派单推进）
- 只读调研与文档：DESIGN-0.63.md、0.63-LICENSE-INVENTORY.md、docs/README.md 登记；回读核验。
- 只读核对：bundled/ 清单与许可原文、docs 现有口径、参考图（本地验证记录）、本地验证记录（已产出；2026-12-22 W5 回填）。
- **允许**：独立副本实机 A/B（先取得 维护者/用户确认）；**不得改 live**（live=`游戏安装目录`）。

### 3.2 原 W0 范围外 / 未授权（不得擅自）
> 注：以下为 W0 只读边界；W1/W2/C4/W6 实现卡已由 维护者 另行授权推进（各自写集、改前备份（本地保留）），不代表可发布/部署/改 live。
- 不改任何源码/配置/live/备份；不 commit/push/发布/部署；不覆盖备份；不移动活动项目路径（`项目仓库`、`发布区` 既有结构）；不删除用户文件；不新建子智能体；不打印/写入 token。
- 0.70.0 的任何发布/部署/改 live 均需用户**当次明确同意**；0.62 授权不延展。
- 不把非公开文档/本地验证记录/人员信息/本地路径带入公开物（收款码按用户要求可保留）。
- 公开再分发第三方组件前必须完成许可复核：Mikohime（NOASSERTION）未取得作者许可前不得公开分发含 `mikohime.zip` 的包；MixinFR（GPL-3.0）不并入。

### 3.3 建议推进顺序（交接记录 L145，待 维护者 建任务树正式派单）
W0 设计 → W1/W2/W4 只读调研并行（W2/W3 依赖 W1 运行时/JDK 决策，先设计评审）→ W3 实现 → W5 整合验收/发布（需授权）。每项先派「只读调研+方案」卡，再派实现卡。

## 4. 文件边界与写集（按角色；详见 交接记录 §2.3、§3.2）

| 角色 | 写集（按工作项收窄，不得互写） | 0.63 职责 |
|---|---|---|
| 维护者 | 设计/索引/集成/任务树/发布 | 需求拆解、工作项、集成、验收复核、发布/回滚决策、文档/记忆总控 |
| 文档审计（本项） | `docs/DESIGN-0.63.md`、`docs/0.63-LICENSE-INVENTORY.md`、`docs/README.md`（登记） | 设计契约、许可盘点、质量/文档审计、证据与未证清单 |
| 引擎工程 | `src/perf/galaxy/**`、`converter/**`、ASM/agent/render/batch 相关、`core/EngineVersion.cs`、`core/Game/CompatibilityChecker.cs`、`core/UI/ConsoleShell.GitHub.cs`、`build.ps1` 版本段 | Java/ASM/agent/JAR 转换与组件内化 / 探针合批正确性；**Combat Turbo 0.9.5 源码并入与硬冲突/CFLH 处理（D63-18）** |
| 性能审计 | `core/CpuAutoTune.cs`、`core/CpuTopology.cs`、launcher CPU 段、`shared/MemoryAdvisor.cs`、审计工具/报告 | JDK25 启动参数/GC/CPU A/B、探针开销/副作用、后台 BC7/缓存/启动耗时 |
| 兼容性工程 | `shared/JvmArgumentSanitizer.cs`、launcher 净化段、`core/ComponentManager.cs`、`scripts/Install-GalaxyKernel.ps1`、战斗容器相关 Java | JDK25 安装/探测/净化/旧 Java 拒绝/回滚、战斗容器兼容 |
| 发布工程 | `scripts/New-ReleasePackage.ps1`、`scripts/Prepare-BundledComponents.ps1`、`src/perf/galaxy/batch/**`、`docs/发布工程记录` | bundled 包/manifest/哈希、免烘焙启动流程与升级、帧级批次依赖/开关 |

> 注：以上为 交接记录 §2.3/§3.2 的规划写集，**最终以 维护者 工作项与 Team 工作列表 write_scopes 为准**；文档审计 实际写 docs/DESIGN-0.63.md、docs/0.63-LICENSE-INVENTORY.md、docs/README.md、docs/MOD-COMPAT-API.md、docs/DESIGN-0.63-COMPAT.md 与 本地验证记录；W1 实现写集与备份见 `jdk25-impl.md` L24-75；C4 实现写集见 本地验证记录；未改 live。

## 5. 回滚方案（每项先写回滚点，再实现）

| 工作项 | 触发条件 | 回滚步骤 | 证据/校验 |
|---|---|---|---|
| W1 JDK25 换装 | 真实 JDK25 参数校验/旧 Java 拒绝/转换 smoke 失败；或启动异常 | 保留旧 JDK28 备份（`.bak-galaxykernel-<stamp>` 既有模式，BAKING L22/L27）；恢复 `bundled/jdk28.zip` + `manifest.json`/`NOTICE.txt`/`LICENSES/`；`EnsureJdk25` 失败时恢复旧目录；回退 bundled 包/安装器到 0.62.0 版本 | `--check-argfile` exit 0、失败恢复夹具 PASS、manifest/hash 复核 |
| W2 组件内化 | 合入后回归失败、许可不清、92 Mod 兼容异常 | 内置第三方包保持可选/可禁用；不把任何组件改为必需；新代码走开关回退；不删除第三方原件与 notices | 逐项许可处置记录 + 回归/冒烟结果 |
| W3 免烘焙启动 | 首次启动失败/缓存生成失败/损坏风险 | 首次自动备份 + 原子替换 + 失败回滚；保留高级手动修复/卸载入口（`Uninstall-GalaxyKernel.ps1`）；启动自动应用可关闭并回退到 0.62 手动烘焙 | 全新安装→直启、失败回滚模拟、二次启动缓存命中 |
| W4 探针/合批 | 性能反降、渲染差异、状态/顺序/fence、崩溃/兼容问题 | 风险项默认关闭；一键关闭（`-Dstarsector.galaxy.hotspotProbe=false`、`genirBatch=false`、`frameBatch=false`、`aggressiveCampaignParallel=false` 等，FLAGS §2.1/§5 L97）；诊断探针默认不开（FLAGS L50） | on/off A/B 报告；build/tests/smoke 0 失败 |
| W5 验收/发布 | 门禁/测试/去敏失败或用户不同意 | 未获用户同意不 commit/push/部署；部署前备份（0.62 部署回滚路径实测生效，UNFINISHED L8）；任何发布失败回到上一版本并保留 `.bak` | 发布包去敏扫描 0 命中、SHA256SUMS、回滚演练记录 |

## 6. 验收判据（带分母；0.62 已知基线 → 0.63 要求）

| 编号 | 判据 | 0.62 基线（真实分母） | 0.63 要求 | 当前状态 |
|---|---|---|---|---|
| D63-1 | JDK25 选型证据完整（许可/官方直链/SHA256/社区评价） | — | 1/1 套证据落盘；未证项标注 | **选型/下载/实测/本地换装已完成（W1）**：Zulu 25 主选（SHA256 `01C1C4CF…20845E`），strict CFLH=true 实测、XML 深度默认 100/300 修复实测、`jdk25.zip` 161,440,488 B/568 条目；备选 Temurin 25；W1-2 硬化 259/0、W1-4 Shenandoah/JDK28 生产判断 0、最新 Zulu25 TESTS 224/0；**未跑**完整游戏/安装器端到端/实机；未发布/部署 |
| D63-2 | 真实 JDK25 下 `java -version`/`--check-argfile`/净化/旧 Java 拒绝 | 真实 JDK28 `--check-argfile` exit 0、removed=4；JDK28 强化 184 PASS/0 FAIL（历史 0.62；0.70 当前 W1-2 259/0） | 真实 JDK25 复跑全绿（新分母 ≥ 184 项，实测 259/0）；strict CFLH/旧存档 XML 深度/三处旧 Java 拒绝口径须实测（§7） | **本地实测通过（W1 + W1-2 + W1-4）**：真实 Zulu25 下 launcher/core csc 0 错 0 警、sanitizer `failures=0`、旧 Java 24/17 拒绝、PS5.1/PS7 Parser 16/0；**W1-2 硬化 259 PASS/0 FAIL**（RUN_EXIT=0，12 组；旧 184 基线取代）；**W1-4** 真实 Zulu25 `-XX:+UseShenandoahGC -Xms/-Xmx` @argfile exit 0/25.0.5.1，launcher `--check-argfile` `ARG_OK`/`gcSource=user`/`heapSource=user`；JDK28 非备份残留 52 文件/170 行、生产版本判断 0；**未跑**完整游戏/安装器端到端/实机；外部 JDK 路径 `CompilerDirectivesFile` 探针缺陷已修复（FileOptions 加入该文件；修复后硬化 harness failures=0 待维护者最终复跑确认；LIMITATIONS） |
| D63-3 | ASM/agent/converter 处理 JDK25 字节码 | TESTS 151/151 PASS、TEST 编译 61 源、5 项 agent smoke、PATCH_DUMP_OK（交接记录 L50、UNFINISHED L10） | 同分母全部复跑通过；JDK25 实机/离线证据；星核约 50 个 ASM transformer 无 strict CFLH 点号名守卫、CT ASM 9.9.1 仅 V25/V26（合并建议保持 9.11.1）须处理 | W1 真实 Zulu 25 全量构建已过（TESTS 190/0、AgentSmoke 5 项、PATCH_DUMP_OK；ASM 9.11.1 内嵌 78/78；`本地验证记录:19-39`）；W2/W4 后整合全量构建未重跑；约 50 transformer 无守卫/完整游戏 strict CFLH 风险仍待处理；CT 0.9.5 已由 W2 部分源码内化（CT095-063-IMPL），完整游戏 19 类复现未跑 |
| D63-4 | 打包/清单/安装器 | verify-packaging 87/87（main=88/mod=13/bundled=13）、公开 manifest 57/57、Parser PS5.1/PS7 0 错 | 按 JDK25+组件调整后复跑 0 失败；0.70 新分母待最终打包复核（W3 打包资产/离线校验 3/3、78/78 已过） | 打包脚本 Parser PS5.1/PS7 0 错；W3 资产/离线校验 3/3、78/78；W7 发布卫生 dry-run 66/66（旧 0.62 输入）；**未跑完整 verify-packaging/安装器端到端**，待最终打包复核 |
| D63-4b | 最坏安装模拟/部署 | 最坏安装 33/33 PASS、GAP 0/FAIL 0；本地部署 15 项校验 PASS（UNFINISHED L8/L12） | 仅用户授权后部署；同分母复跑并演练回滚 | 待授权 |
| D63-6/7 | 许可盘点与红线 | — | 4/4 组件逐项 + 1/1 MixinFR 排除结论 + 1/1 JDK25 选型（Zulu 主选未证项标注）；原文可核 | 盘点完成；JDK25 选型/许可/SHA256/strict CFLH/XML 实测回填（Zulu 主选，W1 本地换装）；CT 源码来源未证（无 `.java`） |
| D63-8 | 组件处置与不稳定项默认关 | Hypernova `textures.lazy.enabled` 默认关（README-install L109、交接记录 L130） | 4/4 组件逐项处置（合入/内置可选/自有实现/剔除）；不稳定项默认关 1/1；92 Mod/旧存档兼容（实机未证） | W2 已实现本地部分（去 Mikohime + 自有 JDK25 启动参数；csc/ProfileHarness 通过；`本地验证记录:9-12,21-43`）；未全量构建/未实机；新装启动与 Mikohime 旧目录兼容未证 |
| D63-10/11 | 免烘焙启动 | 0.62 一键烘焙需用户点击（DESIGN-0.62 D62-6）；VramOptimizer 仅交互 GUI、无无头 CLI（BAKING L55-56） | 全新安装→直接启动 1/1、失败回滚模拟 1/1+、二次启动缓存命中 1/1、不改变原版配置/存档 1/1；启动耗时预算（未定） | W3 设计已完成（BATCH-063-BAKING，工作项 completed；R1 零烘焙+资源包/索引缓存为主、BC7 可选默认关、G0 前不承诺收益）；**未实现/未验证**；组件打包进行中（当前 bundled 仍 FR 1.0.8/HN 1.9.10） |
| D63-12 | 探针/合批清单 | FLAGS 已列：`hotspotProbe`/`genirBatch`/`frameBatch` 默认 true；`method-timing`/`telemetry`/`patch.mod-profiler` 默认 false | 全量清单 n/n（含默认值/风险项）+ 风险项默认关/修复逐项闭环 | W4 审计/计划完成；非 Java 修正已做（诊断默认关/5 退役键清理/安全模式；`本地验证记录:7-28`）；`hotspotProbe` 默认仍 true、实机 A/B 未跑 |
| D63-13/14 | 对照 SSO 0.3.3 与 A/B 证据 | 0.61 探针/合批仅离线测试（交接记录 L53、L184）；SSO 参考图仅第三方自测（交接记录 L127-132） | 量化对照表 1 份 + on/off A/B 证据报告 1 份（命令/分母/环境）；未实机写「未证」 | **未证**（无实机；W4 审计/计划完成、非 Java 已做；实机 A/B/帧时回归未跑） |
| D63-15/16 | 整合验收/发布 | 0.62：编译 0 错 0 警、Critical 0、TESTS 151/151、agent smoke 5/5、UI smoke exit 0、最坏安装 33/33、verify-packaging 87/87、去敏扫描 0 命中（UNFINISHED L10-12、交接记录 L38） | 0 错 0 警、Critical 0、真实分母、未证清单、去敏扫描 0 命中；**用户明确同意**才发布/部署 | W5 0.70.0 文档/许可/公开去敏进行中；发布前全量验收/打包/发布待最终复核 |
| D63-18 | Combat Turbo 0.9.5 源码内化/索引 | 0.62 已合并 CT 0.9.3 类；上游自测：默认 35 项补丁、Wave4 required_ok=16/16、RC8 492 / RC10 454 PASS（未经我方复跑）；参考副本 12 文件无 .java；0.9.5 入口 CombatTurboPremain/ASM 9.9.1/硬冲突守卫 | 近全量源码并入（92/93 + 1 adapter；CFR/Vine 回退 0/93；mod 4/4→8 class；仅 shaded ASM 9.9.1 保留二进制）、own-bundle fork/`GalaxyBvhGuard` 修复、ASM 9.9.1+9.11.1 双声明、MIT 0.9.5、最新 Zulu25 全量构建 EXIT=0（JDK17 本轮未复跑 B7）、TESTS 224/0、AGENT_CT095_SMOKE 11/11/31/0/0（20 安全类）、Ct095GuardTest 6 项（required_ok 16/16 仅 seam 单测）、COMPLIANCE/CHANGELOG/README 更新为 0.70.0 | **发布准备完成/待最终打包与发布前复核**；未跑 live/完整游戏/性能 A/B；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑；完整游戏 19 类 SKIPPED_STRUCTURAL 未复现；`CampaignFleet` Zulu25 无 agent ClassFormatError 已记录不归因补丁；Vineflower 24 文件人工修正未逐类证明字节码等价；启动验证由用户最后自做，我方未实机启动 |

### 6.1 0.62 已知未证（0.63 继承，不得写成已通过）
- 未实机启动游戏；92 Mod、旧存档、战斗实机 A/B 未测（交接记录 L52、UNFINISHED L18）。
- UAC 管理员启动确认/取消未实际授权；真实闪退/OOM 未触发；自更新真实大包未端到端；GPU 渲染优化未在真实 GPU 游戏内 A/B（UNFINISHED L19-22）。
- 0.61 的 GenirBatch/FrameBatch/ManagerProbe/HotspotProbe/Contrail 等优化游戏内收益与副作用未证（交接记录 L53）。

## 7. 未证清单
1. JDK25 选型调研已产出（本地验证记录）并回填，且真实 Zulu 25 已下载/实测（本地验证记录）：主选 Zulu 25（SHA256 `01C1C4CF…20845E`、strict CFLH=**true**、默认 XML 深度 100/`-Djdk.xml.maxElementDepth=300` 修复、`Miko_Simple.txt` 2 项非法参数可自动剔除、`fr.vmparams` 50 项可解析），W1 本地换装 `bundled/jdk25.zip`（161,440,488 B/568 条目，含 `java`/`javac`/`jcmd`）；备选 Temurin 25（CT 上游 strict=true、19 类 `SKIPPED_STRUCTURAL`）。**仍未证**：W2/W4 后整合全量构建（W1 真实 Zulu 25 全量构建已过：EXIT=0、TESTS 190/0、AgentSmoke 5 项、PATCH_DUMP_OK；`本地验证记录:19-39`）、完整游戏启动/实机（0.63 未启动）、完整 184 项 hardening、安装器端到端；CT 0.9.5 在 Zulu 25 下 19 类 `SKIPPED_STRUCTURAL` 的完整清单/损失/35 项实际生效数/Wave4 `required_ok=16/16`；星核约 50 个 ASM transformer 在 strict 下的 `ClassFormatError` 风险；原版 0.98a-RC8 在 JDK25 下是否直接 ClassFormatError；Mikohime 是否支持 Java 25（仅 27/28）；Microsoft/Corretto/Oracle/JBR 25 strict 未证。Zulu strict 已有实测，不再列未证。
2. 第三方参考图与 SSOptimizer 0.3.3 测试说明未由我方复跑；交接记录 §3.1 为摘录，完整原帖/说明未证（交接记录 L131、L222）。
3. FR 上游源码可得性未证（`bundled/fr.zip` 仅 9 条目发行物，不含源码）；Hypernova 无源码；Mikohime 上游条款未取证；VramOptimizer `jars/` 内第三方许可未逐一核；Hypernova-LICENSE.txt 抓取来源/时间未证（COMPLIANCE L28）。
4. 0.62.0 未实机启动游戏；游戏内收益/副作用全部未证（见 §6.1）。
5. 启动耗时预算、A/B 环境（本机 Windows vs 参考图 Arch Linux）未定/未证。
6. 文档状态：本文件不替代实现/验收记录；0.70.0 公开文档已按发布口径去敏；完整构建/实机/安装器/回滚演练仍按 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) 的缺口执行。
7. Combat Turbo 0.9.5（2026-12-23 更新）：**近全量源码并入**——92/93 源文件编译（236 类）+ 1 adapter（`CombatWorkerPool`）= 93/93 覆盖；CFR/Vine 回退 0/93；Vineflower 1.11.1 接手 46 个原 CFR 文件（24 个人工小修正）；mod 4/4→8 类；仅 shaded ASM 9.9.1（143 类）保留二进制（BSD-3）；最新 Zulu25 B7 构建 agent jar 1,648,521 B SHA256 `65e690616878390ecc20551b59af7b5ba52d071d0fc36d11e2aab270eb3ddb53`、mod jar 25,265 B SHA256 `8a036f8add9c158327b99486b805c86401b1c52ca09783fc3d9f9a345f1e8f8c`；own-bundle/`GalaxyBvhGuard`/ASM 双声明/MIT 0.9.5；最新 Zulu25 全量构建 EXIT=0、TESTS 224/0（JDK17 本轮未单独复跑）、CT smoke 11/11/31/0/0（20 安全类）、Ct095GuardTest 6 项；**未证**：live/真实战斗/性能 A/B；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑；完整游戏 19 类 SKIPPED_STRUCTURAL 未复现；`CampaignFleet` Zulu25 无 agent ClassFormatError 已记录不归因补丁；Vineflower 人工修正未逐类证明字节码等价；启动验证由用户最后自做，我方未实机启动。
8. 2026-12-23 0.70.0 文档：公开文档已按发布口径去敏；公开文档子集见 [README.md](README.md)；本文件与许可盘点为公开设计/许可盘点的 0.70.0 版本。
9. 2026-12-23 状态：W1 JDK25 换装/全量构建；W2 去 Mikohime/自有 JDK25 参数/CT 近全量源码；W3 组件打包（FR 1.0.10/FRRC 0.6.1/HN 1.9.11/Vram 1.0.51/JDK25 25.0.5.1）+ 免烘焙仅设计；W4 探针/合批修复；W6 C4 已补全（55/55，在 224/0 内）+ C1–C3 已实现（离线 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s；B2–B7 已完成）；6 模块；26 条规则；`-Strict`/FirstRun/退出码/恢复/自更新联动；未实机；发布前待独立复验）；W7 全面优化推迟到 0.70.0 之后；**0.70.0 未发布/未部署/未打包；启动验证由用户最后自做，我方未实机启动**；完整游戏/安装器/92 Mod/旧存档/性能 A/B 未跑。

## 8. 文档信息
- 新建：2026-12-22（marker 0.70.0 文档）；公开版本：2026-12-23（0.70.0）；本文件不替代实现/验收记录；完整验证与未完成项见 [TESTING.md](TESTING.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)。
- 本文件与 [0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md) 为公开设计/许可文档；公开子集与登记见 [docs/README.md](README.md)。
