# 星核引擎 0.61.5 最终发布与回归准备清单（2026-12-20）

> Stale: 2026-12-21 已复核（0.61.5 复发布最终口径） ｜ 状态：**0.61.5 为 GitHub 最新发布；实机性能/兼容验收未做（未启动游戏）** ｜ 0.62.0 已本地部署（live/package，15 项校验 PASS），已发布 GitHub v0.62.0、未实机；最终大小/SHA256 以 本地验证记录 与 `SHA256SUMS.txt` 为准；目录整理完成（三个 0.62.0 包在 `发布区` 根）。
> 单一源入口：[INDEX.md](../INDEX.md)

## 0. GitHub 发布（2026-12-20 0.61.5 复发布，最终）

- **GitHub latest = v0.61.5**；public commit = `890b4fa`；tag = `v0.61.5`；旧 `v0.61.4` 已删除。
- Release 正文与公开 README 已含：**默认激进并行**说明 + **游戏异常退出闪退弹窗**说明。
- 最终资产：
  - final zip：`StarCore-Engine-v0.61.5-final.zip` = **148204563 bytes**，SHA256 = `577074D6600562BB8BA61283DC6EBED94C645AC780CF2EEEA471F67F7CD6327E`；
  - mod zip：`StarCore-Engine-v0.61.5-mod.zip` = **1392193 bytes**，SHA256 = `A104946A506D45068B9C2670BCDB5F1FA9635C1292CC29F48EA4649ECBF12C16`。
- 历史说明：同日的早期 0.61.5 记录（commit `6282fd3`、final `148202497`/mod `1392120`、live `7277C315…`/`FFF8308C…`/`C3969F5A…`、备份 158w）已被本次复发布取代，仅作历史证据保留在 [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)。

## 1. 当前 live（0.61.5，159 源）

```text
sources=159
tests=151 PASS / 0 FAIL（TEST 61）；UI smoke 0；preflight 12 PASS
core=4E3D72907165473DB1B2CE610F772DDABE00B2BF0FBBB452CA44CF27B0990EEA
agent=F7496A3D4B0BD5516E9D8FA29FAD39A8179BFCDB27ED7B644C514DFCA728DA67
launcher=A61C222F13A9A6A86F9FA1143BF84C9C3511CF352BA6E1A204A6AD83B32EB601
mod_info=0.61.5
BACKUP=package-0.61-live-158x（旧包 158w 等保留）
```

- **默认激进并行**：`aggressiveCampaignParallel=true`（`GameConfig` / `AggressiveFleetBatch.enabled()` / 模板 config 默认 true；安装器迁移旧配置为 true 并输出 `DEFAULT_AGGRESSIVE true`；UI「激进并行（实验）」可取消勾选，取消后写回 false）；异常时按阶段自动回退并弹窗，错误写 `starsector-core/aggressive-errors.log`。
- **Launcher 闪退弹窗**：游戏 `exit != 0` 时 `MessageBoxW` 置顶错误弹窗（`MB_ICONERROR|MB_TOPMOST|MB_SETFOREGROUND`），显示 exit code、`starsector.log` 与 `aggressive-errors.log` 路径。
- **总览「更新软件」按钮**：`EngineUpdater` 读取 GitHub Release 最新 final.zip；GitHub 直连 + 8 个国内镜像前缀并行 4MB Range 探测（ZIP 魔数校验、9s 总超时）选最快源；最多 **6 线程 Range 分块下载**、失败切源、大小/SHA256/ZIP 内容校验；解压后调用 `scripts/Apply-SelfUpdate.ps1`，旧控制台退出后更新 package/游戏安装（保留用户配置）并重启新版。
- **代码开关**：`frameBatch`/`genirBatch` 代码默认 true（未写入模板 config，按 `-D` 系统属性）；`aggressiveScriptParallel`（EveryFrameScript 并行）保持 **false**；`mergeMarketPhases` 默认 **false**；`BaseLocationFastAdvance`/`FleetViewBatch` 默认 true。
- **历史部署记录**：158n/158m/158w 等早期构建与旧备份见 [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)；live 已更新为 0.61.5，回退使用 `package-0.61-live-158x`（218/219 文件以实际备份目录为准）。

## 2. 部署/启动前检查（不启动游戏）

```powershell
node tools/audit/live-preflight.mjs --self-test
node tools/audit/live-preflight.mjs
```

期望：`PREFLIGHT PASS checks=12 failed=0`；当前实际已跑：**PASS（12 项）**。

## 3. 用户允许启动后的验收顺序（待执行）

1. 清空 `starsector-core` 下 `frame/gc/render/hotspot/galaxy-parallel/manager/fleet-cache` 探针日志；
2. 同旧存档启动 60s 大世界、60s 800 规模战斗，重复 3 次；
3. 收集 `frame-probes.log`、`gc-probes.log`、`render-probes.log`、`hotspot-probes.log`、`galaxy-parallel-metrics.log`、`fleet-cache-metrics.log`、`galaxy-agent.log`；
4. 对照 D7：平均 FPS ≥2x、1% low ≥2x、CPU effective ≥50%；对照 P3 截图哈希等价；
5. 跑 92 Mod 兼容、旧存档读档、800 生涯战斗回归；
6. 若任一失败：`-Dstarsector.galaxy.genirBatch=false` / `frameBatch=false` / `aggressiveCampaignParallel=false` 回退，或使用 `package-0.61-live-158x`。

## 4. 已知未证 / 验证缺口

- **0.61.5 构建/实机验收未做**：实机 FPS/1% low/GC/渲染截图、92 Mod、旧存档、800 生涯战斗、4K 均未验证；D7 目标未达/未验；
- **真实 141MB 更新下载未端到端完成**：本地 Range 测试夹具（9MB ZIP，6 线程 + 3 校验文件）通过 DOWNLOAD_OK/EXTRACT_OK，`Apply-SelfUpdate.ps1` 在临时 fixture 完成 package 复制与重启；但当前环境 GitHub 直连速度过慢、国内镜像 DNS 受限，真实 141MB 下载未跑完（保留为验证缺口）；
- **Launcher 闪退弹窗未实机触发**：需游戏 `exit != 0` 才能验证（规则不自行启动游戏）；
- `BaseCampaignEntity.runScripts` 不能做 ASM 重写（JDK28 `ClassFormatError while.super`），已回退；任何修改 `starfarer_obf.jar` 的新增补丁都不允许；
- 独立 P2 实体/管理器并行不单独重开；EveryFrameScript 并行保持关闭。

## 5. 离线验证覆盖

- **151 PASS / TEST 61；UI smoke exit=0；preflight 12 PASS**（0.61.5 最终）；本地 Range fixture 与 Apply-SelfUpdate fixture 通过；`apply_parse_errors=0`。
- 回归用例：`BatchReuseTest`、`BatchMetricsRegressionTest`、`GenirBatchRegressionTest`、`ContrailScratchRegressionTest`、`PerfRuntimeNestedTest`；6 个 audit 脚本 `--self-test` 全 OK；`live-preflight.mjs` 12 项 PASS。