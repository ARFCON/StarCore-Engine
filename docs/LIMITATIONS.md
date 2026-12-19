# 已知限制与坑

> Stale: 2026-12-19 已复核

## JDK28：禁止用 agent 改写 BaseCampaignEntity

在 JDK28 下，只要 `ClassFileTransformer` 对 `com.fs.starfarer.campaign.BaseCampaignEntity` 返回非空字节，加载该类就会触发：

```text
ClassFormatError: Illegal method name "while.super"
```

原因：该类引用 StarfarerSettings 的非法方法名，原类靠关闭验证的加载路径才能加载。后果：

- 不能改写 `BaseCampaignEntity`，也不能对其 `addTag/removeTag/clearTags` 挂钩。
- `TagIndex` 只能做帧级缓存：`CampaignEngine.advance` 入口 `beginFrame()` 清空 + 对象增删时失效 + shadow 对照。
- 同帧内绕过 hooks 的 tag 变更不会立即生效；默认只在下一帧正确，`index.shadow=true` 时可发现失配。

## 钩子里不能调用 CampaignEngine.getInstance()

`CampaignEngine.getInstance()` 在实例为空时会懒构造 `CampaignEngine` 并调用 `Global.setSector`。BaseLocation 的增删钩子可能发生在引擎初始化之前，因此 [CampaignEntityIdMap](../src/perf/galaxy/index/CampaignEntityIdMap.java) 通过反射读取静态 `instance` 字段；为空或 `idToEntity` 为空时跳过。不要改回 `getInstance()`。

## 绕过 hooks 的写入

直接修改 `BaseLocation.objects`、`CampaignEngine.starSystems`、`CampaignEngine.idToEntity` 或 tag 集合不会触发增量维护：

- ID/tag 缓存、全局 `idToEntity` 镜像可能暂时过期（shadow 能发现，fallback 仍存在）。
- 当前选择不接受“为了性能直接改内部字段”的新增路径；若必须，需补 shadow/重建与回归。

## 市场帧分批调度的语义变化

`-Dstarsector.galaxy.schedule=true` 且 `marketDivisor>1`：

- 每个市场每 N 帧推进一次，传入累计时间量；调度数学离线测试通过，但没有 shadow 对照。
- 已在 2026-12-19 的 Aggressive 会话中运行 60 秒并采 JFR；较大 dt 的长期语义、事件/工业/条件插件与全部 MOD 兼容仍未验证，可能改变事件触发时序或表现。
- 必须单独做 Aggressive A/B；异常时关闭 schedule 或恢复 divisor=1。

## 其余验证缺口（2026-12-19 更新）

- 已执行：Shadow 0 mismatch；Index-only/Aggressive/Baseline 60 秒 JFR；旧存档在 90+ MOD 下进入生涯；无 agent 基线启动验证。详见 [RUNTIME-TEST.md](RUNTIME-TEST.md)。
- Shadow 模式会运行 legacy 参考扫描，其 JFR 不代表性能收益；性能对比必须用 `index.shadow=false`。
- `CampaignEngine.getStarSystem` 已有方法级行为测试；create/remove/setBaseName 失效钩子仍未实际验证。
- `CommodityOnMarket.reapplyEventMod` 的非零交易修正分支仍只有离线行为测试。
- `Economy.advance` 的 Aggressive 路径已在游戏内运行 60 秒并安装；长期 dt 语义与跨市场事件/工业/条件 MOD 兼容仍未验证。
- 多轮会话操作未完全受控；未采集帧时间 p95/p99；未做 2 小时压力与全 MOD 逐项回归。
- 基线无 agent 运行出现存量 MOD 空指针（`CampaignState.startEncounterInvolvingPlayerFleet` / `com.fs.starfarer.D.return`），来源未定位。
- 转换器已用转换后的干净备份 JAR 在真实游戏启动并确认进入生涯，随后还原 live JAR；当前 live JAR 已恢复原始哈希，未保留转换。尚未做长时间运行、转换后 JFR 与全 MOD 回归。
- 干净原版 JAR 的 `CommodityOnMarket` fastpath 按设计跳过：原版方法没有旧版 `perfHasEMod`/containsKey 形状；转换器仍应用 3 个索引补丁。
