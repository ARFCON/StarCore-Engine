# 测试与验证（0.50 及以前历史记录）

> Stale: 2026-12-21 已归档复核 ｜ 归档说明：历史内容（归档日期 2026-12-21），原文保留，不作现状依据；单一源入口：[INDEX.md](../../INDEX.md)（现状/链接见该入口）。

> Stale: 2026-12-19 已复核 ｜ **不作 0.60 现状依据**：以下为 0.50/0.49 历史验证流水账，0.60 当前测试口径与缺口见 [../TESTING.md](../TESTING.md)。

---
> Stale: 2026-12-19 已复核

## 0.49.3 覆盖更新（2026-12-19）

- 115 PASS / 0 FAIL；Install-GalaxyKernel.ps1 -DryRun 输出 WOULD_RESTORE_AND_REPATCH_GAME_JAR；待真实覆盖更新验证。

## 0.49.2 TLS/AMD 修复（2026-12-19）

- TLS 下载探针：GitHub API 成功；无效域名可读错误；AMD/多 group 合成测试 4/4；Launcher 合成 6/6；Intel host probe 输出 `P=6 E=8`。
- 未在真实 AMD 硬件/旧 .NET/受限代理或游戏中实测；未做 Adoptium 大文件端到端。

## 0.49.1 默认回退（2026-12-19）

- 115 PASS / 0 FAIL；恢复原默认（marketDivisor=4、maxWorkers=24、minParallelItems=256、auto 60%/保留 2 核/上限 24、粒度 8）。

> Stale: 2026-12-19 已复核

## 0.49 激进默认（2026-12-19）

- 115 PASS / 0 FAIL；自动并行 100% 逻辑核、maxWorkers=64、minParallelItems=32、marketDivisor=1、粒度 4；用户未启动验证。

## 0.48.1 VerifyError 热修复（2026-12-19）

- 115 PASS / 0 FAIL；修复 CampaignFleet.updateCounts 的 stackmap 不一致；agent=FAAD4464145046F9ADC97177DBB9430A3DD997F3BC8A00C36E8E7E22B8F2BDA3；未启动游戏。

# 测试与验证

> Stale: 2026-12-19 已复核

## 构建验证

```powershell
pwsh -NoProfile -File <交付包>\build.ps1
pwsh -NoProfile -File <交付包>\build.ps1 -JdkHome <游戏根>\jdk-28+13
```

最近结果（2026-12-18，JDK17 与 JDK28）：

- `javac --release 17 -Xlint:all -Werror`：0 error / 0 warning
- `TEST_COMPILE_OK`；单测 **45 PASS / 0 FAIL**
- `AGENT_SMOKE_OK`、`AGENT_INDEX_SMOKE_OK`、`AGENT_FASTPATH_SMOKE_OK`、`AGENT_SCHEDULE_SMOKE_OK`、`AGENT_COMBINED_SMOKE_OK`
- `INDEX_BEHAVIOR_OK`、`INDEX_SHADOW_OK`、`STAR_SYSTEM_SHADOW_OK`、`TAG_SHADOW_OK`、`COMMODITY_BEHAVIOR_OK`、`CAMPAIGN_ID_MAP_BEHAVIOR_OK`、`MARKET_BATCH_BEHAVIOR_OK`

## 测试清单

