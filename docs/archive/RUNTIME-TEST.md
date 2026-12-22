# 运行时影子测试与 A/B 方案

> Stale: 2026-12-21 已归档复核 ｜ 归档说明：历史内容（归档日期 2026-12-21），原文保留，不作现状依据；单一源入口：[INDEX.md](../../INDEX.md)（现状/链接见该入口）。

> Stale: 2026-12-19 已复核

状态：**已在用户授权下完成 Shadow、Index-only、Aggressive、Baseline 四组运行（2026-12-19）**；未修改 `Miko_Simple.txt`、游戏 JAR、画面/显卡配置。实测数据与证据见文末第 7 节。

## 1. 测试目标

- 验证 `BaseLocation.getEntityById` 索引补丁与旧语义在真实存档/MOD 环境中的一致性。
- 验证 `CampaignEngine.getStarSystem` 名称索引在真实操作（进入/离开星系、增删星系、改名）下无失配。
- 验证 `CommodityOnMarket.reapplyEventMod` 的 eMod 快路径在真实市场/事件条件下不改变商品可用量状态，并观察 `HashMap.getNode` 热点下降。
- 验证 `BaseLocation.getEntitiesWithTag` 的帧级缓存（`TAG_SHADOW_MISMATCHES=0`，日志 0 mismatch）。
- 记录 `BaseLocation.getEntityById`、`CampaignEngine.getStarSystem`、`BaseLocation.advance`、`CampaignEngine.advance` 的 CPU 占比与帧时间，作为后续激进优化的基线。

## 2. 准备影子启动器（不启动）

```powershell
pwsh -NoProfile -File <工程根>\build.ps1
pwsh -NoProfile -File <工程根>\scripts\Prepare-ShadowRun.ps1              # 正确性：shadow=true
pwsh -NoProfile -File <工程根>\scripts\Prepare-ShadowRun.ps1 -Perf        # 性能：index-only，shadow=false
pwsh -NoProfile -File <工程根>\scripts\Prepare-ShadowRun.ps1 -Aggressive  # 性能：schedule=true，shadow=false
```

脚本只读 `Miko_Simple.txt`，把以下内容注入生成的测试 argfile（不写回原配置）：

```text
-javaagent:<galaxy-agent.jar>
-Dstarsector.galaxy.kernel=shadow
-Dstarsector.galaxy.index=true
-Dstarsector.galaxy.index.shadow=true
-Dstarsector.galaxy.fastpath=true
# -Aggressive 额外追加：
-Dstarsector.galaxy.schedule=true
-Dstarsector.galaxy.marketDivisor=4
```

输出：

```text
runtime/generated/Miko_Simple.galaxy-shadow.txt          # shadow=true（正确性）
runtime/generated/Start-GalaxyShadow.bat
runtime/generated/Miko_Simple.galaxy-index-perf.txt      # shadow=false（性能）
runtime/generated/Start-GalaxyIndexPerf.bat
runtime/generated/Miko_Simple.galaxy-aggressive.txt      # shadow=false + schedule（性能）
runtime/generated/Start-GalaxyAggressive.bat
```

生成的启动器保持 `Miko_Simple.txt` 原有的 classpath、12GB 堆、FR/Hypernova/资源缓存参数不变；我们的 agent 追加在其后。

## 3. 影子运行（需用户授权后手动启动）

1. 用户双击/运行 `runtime/generated/Start-GalaxyShadow.bat`（或由用户授权后由 负责人 启动）。
2. 读取一个大地图存档，进入战役大地图，保持 60 秒以上，做常规操作：打开星图、切换星系、舰队移动、查看星系信息。
3. 检查日志：
   - `starsector-core\galaxy-agent.log` 应包含 `transformer installed` 以及 `index patch installed on com/fs/starfarer/campaign/BaseLocation`、`...CampaignEngine`、`...StarSystem`。
   - 同一日志应包含 `fastpath patch installed on com/fs/starfarer/campaign/econ/CommodityOnMarket`。
   - 如用 `Start-GalaxyAggressive.bat`：同一日志应包含 `schedule patch installed on com/fs/starfarer/campaign/econ/Economy`。
   - `starsector-core\galaxy-index-shadow.log` **不应出现**（0 mismatch 时不会创建）；若出现，逐条分析。
   - fastpath 不走 shadow 对照；其正确性由离线行为测试（`COMMODITY_BEHAVIOR_OK`）与 JFR/商品状态观察保证，出现异常先关闭 `starsector.galaxy.fastpath` 再复测。
   - Aggressive 的 `schedule=true` + `marketDivisor=4` 会把每个市场改为每 4 帧推进一次（传入累计时间量，模拟时间总量保持）；它不走 shadow 对照，正确性由 `MARKET_BATCH_BEHAVIOR_OK` 离线测试与游戏内 JFR/市场状态观察保证，出现异常先去掉这两个属性再复测。

自动审计：

```powershell
pwsh -NoProfile -File <工程根>\scripts\Check-ShadowLogs.ps1
```

预期输出 `SHADOW_MISMATCH_LINES=0` 与 `SHADOW_AUDIT_OK`；有失配或补丁缺日志时脚本会退出非 0。

## 4. JFR / A-B 采集

游戏运行时使用旧工具采集 JFR（它只 attach 运行中的游戏，不重启、不改配置）：

