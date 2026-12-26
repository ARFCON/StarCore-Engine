# 测试与验证（0.70.1 / 0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页记录 0.70.1 历史发布基线与 **0.80.1 正式版**（2026-12-26：整合 0.80.0 十轮与 r11/r12 热修、Vulkan B 透明修复与性能 A/B、`opaquePresent`/`genirBatch` 配置键、自研 Vulkan B 署名）的本地可复现验证事实与未证边界。0.80.1 已发布 GitHub Release `v0.80.1`；0.80.0/0.71 各轮数字作为历史保留。

## 0. 0.80.1 正式版验证（2026-12-26；当前汇总）

- 口径：以下为 0.80.1 最终本地验收数字；版本 0.80.1；已发布 GitHub Release `v0.80.1` 并同步公开仓库；Vulkan B 透明/战斗体感由用户实机确认，GPU 帧时未基准。
- **构建**（`r1-build-3.log`，**EXIT=0**）：`MAIN_COMPILE_OK sources=236`、`AGENT_JAR_OK bytes=880874`、`MOD_FRONTEND_JAR_OK bytes=25630`、`COMBINED_AGENT_JAR_OK bytes=1835201`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=440832`、`TESTS passed=309 failed=0`、`TEST_COMPILE_OK sources=100`、6 项 agent smoke + `PATCH_DUMP_OK` + 索引/市场行为 smoke OK。
- **C# 核心夹具**（`r1-core-1.log`）：**17/17 夹具，263 通过 / 0 失败，compileWarnings=0**，exit 0。
- **环境验收**（`r1-env-2.log`）：`Test-GalaxyEnv -SkipPwsh` **497 PASS / 0 FAIL**，`TEST_GALAXY_ENV_OK`，exit 0。
- **安装/启动器/卸载**（`r1-ila-2.log`，pwsh 外层）：**15/15 PASS**；J1 `noBundledPackage=true componentsPreserved=true workshopRestored=true mod=0.80.1 enabled=true`。
- **UI 验收**（`r1-ui-2.log`，`-SkipScreenshots`）：**35/35 PASS**，`UI_VERIFY_SUMMARY checks=35 failures=0`、`UI_VERIFY_OK`（`uplink-no-topmost` 已按 `TopMost=false`/Owner 规则核对）。
- **FastVerify**（`r1-fv-1.log`）：**FASTVERIFY_OK，ps51 500/0 + pwsh7 500/0，totalWall=62.93s**，exit 0。
- **Vulkan B 性能 A/B（用户实机 D，2026-12-26）**：A 关 `opaquePresent` 与之前差不多；B 关 `genirBatch` 差不多/主观略顺（未证明）；C 临时移除 `fr.jar` 明显更卡 → 保留 FR、透明守卫与默认值；独立 Zink 探针守卫约 3–6µs/帧。
- **打包**（`r1-package-final3.log`）：`PACKAGE_OK version=0.80.1 sourceVersion=0.80.1 mainEntries=83 modEntries=14`；包报告 **80 PASS / 0 FAIL**；`final.zip` 5,211,697 B、SHA256 `E415215AFB269057F9FCBB9CC09D866C791C9FFA8ADBA593B2AA605E19CF236C`；`-mod.zip` 1,782,694 B、SHA256 `10F1F70E7789CC54790438BB2B644B6F8D280212C7E5A8C9ADD85A6281BAD7CA`；含 `docs/VULKAN-ATTRIBUTION.md` 与包 README 署名说明。
- **D/A 部署**（`r1-apply-final3.log`）：`ENV_OK mode=Repair actions=5`，二次 dry-run `actions=0`/exit=3；D/A 版本 0.80.1；agent jar SHA256 `b1cf56a392ac27b64622a41e043d72fb3d0a6e5c2c6af4ae22479dd2d506018c` 与构建一致；`render-backend` 保持 `vulkan`；D 配置 `opaquePresent=true`/`genirBatch=true`；`fr.jar` 已恢复；最终备份 `D-pre-0.80.1-final-20261226-185246`。
- **公开仓库 / GitHub Release**：公开 stage 同步 `files=687|docs=48|docsMd=45|rootDocs=4|bilingual=9|deps=12/12|members=0|work=0|localpaths=0`；公开仓库 main 提交与 GitHub Release `v0.80.1` 两资产（SHA256 见上）由发布流程核对。
- **未证/边界**：真实游戏内完整流程/GPU 帧时基准/战斗性能 A/B 量化未测；Vulkan B 仍实验；其他验证缺口见 `docs/LIMITATIONS.md`。

## 1. 0.80.0 开发版第十轮验证（2026-12-26；历史记录；已被 0.80.1 取代）

- 口径：以下为 2026-12-26 第十轮最终本地验证数字（代码冻结；本地打包与 D 更新待回填）；版本号保持 **0.80.0**（配置/Mod/引擎/安装器/发布包同版本），未创建 GitHub Release、最新正式版仍为 v0.70.1；本轮四组改动：折叠小球仅去 `TopMost`/启动折叠图形/`FeatureSummary` 跳过已退役、游戏内 `InteractionDialog` 推荐 Vulkan B 与临时存档策略、并行分区/会话级回退/六项默认开启、玩家舰船 `crewComposition` 参战修复；**游戏内验证由用户自行完成**。
- **第十轮最终验证记录（2026-12-26，代码冻结）**：
  - 构建（`r10-build-4.log`，**EXIT=0**）：`MAIN_COMPILE_OK sources=233`、CT `92/236 + 4/8`、`MOD_FRONTEND_JAR_OK bytes=25630`、`AGENT_JAR_OK bytes=873523`、`COMBINED_AGENT_JAR_OK bytes=1827850`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=440832`、`TESTS passed=309 failed=0`、`TEST_COMPILE_OK sources=100`、6 项 agent smoke OK、`PATCH_DUMP_OK bytes=34419 commodityBytes=13058 campaignEngineBytes=47386`。
  - C# 核心夹具（`r10-core-1.log`）：**17/17 夹具，263 通过 / 0 失败，compileWarnings=0**，exit 0。
  - `Test-GalaxyEnv -SkipPwsh`（`r10-env-3.log`）：**497 PASS / 0 FAIL**，`SUMMARY pass=497 fail=0`，`TEST_GALAXY_ENV_OK`，exit 0；含 `P.parse.ps51 errors=0`。
  - 安装/启动器/卸载验收（`r10-ila-1.log`，pwsh 外层，run `run-20261226-170245`）：**15/15 PASS**，exit 0；E1 `pathSpacesChinese=true launcher=fake17 args=39 mod=0.80.0 enabled=true legacyFiles=False`。
  - UI 验收（`r10-ui-1.log`）：**35/35 PASS**，`UI_VERIFY_SUMMARY checks=35 failures=0`、`UI_VERIFY_OK`；覆盖 `uplink-no-topmost`、`uplink-keeps-collapse-ball`、`uplink-ball-geometry-on-handle`、`uplink-retired-not-error`、`uplink-ball-square width=81 height=81` 等。
  - `Run-FastVerify -Full -Shards 6`（最终 `r10-fv-2.log`，PS5.1 外层启动）：**FASTVERIFY_OK，ps51 500/0（69.93s）+ pwsh7 500/0（68.24s）= 1000/0**，`totalWall=71.51s`，run `20261226-171137`，exit 0。
  - 类加载/脚本沙箱探针（`r10-probe/probe.log`）：`RESTRICTED_NIO_BLOCKED=true`、`PROMPT_IN_MOD_JAR=false`、`PROMPT_IN_AGENT_JAR=true`、`PROMPT_SYSTEM_LOAD_OK=true`、`PROMPT_LOG_OK=true`、`PROBE_RESULT=PASS`。
  - **待回填**：本地打包（`New-ReleasePackage.ps1 -Version 0.80.0`，`package-round10`）与 D 更新/部署的最终日志和数字；P0-EXEC 十轮的 package/D 行随回填更新。