| 测试/入口 | 覆盖 | 最近结果 |
|---|---|---|
| `DueQueueTest`（8 项） | 空队列、稳定排序、重排、取消、边界、扩容、50,000 次随机差分 | PASS |
| `AsmTransformTest`（3 项） | BaseLocation/CampaignEngine probe 变换、类加载、ProbeHooks 计数 | PASS |
| `EntityIdIndexTest`（5 项） | 精确/折叠查询、重复键拒绝、移除复用、重建回滚、null id | PASS |
| `LocationIndexPatcherTest`（5 项） | BaseLocation 补丁结构、LocationEntityMap 基础/钩子/重复降级/null id | PASS |
| `StarSystemIndexTest`（4 项） | 基本查询、optional id 优先、重复键首项优先、失效重建 | PASS |
| `StarSystemIndexPatcherTest`（2 项） | CampaignEngine/StarSystem 补丁结构 | PASS |
| `ShadowLogTest` | 失配日志写入文件、属性恢复、临时目录清理 | PASS |
| `CommodityOnMarketPatcherTest` | reapplyEventMod 只保留初始 containsKey、3 处 perfHasEMod 写入、goto 移除 | PASS |
| `MarketSchedulePatcherTest` | Economy.advance 含 beginFrame/amountForFrame 且保留 getMarkets | PASS |
| `MarketBatchDefaultTest` | divisor=1 返回拷贝且保留 amount | PASS |
| `CampaignEntityIdMapTest`（2 项） | 增删/同 ID 替换、忽略非实体与 null | PASS |
| `LocationIndexBehaviorMain` | 真实 patched BaseLocation：exact/folded、增量 add/remove、降级回退、5,000 次随机操作 | `INDEX_BEHAVIOR_OK` |
| `LocationIndexBehaviorMain`（shadow） | 5,000 次随机查询 shadow 对照 | `INDEX_SHADOW_MISMATCHES=0` |
| `LocationIndexBehaviorMain`（tag shadow） | tag 查询、独立结果列表、remove 后缓存失效、对照 | `TAG_SHADOW_MISMATCHES=0` / `TAG_SHADOW_OK` |
| `LocationIndexBehaviorMain`（star-system shadow） | StarSystemIndex 快路径 vs 线性参考 | `STAR_SYSTEM_SHADOW_OK` |
| `StarSystemIndexBehaviorMain` | 直接运行 patched CampaignEngine.getStarSystem：base name、optional id、首项优先、null、shadow 对照 | `STAR_SYSTEM_BEHAVIOR_OK` / `STAR_SYSTEM_REAL_MISMATCHES=0` |
| `CommodityEventModBehaviorMain` | 真实 patched CommodityOnMarket：eMod 存在且交易修正为 0 时清除并更新 perfHasEMod | `COMMODITY_BEHAVIOR_OK` |
| `MarketBatchBehaviorMain`（divisor=4） | 分相、到期顺序、累计时间量、每市场更新次数 | `MARKET_BATCH_BEHAVIOR_OK` |
| `CampaignEntityIdMapBehaviorMain` | 游戏验证开关下 hooks 同步 CampaignEngine.idToEntity，且空实例不懒构造引擎 | `CAMPAIGN_ID_MAP_BEHAVIOR_OK` |
| `build.ps1` agent 冒烟 | 五类目标类与 index/fastpath/schedule 同时加载 | `AGENT_COMBINED_SMOKE_OK` |
| `StarSystemIndexPatcherTest` / `LocationIndexBehaviorMain` | CampaignEngine.getEntityById membership 替换结构；`EntityLookup.containsInLocation` 在 patched BaseLocation + ObjectRepository 上验证 true/false | PASS |

## 验证工具

- JFR 热点分析：[JfrHotspots.java](../../tools/JfrHotspots.java)；编译/运行命令见 [RUNTIME-TEST.md](RUNTIME-TEST.md)。
- 运行时日志/失配审计：[Check-ShadowLogs.ps1](../../scripts/Check-ShadowLogs.ps1)。
- JFR 工具已在旧 `emodstate-20261206-211736` capture 上验证（Thread-3 samples=3302；SELF 首领 HashMap.getNode 20.29%、BaseLocation.getEntityById 16.75%、Market.advance 7.84%）。
- 审计脚本已用合成日志验证通过/失败路径（`SHADOW_AUDIT_OK` / exit 1）。

## 运行期验证（2026-12-19）

- Shadow：0 mismatch + `SHADOW_AUDIT_OK`（证据 `runtime/evidence/20261219-001809-shadow`）。
- Index-only / Aggressive / Baseline：各采集 60 秒 JFR，证据在 `runtime/evidence/20261219-*`；详见 [RUNTIME-TEST.md](RUNTIME-TEST.md)。
- 无 agent 正常启动验证：使用原始 `Miko_Simple.txt`，无 `galaxy-agent.log`。

## 转换器验证（离线）

