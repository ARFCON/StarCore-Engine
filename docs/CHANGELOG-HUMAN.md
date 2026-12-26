# 星核引擎 · 人话版更新日志

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 最新修复版 **0.80.4**（2026-12-26，已发布 GitHub Release `v0.80.4` 并部署 D/A；修复 0.80.3 的 Refit 面板闪退）；0.80.3 为上一正式版（已发布并部署 D/A，历史）

## 0.80.4 修复版（2026-12-26）

**发布状态**：已发布 GitHub Release `v0.80.4`（id `498519634`，https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.4；tag `v0.80.4`）；两资产 `StarCore-Engine-v0.80.4-final.zip` 5,163,036B、`StarCore-Engine-v0.80.4-mod.zip` 1,794,803B（SHA256 见 Release 资产与仓库 `SHA256SUMS.txt`；远端 size/digest 已核对）；已部署 D/A（2026-12-26 22:46，stamp `20261226-224646-f92681`，D `starfarer_obf.jar` 已 repatch 且 state engineVersion=0.80.4；D live 探针通过；`render-backend` restart-required）；未启动游戏，用户完整包实机复测待完成。

**为什么会闪退**：0.80.3 的脚本并行把 Refit UI Plus 的每帧脚本 `CampaignRefitObserver` 放到了工作线程；它在工作线程里初始化 Refit 界面树，导致主线程渲染时发现“UI 树线程不对”（`ui_tree_wrong_thread`）并退出游戏。`render-backend` 的 `fallback=zink-exit-1` 只是游戏退出后的收尾记录，不是 Vulkan 又坏了。

**修了什么**：脚本并行预分类现在能识别引擎/API 的 UI 与输入类型（`CampaignUIAPI`/`CoreUITab*`/`InteractionDialogAPI`/`OptionPanelAPI`/`CombatUIAPI` 等），并会检查脚本直接调用的同 jar helper 类；Refit UI Plus 的两个观察者（`CampaignRefitObserver`、`CampaignProductionObserver`）、`HypernovaCombatPlugin` 都回主线程，普通脚本继续并行。新增回归测试覆盖 UI API、Input API、同源 UI helper 与普通 helper（`uiApiAndHelperStaysMain`）。并行覆盖代价：实际策略覆盖 848 脚本 = 771 主线程 / 77 并行（0.80.3 为 479 / 369；新增主线程 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。

**验证**：构建 EXIT=0，`sources=239`，`TESTS passed=321 failed=0`，`TEST_COMPILE 100`，agent jar 891271 字节，combined agent jar 1845598 字节，6 项 smoke 通过；C# 18 夹具 334/0（动效 71/0、编译警告 0）；FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，65.32 秒）；D live 探针：`CampaignRefitObserver`、`CampaignProductionObserver`、`HypernovaCombatPlugin`=true，niko 6/6=true，`qolp_clock`/`BUtil_CampaignEFS`=true，`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；独立只读复核复跑编译后的 Java 测试 321 PASS / 0 FAIL（含新用例）并复跑策略探针确认 848/771/77 一致。D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；0.80.4 已发布并部署 D/A，用户完整包实机复测待完成。

## 0.80.3 正式版（2026-12-26 发布，上一正式版，历史）

**发布说明**：0.80.3 已发布 GitHub Release [v0.80.3](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.3)，提供 `StarCore-Engine-v0.80.3-final.zip` 与 `StarCore-Engine-v0.80.3-mod.zip`；最终大小/SHA256 以 Release 资产页与仓库 `SHA256SUMS.txt` 为准。本版把 0.80.2 之后的 Vulkan 二次根因、动效判定、并行/并发与 CME 修复统一进正式版；上一正式版 0.80.2 保留为历史；不捆绑/不下载/不安装 Java，不随包分发组件或 Mesa。

