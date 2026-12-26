# 测试与验证（TESTING）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[LIMITATIONS.md](LIMITATIONS.md)、[CHANGELOG.md](CHANGELOG.md)

本页只写已复现的本地构建/验证事实与明确未证项；不把未实机项目写成通过。0.80.4 为当前修复版（2026-12-26，修复 0.80.3 的 Refit 闪退），0.80.3 为上一正式版（已发布并部署 D/A，历史），0.80.2 为更早正式版；0.80.4 当前验证、0.80.3 历史验证与 0.80.2 官方基线分开列。

## 1. 0.80.2 官方验收基线（发布时，2026-12-26）

| 项目 | 结果 | 备注 |
|---|---|---|
| Java 构建 | EXIT=0；`MAIN_COMPILE_OK sources=238`；`AGENT_JAR_OK bytes=882176`；`MOD_FRONTEND_JAR_OK bytes=25630`；`COMBINED_AGENT_JAR_OK bytes=1836503`；`CORE_EXE_OK bytes=440832`；`TESTS passed=313 failed=0`；`TEST_COMPILE_OK sources=100`；`PATCH_DUMP_OK bytes=34419` | 6 项 AgentSmoke 与行为 smoke 通过 |
| C# 核心/UI | 17/17 夹具 263/0；UI 35/35 | 含组件下载/导入/启动/报告/界面夹具 |
| 环境安装验证 | `Test-GalaxyEnv` 497/0 | `TEST_GALAXY_ENV_OK` |
| Installer/Launcher | 15/15 | pwsh7 |
| FastVerify | PS5.1 500/0 + pwsh7 500/0（合计 1000/0），72.44s，EXIT=0 | 发布时基线 |
| 打包/公开验收 | 包报告 84 PASS/0 FAIL；包不含 bundled/组件/Java/Java 归档；公开文档/仓库通过去敏检查 | 最终包大小/SHA256 以 GitHub Release 与 `SHA256SUMS.txt` 为准 |
| Vulkan B 透明/A-B | 用户实机确认 0.80.2 的 `OpaqueSwapGuard` 透明修复与 A/B 结论；关 `genirBatch` 主观略顺、移除 FR 明显更卡 | 0.80.2 发布后用户实机日志仍出现 Vulkan B 回退 GL；该问题已在 0.80.3 修复并实机短时验证，见 §3 |

**0.80.2 未证边界**：真实完整游戏流程/92 Mod/旧存档/战斗长跑、GPU 帧时/GC/4K/性能 A/B 未由维护者实机验证；真实网络组件下载/人工点击全流程、真实安装器 GUI 全页点击、卸载/自更新端到端未复跑；旧组件版本/许可/多 Mod 兼容未全量审计。

## 2. 0.80.4 验证（当前修复版，2026-12-26；修复 Refit 闪退）

### 2.1 Refit 闪退修复 + 并行预分类/同源 helper 扫描

