# 功能开关

> Stale: 2026-12-19 已复核

所有开关都**未安装到** `Miko_Simple.txt`；测试启动器由 [Prepare-ShadowRun.ps1](../scripts/Prepare-ShadowRun.ps1) 临时生成，不改原配置。

## 已实现开关

| 属性 | 默认 | 作用 |
|---|---|---|
| `-Dstarsector.galaxy.kernel=off\|shadow\|on` | `off` | 总开关；非 `off` 时才可能注册变换器 |
| `-Dstarsector.galaxy.probe=true\|false` | `false` | 安装 probe 计数变换（离线/诊断用） |
| `-Dstarsector.galaxy.index=true\|false` | `false` | BaseLocation ID/tag 索引、CampaignEngine/StarSystem 名称索引、CampaignEngine.idToEntity 增量镜像 |
| `-Dstarsector.galaxy.index.shadow=true\|false` | `false` | index 启用时，对查询做实时参考扫描对照并写 `galaxy-index-shadow.log` |
| `-Dstarsector.galaxy.fastpath=true\|false` | `false` | CommodityOnMarket.reapplyEventMod 的 eMod 缓存快路径 |
| `-Dstarsector.galaxy.schedule=true\|false` | `false` | `Economy.advance` 市场拟合批调度 |
| `-Dstarsector.galaxy.marketDivisor=1..16` | `1` | 市场更新间隔帧数；1 等价原行为，4 表示每市场每 4 帧推进一次并传入累计时间 |

`GalaxyAgent` 只有在任一功能开关为 true 时才注册变换器。`kernel=shadow` 与 `kernel=on` 在当前代码里都表示“启用已选功能”，区别只在日志/语义命名；正式启用前请按 [RUNTIME-TEST.md](RUNTIME-TEST.md) 做 A/B。

## 计划中/未实现

| 属性 | 状态 |
|---|---|
| `-Dstarsector.galaxy.threads=N` | 计划中的纯计算 worker 数；当前未实现 |
| `-Dstarsector.galaxy.profile=true\|false` | 计划中的低开销分阶段计数；当前未实现 |

## 真实状态

- `<游戏根>\Miko_Simple.txt` 没有 `starsector.galaxy.*` 属性，也没有新的 galaxy agent 行。
- 生成的三套测试启动文件：
  - `Start-GalaxyShadow.bat`（index + shadow=true + fastpath；正确性验证）
  - `Start-GalaxyIndexPerf.bat`（index + shadow=false + fastpath；性能对比）
  - `Start-GalaxyAggressive.bat`（index + shadow=false + fastpath + schedule=true + marketDivisor=4；性能对比）
- 测试结果与证据见 [RUNTIME-TEST.md](RUNTIME-TEST.md)。
- B 路线的本地 JAR 转换器不依赖这些 D 开关；`profile=safe` 内置索引补丁，`profile=aggressive` 写 `marketDivisor=4` 并嵌入 Economy 调度，`profile=all` 再嵌入 Market 商品白名单并行（默认 profile）；写入用户自己的 `starfarer_obf.jar`。见 [JAR-CONVERTER.md](JAR-CONVERTER.md)。
- 任何对用户启动配置的修改都必须经用户明确同意，并先生成 `.bak`。

## collisionGridBvh

- 配置键：collisionGridBvh=true（默认 true；safe profile 不启用）。-D 覆盖：-Dstarsector.galaxy.collisionGridBvh=false。
- 作用：转换器把 CollisionGridQuery（混淆 E/G）碰撞查询替换为扁平 BVH；live JAR 已按 all 重建。


## collisionImpulseClamp

- 配置键：collisionImpulseClamp=true（默认 true；safe profile 不启用）。
- 作用：碰撞冲量 NaN/Inf 钳制；转换器改写 com/fs/starfarer/combat/E/A/ooOO 的 applyCollisionImpulse。


## 默认档（0.49.1 回退原默认）

- `profile=all`、`marketDivisor=4`（默认错峰分片）、`parallelThreads=auto`（60% 逻辑核，保留 2 核，上限 `maxWorkers=24`）、`minParallelItems=256`、并行粒度 8。
- 可用 `-Dstarsector.galaxy.<key>=...` 覆盖；默认值在 `config/galaxy-kernel.properties` 与核心管理器 `GameConfig.cs` 中保持同步。