- **第十轮代码与验收口径**：
  - **折叠小球 / TopMost / FeatureSummary**：`ConsoleUplinkWindow` 不再设置 `TopMost`，保留折叠小球；`OnHandleCreated` 在启动即折叠时调用 `ApplyCollapsedGeometry()` 修复小球图形/尺寸；`FeatureSummary()` 跳过状态为“已退役”的项，`RuntimeReportService` 将精灵/火焰合批标为“已退役”（CT 0.9.5 退役，不参与未启用统计）；UI 验收 35 项覆盖 `uplink-no-topmost`/`uplink-keeps-collapse-ball`/`uplink-ball-geometry-on-handle`/`uplink-retired-not-error`。
  - **游戏内 Vulkan 推荐与临时存档策略**：`BattleModePromptScript` 在战役 UI 空闲时触发（进入战役地图后与普通遭遇战后），`showModeDialog()` 通过 `CampaignUIAPI.showInteractionDialog(new RenderModeSelectDialog(...), playerFleet)` 打开原生对话框；`BattleRenderGuidance` 金色推荐“★ 推荐方案（实验）：Vulkan B — Mesa Zink”并给出 5 步启动步骤（选择→保存进度并关闭游戏→星核启动器重启→读取正常存档进入生涯→再进战斗时沿用 Vulkan B；普通遭遇会新生成固定临时存档 `save_StarCoreBattleTemp`）；`BattleModeContext` 区分普通战役遭遇/战役任务或直接战斗/模拟战斗；`BattleModeFlow` 仅对普通遭遇调用 `saveTempSlot()`（失败只提示、不阻断），其余直接应用已选预设；`pickBattleCreationPlugin` 同步入口只做分类、应用与设置战后提示，不再在 `pick` 中询问；`RenderModeSelectDialog`/`RenderModePanel` 替代 Swing `JOptionPane`。
  - **并行分区与会话级回退**：`aggressiveCampaignParallel`/`aggressiveMarketParallel`/`aggressiveManagerParallel`/`aggressiveEntityParallel`/`aggressiveScriptParallel`/`mergeMarketPhases` 六项默认 `true`（模板与 Mod 副本同为 77 键）；`ParallelLocks` 按 owner（location/market/fleet）分区，同 key 串行、不同 key 并行；`ParallelGuardTransformer` 在 `anyAggressive` 时注册，给 FleetData/BuffManager/RouteManager 共享状态加会话级后备同步锁与 FleetData comparator null 守卫；`BatchDiagnostics.trip` 对阶段做会话级一次性回退（`FALLBACK ... scope=session run=<id>`），重开游戏复位；`aggressive-errors.log` 启动时归档至 `aggressive-errors.history.log`，新日志首行 `# RUN <runId> <epochMillis>`；`RuntimeReportService` 只读取最后一个 `# RUN` 之后的行统计 `FALLBACK`（历史日志仅作尾部展示）；快捷路径状态按原生 `feature.marketSkipGate`/`feature.memoryAdvanceFastPath` 计算。
  - **玩家舰船参战修复**：`FleetMember.writeReplace` 在 combined AI fleet 下清空玩家成员 `crewComposition`，导致临时存档/内存玩家舰船 `crewFraction=0→CR=0` 不可部署；`FleetSaveCrewSupport.shouldClearCrewOnSave` + `FleetCountsTransformer.patchFleetMember` 注入守卫，玩家成员（commander/owner 为玩家或 stats fleet 为玩家舰队）保留 live crew，非玩家 AI 成员行为不变，异常 fail-open；`FleetSaveCrewGuardTest` 覆盖。
- **第十轮未证/边界**：本地打包与 D 更新数字待回填；游戏内验证由用户完成——折叠小球去置顶后的桌面层级/启动折叠图形、游戏内 `InteractionDialog` 显示与点击、Vulkan B 金色推荐与 5 步/重启后真实 B 渲染、普通遭遇新生成/保存 `save_StarCoreBattleTemp`（读回由用户确认）、战役任务/直接战斗/模拟战不写临时存档、玩家舰船可部署参战、六项并行默认开启下真实长跑与回退日志/报告、HUD 全核 Idle 读数；真实网络组件下载/组件工坊人工点击仍未证。

## 1.1 0.80.0 开发版第九轮验证（2026-12-26；历史记录；已被第十轮取代）

- 口径：第九轮最终本地验收数字（现为历史，不得当作十轮现状）：`build.ps1` EXIT=0（`r9-build-2.log`：`MAIN_COMPILE_OK sources=222`、`MOD_FRONTEND 25630B`、`AGENT_JAR 844277B`、`COMBINED_AGENT 1798604B`、`CORE_EXE 438272B`、`TESTS 282/0`、`TEST_COMPILE 96`、6 项 smoke、`PATCH_DUMP_OK` 34419）；C# 15 夹具 226/0；`Test-GalaxyEnv` 497/0；FastVerify ps51 500/0 + pwsh7 500/0 = 1000/0（67.34s，run `20261226-154831`）；InstallerLauncher 15/15；UI 27/27；类加载探针 PASS；打包 78 项全 PASS；D 更新 0.80.0（二次同步 `ENV_NOOP`、dry-run `actions=0` exit=3、`enabled_mods=92`、FR 6 文件在、无 `render-backend`、`JAR_PROMPT mod=0 agent=1`、`LAST_APPLY mode=Repair actions=5`）；游戏内验证由用户自行完成。
- 九轮代码口径：HUD `FPS: %3d, AllCore Idle: %3d%%` + `AllCoreLoad.remainingPercent()`；`BattleModePromptPlugin` 移到 agent jar（系统类加载器可见），修复脚本沙箱下进入生涯 `SecurityException` 闪退；战斗三档弹窗与 `save_StarCoreBattleTemp` 保留（十轮已改为游戏内 `InteractionDialog` 与新临时存档策略，见 §1）。

## 1.2 0.80.0 开发版第八轮验证（2026-12-26；历史记录；已被第九/十轮取代）