- **根因与修复**：见 [CHANGELOG.md](CHANGELOG.md) 0.80.4 节。0.80.3 的 `AggressiveScriptBatch` 将 `refituiplus.CampaignRefitObserver` 提交到并行 worker；其 `advance → RefitLoop.tick → HullModUI.modify` 在工作线程构造 `UiTreeRuntime`，主线程渲染 Refit 界面时抛 `IllegalStateException: ui_tree_wrong_thread`（`CombatMain` ERROR、exit=1；`render-backend` 的 `fallback=zink-exit-1` 是退出后 launcher 的收尾记录，不是 Vulkan 回退）。`ScriptThreadPolicy` 扩展 `MAIN_THREAD_REFS`（API UI/Input、`CampaignUIAPI`、`CoreUITab*`、`InteractionDialogAPI`、`OptionPanelAPI`、`CombatUIAPI` 等），主线程引用递归覆盖父类链/接口，并新增同代码源（同 mod jar）直接 helper 类引用扫描；`ParallelSafetyTest` 新增 `uiApiAndHelperStaysMain`（UI API、Input API、同源 UI helper 判主线程；普通 helper/普通脚本保持可并行）。
- **D live 探针（0.80.4 策略，策略实现从仓库 0.80.4 agent jar 加载，读取 D 的 mod jar）**：`refituiplus.CampaignRefitObserver`=true、`refituiplus.CampaignProductionObserver`=true、`hypernova.adapter.HypernovaCombatPlugin`=true；niko 基类+5 个具体子类 6/6=true；`qolp_clock`=true、`BUtil_CampaignEFS`=true；`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true。D/A 已部署 0.80.4（2026-12-26 22:46，stamp `20261226-224646-f92681`）；部署后 D live 探针（类来自 D 的 `starfarer_obf.jar` 与 D agent）复核上述目标类一致，D `starfarer_obf.jar` 已 repatch、state engineVersion=0.80.4；尚未启动游戏。
- **并行覆盖（唯一 Mod 脚本，848）**：实际策略 **771 main / 77 parallel**（90.9% / 9.1%）；0.80.3 为 479 main / 369 parallel（43.5%）；新增 main 292（direct/hierarchy 223 + helper-only 69），**helper 扫描是主要保守代价**。不变量：`AggressiveScriptBatch.collect` 在提交 worker 前调用 `ScriptThreadPolicy.requiresMainThread(script)` 并跳过主线程脚本；未覆盖的间接/动态路径仍由单脚本 quarantine 兜底（不写 `FALLBACK`）。长跑/帧耗实机未证。
- **独立复核**：只读复跑编译后的 Java 测试入口 `perf.galaxy.test.TestMain`：`PASS` 321 / `FAIL` 0（含新用例 `script batch: UI/input API and same-origin helper UI scripts stay on main` 通过）；只读策略探针复跑覆盖 `848 = 771 main + 77 parallel`（与构建侧 `policy-coverage.txt` 一致）、`added main 292 = 223 direct/hierarchy + 69 helper-only`，目标类判定与上列一致。

### 2.2 构建/测试/探针汇总（0.80.4 当前树）

| 项目 | 当前结果 | 备注 |
|---|---|---|
| Java 构建 | EXIT=0；`MAIN_COMPILE_OK sources=239`；`AGENT_JAR_OK bytes=891271`；`MOD_FRONTEND_JAR_OK bytes=25630`；`COMBINED_AGENT_JAR_OK bytes=1845598`；`CORE_EXE_OK bytes=441856`；`TESTS passed=321 failed=0`；`TEST_COMPILE_OK sources=100`；`PATCH_DUMP_OK 34419/13058/47386` | 6 项 AgentSmoke 与行为 smoke 通过；0.80.4 版本统一；新增 `uiApiAndHelperStaysMain` |
| C# 核心/动效 | 18/18 夹具 334/0，`compileWarnings=0`；`UiMotionTests` 71/0 | 动效 D62-23 与并发回归测试 |
| FastVerify | 已通过：PS5.1 500/0 + pwsh7 500/0，totalWall=65.32s（0.80.3 历史 66.36s，0.80.2 历史 72.44s） | 本轮文档同步未复跑 build/FastVerify |
| 版本口径 | `config/engine-version.txt`、`config/env-manifest.json`、`config/migrations.json` 的 `minEngineVersion`、`mod/galaxy-kernel/mod_info.json`、`mod/galaxy-kernel/engine-version.txt`、`shared/EnvContract.cs`、`scripts/lib/GalaxyEnv.Common.psm1`、`tools/acceptance/` 两文件均为 0.80.4 | 模板/Mod 配置仍为 79 键、62 个优化布尔 true、六项并行 true、`safeMode=false` |
| 并行预分类/探针 | `ScriptThreadPolicy` 新增 UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源直接 helper 扫描；D live 探针 `CampaignRefitObserver`/`CampaignProductionObserver`/`HypernovaCombatPlugin`=true、niko 6/6=true、qolp/BUtil=true、No101_Voyager=false、No101_Derelict=true；覆盖 771 main / 77 parallel（848） | 0.80.3 历史：320/0、agent 888939 B、combined 1843266 B、覆盖 479/369；0.80.4 当前：321/0、agent 891271 B、combined 1845598 B |
| 发布与部署 | D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp `20261226-224646-f92681`；备份后 repatch、D live 探针通过、配置 62 true/六项并行 true/`safeMode=false`、`render-backend` restart-required）；0.80.4 已发布 GitHub Release `v0.80.4`（id `498519634`）、公开仓库同步 files=677 / sanitized=5 / members=0 / work=0 / localpaths=0 / deps=12/12；打包 84/84 PASS；两资产 final 5,163,036B、mod 1,794,803B（SHA256 见 Release 与 `SHA256SUMS.txt`）；用户 0.80.4 完整发布包实机复测待完成 | 未启动游戏；0.80.3 历史发布/部署见 §3 |

**0.80.4 验证缺口**：用户 0.80.4 完整发布包实机复测（D/A 已升级为 0.80.4，尚未启动）；Refit 面板修复后长跑、同轮其它并行风险（`UW_MarketRiggerScript` NPE、`PortsideBarData` CME 等由单脚本隔离兜底）、长跑/帧耗、真实游戏/92 Mod/旧存档/战斗长跑；真实桌面多屏/DPI/前台切换下的动效判定；其它脚本/间接引用长期隔离表现；RuntimeReport/启动参数运行时覆盖与真实完整游戏流程；真实网络组件下载/人工点击/卸载/自更新端到端；GPU 帧时/GC/4K 性能基准。0.80.4 的 Refit 修复由 Java 321/0（含 `uiApiAndHelperStaysMain`）、真实 D 类探针与独立只读复核确认；发布后文档回填未重跑 build/FastVerify（构建/测试已在发布前全量通过）。

## 3. 0.80.3 验证（上一正式版，历史；含 0.80.2 后累计修复）

### 3.1 Vulkan B 二次根因 + repatch（0.80.3 历史：实机短时验证；长跑未证）

- 修复内容与根因见 [CHANGELOG.md](CHANGELOG.md) 0.80.3 节：`OpaqueSwapGuard.forceOpaque()` 在渲染线程先调用 `ZinkProbe.captureRenderThreadGl()`；`ZinkProbe` 缓存不可变 GL 快照；Zink 启动始终注册捕获钩子；日志 `ZINK_GL_CAPTURE` / `OPAQUE_PRESENT ... glcapture=REGISTERED|SKIPPED`；新增测试 `zink-probe-uses-render-thread-gl-snapshot`。
- **实机验证结果（2026-12-26 21:37-21:39，用户短时启动/读档/战斗）**：`OPAQUE_PRESENT switch=true glcapture=REGISTERED`；`ZINK_GL_CAPTURE thread=Thread-2-FR-Render ok`（Mesa zink Vulkan 1.4 / Mesa 26.3.3）；`render-backend` `mode=vulkan/backend=vulkan/status=applied/reason=mesa-zink-verified`（updated 13:39:24Z）；`battle-mode` 13:39:08/12/24 `applied=vulkan`；无 `configure failed`/新 `NoSuchMethodError`。该次为 0.80.3 修复前序热修的实机短时验证。
- **repatch 根因/铁律**：用户环境 `starfarer_obf.jar` 内旧 perf 类遮蔽新 agent jar（旧 `OpaqueSwapGuard` 无 `setEnabled`、旧 `ZinkProbe` 无捕获、旧 `AggressiveScriptBatch` 无隔离/`ScriptThreadPolicy`）；只替换 agent jar 无效。修复为备份后 repatch `starfarer_obf.jar`（还原原始基线→重新 patch→注入 `frfix`），并核对 state 的 jar 摘要/sourceFingerprint、jar 内新类、独立探针与真实 D 类；旧嵌套重复目录（agent/api/jars）与旧 config 已清理。**铁律：任何 perf helper 改动必须同步 repatch `starfarer_obf.jar` 并验证，不得只替换 agent jar。**
- **残余（0.80.3 历史）**：长跑/多屏动效未证；Vulkan B 仍为实验方案；0.80.3 完整发布包实机复验未单独宣称通过（0.80.3 打开 Refit 面板闪退由 0.80.4 修复）。

### 3.2 动效 D62-23 + 并行预分类/CME 修复/EntityLookup 并发（0.80.3 当时验证，历史）

| 项目 | 当前结果 | 备注 |
|---|---|---|
| Java 构建 | EXIT=0；`MAIN_COMPILE_OK sources=239`；`AGENT_JAR_OK bytes=888939`；`MOD_FRONTEND_JAR_OK bytes=25630`；`COMBINED_AGENT_JAR_OK bytes=1843266`；`CORE_EXE_OK bytes=441856`；`TESTS passed=320 failed=0`；`TEST_COMPILE_OK sources=100`；`PATCH_DUMP_OK 34419/13058/47386` | 6 项 AgentSmoke 与行为 smoke 通过；0.80.3 版本统一 |
| C# 核心/动效 | 18/18 夹具 334/0，`compileWarnings=0`；`UiMotionTests` 71/0 | 动效 D62-23 与并发回归测试 |
| FastVerify / 打包 | FastVerify 已通过：PS5.1 500/0 + pwsh7 500/0，totalWall=66.36s（0.80.2 基线 72.44s；前序热修阶段 77.16s）；打包校验 84/84 PASS（final 84 条目 / mod 14 条目）；公开仓库同步 files=677 / members=0 / work=0 / localpaths=0 / deps=12/12（本轮文档同步未复跑） | 0.80.3 最终资产大小/SHA 以 GitHub Release 与发布说明为准 |
| 版本口径 | `config/engine-version.txt`、`config/env-manifest.json`、`config/migrations.json` 的 `minEngineVersion`、`mod/galaxy-kernel/mod_info.json`、`mod/galaxy-kernel/engine-version.txt`、`shared/EnvContract.cs`、`scripts/lib/GalaxyEnv.Common.psm1`、`tools/acceptance/` 两文件均为 0.80.3 | 模板/Mod 配置仍为 79 键、62 个优化布尔 true、六项并行 true、`safeMode=false` |
| CME 修复与探针（继承链扫描） | `ScriptThreadPolicy` 扫描自身 GL/UI 引用与自身/父类链/接口的脚本列表修改 needles（`addScript`/`removeScript`/`addTransientScript`/`removeTransientScript`）；`ParallelSafetyTest` 新增 `scriptListMutatorStaysMain`；真实 D 类探针：niko 基类+5 个具体子类共 6/6=true、`qolp_clock=true`、`BUtil_CampaignEFS=true`、`No101_VoyagerDerelictFleetManager=false`、`No101_DerelictFleetManager=true`；全量唯一 Mod 脚本 848（concrete 822）并行覆盖 369/848=43.5%（旧策略 95.2%、仅自身扫描阶段 67.2%），保守安全排除、无纯普通误伤（新增 438 个主线程判定均有真实脚本列表增删引用：自身 237+继承链 201；Top 祖先 BaseHubMission 77 等；长跑/帧耗实机未证） | niko 6/6 回主线程，不再进 worker（修复 CME）；Java 320/0 含新用例；0.80.3 继承链扫描重建后 agent 888939 B / combined 1843266 B |
| 实机日志与并行 | 用户实机 2026-12-26 21:37-21:39：Vulkan `applied/mesa-zink-verified`、`ZINK_GL_CAPTURE thread=Thread-2-FR-Render`、`OPAQUE_PRESENT glcapture=REGISTERED`、无 `configure failed`/`NoSuchMethodError`；`aggressive-errors.log` 新 run 仅 1 条 `aggressive-script-isolated`（`niko_MPC_conditionRemovalScript` 在 `CampaignEngine.removeScript` 处 CME，为 0.80.3 CME 修复前序记录），无 `FALLBACK phase=SCRIPT`，SCRIPT 未 trip；并行 metrics `serialFallbacks=0` | 0.80.3 继承链扫描后 niko 基类+5 个具体子类均不再进 worker；其它脚本/代理/隐藏类加载器间接引用与长跑未证；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（长跑/帧耗实机未证） |
| 发布与部署（2026-12-26） | GitHub Release `v0.80.3`（latest）已发布；final 5,150,615B / mod 1,792,145B，远端 size/digest 已核对；打包校验 84/84 PASS（final 84 条目、mod 14 条目）；公开仓库同步 files=677、sanitized=5、members=0、work=0、localpaths=0、deps=12/12。D/A 已升级 0.80.3（备份后 repatch；D `starfarer_obf.jar` 7,422,975B；state `engineVersion=0.80.3`；A `PACKAGE-MANIFEST.json` 83/83；活跃配置 62 true/六项并行 true/`safeMode=false`；launcher `--print-args` exit=0）；D live 探针 niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；policy/Opaque/Zink 从 D `starfarer_obf.jar` 加载、`GalaxyAgent` 从 agent jar；旧嵌套目录已清理；`render-backend` restart-required | 用户 0.80.3 完整发布包实机复测待用户（D/A 已部署，尚未启动）；长跑/帧耗/多屏动效未证 |
| 独立探针 | `containsInLocation` 200000 次：0 false / 0 error；并行探针 4 脚本分为 3 worker + 1 main 分块，失败脚本回主线程、不写 FALLBACK、batch 仍启用 | 探针为本地验证，不等同真实游戏长跑 |

**验证缺口（0.80.3 当时，历史）**：用户 0.80.3 完整发布包实机复测（D/A 已部署，尚未启动）、真实游戏/92 Mod/旧存档/战斗长跑；真实桌面多屏/DPI/前台切换下的动效判定；其它脚本/间接引用长期隔离表现；RuntimeReport/启动参数运行时覆盖与真实完整游戏流程；真实网络组件下载/人工点击/卸载/自更新端到端；GPU 帧时/GC/4K 性能基准。用户实机短时启动/读档/战斗与 Vulkan 实机日志已由 2026-12-26 21:37-21:39 验证；0.80.3 的 CME 修复（含继承链扫描，niko 6/6 回主线程）由测试/真实 D 类探针/独立复核确认；D/A 0.80.3 已部署（repatch 完成，D live 探针 niko 6/6=true、`qolp_clock`/`BUtil_CampaignEFS`=true、`No101_VoyagerDerelictFleetManager`=false、`No101_DerelictFleetManager`=true；配置 62 true、六项并行 true、`safeMode=false`；`render-backend` restart-required；launcher `--print-args` exit=0）；并行覆盖 369/848=43.5%，保守安全排除、无纯普通误伤（新增 438 个主线程判定均有真实脚本列表增删引用；长跑/帧耗实机未证）；本轮文档同步只做文档与门禁，未重跑 build/FastVerify。

## 4. 环境说明

- FastVerify 在 PS5.1 子进程首次运行时曾因 `PSModulePath` 缺少模块目录导致 `Get-FileHash` 失败；显式设置 `PSModulePath` 后 0.80.2/前序热修阶段通过（0.80.2 为 500/0 + 500/0、72.44s；前序热修阶段 77.16s）。这是测试环境问题，不是产品代码失败；0.80.3 的 FastVerify 已通过（500/0 + 500/0，66.36s）；0.80.4 的 FastVerify 已通过（PS5.1 500/0 + pwsh7 500/0，totalWall=65.32s）；打包与公开同步以 GitHub Release `v0.80.4` 与 `SHA256SUMS.txt` 为准。
- 真实游戏/实机验证均由用户侧启动完成；维护侧的本地构建与离线测试不能替代实机结论。

## 5. 历史版本验证

- 0.80.1、0.80.0、0.70.1 及更早的验证快照与旧轮次细节不再在本页重复，沿革见 [CHANGELOG.md](CHANGELOG.md)，旧测试原文/历史缺口见 [archive/TESTING-0.50.md](archive/TESTING-0.50.md) 等历史归档（仅追溯，不作 0.80.4 现状依据）。