**0. 为什么还要重新打补丁（repatch）？**
- 之前只更新了 agent jar，但游戏 `starsector-core/starfarer_obf.jar` 里还留着旧版星核性能补丁类；这些旧类排在前面，会遮蔽新 agent 里的实现，所以 Vulkan 和并行还在走旧逻辑。
- 修复时必须备份后重新 repatch `starfarer_obf.jar`（还原原始基线→重新打补丁→注入 `frfix`），并核对 state 的 jar 摘要/sourceFingerprint、jar 内新类与独立探针加载结果；旧嵌套重复目录（agent/api/jars）与旧 config 也已清理。
- **铁律：以后只要改了任何 perf helper，必须同步 repatch `starfarer_obf.jar` 并验证，不能只替换 agent jar。**

**1. Vulkan B 为什么之前还是回退 GL？——第二次根因已修复并实机验证**
- 0.80.2 发布后仍出现 `ZINK_PRELOAD ok`、`OPAQUE_PRESENT switch=true` 却回退 GL：`zink-not-active:gl-strings-unavailable`。原因是 Genir 渲染线程才持有 GL 上下文，逻辑线程和主线程探测都拿不到。
- 修复为在渲染线程交换缓冲前抓取一次 GL 快照，之后探测读不到时使用这份不可变快照；Zink 启动时始终安装捕获钩子。日志新增 `ZINK_GL_CAPTURE` 和 `OPAQUE_PRESENT ... glcapture=...`。
- **实机结果（2026-12-26 21:37-21:39）**：用户短时启动/读档/战斗，日志出现 `OPAQUE_PRESENT switch=true glcapture=REGISTERED`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok`（Mesa zink Vulkan 1.4 / Mesa 26.3.3）、`render-backend` `status=applied/reason=mesa-zink-verified`、battle-mode `applied=vulkan`，无 `configure failed`/新 `NoSuchMethodError`。**残余**：长跑/多屏动效仍未验证；Vulkan B 仍按实验方案对待。

**2. 动效暂停判定更克制（D62-23）**
- 不再扫描所有窗口；每 0.4 秒只看一次当前窗口所在屏幕的前台窗口。
- 只有其它应用全屏/过扫描，或者最大化盖住工作区时才暂停动效；自己的窗口、隐藏/最小化窗口等不会误触发。
- 正在滚动时如果系统要求减少动效，会立即到目标位置并停止计时器，不再慢慢滚。程序刷新率和游戏 FPS 没有改。真实多屏/DPI/前台切换未实机验证。

**3. 脚本并行更稳，niko_MPC 的 CME 已修复，单脚本出错不再拖累全部**
- 主线程脚本、引用 GL/渲染/图形/UI/Swing 的脚本会被识别并留在主线程循环（包括 `org/boxutil/`、`qolp_clock` 相关类），其它普通脚本继续并行。
- **0.80.3 新增 CME 修复**：扫描脚本自身及父类链/接口，凡是会增删脚本列表的类（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）都在提交 worker 前判定为主线程；`niko_MPC` 基类与 5 个具体子类共 6/6 回主线程，不再在 worker 上调用 `CampaignEngine.removeScript`，从而避免并发修改异常。真实 D 类探针：niko 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；新增 `ParallelSafetyTest` 用例 `scriptListMutatorStaysMain`；并行覆盖 369/848=43.5%，旧策略 95.2%、仅自身扫描阶段 67.2%；保守安全排除、无纯普通误伤；新增 438 个主线程判定均有真实脚本列表增删引用：自身 237+继承链 201；长跑/帧耗实机未证。
- 2026-12-26 21:37-21:39 实机（修复前序热修）新 run 只有 1 条 `aggressive-script-isolated`（`niko_MPC_conditionRemovalScript` CME），无 `FALLBACK phase=SCRIPT`，SCRIPT 未 trip；0.80.3 继承链扫描后 niko 基类+5 个具体子类均不再进 worker（CME 修复）。**残余**：其它间接引用/未覆盖脚本仍可能被单脚本隔离，长跑需观察。
- 单个脚本出错时只隔离出错的类：不写会话级 `FALLBACK`、不再让整个 SCRIPT 阶段退回慢速模式，其它脚本继续跑；出错的脚本回到主线程循环并允许之后重试。
- 实体查找/索引相关数据结构加并发保护并增加快照重试，减少并发读写导致的不一致；新增了对应并发测试。

**4. 0.80.3 当时本地验证结果（历史）**
- 构建：EXIT=0，`sources=239`，`TESTS passed=320 failed=0`，agent jar 888939 字节，combined agent jar 1843266 字节，6 项 agent smoke 与行为 smoke 通过。
- C#：18 个夹具 334/0（动效 71/0，编译警告 0）。
- 实机：以上 21:37-21:39 短时验证已证 Vulkan/隔离链路；0.80.3 新增 CME 预分类+继承链扫描由 Java 320/0、真实 D 类探针（niko 6/6=true 等）与独立复核确认，并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（新增 438 个主线程判定均有真实脚本列表增删引用；长跑/帧耗实机未证）；**0.80.3 完整发布包实机复验、长跑/多屏动效仍未证**。
- FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，66.36 秒）；打包与最终资产大小/SHA 由维护侧发布前并行完成，以 GitHub Release 与发布说明为准（本轮文档同步未复跑）。
- 没验证的：真实完整游戏/92 Mod 长跑、真实多屏/DPI 前台切换、其它脚本长期隔离行为；这些不要当成已经通过。

## 0.80.2 正式版（2026-12-26 发布，上一正式版）

- **Vulkan B 一直回退修复**：推荐/模式选择脚本改回主线程执行；外置模式对话框不在 Swing EDT 里探测 GL，也不在 EDT 直接应用模式，而是把选择放进队列交给主线程脚本处理。
- **Vulkan B 透明与 A/B 开关**：保留 `OpaqueSwapGuard`（每帧把默认帧缓冲 alpha 清为 1，解决启动器/游戏 UI 半透明）；`opaquePresent` 与 `genirBatch` 默认 true。实测关闭 `opaquePresent` 没明显差异；关闭 `genirBatch` 主观略顺但证据不足，不默认关闭；临时移除 FR 明显更卡，所以保留 FR，但 FR 仍可由用户手动移除。Vulkan B 仍是实验方案，战斗仍可能有 Zink 翻译带来的轻微卡顿。
- **组件工坊回归**：FR / Hypernova / VramOptimizer 仍可选、默认不勾选、不强制安装，也不随包分发；只有你在组件工坊手动勾选并下载，或导入本地 zip 才会安装。安装/更新/修复/卸载不会自动装组件，也不会自动删你已有的组件文件。
- **其它**：折叠小球只去掉置顶（TopMost）并修好了启动时折叠的小球尺寸；游戏内推荐 Vulkan B 的对话回归；六项激进并行默认开启；玩家舰船临时存档/参战保存问题修复；自研 Vulkan B 模块保留署名要求。
- **官方验证**：构建 `sources=238`、`313/0`；C# 17 夹具 `263/0`；环境安装验证 `497/0`；Installer/Launcher `15/15`；UI `35/35`；FastVerify 两次 `500/0`（72.44 秒）。

## 0.80.1、0.80.0 与 0.70.1（历史摘要）

- **0.80.1**：加入 Vulkan B 透明守卫、`opaquePresent`/`genirBatch` 开关与自研 Vulkan B 署名，整合 0.80.0 十轮与 r11/r12 修复。
- **0.80.0**：内部开发/热修汇总版本（折叠小球、游戏内 Vulkan 推荐、并行分区/会话回退/六项默认开启、玩家舰船参战修复、HUD AllCore Idle、组件工坊回归等），已包含在后续正式版中，不再单独发布。
- **0.70.1**：Java 17+ 由用户自备、启动参数由星核启动器自建、旧 `Miko_Rouge.bat` 备份后改写、VIC 兼容修复、LunaLib `frfix` 注入、字体 DDS 缓存清理、SGB/Polaris Prime 映射修复。
- 更早版本（0.70.0、0.62、0.61、0.60、0.50 等）的细节已归档到 [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)，当前只保留这段沿革。完整技术记录见 [CHANGELOG.md](CHANGELOG.md)。
