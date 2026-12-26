# Galaxy Kernel 多核无损性能优化（Mod 前端）

> Stale: 2026-12-26 已复核
> 单一源入口：[INDEX.md](../../INDEX.md)

本目录是 **Galaxy Kernel** 的 Starsector Mod 前端：包含由 `galaxy-converter` 写入 `starfarer_obf.jar` 的战役 JAR 补丁，以及内化/合并的上游 Combat Turbo 0.9.5 前端与 agent（MIT；shaded ASM 9.9.1 + unshaded ASM 9.11.1；统一入口 `GalaxyCombinedAgent`）。

- 上游 Combat Turbo 0.9.5 源码/二进制内化与 fork 说明见仓库 `upstream/combat-turbo-0.9.5/` 与 `PROVENANCE.md`；当前为**近全量源码并入**：上游 92/93 源文件编译（236 类）+ 1 adapter 覆盖（`CombatWorkerPool`）= 93/93 覆盖；CFR 回退 0；仅上游 shaded ASM 9.9.1（143 类）保留二进制（BSD-3，许可证保留）；mod 前端含 `GalaxyKernelModPlugin`（注册战斗提示插件）与 `BattleModePromptPlugin`。
- 组合 agent 通过 own-bundle 守卫避免与自身 `galaxy-kernel` 路径/属性误冲突，同时保留外部独立 CT / SSOptimizer 冲突拒绝；`GalaxyBvhGuard` 只认证实际启用的 BVH 路径（`TurboRuntime.replaceWave4RequiredId`），不伪造 `collision-grid` 状态。
- 保留 `Ctrl+Shift+F7` 游戏内状态面板；`GalaxyBvhGuard` / CT 入口状态写入 `galaxy-agent.log`，CT 补丁详情写入 `config/log.path`（默认 `logs/combat-turbo.log`）。
- 最新正式版本 **0.70.1** 已发布 GitHub Release v0.70.1；**开发树当前版本号 0.80.0**（承接原 0.71 九轮；配置/Mod/引擎/安装器统一 0.80.0；未发布 Release）。2026-12-26 **第九轮**：HUD 改为 `FPS: %3d, AllCore Idle: %3d%%` 并注入全核空闲率（`AllCoreLoad.remainingPercent()`）；`BattleModePromptPlugin` 移入 agent jar（系统类加载器可见，避开脚本类加载器 `java.nio.file.File*`/反射限制），保留战斗三档弹窗（原版/方式 A/Vulkan B）与战斗前固定自动存档 `save_StarCoreBattleTemp`；`GalaxyKernelModPlugin` 经系统类加载器注册、入口/catch 只用安全日志；`applyRenderMode` 直接调用 `BattleRenderMode.apply`。第九轮最终本地验收：`build.ps1` EXIT=0、`TESTS 282/0`、C# 15 夹具 226/0、`Test-GalaxyEnv` 497/0、FastVerify 1000/0、InstallerLauncher 15/15、UI 27/27、类加载探针 PASS；D 更新 0.80.0，**游戏内验证由用户自行完成**（详见 [TESTING.md](../../docs/TESTING.md) §1）。
- **第八轮（历史）**：恢复组件工坊/下载器/续传缓存/本地 zip 导入/清空缓存与手动可选组件（FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制；仅用户手动勾选下载或本地 zip 导入时安装；发布包仍不含组件二进制）；修复 VOpt 误判 FR 启动崩溃（FR 存在时 `fr.jar` 置于 classpath 首位）；保留七轮不自动移除规则、HUD 回退、战斗提示/临时存档、FLEET/MARKET 并行默认关闭、Vulkan B/Mesa Zink 与 FR 共存。八轮最终本地验收：`build.ps1` EXIT=0、`TESTS 282/0`、C# 15 夹具 226/0、`Test-GalaxyEnv` 497/0、FastVerify ps51 500/0 + pwsh7 500/0、InstallerLauncher 15/15、UI 27/27、D 更新 0.80.0 与实机启动冒烟见 [TESTING.md](../../docs/TESTING.md) §1；真实网络下载/人工点击全流程与真实游戏整局/战斗/性能 A/B 尚未验证。
- 0.70.1 起不捆绑、不下载、不安装 Java（用户自备任意 Java 17+）；启动参数由星核启动器自建并直传；不再读取/生成 `Miko_Simple.txt` / `Miko_Lite.txt` / `vmparams` / `fr.vmparams`；旧 `Miko_Rouge.bat` 由安装/修复自动备份改写为调用 `GalaxyKernelLauncher.exe`。
- **0.80.0 八轮组件状态**：组件工坊、下载器/续传缓存、本地 zip 导入、清空下载缓存与手动可选安装已恢复；FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制安装，只有用户手动勾选下载或本地 zip 导入时才写入；启动器按 `galaxy-kernel-agent.jar → hypernova.agent.jar → fr.jar`（文件存在才加）挂载，FR 存在时加 `-Dstarsector.galaxy.frPresent=true` 且把 `fr.jar` 置于 classpath 首位（供 VramOptimizer 1.0.48 的 `java.class.path.contains("fr.jar")` 正确识别 FR，修复启动崩溃）；安装/更新/卸载不再自动移除旧组件文件或 `enabled_mods.json` 启用项。D 已更新到 0.80.0（92 项启用、FR 6 文件与两组件保留）；**本 Mod/发布包不分发组件二进制**，干净环境通过组件工坊手动下载或本地 zip 导入获取。
- **0.71 七轮反馈修复/渲染**：HUD 七轮回退原版 `FPS: %3d, Idle: %3d%%`（九轮已改为 `AllCore Idle` 标签与全核注入）；战斗提示先保存固定临时槽 `save_StarCoreBattleTemp` 再弹三档并返回 `super.pickBattleCreationPlugin` 的 null pick；`aggressiveCampaignParallel`/`aggressiveMarketParallel` 默认关闭；Vulkan B 用本地 Mesa Zink 载荷（不随包分发，仅由启动器在 B 模式 stage/restore）并保留失败回退/重启提示；FR 存在时 RenderFabric 默认关闭；**FR 下 `tesselator-bounds-cache` 明确 DISABLED、非 FR APPLIED，Wave4 required guard 16/16 certified**；遭遇音乐守卫 3 项单测 PASS（未实机）；**真实游戏 B/FR 实机与性能 A/B 未验证**。详见 [FLAGS.md](../../docs/FLAGS.md) 与 [INDEX.md](../../INDEX.md)。

