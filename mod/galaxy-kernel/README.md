# Galaxy Kernel 多核无损性能优化（Mod 前端）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../../INDEX.md)

本目录是 **Galaxy Kernel（星核引擎）** 的 Starsector Mod 前端：包含由 `galaxy-converter` 写入 `starfarer_obf.jar` 的战役 JAR 补丁，以及内化/合并的上游 Combat Turbo 0.9.5 前端与 agent（MIT；shaded ASM 9.9.1 + unshaded ASM 9.11.1；统一入口 `GalaxyCombinedAgent`）。

- 上游 Combat Turbo 0.9.5 源码/二进制内化与 fork 说明见仓库 `upstream/combat-turbo-0.9.5/` 与 `PROVENANCE.md`；当前为**近全量源码并入**：上游 92/93 源文件编译（236 类）+ 1 adapter 覆盖（`CombatWorkerPool`）= 93/93 覆盖；CFR 回退 0；仅上游 shaded ASM 9.9.1（143 类）保留二进制（BSD-3，许可证保留）；mod 前端含 `GalaxyKernelModPlugin`（注册战斗提示插件）与 `BattleModePromptPlugin`。
- 组合 agent 通过 own-bundle 守卫避免与自身 `galaxy-kernel` 路径/属性误冲突，同时保留外部独立 CT / SSOptimizer 冲突拒绝；`GalaxyBvhGuard` 只认证实际启用的 BVH 路径（`TurboRuntime.replaceWave4RequiredId`），不伪造 `collision-grid` 状态。
- 保留 `Ctrl+Shift+F7` 游戏内状态面板；`GalaxyBvhGuard` / CT 入口状态写入 `galaxy-agent.log`，CT 补丁详情写入 `config/log.path`（默认 `logs/combat-turbo.log`）。
- **0.80.4 修复版（2026-12-26）**：修复 0.80.3 实机打开舰队/装配（Refit）面板闪退（`CampaignRefitObserver` 被 0.80.3 脚本并行提交到 worker 后在工作线程构造 `UiTreeRuntime`，主线程渲染触发 `ui_tree_wrong_thread`；`render-backend` 的 `fallback=zink-exit-1` 是退出收尾记录，不是 Vulkan 回退）。`ScriptThreadPolicy` 新增 API UI/Input/CampaignUIAPI/CoreUITab/InteractionDialogAPI/OptionPanelAPI/CombatUIAPI 前缀、父类/接口主线程引用扫描与同代码源直接 helper 扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`。D live 探针：`CampaignRefitObserver`、`CampaignProductionObserver`、`HypernovaCombatPlugin`=true，niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true。实际策略覆盖 848 脚本：771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价；长跑/帧耗实机未证）。构建 EXIT=0、Java 321/0、C# 18 夹具 334/0（`UiMotionTests` 71/0、warnings=0）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；配置/Mod/引擎/安装器统一 0.80.4；0.80.4 发布/部署与用户完整包实机复测待完成；正式下载以 GitHub Release `v0.80.4` 与 `SHA256SUMS.txt` 为准（发布后回填）；不捆绑/不下载/不安装 Java（用户自备任意 Java 17+）；启动参数由星核启动器自建并直传；不随包分发组件与 Mesa Zink 本地载荷。
- **0.80.3 上一正式版（2026-12-26，历史）**：配置/Mod/引擎/安装器统一 0.80.3；纳入 0.80.2 后累计修复——Vulkan B 二次根因（渲染线程 GL 快照；用户实机 2026-12-26 21:37-21:39 确认 `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、无 `configure failed`）、动效判定 D62-23、`ScriptThreadPolicy` 预分类（含 `addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）+ `AggressiveScriptBatch` 单脚本隔离、`niko_MPC_conditionRemovalScript` 等脚本列表修改类预分类主线程（CME 修复）、`EntityLookup`/Map/Patch 并发加固；版本统一；Java 320/0、C# 18 夹具 334/0、FastVerify 通过（66.36s）；并行覆盖 369/848（43.5%），保守安全排除、无纯普通误伤（长跑/帧耗实机未证）；D/A 已升级 0.80.3（repatch/探针/配置通过，用户完整发布包实机复测待用户）；不捆绑/不下载/不安装 Java（用户自备任意 Java 17+）；启动参数由星核启动器自建并直传；不随包分发组件与 Mesa Zink 本地载荷。
- **repatch 根因/铁律**：用户环境 `starfarer_obf.jar` 内旧 perf 类会遮蔽新 agent jar（旧 `OpaqueSwapGuard`/`ZinkProbe`/`AggressiveScriptBatch`/无 `ScriptThreadPolicy`）；任何 perf helper 改动必须同步备份并 repatch `starfarer_obf.jar`（还原原始基线→重新 patch→注入 `frfix`），核对 state 的 jar 摘要/sourceFingerprint、jar 新类与独立类加载探针，不能只替换 agent jar。
- **0.80.2 正式版（2026-12-26，上一正式版）**：配置/Mod/引擎/安装器统一 0.80.2；继承 0.80.1 全部特性并合入 Vulkan B 一直回退正式修复（主线程 GL 探测 + Swing EDT 队列）；不捆绑/不下载/不安装 Java（用户自备任意 Java 17+）；启动参数由星核启动器自建并直传；不随包分发组件与 Mesa Zink 本地载荷。
- **Vulkan B（Mesa Zink，实验）**：提供启动器/游戏内选择与 5 步引导；`OpaqueSwapGuard` 在 `ContextGL.swapBuffers()` 前仅把默认帧缓冲 alpha 清为 1.0（RGB/GL 状态保持），修复启动器与游戏 UI 半透明；`opaquePresent=true`、`genirBatch=true` 为配置键（共 79 键），可在 `mods/galaxy-kernel/config/galaxy-kernel.properties` 做 A/B；Vulkan B 仍为实验方案，轻微战斗卡顿更可能来自 Zink 翻译/管线开销，GPU 帧时基准未测。
- **Vulkan B 回退修复（0.80.2 + 0.80.3）**：0.80.2 将 `BattleModePromptScript` 改为 `MainThreadScript`（由 `AggressiveScriptBatch` 跳过），`DesktopModeDialog` 改为主线程预计算状态 + `PendingModeChoice` 队列；0.80.3 修复二次根因：`OpaqueSwapGuard.forceOpaque()` 在 `ContextGL.swapBuffers()` 渲染线程调用 `ZinkProbe.captureRenderThreadGl()` 缓存不可变 GL 快照，Zink 启动始终注册捕获钩子；日志 `ZINK_GL_CAPTURE`、`OPAQUE_PRESENT ... glcapture=REGISTERED|SKIPPED`；用户实机 21:37-21:39 确认 `applied/mesa-zink-verified`、无 `configure failed`。
- **Vulkan B 战斗性能 A/B（用户实机）**：A 关 `opaquePresent` 无差异；B 关 `genirBatch` 差不多/主观略顺（未证明）；C 临时移除 `fr.jar` 明显更卡 → **保留 FR、透明守卫与默认优化**，不删除组件；Vulkan B 仍为实验方案，长跑/多屏动效未证。
- **0.80.3 并行/CME 修复**：`ScriptThreadPolicy` 排除 `MainThreadScript`、类文件引用 GL/渲染/图形/UI/Swing 的脚本（含 `org/boxutil/`、`qolp_clock`），并递归扫描自身+父类链/接口的脚本列表修改类（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）；niko 基类+5 个具体子类 6/6 回主线程，不再在 worker 调用 `CampaignEngine.removeScript` 引发 CME（并行覆盖 369/848=43.5%，旧策略 95.2%、仅自身扫描阶段 67.2%；保守安全排除、无纯普通误伤；新增 438 个主线程判定均有真实脚本列表增删引用：自身 237+继承链 201；长跑/帧耗实机未证）；`AggressiveScriptBatch` 单脚本失败按类 quarantine（`aggressive-script-isolated`，不写 `FALLBACK`、不触发 SCRIPT 会话回退、其它脚本继续并行）；`EntityLookup`/Map/Patch 并发加固；真实 D 类探针：niko 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；2026-12-26 21:37-21:39 实机新 run 仅 1 条 `aggressive-script-isolated`（CME，修复前序记录）、无 `FALLBACK`。
- **0.80.1 并行与战斗修复**：六项激进并行默认开启（campaign/market/manager/entity/script/mergeMarketPhases），`ParallelLocks` 按依赖 owner 分区、会话级回退与旧回退日志归档；玩家舰船 `crewComposition` 保留修复可参战；HUD 显示 `FPS + AllCore Idle`；折叠小球仅去窗口置顶（`TopMost=false`/Owner）并修复启动折叠图形；`InteractionDialog` 推荐 Vulkan B 与 5 步；普通遭遇临时档为 `save_StarCoreBattleTemp`，战役任务/直接战斗/模拟战跳过；默认 `RENDER_FABRIC` 在 FR 存在或 Vulkan B 时关闭。
- **0.70.1 基线保留**：Java 17+ 自备；LunaLib `frfix` 自动修复、字体 DDS 缓存清理、VIC 兼容修复；旧 `Miko_Rouge.bat` 备份改写；S10 卸载恢复 `Miko_Rouge.bat`/修复 FR 文件清理；Mikohime 自 0.70.0 移除、组件包自 0.70.1 移除。
- **组件工坊**：FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 可选、默认不勾选、不强制安装；组件工坊支持官方 Releases 手动下载或本地 zip 导入；FR 存在时启动器把 `fr.jar` 置于 classpath 首位（供 VramOptimizer 正确识别 FR），三 agent 顺序 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（存在才加）；安装/更新不自动安装、不自动移除已有组件；发布包不含组件二进制；VramOptimizer 的 DDS/BC7 转换仍需用户手动 `DDSCreator.exe`。

## 文档入口
- **单一源入口**：[INDEX.md](../../INDEX.md)
- 用户入口：[README.md](../../README.md)
- 上游原始文档（v0.9.5，随 MIT 合并保留、正文未改写，仅顶部加星核使用说明）：[README-UPSTREAM.md](README-UPSTREAM.md)、[CHANGELOG-UPSTREAM.md](CHANGELOG-UPSTREAM.md)
- 许可与合规：[COMPLIANCE.md](../../docs/COMPLIANCE.md) ｜ 自研 Vulkan B 署名与借鉴要求：[VULKAN-ATTRIBUTION.md](../../docs/VULKAN-ATTRIBUTION.md)

## 自研 Vulkan B 模块署名与借鉴要求
- 星核自研 Vulkan B（Mesa Zink 集成、渲染后端选择与回退、Vulkan 引导、`OpaqueSwapGuard` 呈现守卫）由 StarCore Engine / 星核引擎（ARFCON/StarCore-Engine）开发，Copyright (c) 2026 StarCore Engine Contributors。
- **如需借鉴、引用、复制、改写或再分发本模块的代码、设计或文档，请保留署名「StarCore Engine / ARFCON」并注明来源 https://github.com/ARFCON/StarCore-Engine ，同时遵守 MIT 许可。**
- 完整声明见 [docs/VULKAN-ATTRIBUTION.md](../../docs/VULKAN-ATTRIBUTION.md)；Mesa Zink 为第三方 MIT 本地载荷，不随包分发；FR / Hypernova / VramOptimizer 为可选第三方组件，归各自作者。

## 许可（摘要）
- 上游 Combat Turbo 0.9.5：MIT（`LICENSE-COMBAT-TURBO-MIT.txt`）；内嵌重定位 OW2 ASM 9.9.1（`THIRD-PARTY-ASM.txt`），另含未重定位 OW2 ASM 9.11.1（BSD-3-Clause）。
- 本目录修改了 Mod 元数据、目录组织、构建合并、统一 agent 入口与安装整合；完整许可/边界/安装步骤见 [COMPLIANCE.md](../../docs/COMPLIANCE.md) 与 [INDEX.md](../../INDEX.md)。
- 最终包大小/SHA256 以官方发布页与 `SHA256SUMS.txt` 为准（文档不写死）；0.80.4 两资产为 `StarCore-Engine-v0.80.4-final.zip` 与 `StarCore-Engine-v0.80.4-mod.zip`（Release 链接/资产大小/SHA 由维护侧发布后回填）；0.80.3 两资产为 `StarCore-Engine-v0.80.3-final.zip`（5,150,615B）与 `StarCore-Engine-v0.80.3-mod.zip`（1,792,145B），0.80.2 两资产保留为历史。
- Mikohime 已从 0.70.0 起移除；0.70.1 已移除组件包与 Java 分发；0.80.1/0.80.2/0.80.3/0.80.4 保留组件工坊/官方 Releases 手动下载/本地 zip 导入；组件不随包分发（历史 0.62 发布包许可风险见 [COMPLIANCE.md](../../docs/COMPLIANCE.md)）。