- 干净备份 JAR 临时副本：`check` = `requiredOk=3/3 runtimeHelpers=10`；`CommodityOnMarket` fastpath 为 optional skip。
- `profile=aggressive`：干净副本 `check --profile aggressive` = `requiredOk=4/4`（含 Economy 调度）；marker 写入 `profile=aggressive` / `marketDivisor=4`；`MarkerProbe` 在转换后的 jar 上读到 `DIVISOR=4`。
- `patch` 生成转换 JAR 与备份；`restore` 后 SHA-256 还原到 `BEEA1C39…`。
- 转换后 BaseLocation / CampaignEngine / StarSystem / CommodityOnMarket 在离线验证 JVM 中 `Class.forName(..., true)` + `-Xverify:all` 通过。
- `build.ps1` 增加 `CONVERTER_JAR_OK`、`CONVERTER_CHECK_OK`（当前 JAR 上）、`CONVERTER_AGGRESSIVE_CHECK_OK`、`CONVERTER_ALL_CHECK_OK`。
- `profile=all`：原始 JAR 副本 `check` = `requiredOk=5/5 runtimeHelpers=15`；`patch` 生成含 `MarketCommodityPatcher`、`StarSystemSchedulePatcher` 的 all JAR，marker `profile=all`/`parallelThreads=auto`/`marketCommodityParallel=true`/`starSystemSchedule=true`；restore 回到原哈希。live 从 `3B8B6A7A…` 经 restore → all patch 得 `28244E0B…`，用 Miko_Simple + Combat Turbo agent 启动 45 秒存活、无新类/栈帧/NPE/初始化错误；`StarSystemSchedule` 反射初始化在游戏 flags 下 `SCHEDULE_INIT_OK`；`CommodityOnMarket` 在 all 补丁 JAR 中成功加载（含 eMod 缓存字段）。
- `CommodityDirtyPatcherTest`：在 `CommodityOnMarketPatcher` 之后再应用缓存补丁，缓存字段存在；测试总计 41 PASS / 0 FAIL。
- 回退套件 `scripts/Test-ConverterRollback.ps1` 在干净备份 JAR 副本上通过：`CONVERTER_ROLLBACK_OK`、`ROLLBACK_CASES=4`（backup/state 校验、restore 哈希、改动当前 JAR 拒绝、`--force`、备份损坏拒绝）。
- 真实游戏验证：转换后的干净备份 JAR 替换 live JAR，用原始 `Miko_Simple.txt` 启动（无 galaxy-agent），用户确认进入生涯；未发现类加载/栈帧异常，`jcmd` 看到 helper 类加载；随后停止并还原 live JAR（哈希一致）。

## Mod 前端验证（2026-12-19）

- `build.ps1` 编译 `modsrc` 并打包 `galaxy-kernel-mod.jar`，输出 `MOD_FRONTEND_JAR_OK`；mod_info 改为前端插件并保留上游 mod jar。
- 游戏日志出现：`WARN perf.galaxy.mod.GalaxyKernelModPlugin - Galaxy Kernel status: ... profile=all；商品并行=true；星系调度=true；eMod缓存=true`，证明 onGameLoad 状态路径执行。
- 独立前端探针（游戏 flags + 游戏 jar）输出：`Galaxy Kernel 自动分核：8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`。
- 说明：前端通过多个 classloader 尝试加载 `GalaxyParallel`，均未命中；worker 数回退使用与 `GalaxyParallel.autoWorkers` 相同的 `clamp(logical-2,1,8)` 公式。游戏内实际辅助类已加载（class histogram 可见 GalaxyParallel/StarSystemSchedule）。
- 验证缺口：大地图 CampaignUI 消息未截图验证；前端只在应用/存档加载时报告，不是实时面板。

## 最终游戏内验证（2026-12-19）

- live JAR `28244E0B…` + Combat Turbo agent + `galaxy_kernel` Mod；进入新战役生成流程，状态行 `Galaxy Kernel 自动分核：8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`。
- `jcmd`：8 个 `GalaxyParallel-*` daemon 线程；`CommodityOnMarket` 231600 实例、`StarSystemSchedule$State` 1、`LocationEntityMap` 270、`GalaxyParallel` lambda 1。
- 最近 5000 行日志无 `perf.galaxy` helper 异常、`VerifyError`、`ClassFormatError`、`NoClassDefFoundError`、`ExceptionInInitializerError`。证据在 `converter/live-validation/20261219-final-validation/`。
- 离线：41 PASS / 0 FAIL；all check 5/5 runtimeHelpers=15；回滚 4 类通过；具体边界见 [COMPLIANCE.md](../COMPLIANCE.md)。