## 文档入口
- **单一源入口**：[INDEX.md](../../INDEX.md)
- 用户入口：[README.md](../../README.md)
- 上游原始文档（v0.9.5，随 MIT 合并保留、正文未改写）：[README-UPSTREAM.md](README-UPSTREAM.md)、[CHANGELOG-UPSTREAM.md](CHANGELOG-UPSTREAM.md)
- 许可与合规：[COMPLIANCE.md](../../docs/COMPLIANCE.md)

## 自研 Vulkan B 模块署名与借鉴要求
- 星核自研 Vulkan B（Mesa Zink 集成、渲染后端选择与回退、Vulkan 引导、`OpaqueSwapGuard` 呈现守卫）由 StarCore Engine / 星核引擎（ARFCON/StarCore-Engine）开发，Copyright (c) 2026 StarCore Engine Contributors。
- **如需借鉴、引用、复制、改写或再分发本模块的代码、设计或文档，请保留署名「StarCore Engine / ARFCON」并注明来源 https://github.com/ARFCON/StarCore-Engine ，同时遵守 MIT 许可。**
- 完整声明见 [docs/VULKAN-ATTRIBUTION.md](../../docs/VULKAN-ATTRIBUTION.md)；Mesa Zink 为第三方 MIT 本地载荷，不随包分发；FR / Hypernova / VramOptimizer 为可选第三方组件，归各自作者。

## 许可（摘要）
- 上游 Combat Turbo 0.9.5：MIT（`LICENSE-COMBAT-TURBO-MIT.txt`）；内嵌重定位 OW2 ASM 9.9.1（`THIRD-PARTY-ASM.txt`），另含未重定位 OW2 ASM 9.11.1（BSD-3-Clause）。
- 本目录修改了 Mod 元数据、目录组织、构建合并、统一 agent 入口与安装整合；完整许可/边界/安装步骤见 [COMPLIANCE.md](../../docs/COMPLIANCE.md) 与 [INDEX.md](../../INDEX.md)。
- 最终包大小/SHA256 以官方发布页与 `SHA256SUMS.txt` 为准（文档不写死）。
- Mikohime 已从 0.70.0 起移除；0.70.1 已移除组件包与 Java 分发；0.71 六轮曾移除三组件/组件工坊，七轮恢复三组件运行态，**八轮恢复组件工坊/下载/本地 zip 导入与手动可选安装**；组件仍不随包分发（历史 0.62 发布包许可风险见 [COMPLIANCE.md](../../docs/COMPLIANCE.md)）。