```powershell
pwsh -NoProfile -File <工具目录>\starsector-perf\profile\Capture-Starsector.ps1 -DurationSeconds 60 -Label galaxy-shadow
```

结果在 `<内部工作目录>\captures\<时间>-galaxy-shadow\`（含 `profile.jfr`、`threads.txt`、`heap.txt`、`vm-flags.txt`、`summary.json`）。

快速查看 CPU 热点（只读 JFR，线程过滤可选）：

```powershell
$jdk28 = '<游戏根>\jdk-28+13'
$root = '<工程根>'
New-Item -ItemType Directory -Force (Join-Path $root 'build\jfr-tool') | Out-Null
& (Join-Path $jdk28 'bin\javac.exe') --add-modules jdk.jfr -d (Join-Path $root 'build\jfr-tool') (Join-Path $root 'tools\JfrHotspots.java')
& (Join-Path $jdk28 'bin\java.exe') --add-modules jdk.jfr -cp (Join-Path $root 'build\jfr-tool') JfrHotspots '<profile.jfr>' Thread-3
```

对照 A/B：

- Baseline：正常通过 `Miko_Rouge.bat` 启动，同一存档、同一时长、同一操作，采集 JFR。
- Shadow/Index：通过 `Start-GalaxyShadow.bat` 启动，条件相同，采集 JFR。
- Aggressive：通过 `Start-GalaxyAggressive.bat` 启动，条件相同，单独采集 JFR（与 Shadow/Index 分开对比，便于归因）。
- 关注：`CampaignEngine.advance`、`BaseLocation.advance`、`BaseLocation.getEntityById`、`BaseLocation.getEntitiesWithTag`、`CampaignEngine.getStarSystem`、`CommodityOnMarket.reapplyEventMod`、`Market.advance`、`Economy.advance`、`String.toLowerCase`、`HashMap.getNode`、堆分配/GC、p95/p99 帧时间。

## 5. 回滚

- 本次影子测试**不需要改 Miko_Simple.txt 或任何游戏 JAR**。
- 回滚：关闭游戏；删除 `runtime/generated/` 下的测试文件即可。正常启动继续使用 `Miko_Rouge.bat`，行为与测试前一致。
- 若未来因排障改过 `Miko_Simple.txt`：关闭游戏后用对应 `.bak-*` 还原，并确认不再包含 `-javaagent:<galaxy-agent.jar>` 与 `starsector.galaxy.*` 属性。
- 本 agent 未安装进 `starfarer_obf.jar`；不要通过替换游戏 JAR 回滚。

## 6. 进入正式启用前的门槛

- 影子日志 0 mismatch（至少一个大图存档、60 秒、覆盖星系切换/增删/改名操作）。
- 与基线对比 JFR，目标：`BaseLocation.getEntityById` / `CampaignEngine.getStarSystem` 相关热点显著下降；p95/p99 不退化。
- 若无稳定收益，不进入默认启用；保留开关与回滚。

## 7. 2026-12-19 实测记录

- 用户授权后在 0.98a-RC8 / JDK28 / 90+ MOD 环境运行；未修改 `Miko_Simple.txt` 或游戏 JAR。
- **Shadow 正确性**：进入生涯运行 60 秒；`Check-ShadowLogs.ps1` 输出 `AGENT_LOG_OK`、`SHADOW_MISMATCH_LINES=0`、`SHADOW_AUDIT_OK`；证据 `runtime/evidence/20261219-001809-shadow`。
- **Shadow JFR 注意**：shadow 模式会额外运行 legacy 参考扫描（本次 `EntityLookup.legacy` self 29.64%），其 JFR 不能用于性能对比；性能模式必须 `index.shadow=false`。
- **Index-only 性能**（`Start-GalaxyIndexPerf.bat`）：60 秒 JFR，`BaseLocation.getEntityById` / `CampaignEngine.getEntityById` 与 `toLowerCase` 退出热点；主要剩余 `MutableStatWithTempMods.advance` 21.06%、`HashMap.getNode` 13.71%；`Market.advance` inclusive 33.29%。证据 `runtime/evidence/20261219-002421-index`。
- **Aggressive 性能**（`Start-GalaxyAggressive.bat`，`marketDivisor=4`）：`Market.advance` inclusive 33.29% → 20.47%；`Economy.advance` 31.13% → 16.18%；`MutableStatWithTempMods.advance` 退出前 30；`CommodityOnMarket.reapplyEventMod` 14.68% self。证据 `runtime/evidence/20261219-002739-aggressive`。
- **Baseline（无 agent）**：用原始 `Miko_Simple.txt` 启动，无 `galaxy-agent.log`；60 秒 JFR 中 `BaseLocation.getEntityById` self 7.53%、inclusive 10.38%。采集后游戏因存量 MOD 侧 `NullPointerException` 退出（`CampaignState.startEncounterInvolvingPlayerFleet` / `com.fs.starfarer.D.return`），不是本 agent 触发。证据 `runtime/evidence/20261219-003114-baseline`。
- **证据链**：完整 JFR 在 `<内部工作目录>\captures\`；汇总与审计副本在 `<交付包>\runtime\evidence\`。
- **限制**：多次会话操作未完全一致，属于方向性 A/B；未采帧时间 p95/p99，未做 2 小时压力与全 MOD 回归。基线无 agent 也会出现的 NPE 记为存量问题。