## 代码级合并验证（2026-12-19）

- 合并构建：`MOD_FRONTEND_JAR_OK`（galaxy-kernel-mod.jar 24972 bytes，含 `io.combatturbo.mod.*` 与 `perf.galaxy.mod.*`）；`COMBINED_AGENT_JAR_OK`（galaxy-kernel-agent.jar 1077194 bytes，含上游 agent/ASM 9.11.1 与我们的 agent/ASM 9.7.1，manifest 指向 `GalaxyCombinedAgent`）。
- `mod_info.json` 只加载 `jars/galaxy-kernel-mod.jar`；安装器迁移 `Miko_Simple.txt`/`vmparams` 的 agent 行到 `agent/galaxy-kernel-agent.jar`，旧 upstream jar/agent 文件已从 mod 目录移除；当前两个启动文件各 1 条新 agent 行。
- 游戏启动并进入新战役：状态行 `8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`；`jcmd` 可见 `StarSystemSchedule$State`、`GalaxyParallel` lambda、`GalaxyKernelModPlugin`、`TurboModPlugin`；agent 日志 `APPLIED`；新日志无类加载/栈帧错误。证据在 `converter/live-validation/20261219-merged-agent/`。

## 在线最终验证（2026-12-19，实时战役）

- 用户进入新战役后：PID 11832，10G 堆（`MaxHeapSize=InitialHeapSize=10737418240`，G1GC，AlwaysPreTouch），前端状态 `8/20 workers；profile=all；商品并行=true；星系调度=true；eMod缓存=true`；无新增类加载/栈帧错误。
- 8 个 `GalaxyParallel-0..7` daemon 线程实际运行（约 12s CPU / 101s elapsed）；`CommodityOnMarket` 304100、`StarSystemSchedule$State` 1、`LocationEntityMap` 309。
- JFR 60s 热点：`HashMap.getNode` 14.30%、`ForkJoinPool.deactivate` 9.17%、`CampaignEngine.advance` 3.39%、`reapplyEventMod` 2.59%；`ForkJoinPool.deactivate` 是新暴露开销。当前市场平均约 100 个商品，`CommodityBatch` 阈值已从 8 调整为 128，等待下次 restart 做 A/B。证据在 `converter/live-validation/20261219-online-final/`。

## 0.23 阈值版线上 A/B（2026-12-19）

- live `65C4B7DD…`（0.23，阈值 128）+ 合并 agent（1078982）重启：PID 28792，10G/G1；用户进入战役；`Thread.print` 无 GalaxyParallel worker 线程；2587 Market / 258700 CommodityOnMarket；当前战役日志无 VerifyError/ClassFormatError/NoClassDefFoundError/ExceptionInInitializerError。
- 60s JFR（`converter/live-validation/20261219-online-023/online-023.jfr`）：HashMap.getNode 25.78%、ArrayList.indexOfRange 2.41%、CampaignEngine.advance 2.17%、Phaser.internalAwaitAdvance 1.63%、CommodityBatch.advanceList 1.26%；`ForkJoinPool.deactivate` 与 `CommodityOnMarket.reapplyEventMod` 均退出前 20（前轮分别为 9.17%/2.59%）。用户反馈提升巨大；工作负载不完全受控。

## 0.48 核心收尾（2026-12-19）

- 115 PASS / 0 FAIL；新增 FleetCallSiteTransformerTest 7 项、ObjectRepositoryBatch/LayeredRenderer/CombatEngineMembership 测试 8 项；Fleet/战斗容器均为 ASM/离线转换器路径；未启动游戏、未做实机 A/B。

## 0.47 CampaignFrameClock（2026-12-19）

- 100 PASS / 0 FAIL；FleetFrameClockTransformerTest；COMPUTE_MAXS 修复 obf ClassFormatError；live repatch 注入 CampaignFrameClock；未启动游戏。

