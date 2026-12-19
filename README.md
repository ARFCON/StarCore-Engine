# 星核引擎 · StarCore Engine

> Stale: 2026-12-19 已复核 ｜ 内部代号 Galaxy Kernel ｜ 适配 Starsector 0.98a-RC8 Windows

星核引擎是一套面向 Starsector 星区模拟与战斗的性能优化工程：以 JAR 转换器 + Java agent/ASM 补丁 + 统一 Mod 的方式，把可验证的 CPU/内存/存档读写优化合并为一份配置、一个安装器、一套归档。

## 快速使用

1. 运行 `GalaxyKernelCore.exe`。
2. 「状态 / 安装」→ 选择 Starsector 根目录（包含 `starsector-core`）→「一键安装 / 修复」。
3. 安装完成后点「启动游戏」；或直接运行游戏根目录的 `GalaxyKernelLauncher.exe`。
4. 如需重置/回滚 live JAR：核心管理器运行安装器，或使用 `scripts/Convert-GalaxyKernel.ps1 -Action restore`。

## 下载

- 完整发布包（推荐）：[StarCore-Engine-v0.49.3-final.zip](release/StarCore-Engine-v0.49.2-final.zip)  
  含 `GalaxyKernelCore.exe`、Mod、agent、配置、安装/转换脚本；按上面的「快速使用」安装。
- 仅 Mod 包：[StarCore-Engine-v0.49.2-mod.zip](release/StarCore-Engine-v0.49.2-mod.zip)  
  用于论坛/手动安装；完整优化仍需安装器与 GitHub 完整包。
- GitHub Release：https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.49.2

> 不要把 Mod 包直接拖进 `mods/` 就当作完整安装；JAR 转换与 agent 需要由完整包的安装器写入。

## 当前状态（0.49.2 · TLS/AMD 修复）

- 离线测试：**115 PASS / 0 FAIL**。
- 原始 JAR 转换检查：`requiredOk=5/5`，`runtimeHelpers=101`。
- 当前 live JAR：`8DFCFB0DE13295165B4E611A8BCA792A06F6A46202F23E45328BB7815F8C242D`。
- 当前 agent jar：`7A959B18875849467174DE0A4BE8F89EE5AB8A511F85808505F1C3AB3F7A7D04`。
- 默认性能配置：`profile=all`、`marketDivisor=4`、`parallelThreads=auto`（60% 逻辑核，保留 2 核）、`maxWorkers=24`、`minParallelItems=256`、并行粒度 8。
- 已修复 0.48 的 `CampaignFleet.updateCounts` VerifyError；用户重启日志显示正常退出（`game exit=0`）。
- 0.49.2：修复 TLS 下载失败（TlsBootstrap，TLS1.2 全局 + 重试/镜像回退/原子写入）；修复 AMD CPU 适配（统一架构显示、GetSystemTimes、全逻辑核选低负载）。
- 工程侧未启动游戏；完整生涯/战斗 A/B 与全 MOD 回归仍是验证缺口。

## 已并入的核心能力

- 战斗：碰撞 BVH、碰撞冲量 NaN/Inf 钳制、CompactStatMap、StatMutation 代际、TacticalModule 强度缓存。
- 舰队/星区：FleetData 成员版本、UpdateCounts/TravelSpeed、Fleet Strength、HullVariant/DModManager 缓存、CampaignFrameClock。
- 容器：ObjectRepositoryBatch、LayeredRendererIndex、CombatEngineFastMembership（`FastContainsArrayList` 真实接线）。
- 存档与数学：FastUtf8XmlReader/Writer、FastMath、Utils/Misc normalizeAngle。
- 配置/索引：单一配置源、IndexRegistry、FastXml 读写快速路径、索引/集合基础设施。
- 全量审计与三包处置：见 [docs/AUDITS.md](docs/AUDITS.md)。

## 文档

| 文档 | 用途 |
|---|---|
| [docs/README.md](docs/README.md) | 文档导航与维护规则 |
| [docs/OPTIMIZATION-INDEX.md](docs/OPTIMIZATION-INDEX.md) | 唯一优化总索引（配置键/目标/状态） |
| [docs/TESTING.md](docs/TESTING.md) | 测试、验证与缺口 |
| [docs/LIMITATIONS.md](docs/LIMITATIONS.md) | 已知限制与边界 |
| [docs/AUDITS.md](docs/AUDITS.md) | 审计结论与归档入口 |
| [docs/MOD-PACKAGING.md](docs/MOD-PACKAGING.md) | Mod/agent/JAR 打包与兼容 |
| [ARCHITECTURE.md](ARCHITECTURE.md) | 架构与数据流 |
| [BASELINE.md](BASELINE.md) | 只读基线、哈希与备份 |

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

## 支持作者

**本项目完全免费！**

下面为请我喝一瓶可乐的方式：

| 支付宝 | 微信支付 |
|:---:|:---:|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |

## 许可与合规

- 自有代码：星核引擎（StarCore Engine，内部代号 Galaxy Kernel）。
- 借鉴/并入的 SSOptimizer 优化保留 MIT 署名（KasumiNova, 2026），见 `docs/LICENSE-SSOPTIMIZER-MIT.txt`。
- Combat Turbo 按 MIT 合并，见 `mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`。
- 发布版不包含游戏 JAR、反编译源码或第三方原始 JAR；详见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md)。
