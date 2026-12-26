# 测试与验证（0.80.2 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页记录 **0.80.2 正式版**（2026-12-26 发布，GitHub Release [v0.80.2](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.2)）的本地可复现验证事实、用户实机 A/B 与未证边界。0.80.2 在 0.80.1 基础上合入 Vulkan B 一直回退正式修复（r13）；上一正式版 0.80.1 为历史基线。Vulkan B 仍为实验方案，完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未测，详见 [LIMITATIONS.md](LIMITATIONS.md)。

## 0. 0.80.2 正式版验证（当前）

- 口径：以下为 0.80.2 最终本地验收数字；版本 0.80.2；已发布 GitHub Release `v0.80.2` 并同步公开仓库；Vulkan B 真实生效仍需用户进入生涯后看日志确认，GPU 帧时未基准。
- **Vulkan B 回退修复**：`MainThreadScript` 标记 + `AggressiveScriptBatch` 跳过 `BattleModePromptScript`；`DesktopModeDialog` 不再在 EDT 调用 `ZinkProbe`/`BattleRenderMode`/`onModeSelected`，选择经 `PendingModeChoice` 队列由主线程排空；新增 4 个线程/队列回归测试。
- **构建**（EXIT=0）：`MAIN_COMPILE_OK sources=238`、`AGENT_JAR_OK bytes=882176`、`MOD_FRONTEND_JAR_OK bytes=25630`、`COMBINED_AGENT_JAR_OK bytes=1836503`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=440832`、`TESTS passed=313 failed=0`、`TEST_COMPILE_OK sources=100`、`PATCH_DUMP_OK bytes=34419`；6 项 agent smoke 与索引/市场行为 smoke 通过。
- **C# 核心夹具**：**17/17 夹具，263 通过 / 0 失败，compileWarnings=0**，exit 0。
- **环境验收**：`Test-GalaxyEnv -SkipPwsh` **497 PASS / 0 FAIL**，`TEST_GALAXY_ENV_OK`，exit 0。
- **安装/启动器/卸载**：**15/15 PASS**（pwsh7）。
- **UI 验收**（`-SkipScreenshots`）：**35/35 PASS**，`UI_VERIFY_OK`。
- **FastVerify**：`Run-FastVerify -Full -Shards 6` **FASTVERIFY_OK，ps51 500/0 + pwsh7 500/0，totalWall=72.44s**，exit 0。
- **打包**：两件套 `StarCore-Engine-v0.80.2-final.zip` 与 `-mod.zip` 打包校验通过；包内不含 `bundled/`、组件二进制或 Java 归档；公开文档 35 项（含 `VULKAN-ATTRIBUTION.md` 与捐献图）；最终大小/SHA256 以 GitHub Release v0.80.2 资产页与 `SHA256SUMS.txt` 为准。
- **未证/边界**：真实游戏进入战役后的主线程 Vulkan 探测结果、完整流程/GPU 帧时基准/战斗性能量化 A/B 未在本会话实测；Vulkan B 仍实验；其他缺口见 [LIMITATIONS.md](LIMITATIONS.md)。


> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页记录 **0.80.1 正式版**（2026-12-26 发布，GitHub Release [v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)）的本地可复现验证事实、用户实机 A/B 与未证边界。上一正式版 0.70.1 的测试数字作为历史基线保留。Vulkan B 仍为实验方案，完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未测，详见 [LIMITATIONS.md](LIMITATIONS.md)。

## 1. 0.70.1 发布基线（历史；已被 0.80.1 取代）

- 0.70.1 已发布 GitHub Release `v0.70.1`；最终本地验证：`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、`Test-GalaxyEnv` 374/0、`FastVerify ps51 374/0 + pwsh7 374/0`（合计 748/0，51.59s）、安装/启动器/卸载 15/15、文档门禁通过。
- 0.70.1 历史缺口见 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)；0.70.1 的 Java 17+ 自备、启动参数自建、LunaLib `frfix`/字体 DDS 清理、旧 `Miko_Rouge.bat` 备份改写、VIC 兼容修复在 0.80.1 中保留。

## 2. 复现与验证边界

- 公开仓库不发布本地日志/构建产物；构建需自备 Starsector 游戏根（含 `starsector-core`）与 JDK 17+，详见 [README.md](../README.md) 与 `build.ps1`。
- 组件（FR / Hypernova / VramOptimizer）为可选、不随包分发；真实网络组件下载与人工点击全流程未证。Vulkan B 的 Mesa Zink 载荷不随包分发。
- 署名与借鉴合规：[VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)；限制与未证项：[LIMITATIONS.md](LIMITATIONS.md)。