## 0.46 Fleet 缓存（2026-12-19）

- 99 PASS / 0 FAIL；FleetCacheTransformerTest 5 项；只做 ASM 形状/组合测试，未离线 defineClass（原版 obf 类有非法方法名），未游戏内验证；StrengthBridge 无调用方；未启动游戏。

## 0.45 FleetData 成员版本（2026-12-19）

- 94 PASS / 0 FAIL；FleetMembershipVersionPatcherTest；agent jar 更新；live 不变；未启动游戏。

## 0.44 StatMutationBridge 代际（2026-12-19）

- 93 PASS / 0 FAIL；StatMutationPatcherTest；离线 agent 加载 MutableStat 接口包含 CompactStatMapOwner/StatMutationBridge，modifyFlat 后 GEN 0→1；未启动游戏。

## 0.43 CompactStatMap（2026-12-19）

- 92 PASS / 0 FAIL；CompactStatMap 8 项；文件≤500 行；agent 与 live 同步；未在游戏内/真实存档验证；StatMutationBridge 未注入；未启动游戏。

## 0.42 Misc.normalizeAngle agent 补丁（2026-12-19）

- 84 PASS / 0 FAIL；MiscNormalizeAnglePatcherTest 通过；agent jar 更新；live JAR 不变；未启动游戏。

## 0.41 FastXml Writer + 单一配置源（2026-12-19）

- 83 PASS / 0 FAIL；FastUtf8XmlWriter 7 项（往返/转义/节点 id/IO 异常/关闭语义）；原始 JAR `PATCH_OK CampaignGameManager$5`（reader+writer），helpers=48；未启动游戏。

## 0.40 FastXml Reader 与索引（2026-12-19）

- 73 PASS / 0 FAIL；FastUtf8XmlReader 读元素/属性测试；索引 17 项（FastContainsArrayList/WeakKeyMap/StatIndex）；原始 JAR PATCH_OK FastXml；未启动游戏。

## 0.39 FastMath 与全量审计（2026-12-19）

- 55 PASS / 0 FAIL；FastMath hypot/normalizeAngle/MathBits 3 项；原始 JAR `PATCH_OK com/fs/starfarer/prototype/Utils`、`requiredOk=5/5 runtimeHelpers=30`。
- 全量审计报告：SSOptimizer 历史记录/OTHER、探针历史记录；未启动游戏。

## 0.38 对比择优与冲量 NaN 钳制（2026-12-19）

- 原始 JAR：`PATCH_OK com/fs/starfarer/combat/E/G`、`PATCH_OK com/fs/starfarer/combat/E/A/ooOO`；`CHECK requiredOk=5/5 runtimeHelpers=28`；50 PASS。
- Combat Turbo `patch.collision-grid.enabled` 已置 false；live 使用 SSOptimizer BVH。
- live `77594DAE4A09C1BDAB45531F260DD1820B3E421354E0F3225FC4E99E6D02869B`；未启动游戏。

## 0.37 SSOptimizer 碰撞 BVH（2026-12-19）

- 单元测试新增 BVH 查询/移除/重复注册/越界；`CollisionGridPatcher` 对原始 JAR 临时副本 patch 成功，helper `perf/galaxy/combat/*` 注入，`E/G` 新增 `perfGalaxyBvh` 字段。
- 结果：50 PASS / 0 FAIL；原始 JAR `PATCH_OK com/fs/starfarer/combat/E/G`、`requiredOk=5/5 runtimeHelpers=27`；live JAR 已重新 patch；补丁后 `com.fs.starfarer.combat.E.G` 可加载（13 个字段，含 `perfGalaxyBvh`）；尚未实机启动验证。

## 0.36.1 组件识别修复（2026-12-19）

- 诊断结果：FR=v1.0.8、Hypernova=1.9.10、Miko=已安装、VramOptimizer=v1.0.51；全部烘焙=是；GameRoot 自动探测修复。
- VramOptimizer 从本地官方 1.0.51 压缩包安装并启用；未联网下载 50MB。
- 47 PASS / 0 FAIL；未启动游戏。

## 0.36 UI 滚动与高质主题（2026-12-19）

