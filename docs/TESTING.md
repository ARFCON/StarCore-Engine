# 测试与验证（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)

本页记录 **0.80.1 正式版**（2026-12-26 发布，GitHub Release [v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)）的本地可复现验证事实、用户实机 A/B 与未证边界。上一正式版 0.70.1 的测试数字作为历史基线保留。Vulkan B 仍为实验方案，完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未测，详见 [LIMITATIONS.md](LIMITATIONS.md)。

## 0. 0.80.1 正式版验证（当前）

- 口径：以下为 0.80.1 最终本地验收数字；版本 0.80.1；已发布 GitHub Release `v0.80.1` 并同步公开仓库；Vulkan B 透明/战斗体感由用户实机 A/B 确认，GPU 帧时未基准。
- **构建**（EXIT=0）：`MAIN_COMPILE_OK sources=236`、`AGENT_JAR_OK bytes=880874`、`MOD_FRONTEND_JAR_OK bytes=25630`、`COMBINED_AGENT_JAR_OK bytes=1835201`、`LAUNCHER_EXE_OK`、`CORE_EXE_OK bytes=440832`、`TESTS passed=309 failed=0`、`TEST_COMPILE_OK sources=100`、`PATCH_DUMP_OK bytes=34419`；6 项 agent smoke 与索引/市场行为 smoke 通过。
- **C# 核心夹具**：**17/17 夹具，263 通过 / 0 失败，compileWarnings=0**，exit 0。
- **环境验收**：`Test-GalaxyEnv -SkipPwsh` **497 PASS / 0 FAIL**，`TEST_GALAXY_ENV_OK`，exit 0。
- **安装/启动器/卸载**：**15/15 PASS**；J1 `noBundledPackage=true componentsPreserved=true workshopRestored=true mod=0.80.1 enabled=true`。
- **UI 验收**（`-SkipScreenshots`）：**35/35 PASS**，`UI_VERIFY_SUMMARY checks=35 failures=0`、`UI_VERIFY_OK`（`uplink-no-topmost` 按 `TopMost=false`/Owner 规则核对）。
- **FastVerify**：**FASTVERIFY_OK，ps51 500/0 + pwsh7 500/0，totalWall=62.93s**，exit 0。
- **Vulkan B 性能 A/B（用户实机）**：A 关 `opaquePresent` 与之前差不多（UI 半透明为预期）；B 关 `genirBatch` 差不多/主观略顺（未证明）；C 临时移除 `fr.jar` 明显更卡 → 保留 FR、透明守卫与默认值（`opaquePresent=true`、`genirBatch=true`）；独立 Zink 探针测得守卫约 3–6µs/帧，整帧与 baseline 差异在噪声内，RGBA 正确性验证通过；Vulkan B 仍为实验方案。
- **打包**：`PACKAGE_OK version=0.80.1 sourceVersion=0.80.1 mainEntries=83 modEntries=14`；包报告 **80 PASS / 0 FAIL**；`final.zip` 5,211,697 B、SHA256 `E415215AFB269057F9FCBB9CC09D866C791C9FFA8ADBA593B2AA605E19CF236C`；`-mod.zip` 1,782,694 B、SHA256 `10F1F70E7789CC54790438BB2B644B6F8D280212C7E5A8C9ADD85A6281BAD7CA`；含 `docs/VULKAN-ATTRIBUTION.md` 与包 README 署名说明。
- **本地部署**：0.80.1 安装/修复 `ENV_OK`，二次 dry-run `actions=0`/exit=3；本地已装目录版本 0.80.1；agent jar SHA256 `b1cf56a392ac27b64622a41e043d72fb3d0a6e5c2c6af4ae22479dd2d506018c` 与构建一致；`render-backend` 保持 `vulkan`；配置 `opaquePresent=true`/`genirBatch=true`；`fr.jar` 已恢复；详见发布说明。
- **公开仓库 / GitHub Release**：GitHub Release `v0.80.1`（id=498312977）两资产已上传并核对 digest；公开文档 35 个（32 md + 许可 + 2 张捐献图），公开树敏感扫描 `member_hits=0|work_hits=0|local_path_hits=0|path_violations=0`，链接检查通过。
- **未证/边界**：真实游戏内完整流程/GPU 帧时基准/战斗性能量化 A/B 未测；Vulkan B 仍实验；其他缺口见 [LIMITATIONS.md](LIMITATIONS.md)。

## 1. 0.70.1 发布基线（历史；已被 0.80.1 取代）

- 0.70.1 已发布 GitHub Release `v0.70.1`；最终本地验证：`TESTS passed=226 failed=0`、`TEST_COMPILE_OK sources=77`、`Test-GalaxyEnv` 374/0、`FastVerify ps51 374/0 + pwsh7 374/0`（合计 748/0，51.59s）、安装/启动器/卸载 15/15、文档门禁通过。
- 0.70.1 历史缺口见 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)；0.70.1 的 Java 17+ 自备、启动参数自建、LunaLib `frfix`/字体 DDS 清理、旧 `Miko_Rouge.bat` 备份改写、VIC 兼容修复在 0.80.1 中保留。

## 2. 复现与验证边界

- 公开仓库不发布本地日志/构建产物；构建需自备 Starsector 游戏根（含 `starsector-core`）与 JDK 17+，详见 [README.md](../README.md) 与 `build.ps1`。
- 组件（FR / Hypernova / VramOptimizer）为可选、不随包分发；真实网络组件下载与人工点击全流程未证。Vulkan B 的 Mesa Zink 载荷不随包分发。
- 署名与借鉴合规：[VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)；限制与未证项：[LIMITATIONS.md](LIMITATIONS.md)。
