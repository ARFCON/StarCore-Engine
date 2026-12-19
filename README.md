# 星核引擎 · StarCore Engine

> Stale: 2026-12-19 已复核 ｜ 内部代号 Galaxy Kernel ｜ 适配 Starsector 0.98a-RC8 Windows

星核引擎是一套面向 Starsector 星区模拟与战斗的性能优化工程：以 JAR 转换器 + Java agent/ASM 补丁 + 统一 Mod 的方式，把可验证的 CPU/内存/存档读写优化合并为一份配置、一个安装器、一套归档。

## 快速使用

1. 运行 `GalaxyKernelCore.exe`。
2. 「状态 / 安装」→ 选择 Starsector 根目录（包含 `starsector-core`）→「一键安装 / 修复」。
3. 安装完成后点「启动游戏」；或直接运行游戏根目录的 `GalaxyKernelLauncher.exe`。
4. 如需重置/回滚 live JAR：核心管理器运行安装器，或使用 `scripts/Convert-GalaxyKernel.ps1 -Action restore`。

## 下载

- 完整发布包（推荐）：[StarCore-Engine-v0.49-final.zip](release/StarCore-Engine-v0.49-final.zip)  
  含 `GalaxyKernelCore.exe`、Mod、agent、配置、安装/转换脚本；按上面的「快速使用」安装。
- 仅 Mod 包：[StarCore-Engine-v0.49-mod.zip](release/StarCore-Engine-v0.49-mod.zip)  
  用于论坛/手动安装；完整优化仍需安装器与 GitHub 完整包。
- GitHub Release：https://github.com/ARFCON/StarCore-Engine/releases

> 不要把 Mod 包直接拖进 `mods/` 就当作完整安装；JAR 转换与 agent 需要由完整包的安装器写入。

## 当前状态（0.49 · Aggressive）

- 离线测试：**115 PASS / 0 FAIL**。
- 原始 JAR 转换检查：`requiredOk=5/5`，`runtimeHelpers=101`。
- 当前 live JAR：`69D5322589B2F8E5A3BFB162C8A6B8A5AB872B4AEFF89A38A2A77F99740C9438`。
- 当前 agent jar：`671210A24306EBC02CFB53C875DEB4CA4142ED372D55046F8B022ED189BC60E1`。
- 默认激进性能：`profile=all`、`marketDivisor=1`、`parallelThreads=auto`（自动使用 100% 逻辑核）、`maxWorkers=64`、`minParallelItems=32`、并行粒度 4。
- 已修复 0.48 的 `CampaignFleet.updateCounts` VerifyError；用户重启日志显示正常退出（`game exit=0`）。
- 工程侧未启动游戏；完整生涯/战斗 A/B 与全 MOD 回归仍是验证缺口。

## 发布说明

- 起始版本：`v0.49.0`（Mod 内部版本仍为 `0.9.3-gk.2`，与 `mod_info.json` 一致）。
- 源码：本仓库根目录；完整包与仅 Mod 包在 `release/` 与 Releases 附件中。
- 提交 0.48.1 修复了 `CampaignFleet.updateCounts` 的 `VerifyError`；0.49 将默认并行策略改为激进档。

## 已并入的核心能力

- 战斗：碰撞 BVH、碰撞冲量 NaN/Inf 钳制、CompactStatMap、StatMutation 代际、TacticalModule 强度缓存。
- 舰队/星区：FleetData 成员版本、UpdateCounts/TravelSpeed、Fleet Strength、HullVariant/DModManager 缓存、CampaignFrameClock。
- 容器：ObjectRepositoryBatch、LayeredRendererIndex、CombatEngineFastMembership（`FastContainsArrayList` 真实接线）。
- 存档与数学：FastUtf8XmlReader/Writer、FastMath、Utils/Misc normalizeAngle。
- 配置/索引：单一配置源、IndexRegistry、FastXml 读写快速路径、索引/集合基础设施。
- 优化与兼容性结论：见 [docs/OPTIMIZATION-INDEX.md](docs/OPTIMIZATION-INDEX.md) 与 [docs/LIMITATIONS.md](docs/LIMITATIONS.md)。

## 文档

| 文档 | 用途 |
|---|---|
| [docs/README.md](docs/README.md) | 文档导航与维护规则 |
| [docs/OPTIMIZATION-INDEX.md](docs/OPTIMIZATION-INDEX.md) | 唯一优化总索引（配置键/目标/状态） |
| [docs/TESTING.md](docs/TESTING.md) | 测试、验证与缺口 |
| [docs/LIMITATIONS.md](docs/LIMITATIONS.md) | 已知限制与边界 |
| [docs/MOD-PACKAGING.md](docs/MOD-PACKAGING.md) | Mod/agent/JAR 打包与兼容 |
| [ARCHITECTURE.md](ARCHITECTURE.md) | 架构与数据流 |

## 目录

```text
src/      运行时与转换器源码（agent/ASM/索引/统计/舰队/容器）
test/     离线单测与行为测试
docs/     活跃文档；审计与团队历史在 docs/archive/
config/   唯一配置源 galaxy-kernel.properties
dist/     编译产物（jar / exe）
mod/      统一下载 Mod（jar/agent/config/许可）
public/   公开分发目录（README + 压缩包）
scripts/  安装、转换、启动脚本
```

## 构建与测试

```powershell
pwsh -NoProfile -File .\build.ps1 -JdkHome <游戏根>\jdk-28+13
```

产物：`dist/galaxy-kernel.jar`、`dist/galaxy-agent.jar`、`dist/galaxy-converter.jar`、`dist/GalaxyKernelCore.exe`。

## 许可与合规

- 自有代码：星核引擎（StarCore Engine，内部代号 Galaxy Kernel）。
- 借鉴/并入的 SSOptimizer 优化保留 MIT 署名（KasumiNova, 2026），见 `docs/LICENSE-SSOPTIMIZER-MIT.txt`。
- Combat Turbo 按 MIT 合并，见 `mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`。
- 发布版不包含游戏 JAR、反编译源码或第三方原始 JAR；详见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。