- UI 冒烟：窗口 `Galaxy Kernel 核心管理器`，Responding=True；五个标签页；标题栏渐变/徽章、圆角按钮、圆角标签；状态卡片与进度条渲染；窗口可调整大小。
- 各 TabPage 启用 AutoScroll + AutoScrollMinSize；组件页/状态页超出高度可纵向滚动。
- 47 PASS / 0 FAIL；CORE_EXE_OK；未启动游戏。

## 0.35 VramOptimizer / 游戏目录选择（2026-12-19）

- 变更：组件页新增 VramOptimizer 勾选/最新版本检查/安装/打开原版 DDSCreator；状态页新增游戏目录选择器并持久化。
- 实测：VramOptimizer 最新 release v1.0.51，资产 `VramOptimizer-win-x64-sc.zip`；gitHub API asset 解析规则验证通过。
- 47 PASS / 0 FAIL；CORE_EXE_OK；未启动游戏；未进行 VramOptimizer 50MB 下载/烘焙实测。

## 0.34 烘焙质量与中文化（2026-12-19）

- 变更：烘焙按钮仅执行安装/校验，不启动游戏；烘焙质量 profile 三档写入单一源；wrapper/installer 不再强制 all。
- UI：中文字段、顶部标题栏、统一按钮样式；核心管理器启动截图为 `converter/live-validation/core-manager-0.34.png`（如已生成）。
- 47 PASS / 0 FAIL；CORE_EXE_OK；未启动游戏。

## 0.33 组件下载/烘焙管理器（2026-12-19）

- 组件页 UI 冒烟：五标签页可见（含「优化组件 / 烘焙」）；全局进度条/状态行就绪；状态页显示已装优化清单。
- 最新版本 API 实测（PowerShell）：FR v1.0.10、Hypernova v1.9.11、Miko v0.8.3；镜像 gh-proxy.com 可下载 FR zip；ghfast.top 当前 DNS 失败。C# 最新 asset 解析已实现（未在 UI 逐项点击完整下载安装）。
- 47 PASS / 0 FAIL；CORE_EXE_OK；live `4CC7AEF1…`；未启动游戏。

## 0.32 核心管理器配置功能（2026-12-19）

- 核心管理器四标签页 UI 冒烟：窗口 `Galaxy Kernel Core`、Responding=True；屏幕配置页 fps=360、vsync=true。
- 新增优先启动按钮、性能/屏幕/内存配置页；性能配置写回单一源并运行安装器；屏幕/内存直接写游戏配置并备份；Miko_Info 同步内存行。
- 外部单一源：转换器脚本传 `-Dstarsector.galaxy.config=<package>/config/galaxy-kernel.properties`，`GalaxySettings` 外部 > jar 资源 > marker；系统属性最高。
- 47 PASS / 0 FAIL；live `38D37D4B…`；未启动游戏。

## 0.31 全核 OSD / 核心管理程序（2026-12-19）

- `FpsDisplayPatcher` 将 `com.fs.graphics.util.A` 的 Idle 数值替换为全核剩余；`FpsDisplayPatcherTest` 47 PASS / 0 FAIL。用 dist agent 与部署后的游戏 agent 加载 `com.fs.graphics.util.A` 均出现 `fps display patched: all-core idle`。
- launcher `SetThreadIdealProcessor`，日志 `main ideal ... (all cores enabled)`；P-core ideal，非硬绑核。
- `GalaxyKernelCore.exe` 冒烟：窗口标题 `Galaxy Kernel Core`，Responding=True；CORE_EXE_OK；未测试 Adoptium 下载网络路径（本机已有 Java）。
- live `F8A7CE70…`；47 PASS；未启动游戏。

## 0.30 worker 自动扩展与 FPS 核对（2026-12-19）

- worker 策略：20 逻辑核 → 12（原 8）；8 → 5；4 → 2；3 → 1；64 → cap 24。`maxWorkers=24`，来自单一源配置。
- 测试：`parallel: automatic worker policy` PASS；45 PASS / 0 FAIL。
- FPS：`settings.json` 第 9 行已是 `"fps":360`，文件修改时间 2026-12-06；本轮未改。当前运行中游戏为旧 live，worker 改动未写入 live。