- 口径：以下为 2026-12-26 汇总的第八轮最终本地验证数字（关键日志已核对）；版本号统一改为 **0.80.0**（原 0.71 开发树；配置/Mod/引擎/安装器/发布包同版本），未创建 GitHub Release、最新正式版仍为 v0.70.1；**真实网络组件下载/组件工坊人工点击全流程未证；真实游戏整局/遭遇/三档提示/性能 A/B 未证**；0.70.1 发布基线见后续章节。
- **第八轮最终验证记录（2026-12-26）**：
  - 构建（`r8-build-2.log`，**EXIT=0**）：`MAIN_COMPILE_OK sources=221`、CT `92/236 + 4/8`、`MOD_FRONTEND_JAR_OK bytes=30119`、`COMBINED_AGENT_JAR_OK bytes=1793385`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=438272`、`TESTS passed=282 failed=0`、`TEST_COMPILE_OK sources=96`、6 项 agent smoke OK、`PATCH_DUMP_OK bytes=34419`。
  - C# 核心夹具（`r8-core-5.log`）：**15/15 夹具，226 通过 / 0 失败，compileWarnings=0**，exit 0；`ComponentDownloaderTests` 52/0、`ComponentImportTests` 11/0、`ComponentLaunchTests` 15/0、`ComponentReportTests` 10/0、`ComponentSurfaceTests` 8/0、`VramVersionSelectionTests` 12/0、`PolarisCompatTests` 32/0、`SgbCompatTests` 24/0、其余 7 夹具 58/0。
  - `Test-GalaxyEnv -SkipPwsh`（`r8-env-2.log`）：**497 PASS / 0 FAIL**，`SUMMARY pass=497 fail=0`，`TEST_GALAXY_ENV_OK`，exit 0；版本断言已按 0.80.0 更新。
  - `Run-FastVerify -Full -Shards 6`（`r8-fv-3.log`，PS5.1 外层启动以避开 pwsh 子进程 PSModulePath 干扰）：**ps51 500/0 + pwsh7 500/0 = 1000/0**，`FASTVERIFY_OK`，`totalWall=72.29s`，run `20261226-150558`，minPass=500。
  - 安装/启动器/卸载验收（`r8-ila-3.log`）：**15/15 PASS**；E1 `pathSpacesChinese=true launcher=fake17 args=38 mod=0.80.0 enabled=true legacyFiles=False`；J1 `noBundledPackage=true componentsPreserved=true workshopRestored=true mod=0.80.0 enabled=true legacyFiles=False`；U3 `componentsPreserved=true`。
  - UI 验收（`r8-ui-2.log`）：**27/27 PASS**，`UI_VERIFY_OK`；含 `--smoke-bake`（组件工坊对话框）、`UPLINK_COMPONENTS=4`、`COMPONENT FR/Hypernova/Java 运行时/VramOptimizer` 行、`UPLINK_LAYOUT_DETAIL=featureRows=14 componentTitleY=321 componentCount=4 todosTop=444 flowOk=true textOverlap=false`、主页组件卡（`可选组件`/`Fast Rendering:`/`Hypernova:`/`VramOptimizer:`）与快捷宫格（Java 管理器/组件工坊/星核自研优化/Mod 管理器/游戏配置/备份与回滚）。
  - D 更新/部署（项目负责人 汇总）：备份后更新到 0.80.0，`ENV_OK mode=Upgrade actions=5`；第二次 dry-run `actions=0`、exit=3；`D_MOD_VERSION=0.80.0`、`enabled_mods=92`（含 `VramOptimizer`、`hypernova_infinite_engine`）、FR 6 文件与两组件目录在、无 `render-backend`（默认 GL）；D 包 launcher/core SHA256 前缀 `DAA6AC41`/`274D6B15` 与构建一致；`last-apply.json` `mode=Upgrade engineVersion=0.80.0 packageVersion=0.80.0 actions=5`。
  - D 实机启动冒烟（`r8-smoke-d.log`、`r8-smoke-d-evidence.log`）：用 D/A 0.80.0 启动器（`--game-root`/`--package-root`，默认 GL、无 `render-backend`）启动真实 D 游戏；启动过程中 `starsector.log` 在约 50MB 处轮转，当前日志显示 `DeCell.VOpt.VOpt - VOpt Loaded`、`FR Version: v1.0.10`、`Suitable FR Version found, skipping DDS file handling`；同日志计数 `FR not enabled, handling DDS files manually`=0、`Failed to set texture float`=0、`ERROR DeCell`=0、`ERROR com.fs.starfarer.combat.CombatMain  - java`=0；`--print-args` 确认 classpath 以 `fr.jar;janino.jar;...` 开头、agents=`galaxy-kernel-agent.jar,hypernova.agent.jar,fr.jar`；游戏进程持续运行约 4 分 20 秒至主菜单资源加载阶段，随后由本次冒烟清理结束（未进入新开局/生涯/实际战斗/整局；VOpt 崩溃不再复现，冒烟后无遗留 java/launcher 进程）。
- **八轮代码与验收口径**：
  - **组件工坊恢复**：恢复 `ComponentManager*`、`ComponentDownloader*`、`DownloadCache`、`core/Baking/*` 与组件工坊 UI（主页第三张组件卡、快捷宫格组件工坊、星核链路组件状态/动态布局、设置页组件工坊、`--open-bake`/`--smoke-bake`）；`Report`/`Uplink` 保留 `Modules` 并恢复 `Components`（4 项：FR/Hypernova/Java 运行时/VramOptimizer）与组件摘要/COMPONENT 行。
  - **下载/缓存/导入**：大文件最多 16 路 Range 分段（≥256KiB/段，小文件自动减少段数）、多源并发探测+慢源过滤、每段最多 4 次尝试并切换源、保留官方直连回退；合并后校验 SHA256/大小/zip 可读性，取消立即停止并保留分段；续传缓存 `%LOCALAPPDATA%/GalaxyKernel/downloads`（默认 512MB 清理）；本地 zip 导入保留原 zip 并复用 FR / Hypernova / VramOptimizer 安装器；`GALAXYKERNEL_DOWNLOAD_MIRRORS`/`download-mirrors.txt` 镜像配置。
  - **手动可选与保留规则**：三组件可选、默认不勾选、不强制安装；只有用户在组件工坊手动勾选下载/更新/修复或显式本地 zip 导入时才写入组件文件；安装/更新/修复/启动不自动安装组件；七轮规则保留：安装/更新/修复/卸载不自动移除旧组件或 `enabled_mods.json` 启用项；发布包仍无 `bundled/`、Java、组件二进制或组件 zip。
  - **VOpt 崩溃修复**：崩溃日志（历史）为 `DeCell.VOpt.VOpt` 报 `Failed to set texture float 1 via VarHandle`、根因 `TextureUtils.textureFloatHandle1 is null`；VOpt 1.0.48 通过 `java.class.path.contains("fr.jar")` 判断 FR，七轮只以 `-javaagent:fr.jar` 挂载导致误判 `FR not enabled` 并走旧 DDS 路径；`shared/GameLaunchSpec.cs` 在 FR 存在时把 `fr.jar` 放在 classpath 首位，保留 `-javaagent`、`-Dstarsector.galaxy.frPresent=true` 与 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar` 顺序；缺 `fr.jar` 不添加 classpath 条目。
  - **版本号 0.80.0**：`config/engine-version.txt`、`mod/galaxy-kernel/engine-version.txt`、`mod/galaxy-kernel/mod_info.json`、`config/env-manifest.json`、`config/migrations.json`（`minEngineVersion`）、`shared/EnvContract.cs`、`scripts/lib/GalaxyEnv.Common.psm1` 与验收夹具/测试断言统一 0.80.0；旧历史 `0.70.1` 发布文档与迁移 `since` 保留。
- **八轮未证/边界**：真实网络官方最新版下载（三组件/镜像/超时/代理）、组件工坊手动勾选完整下载安装、本地 zip 导入后的真实用户操作、WinForms 组件工坊人工点击全流程、镜像长期可用性、旧组件版本/许可/多 Mod 兼容、VramOptimizer 的 `DDSCreator.exe` 仍由用户手动运行；真实游戏整局/遭遇/三档提示/性能 A/B 与战斗内 Vulkan B 仍未实机；**D 实机启动冒烟 PASS 不等同于真实整局/战斗验证**。

## 1.3 0.71 开发版第七轮验证（2026-12-26；历史记录；已被 0.80.0 九/十轮取代）

- 口径：以下为 2026-12-26 汇总的第七轮最终验证数字（`build-r7-c` EXIT=0；关键日志已核对）；Release 未发布、最新正式版仍为 v0.70.1；版本号 0.71.0 为占位；**B 启动冒烟 PASS，但未进入实际战斗/主菜单，战斗内 B GL 字符串/画面/FPS 未证；真实游戏整局/遭遇/三档提示/性能 A/B 尚未验证；D 更新后数值为 项目负责人 汇总、audit 未独立核对 D**；0.70.1 发布基线见 §2–§9。
- **七轮最终验证记录（2026-12-26；项目负责人 汇总，关键数字已对照日志）**：
  - 构建（`build-r7-c.log`，**EXIT=0**）：`MAIN_COMPILE_OK sources=221`、CT `92/236 + 4/8`、`MOD_FRONTEND_JAR_OK bytes=30119`、`COMBINED_AGENT_JAR_OK bytes=1793385`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=355328`、`TESTS passed=282 failed=0`、`TEST_COMPILE_OK sources=96`、6 项 smoke OK（`AGENT_SMOKE_OK`/`AGENT_INDEX_SMOKE_OK`/`AGENT_FASTPATH_SMOKE_OK`/`AGENT_SCHEDULE_SMOKE_OK`/`AGENT_COMBINED_SMOKE_OK`/`AGENT_CT095_SMOKE_OK`）、`PATCH_DUMP_OK bytes=34419 commodityBytes=13058 campaignEngineBytes=47386`。
  - C# 核心夹具（`r7-core-c.log`）：**12/12 夹具文件、143 通过 / 0 失败**，exit 0；`NoComponentLaunchTests` 14/0、`NoComponentReportTests` 5/0、`NoComponentSurfaceTests` 6/0、`PolarisCompatTests` 32/0、`SgbCompatTests` 24/0（夹具已按七轮恢复组件/启动参数更新）。
  - FastVerify（`r7-fv-final2.log`）：`Run-FastVerify -Full -Shards 6` **ps51 500/0 + pwsh7 500/0 = 1000/0**，`FASTVERIFY_OK`，`totalWall=79.09s`，run `20261226-135012`，minPass=500。
  - 安装/启动器/卸载验收：`Run-InstallerLauncherAcceptance` **15/15 PASS**（`r7-ila-final.log`：J1 `noBundledPackage=true componentsPreserved=true noWorkshopEntry=true`、E1 启动参数 38、U3 `componentsPreserved=true`；较早 `r7-ila.log` 为 15/15/args=37）。
  - 启动参数检查（较早 `r7-launch-run.log`）：全组件 `AGENTS=galaxy-kernel-agent.jar,hypernova.agent.jar,fr.jar COUNT=37`、`HAS_FR_AGENT=True`；安全模式同 3 agents；缺 FR 时 `MISSING_FR_AGENTS=galaxy-kernel-agent.jar,hypernova.agent.jar COUNT=36`；仅星核时 `COUNT=35`；最终 `r7-ila-final.log` E1 args=38。
  - Vulkan B / Mesa Zink：Mesa 26.3.3 release-msvc x64（归档 66,311,245 B，SHA256 `13e1eac0…` 与上游 digest 一致）独立 LWJGL2 320×240 探针 PASS：`GL_VENDOR=Mesa`、`GL_RENDERER=zink Vulkan 1.4 (NVIDIA GeForce RTX 4060 Laptop GPU)`、`GL_VERSION=4.6 Compatibility Mesa 26.3.3`，清屏/三角形读回正确、GL 错误 0、exit 0；**Zink CLI 真 D `validate/stage/restore` PASS；批处理 LWJGL2 冒烟 PASS（`GL_VENDOR=Mesa`、`GL_RENDERER=zink Vulkan RTX4060`）**；launcher 接线（读 `starsector-core/render-backend`、`ZinkDriverCli stage/restore`、Zink 环境与 `-Dstarsector.galaxy.renderBackend=vulkan`、失败回退）已完成。**以上是最小探针/CLI/批处理与接线验证，不是完整 Starsector 游戏验证**。**B 启动冒烟（D/A 启动器，`backend=vulkan`）：`ZinkDriverCli stage` 成功；`galaxy-agent.log` 两次 `ZINK_PRELOAD ok=libgallium_wgl.dll,opengl32.dll`；`RENDER_FABRIC switch=false frPresent=true renderBackend=vulkan`；FR 创建虚拟 OpenGL 上下文并加载 Starsector 启动器贴图。未进入实际战斗/主菜单，战斗内 B GL 字符串/画面/FPS 仍未证；冒烟后已 restore 两 DLL 并清理 `render-backend`，D 默认回 GL。**
  - UI/渲染自测：`UI_VERIFY_OK`（`r7-ui-final.log` 各项 smoke/layout/Java/quick-grid/uplink 检查 PASS）；渲染自测 **16/0 PASS**。
  - D 更新/部署（项目负责人 汇总）：D 更新后 `enabled_mods=92`（含 `VramOptimizer`、`hypernova_infinite_engine`）；6 个 FR 文件与两组件目录在；agent/mod/launcher/core SHA256 前缀 `a0de3e2e`/`258d4dd1`/`876e7f7e`/`1d27379d` 与构建一致；第二次 dry-run `actions=0`、exit=3；配置 `aggressiveCampaignParallel=false`/`aggressiveMarketParallel=false`。**文档审阅未直接核对 D**；冒烟后已 restore 两 DLL 并清理 `render-backend`，D 默认回 GL；真实游戏整局/遭遇/三档提示/性能 A/B 待用户实机。
- **七轮代码与最终验收口径**：
  - **恢复组件运行态**：启动器 `GameLaunchSpec.AgentDefs` 按 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（文件存在才加；FR 存在加 `-Dstarsector.galaxy.frPresent=true`）；安装/更新/修复/卸载不再移除旧组件或去掉 enabled 项；组件工坊/下载/检测/安装/本地 zip 导入/镜像缓存/烘焙入口仍保持删除，发布包仍无 `bundled/` 或组件二进制（干净/无旧备份环境无获取路径；`fr-resource-cache` 不在三 agent 列表）。
  - **HUD 回退**：`FpsDisplayPatcher` 恢复原版 `FPS: %3d, Idle: %3d%%`，不再改写 HUD 为 `1%Low`；`FrameProbe.low1Fps()` 保留内部用；六轮 1%Low 为历史。
  - **战斗提示/临时存档**：`BattleModePromptPlugin` 先保存固定临时槽 `save_StarCoreBattleTemp`（失败只提示，不自动读档），再弹三档；返回 `super.pickBattleCreationPlugin(target)` 的 null pick；`GalaxyKernelModPlugin.onGameLoad` 注册写 `galaxy-battle-mode.log`；`-Dstarsector.galaxy.battleModePrompt=false` 可跳过。
  - **并行默认关闭**：`aggressiveCampaignParallel=false`、`aggressiveMarketParallel=false`（`aggressiveEntityParallel=true`/`aggressiveManagerParallel=true` 保留）；补 `FleetData.syncMemberLists` 空成员与 `RouteManager.addRoute` 回退保护。
  - **Vulkan B / FR 共存**：B 模式采用 Mesa Zink（`BattleRenderMode`/`ZinkDriver`/`ZinkDriverCli`/`ZinkPreload`/`RenderBackendState`/`FrPresence`；状态 `starsector-core/render-backend`，首次选 B/切回 GL 需重启，失败回退 GL；仅 B 加载 Mesa DLL）。FR 存在或 B 启动时 `starsector.galaxy.renderFabric.enabled` 默认 false；FR 存在时方式 A 不启用 Fabric（`fr-present-render-fabric-off`）。**FR 下 `tesselator-bounds-cache` 明确 DISABLED、非 FR 为 APPLIED；Wave4 required guard 16/16 certified**；真实游戏整局/遭遇/三档提示与同存档 FPS/均核 A/B 尚未验证；B 仅启动冒烟（未进实际战斗/主菜单，战斗内 B GL 字符串/画面/FPS 未证），不宣称 FPS/均核收益。
  - **遭遇音乐 NPE 守卫（已落盘）**：`MusicSpecGuardTransformer` 覆盖市场类 `com/fs/starfarer/D/class` 与遭遇音乐类 `com/fs/starfarer/D/OO0...`，对 null spec 记一次 `MUSIC_SPEC_GUARD` 日志并安全返回，非空路径保持；`build-r7-a.log` 3 项单测 PASS（市场+遭遇 null、非空路径、无关 owner/幂等）；**真实遭遇/市场音乐与旧存档未实机验证**。
  - **保留能力**：W1 `sourceFingerprint`/`repatch-jar`、`sound.C` NPE 防护、`CustomCampaignEntity` 与 `CampaignTerrain`（含子类）/`CampaignFleet` 排除、`TagIndex` 6 次重试、`LayeredRendererIndex` 同步化、SGB/Polaris 兼容修复、`HS.*` 46 条、Java 检测/切换、Moci RenderGuard、FleetCounts fail-open、W5 资产模块（17 类/28 单测，未实机接线）等保留。
- **七轮未证/实机边界**：本地最终验收数字见上；**真实游戏整局/遭遇/三档提示/性能 A/B 未验证；B 仅启动冒烟（未进实际战斗/主菜单，战斗内 B GL 字符串/画面/FPS 未证）；D 更新后数值为 项目负责人 汇总且未独立核对**；13:32 早期失败（`TESTS 266/10`、`r7-core-tests 131/137`、`r7-fv2 493/6`）为六轮旧期望未同步的过程记录，已被最终 `build-r7-c`/`r7-core-c`/`r7-fv-final2` 等取代；D 恢复记录未由文档审阅独立核对；遭遇音乐守卫未实机；Vulkan B 仅启动冒烟（未进入实际战斗/主菜单），未在真实游戏完整渲染/战斗/长稳/其它 GPU 验证；战斗提示、临时存档与并行默认关闭未实机点击/长跑；配置模板与 Mod 副本已核对同为 73 键、无重复键；W5 未实机接线；FR 存在时 RenderFabric 关闭、`tesselator` DISABLED、Wave4 16/16 certified 为最终验收，但真实游戏 FR/B 实机与性能 A/B 仍未做；不得写成 Release/通过。其余 0.70.1/早期缺口见 §8、§9 与 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)。
- **历史（六轮，已被七轮取代）**：六轮曾彻底移除三组件与组件工坊/下载/安装/检测/引导/本地 zip 导入/镜像缓存/烘焙入口并自动迁移旧组件；数字为 `TESTS 276/0`、C# 12/137/0、`Test-GalaxyEnv -SkipPwsh 506/0`、FastVerify `ps51 509/0 + pwsh7 509/0 = 1018/0`（75.62s，run `20261226-123137`）、InstallerLauncher 15/15；W1 `sourceFingerprint`/`repatch-jar`、W3 `sound.C` 防护 + `CustomCampaignEntity` 排除、W4 Render Fabric `observer`+战斗三档（当时 Vulkan B 未构建回退 A）+临时存档、W5 assets、W6 1%Low HUD（七轮已回退）均属六轮口径，仅作历史记录。
- **历史（五轮及更早）**：五轮 `TESTS 223/0`、C# 12/149/0、`Test-GalaxyEnv 477/0`、FastVerify 960/0（67.69s，run `20261226-112709`）、UI 22/22；四轮 `CORE_EXE_OK bytes=434688`、`TESTS 218/0`；三轮 `CORE 431104`、C# 11/117/0；二轮 C# 10/93/0、`Test-GalaxyEnv 431/0`；深夜一轮 C# 8/74/0、UI 19/19；详细历史见 CHANGELOG 与归档。

## 2. 0.70.1 发布版最终构建与单测（2026-12-24）


- 命令（本地构建环境使用构建期 JDK，不进入产品逻辑）：`build.ps1 -JdkHome <构建期 JDK> -GameRoot <游戏根只读>`。
- 结果（2026-12-24 自动兼容修复最终构建）：`EXIT=0`；`FRFIX_CLASS_OK bytes=4006 sha256=CBE3FC017246FD3F1B8B246AE8C54D8D4FFE5C93264172A7E6220DBCC0C96C60`；`LAUNCHER_EXE_OK`（`GalaxyKernelLauncher.exe` SHA256 `7D60CE4A81FA98427E38683D0560FE76C79259BBC66648B1E93650B391B12C0A` / `GalaxyKernelLauncherSilent.exe` `3BA9FC4EF9875C2A526567CCAB10B75B836A95F9F63C4C235726C4C36FA0EBF7`）、`CORE_EXE_OK bytes=367104`（SHA256 `1C4C690DE94FE4C4D1BED52BD04EA2DC32FF566E69D222CB5607D96D67C958E8`）、`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`；agent smoke 与 `PATCH_DUMP_OK`、behavior/shadow 检查通过。
- 构建不依赖任何产品内置 Java；发行产物不包含 JDK/Java 运行时、不包含组件包。

## 3. 0.70.1 发布版环境/安装/卸载离线夹具（Test-GalaxyEnv）

- 入口：`tools/acceptance/Test-GalaxyEnv.ps1`；夹具：`tools/acceptance/New-GalaxyEnvFixture.ps1`。
- 全量结果：**374 PASS / 0 FAIL**（含 pwsh7 段），输出 `TEST_GALAXY_ENV_OK`；新增 27 条自动兼容修复断言（frfix 13 + 字体 DDS 14），夹具支持 `-WithFrfix` / `-WithStaleFontDds`（0.70.1 发布基线；0.71 六轮历史直接夹具为 506 PASS / 0 FAIL；**七轮最终 `Test-GalaxyEnv` 为 497 PASS / 0 FAIL，输出 `TEST_GALAXY_ENV_OK`，见 `r7-env-final2.log` 与 §1**）。
- 覆盖要点：DryRun 零写入与 JSON 契约；干净安装/幂等/备份恢复；缺 `enabled_mods.json` 与缺游戏根预检；失败回滚（早期/中期）；JAR 转换器与外部回滚；升级 properties 合并保留用户键/未知键；旧启动文件（`Miko_Simple.txt`、`Miko_Lite.txt`、`vmparams`、`fr.vmparams`）不被读取或改写；旧 `Miko_Rouge.bat` 备份并改写为调用启动器且重复运行不重复备份；卸载保留/清除用户配置；stale txn 崩溃恢复；只读/占用预检 exit 21 与 silent consent exit 22；`-Strict` 零写入；迁移规则 18 条（含 `DEP-LEGACY-MIKO-BAT`）；`Miko_Rouge.bat` 改写动作 schema；自定义 .bat 与 Mod 备份目录不动；`Apply-SelfUpdate` 失败回滚；包装器转发；`FirstRun`；JavaRuntime 解析与启动器 `--print-args`（真实 JRE17 与 Zulu25 只读实测；伪造 Java 11/21 验证拒绝与选择；`--java` 目录/文件）；VIC 修复（备份并删除 `AlcoholItemPlugin` 行，幂等）；Java 17+ 启动参数静态契约、4 个校验关闭标志顺序（`-noverify` → `-XX:+UnlockDiagnosticVMOptions` → `-XX:-BytecodeVerificationLocal` → `-XX:-BytecodeVerificationRemote`）与 `-Djava.util.Arrays.useLegacyMergeSort=true`；进程占用检测不把星核自身 exe 当作游戏进程；自动兼容修复（inject-frfix / repair-font-dds）的 dry-run/apply/回滚/幂等/Verify 与双故障夹具；0.71 开发版新增同版本内容哈希修复 `HS.*`（46 条，含 `MOD_HASH_MISMATCH` 警告、`ensure-mod` 规划、仅配置差异 NOOP 与零写入）；0.71 六轮曾新增组件自动迁移/备份（`COMPONENT_REMOVED`/`COMPONENT_DISABLED`，已因七轮恢复组件改为历史）、无组件启动参数与 W1 `sourceFingerprint`/`repatch-jar`/`REPATCH_BACKUP_MISSING` 断言；七轮改为保留旧组件/3 agents 启动参数等断言，最终 `Test-GalaxyEnv` 497/0 通过。
- 运行方式：`powershell -NoProfile -ExecutionPolicy Bypass -File tools/acceptance/Test-GalaxyEnv.ps1`。

## 4. 0.70.1 发布版快速验证（Run-FastVerify）

- 入口：`tools/acceptance/Run-FastVerify.ps1 -Full -Shards 6`（脚本默认 `MinPass=342`；0.70.1 最终复跑实际 374 条/平台；0.71 六轮历史为 ps51 509/0 + pwsh7 509/0 = 1018/0；**七轮最终复跑为 ps51 500/0 + pwsh7 500/0 = 1000/0，FASTVERIFY_OK，79.09s，run `20261226-135012`，见 §1**）。
- 结果（2026-12-24 自动兼容修复最终复跑）：**FASTVERIFY_OK**，`ps51=374/0`、`pwsh7=374/0`（合计 **748/0**），`totalWall=51.59s`（run `20261224-214005`）；夹具模板预建 6 个变体（base / MissingEnabled / Upgrade / Legacy / Frfix / StaleFontDds）。

## 5. 0.70.1 发布版安装/启动器/卸载场景验收

- 入口：`tools/acceptance/Run-InstallerLauncherAcceptance.ps1`；结果：**15/15 PASS**（2026-12-24 最终构建；INPUT launcher `7D60CE4A…`、coreExe `1C4C690D…`）。；**十轮 `r10-ila-1.log` 15/15（E1 args=39、`mod=0.80.0`）**
- 覆盖：PS5.1 与 pwsh7 下安装包装器；缺 enabled/无效游戏根预检且零写入；旧版 `Miko_Rouge.bat` 备份改写且旧启动文件保留；重复安装 `ENV_NOOP`；中文/空格路径下安装与启动器 `--print-args`（fake17、参数含 4 个校验关闭标志、`useLegacyMergeSort` 与 14 条 `--add-opens`、无旧启动文件）；Java 11 被拒；无游戏根失败；嵌套目录自动定位游戏根；卸载 DryRun 零写入、选择性卸载保留用户配置、用户文件与旧 JDK 目录不被触碰；无组件包/无内置组件安装；**七轮起安装器不再移除旧组件（最终 `r7-ila-final.log` 15/15：`noBundledPackage=true componentsPreserved=true noWorkshopEntry=true`，E1 args=38；较早 `r7-ila.log` 为 15/15/args=37）；组件工坊/下载/检测/安装/烘焙入口保持移除，发布包仍无组件二进制（六轮自动备份迁移为历史；0.70.1 历史基线为仅保留官方最新版提示）**；七轮最终 `Run-InstallerLauncherAcceptance` 15/15 通过。

## 6. 文档与格式

- 文档门禁（2026-12-26 第十轮文档复核）：`docs-maintenance --root <project> --report` 与 `--check` 均 exit 0，结果 `docs=16|missingStale=0|older90=0|unregistered=0|skills=20|skillsStale90=0`；`docs-gate` 通过（exit 0，critical=0，info=19：`g6=skip g9=info(7) g11=info`，均为非 Critical；`docs=16 body=16 frozen=18 vol=0`，G1/G2 16 份已登记/45 条链接全部存在，G4 时效 16，G10 死链 0/20；G9 7 个 PS1 缺 UTF-8 BOM 为 Info；G11 悬空引用为误报 Info）。第八轮门禁记录（`g9=info(8)` 等）作为历史保留。
- 本地打包：0.70.1 历史（`New-ReleasePackage.ps1 -Version 0.70.1 ...`）：`RP|PACKAGE_OK version=0.70.1 sourceVersion=0.70.1 mainEntries=82 modEntries=14`，退出码 0；`final.zip` 82 条目、`mod.zip` 14 条目；无 `bundled/` 组件包、无 Java/JDK 归档、无旧 Mikohime/JDK28 条目；公开文档白名单匹配、卫生/路径扫描通过。**八轮 0.80.0 本地打包（2026-12-26）**：`New-ReleasePackage.ps1 -Version 0.80.0` 返回 `RP|PACKAGE_OK version=0.80.0 sourceVersion=0.80.0 mainEntries=82 modEntries=14`，exit 0；`StarCore-Engine-v0.80.0-final.zip` / `StarCore-Engine-v0.80.0-mod.zip` 已生成到本地发布区并更新 `SHA256SUMS.txt`；报告全 PASS（`main_docs_whitelist_match docs=36 expected=36`、`main_no_hygiene_violations entries=82 bad=`、`main_env_no_jdk_launch_or_component_contract hasComponents=False`、`output_no_bundled_7z`）；包内 README 与打包报告已改为组件工坊手动可选口径（组件仍不随包分发/不内置）；个人路径替换 7 处、其余扫描 0 命中；**0.80.0 未创建 GitHub Release、未推公开仓库；具体字节与 SHA256 以 `SHA256SUMS.txt` 与 package-report 为准**。 **十轮 0.80.0 本地打包（`package-round10`）与 D 更新数字待回填**（最终以回填日志为准）。
- PowerShell Parser（PS5.1）对运行脚本与测试脚本 0 错误。

## 7. 本地部署验证（0.70.1 历史过程；组件相关项先于六轮退役、七轮恢复组件运行态）

- 部署前备份 `_archive\backup-pre-0.70.1-20261223-231957`（live mod/配置/旧文件/exe、核心管理器包 386 文件、0.70.0 本地发布包与 README/SHA、JAR 原文件与状态，必需项 13/13 校验存在；备份清单 BACKUP-MANIFEST.txt）。
- 安装结果：`Configure-GalaxyEnv.ps1 -Mode Auto` 从 0.62.0 升级到 0.70.1，`ENV_OK actions=5`；第二次运行 `ENV_NOOP`；dry-run 在修复配置后 exit 3（actions=[]、PATCH-JAR ALREADY_PATCHED）。
- 产物校验：`mods/galaxy-kernel/engine-version.txt`=0.70.1、`mod_info.json` version=0.70.1；核心管理器包 81 文件且无 `bundled/`；live 根 `GalaxyKernelCore.exe`/`GalaxyKernelLauncher.exe`/`GalaxyKernelLauncherSilent.exe` 与包内 exe SHA256 一致。
- JAR：`starfarer_obf.jar` SHA256 `A03A2EBBE642408C54932F1E9FABEF84BDD2830B9C450E062B58A66A7AE90452`；状态 JSON `engineVersion=0.70.1` 且 `jarSha256` 与 JAR 哈希一致；原始备份 `starfarer_obf.jar.galaxy-kernel.bak` 存在（原始 SHA256 `3B8B6A7A…`）。首次安装因旧 properties 状态被转换器拒绝并自动回滚（`ENV_ROLLBACK_OK`），回滚恢复原始 JAR 与旧版本后第二次安装成功。
- 旧启动文件：`Miko_Rouge.bat` 备份为 `Miko_Rouge.bat.bak-galaxykernel-20261223-232139-fd445b` 并改写为调用 `GalaxyKernelLauncher.exe`；重复安装后备份数仍 1；`Miko_Simple.txt`、`Miko_Info.txt`、`vmparams`、`Launch_Silently.bat` 与 `mods/enabled_mods.json` 的 SHA256 与备份前一致。
- 历史（0.70.1 部署时点）配置与组件：live 配置为 0.70.1 默认（7 个退休键已无、`parallelMetrics=false`、`fleetCacheMetrics=false`、`patch.campaign-market-fastpath=false`、`patch.campaign-memory-empty-guard=false`、`patch.fighter-ai-target-wing-fastpath=true`、`safeMode=false`），并写入 `memoryMinMb=10240`、`memoryMaxMb=10240`（来自旧 `Miko_Simple.txt` 的 `-Xms10240m/-Xmx10240m`）；`mods/VramOptimizer`、`mods/hypernova_infinite_engine`、`mikohime`、`fr-resource-cache` 存在且未被删除/改写；无 `.new`、无残留 `.galaxy-kernel-tmp`。
- 启动器只读验证：launchfix 最终构建 `GalaxyKernelLauncher.exe --print-args` 选择游戏根 `jre\bin\java.exe`（17.0.10），输出 **38 个启动参数**、4 个 agents、`-Xms10240m -Xmx10240m`；D 新装（无 FR 组件，2 个 agents）输出 **36 个启动参数**、`heapMb=8192-12288`。
- 发布区：本地发布根放入 0.70.1 两件套（final 82 条目、mod 14 条目，无 bundled、无 Java 归档）、新 README 与 SHA256SUMS；0.70.0 本地发布包、README、SHA 已归档到备份目录；0.70.1 已发布 GitHub Release v0.70.1（tag v0.70.1，final/mod 资产与本地一致）。
> 注：本节与 §9 含 0.70.1 早期构建/中间部署过程数字（如 224/0、346/0、360960 B 等），为历史过程记录；0.70.1 最终验收以 §2–§6、§9 与 2026-12-24 维护增量为准；0.71 开发版当前见 §1。
- 控制台状态兼容修复后重新构建 `build.ps1 EXIT=0`、`TESTS passed=224 failed=0`、`CORE_EXE_OK bytes=360960`；重新打包校验与最终字节/SHA 见本地打包报告。
- 过程记录：部署校验中旧版 `GalaxyKernelLauncher.exe --print-args` 不被旧版识别而短暂启动一次游戏启动器界面后自行退出；未进入存档/战斗，`saves` 无新写入，旧文件哈希未变；随后已同步新版启动器并用新版只读验证。
- launchfix / D 新装修复（2026-12-23 晚）：D 新装 0.98a-RC8 启动失败原因为 0.70.1 启动器初版漏掉原版 `-noverify -XX:+UnlockDiagnosticVMOptions -XX:-BytecodeVerificationLocal -XX:-BytecodeVerificationRemote`（`StarfarerLauncher` 报 `ClassFormatError: Illegal method name "new.super"`）以及 `-Djava.util.Arrays.useLegacyMergeSort=true`（`GLLauncher.createUI → DisplayManager.detectResolutions` 报 `IllegalArgumentException: Comparison method violates its general contract!`）；补齐后 `build7` EXIT=0、TESTS 224/0、`TEST_COMPILE_OK sources=76`；FastVerify ps51 346/0 + pwsh7 346/0 = 692/0；JVM 参数在 JDK 17.0.13 与 Zulu25 25.0.5.1 上通过 `java -version` 实测接受；D 的真实游戏 JRE 17.0.10 用新启动器实机启动到 Starsector 启动器主界面（窗口标题 `Starsector 0.98a-RC8`，日志 23:42:39 更新，纹理加载无 ERROR/异常；14s 后结束进程，未进入存档/战斗，残留进程 0）。
- D `vmparams` 修复：备份 `<D 游戏根>\vmparams.bak-galaxykernel-20261223-234029`（3,381 B，SHA256 `C989CA2B…`，首行 `-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar`）；按 D `<D 游戏根>\starsector-core\starsector.bat` 首行把 `..\jre\bin\java.exe` 替换为 `java.exe` 写回单行原版内容（3,305 B，SHA256 `A4B19CDF8EBAF3C020C162050F7134F60254DED9DA9018D5FF79DDE684500E01`，CRLF 1 行，无 `-javaagent`、含 4 个校验关闭标志、`useLegacyMergeSort`、`-Xmx2048m -Xms2048m -Xss4m`）；该文件供原版 `starsector.exe` 使用，星核启动器不读取。
- launchfix 重新打包与 C/D 重部署（含 C 根 exe/包/发布区与 D 的 `A` 包/启动器；保留 C/D 用户配置）的最终哈希与校验见内部验证记录。

## 8. 未证边界（0.70.1 发布基线历史；禁止写成通过；0.71 当前缺口见 §1）

- 已实机启动到 Starsector 启动器主界面并关闭（未进入存档/战斗）；未实机进入游戏/读档，未实机验证真实 GPU/帧时/GC/CPU 占用/92 Mod/旧存档/800 生涯战斗/4K 截图。
- 真实安装器/卸载/自更新端到端、真实整包 HTTPS 下载、真实 TTY 交互 consent、WinForms 全页人工点击未验；本次修复的 `ButtonRowTo` 崩溃仅通过源码修复与编译验证，未做人工点击复现。
- 进程占用修复通过离线夹具中的星核同名伪造进程与源码静态断言验证；未在真实运行的游戏与星核进程并发下实测。
- VIC 修复的单元/夹具验证使用合成 `special_items.csv`；未在真实游戏存档/Mod 环境中端到端运行 VIC。
- 启动器 Java 解析使用真实 JRE17/Zulu25 做 `--print-args`；校验关闭与 `useLegacyMergeSort` 参数在真实游戏 JRE 17.0.10 上以 D 启动到启动器主界面验证，未进入游戏/读档；Zulu25 仅以 `java -version` 验证参数接受。
- 本地打包产物校验结果见本地发布报告；打包不代表实机验收通过。
## 9. 0.70.1 自动兼容修复历史（2026-12-24，版本仍 0.70.1；组件相关于 0.71 六轮退役）

- 背景与根因：D 的 LunaLib 2.0.5 `LunaSettingsLoader` 引用 `frfix/CsvFix`，但 `starfarer_obf.jar` 缺类，导致 LunaLib CSV 加载失败并伴随 CjyToyBox 设置缺失 NPE；Hypernova `fontHd` 把字体 PNG 转成 HD 后，`mods/DDSCache` 字体元数据/旧 DDS 尺寸与源 PNG 不一致（D 12 条，C 首次启动后 11 条），仅删除 DDS 会触发 `java.exe c0000005`。
- 实现：新增 `src/frfix/CsvFix.java`（4006 B）及构建复制 `scripts/lib/frfix/CsvFix.class`；环境 Plan/Apply/Transforms/Verify 新增 `inject-frfix` 与 `repair-font-dds`（备份 + journal + 回滚 + 幂等）；`shared/CompatHealth.cs` 只读检测供 `GalaxyKernelCore --dump-ui` 的 `FEATURE 兼容修复` 与启动器 `COMPAT_OK`/`COMPAT_WARN` 使用；不改原版 `LunaLib.jar`。
- 夹具：`New-GalaxyEnvFixture.ps1` 新增 `-WithFrfix` / `-WithStaleFontDds`；`Test-GalaxyEnv` 374/0、FastVerify 748/0、安装验收 15/15（命令与日志见上）。
- D 故障重放（真实游戏根）：先恢复故障态（核心 jar/state + 12 条字体 DDS/元数据，备份当前健康态），`Configure-GalaxyEnv.ps1 -Mode Repair` dry-run exit=2 且列出 `inject-frfix,repair-font-dds`；apply exit=0（备份 `starcore-data/backups/20261224-213509-1eada9-compat`）；校验 `frfix/CsvFix.class` 条目 SHA256 与资产一致、state `jarSha256` 与 jar 一致（最终 jar SHA256 `B9069A45…`）；字体元数据 stale 0、12 个过期 DDS 已备份；二次 dry-run exit=3（空动作）。
- C 自动修复：C 更新后首次启动 Hypernova `fontHd` 首次转 HD 字体，`mods/DDSCache` 出现 11 条过期字体条目；运行 `Configure-GalaxyEnv.ps1 -Mode Repair` 自动清理（备份 `starcore-data/backups/20261224-214801-5d6dd2-compat`），之后 stale=0、dry-run exit=3；用户确认 C 可正常进入游戏（未再截图验证文字）。
- 状态/提醒：健康 C/D `--dump-ui` 输出 `REPORT features=27 components=4 todos=0`、`FEATURE 兼容修复 = 正常`；`galaxy-launcher.log` 写 `COMPAT_OK`；双故障夹具运行启动器写 3 条 `COMPAT_WARN`（缺 frfix / 过期字体缓存 3 条 / 允许继续启动）并继续给出 `JAVA_VERSION`/`LAUNCH_SPEC`/`LAUNCH_ARGS_COUNT=34`，不阻止启动、不改文件。
- 实机：D 启动到 Starsector 主菜单并截图（内部截图记录，中文显示正常），进程存活至检查结束；`starsector.log`/`.log.1` 无 `Could not find mod CjyToyBox` / `CTBModPlugin.updateLunaSettings` 匹配；2026-12-24 20:53:35 后无新 `java.exe c0000005`；测试进程清理后 java/javaw/launcher 计数 0；C 启动器阶段非缓存存档哈希未变（仅 Hypernova 在 `saves/hypernova` 写缓存）。
- 本地部署：stamp `20261224-213444`（及本最终包重新部署）C 原地更新保留原有 `GalaxyKernel\package` 旧布局，D 更新其 `A` 包根；部署前后 11 个保留项（C/D config、Mod 配置、vmparams、saves 等）哈希一致；备份见 C `_archive\package-*`、`_archive\mod-galaxy-kernel-*`、`_archive\c-game-exes-*`，D `starcore-data\backups\A-*`、`mod-galaxy-kernel-*` 及 `frfix-20261224`、`pre-tool-replay-*`。
- 未证边界：C/D 未进入存档/战斗/完整游戏流程；真实安装器 GUI 全页点击、卸载/自更新端到端未在本轮复跑；**组件下载入口已于 0.71 第六轮随组件工坊退役删除，真实组件联网下载在 0.71 不再适用**；DD 完全未动，待用户用发布压缩包自测；后续已发布 GitHub Release v0.70.1。