## 0.29 启动器参数修复（2026-12-19）

- 复现：cmd 传 `--game-root "<游戏根>\"` 触发「路径中具有非法字符」；原因是 `%~dp0` 的尾随反斜杠转义引号。
- 修复：`GalaxyKernelLauncher.CleanPath` + bat 使用 `%~dp0.`；cmd 尾随反斜杠与尾随点两种传参均 exit 0，输出 `selected cpu=1 efficiency=1 load=0.000 P=6 E=8`。
- 45 PASS / 0 FAIL；未启动游戏；live 未变。

## 0.28 多核批次商品并行与可选开关（2026-12-19）

- 新增 `batchCommodityParallel=true`：`MarketBatch.beginFrame` 对 due markets 调一次 `CommodityBatch.advanceMarkets`，跨市场批量并行；`Market.advance` 通过 `PRECOMPUTED` 跳过已推进市场。当前 754 due markets × 约 100 商品会真正启动 GalaxyParallel worker。
- 新增 `commodity batch: empty market batch` 测试；45 PASS / 0 FAIL；`CONVERTER_ALL_CHECK_OK`。
- 5 个上游可选开关全部设为 true；离线日志：render-sprite-batch APPLIED、render-engine-flame-batch APPLIED；campaign reach/fleet 探针中 SKIPPED_STRUCTURAL，pattern-cache 目标类在探针中出现 ClassNotFoundException；均为 fail-open，需实机日志复核。
- live 已应用 `2781F80F…`，marker 含 `batchCommodityParallel=true`；未启动游戏。

## 0.27 单一源配置（2026-12-19）

- 唯一源 `config/galaxy-kernel.properties`；构建生成 jar 资源、Mod config 与 converter marker；`GalaxySettings` 统一读取，系统 `-Dstarsector.galaxy.*` 可覆盖。
- `MarketBatch`、`CommodityBatch`、`GalaxyParallel`、`GalaxyJarConverter` 不再各自硬编码/各自解析 marker。
- `GalaxySettingsTest` 验证核心默认值；44 PASS / 0 FAIL；live marker 含完整配置（profile=all、marketDivisor=4、parallelThreads=auto、maxWorkers=8、minParallelItems=256、marketCommodityParallel=true、starSystemSchedule=true、marketEventCache=true）。
- 尚未纳入：上游 `combat_turbo.properties`、启动器亲和策略与 Miko_Simple 堆参数。

## 0.26 阈值安全线（2026-12-19）

- `CommodityBatch` 默认并行阈值 128→256；2587 市场 × 约 100 商品，当前数据全部在 128 以下，故该改动对当前存档无额外行为变化；仅影响 ≥256 商品的极端市场。
- 测试断言：100/128 串行、256/512 可并行；43 PASS / 0 FAIL。

## 0.25 离线验证与崩溃定位（2026-12-19）

- 源码：自有 Java/C# 源无 >500 行文件，无 TODO/FIXME；43 PASS / 0 FAIL；`CONVERTER_ALL_CHECK_OK`。
- 崩溃定位：`com.fs.starfarer.D.class.null` 是 music set 加载任务；NPE 为 `loading.specs.b`（music set spec）为 null，源于 encounter token 对应的 music set 不存在；栈中无 `perf.galaxy.*`，baseline 同 NPE；候选 ArmaArmatura 旧 `MusicPlayerPluginImpl`（hash 不同）与 rules.csv 的 `music_encounter_mysterious`。未改第三方 MOD。
- 启动器：i7-13700H 拓扑 P=6/E=8；`GalaxyKernelLauncher --probe` 选 cpu=1（efficiency=1 类为 P，按每核 SMT 线程数识别），load=0.000；MainThreadProbe 测试 `pinned main nid=28512 cpu=9`；`LAUNCHER_EXE_OK`。
- 性能补丁：`CommodityOnMarketPatcher` 去掉 `getModValueForQuantity`/`getQuantityForModValue` 中 4 处 `HashMap.get`；`CommodityBatch.getEMod` 已注入 live；`LOADED` 6 个核心类 + `SCHEDULE_INIT_OK`。
- live 已应用 `06EBCDD8…`，游戏未启动。

## 验证缺口

- 运行 A/B 的操作未完全受控；未采帧时间 p95/p99、未做 2 小时压力与全 MOD 逐项回归。
- 基线无 agent 运行出现存量 MOD 空指针（`CampaignState.startEncounterInvolvingPlayerFleet` / `com.fs.starfarer.D.return`），来源未定位。
- CampaignEngine/StarSystem/CommodityOnMarket 的行为测试覆盖有限：StarSystem.getStarSystem 已做方法级行为测试，但 create/remove/setBaseName 失效钩子、Commodity 非零分支、Economy.advance 实际运行仍未覆盖。
- 干净原版 JAR 的 `CommodityOnMarket` fastpath 按设计跳过（原版无旧 `perfHasEMod`/containsKey 形状，转换器仍应用索引补丁）。
- 转换后 JAR 已完成一次主菜单/生涯启动验证与回滚；长时间运行、JFR 与全 MOD 回归仍未做。

## 第三方 Mod 整合验证（2026-12-19）

- 上游 Starsector Combat Turbo 0.9.3 agent 原版在 JDK28/fr.jar 环境出现 24 项 `Unsupported class file major version 72`；替换为 ASM 9.11.1 后，`Market`/`MutableStat`、`BaseCampaignEntity`、`Memory` 等目标 `APPLIED`。
- 通过 `scripts/Install-GalaxyKernel.ps1` 安装 `mods/galaxy-kernel`、启用 `galaxy_kernel`、给 `Miko_Simple.txt` / `vmparams` 添加 agent（备份 `*.bak-galaxykernel-*`）。
- 用安装后的 `Miko_Simple.txt` 启动 45 秒：进程存活；新日志无 VerifyError/ClassFormatError/NoClassDefFoundError；agent 报告多数补丁 APPLIED；`tesselator-bounds-cache` 自动 `SKIPPED_STRUCTURAL`；停进程后无残留 java。
- 验证缺口：未在合装后进入生涯/战斗、未验证 Ctrl+Shift+F7 面板与全部上游补丁；`Miko_Simple.txt` 启动时 campaign 相关类仅部分加载，需实机继续观察。

## 0.43 最终状态

- live：3659ABF0D34A2E0812EADCD59E848E7F336951782D28B8FB09D3B6A377438432
- agent：9898DDACF3EA9AFF582EBA049D520FB4B02419FDE31B3377C92814A303B7B544
- 92 PASS；CompactStatMap agent 离线反射验证 latMods=perf.galaxy.stat.CompactStatModMap；未启动游戏。

## 0.44 最终状态

- live：50BB84A9B3A3F5C34A75C43A20B26264D9000431F16B06FB7D43091E302ED170
- agent：C85C89210286C517AC362C85D030F8ECCE72F0A870A2005C323340D3E6B82A8C
- 93 PASS；离线 agent 验证 MutableStat 实现 CompactStatMapOwner+StatMutationBridge，modifyFlat 后 GEN=0→1；未启动游戏。

## 0.45 最终状态

- live：50BB84A9B3A3F5C34A75C43A20B26264D9000431F16B06FB7D43091E302ED170
- agent：DE6EC79EFA49F746BA701134ED4C927A8BC10CF0E9743701DB41572EFE26B891
- 94 PASS；FleetData 成员版本桥已并入；未启动游戏。

## 0.46 最终状态

- live：1ED5E1ABD0B770855372BE5B88A82EC99A459EBDF135DA47AAC4A705F79DC53F
- agent：25439309A1E5787448ABD2E75EE9FCD1AF62856C503C972B4B324B8D6F91306E
- 99 PASS；Fleet 缓存核心已并入；StrengthBridge 暂无调用方；未启动游戏。

## 0.48 最终状态

- live：663A2D445305995563A744A2751115FD83D4914B2207562DF450095C37956489
- agent：71BED8BF4B247FB1339C1677A59DAF500292AABFE22C6A4BAC5D19F70FE250E6
- 115 PASS / 0 FAIL；原始 JAR requiredOk=5/5、runtimeHelpers=101；未启动游戏。