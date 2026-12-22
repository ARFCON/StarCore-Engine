# JAR 转换器（本地原型）

> Stale: 2026-12-21 已复核（0.62.0 本地包复核；历史文档口径见正文）
> 单一源入口：[INDEX.md](../INDEX.md)

## 定位

把已验证的运行期优化内嵌到玩家自己的 `starfarer_obf.jar`，不再需要 `-javaagent` 或专用启动器。支持 `profile=safe`（BaseLocation / CampaignEngine / StarSystem + helper）、`profile=aggressive`（追加 `Economy` 市场调度）与 `profile=all`（再追加 `Market` 商品循环白名单并行与 `CampaignEngine.advance` 星系 60 槽到期调度；默认 profile）。`marketDivisor=4` 通过 `perf/galaxy/converter.info` 的 marker 生效，`all` 还写入 `parallelThreads=auto`、`marketCommodityParallel=true`、`starSystemSchedule=true`、`marketEventCache=true`；`CommodityOnMarket` fastpath 仅在目标类形状匹配时附加（干净原版当前会标记 optional skip）。`shadow`/`probe` 诊断模式不嵌入。

## 入口

- 源码：`src/perf/galaxy/convert/GalaxyJarConverter.java`
- 构建产物：`dist/galaxy-converter.jar`（由 `build.ps1` 生成）
- 包装脚本：`scripts/Convert-GalaxyKernel.ps1` 与 `.bat`
- 目标 JAR：`<game>/starsector-core/starfarer_obf.jar`（默认位置）

## 用法

```powershell
# 只读检查：验证类形状与运行 helper 数量，不写盘
pwsh -NoProfile -File scripts\Convert-GalaxyKernel.ps1 -Action check -GameRoot <游戏根>

# 全开默认 / 安全 / 激进模式（先退出游戏；自动生成 starfarer_obf.jar.galaxy-kernel.bak）
pwsh -NoProfile -File scripts\Convert-GalaxyKernel.ps1 -Action patch -Profile all -GameRoot <游戏根>
pwsh -NoProfile -File scripts\Convert-GalaxyKernel.ps1 -Action patch -Profile safe -GameRoot <游戏根>
pwsh -NoProfile -File scripts\Convert-GalaxyKernel.ps1 -Action patch -Profile aggressive -GameRoot <游戏根>

# 还原备份
pwsh -NoProfile -File scripts\Convert-GalaxyKernel.ps1 -Action restore -GameRoot <游戏根>

# 也可直接指定 JAR 或使用 converter jar
java -jar dist\galaxy-converter.jar check --jar <game>\starsector-core\starfarer_obf.jar
```

- 包装脚本会优先寻找游戏目录中的 JDK/JRE，再找 `JAVA_HOME` / PATH；找不到 Java 时明确报错。
- 转换器不会删除原 JAR：首次 `patch` 会写 `starfarer_obf.jar.galaxy-kernel.bak` 与 `starfarer_obf.jar.galaxy-kernel.state`（记录 original/patched SHA-256、profile、converterVersion）。
- `profile=aggressive`/`all` 时写入 `marketDivisor=4`；`all` 写入 `profile=all`、`parallelThreads=auto`、`marketCommodityParallel=true`、`starSystemSchedule=true`、`marketEventCache=true`；`MarketBatch` 在未设置同名 JVM 属性时读取该 marker；`marketEventCache` 用于 CommodityOnMarket 的 eMod 输入缓存。
- `restore` 会先校验备份哈希以及当前 JAR 是否仍是已转换的哈希；任一不匹配就拒绝还原并保留备份/状态。
- 当前 JAR 已被外部修改时可使用 `restore --force`（包装脚本 `-Force`）强制还原；备份损坏时即使 `--force` 也拒绝。
- 相同输入重复 `patch` 前必须先 `restore`；补丁拒绝覆盖已有备份/状态。
- 回退安全性由 `scripts\Test-ConverterRollback.ps1` 自动验证：正常往返、当前 JAR 被改动、强制还原、备份损坏四类。

## 当前验证

- 干净原版候选 JAR（备份副本，SHA-256 `BEEA1C39…`）离线测试：
  - `check`：当前全开 `requiredOk=5/5 runtimeHelpers=15`（含 Market 商品并行与星系到期调度；`CommodityOnMarket` 为 `OPTIONAL_MISMATCH` 按设计跳过）；safe 为 3 个索引必需，aggressive 为 4 个。
  - `patch`：生成转换 JAR + 备份；`restore` 后哈希与原备份一致。
  - 转换后的类在离线验证 JVM 中通过 `Class.forName(..., true)` / `Xverify:all` 类初始化检查（BaseLocation、CampaignEngine、StarSystem、CommodityOnMarket）。
- 当前工作 JAR 的 `check` 通过构建门禁 `CONVERTER_CHECK_OK` / `CONVERTER_AGGRESSIVE_CHECK_OK` / `CONVERTER_ALL_CHECK_OK`。
- `profile=aggressive` 在干净备份 JAR 上 `requiredOk=4/4`（Economy 调度）；`profile=all` 在原始 JAR 副本上 `requiredOk=5/5`（含 Market 商品循环与 CampaignEngine 调度；`runtimeHelpers=15`），`patch` 后 marker 为 `profile=all`，`restore` 哈希与原件一致（`3B8B6A7A…`）。
- `MarketBatch.divisor()` 在转换 JAR 中读到 4，在未转换 JAR 中无 helper。
- 回退验证脚本在干净备份 JAR 副本上通过：`CONVERTER_ROLLBACK_OK` / `ROLLBACK_CASES=4`（正常 patch→restore、当前 JAR 被改动时拒绝 restore、`--force` 还原成功、备份损坏时拒绝且保留状态）。
- **真实游戏验证（2026-12-19）**：把转换后的干净备份 JAR 替换进 live 路径，使用原始 `Miko_Simple.txt` 启动（无 `galaxy-agent.log`）；用户确认进入生涯。新日志未发现 `VerifyError` / `ClassFormatError` / `NoClassDefFoundError` 等；运行中 `jcmd GC.class_histogram` 看到 `perf.galaxy.index.LocationEntityMap` 与 `StarSystemIndex$Snapshot` 已加载。随后停止游戏，并用安全备份还原 live JAR，哈希与测试前一致；live 目录无残留 sidecar。
- 尚未验证：转换后 JAR 的长时间运行、JFR 收益与全 MOD 回归；一次启动不能替代全面的兼容性证明。

- **2026-12-19 全开 live 验证**：从原 JAR 备份（`3B8B6A7A…`）restore 后按 `profile=all` 转换（当前 `28244E0B…`，包含 Market 商品并行、CampaignEngine 星系调度与 eMod 输入缓存），生成新 `.bak`/`.state`；通过已安装的 `Miko_Simple.txt` 启动 45 秒，进程存活，新日志无类加载/栈帧错误；Combat Turbo agent 多数补丁 APPLIED；无新 NPE/初始化错误；已停止测试进程。未进入完整生涯/战斗 A/B。

## 限制与安全

- 仅支持 `0.98a-RC8` 的类形状；形状不匹配会拒绝 patch，不写盘。
- 支持 `safe`、`aggressive`、`all`；`shadow`/`probe` 诊断不嵌入。`all` 的商品并行仅覆盖精确 `CommodityOnMarket`，MOD 子类自动退回主线程。
- 干净原版 `CommodityOnMarket` 没有旧版 `perfHasEMod`/containsKey 形状，当前转换器按设计跳过 fastpath；3 个必需索引补丁不受影响。旧已改动 JAR 若具备对应形状可附加。
- 修改前必须关闭游戏；补丁是本地文件级修改，不是运行时回退。
- 只用于玩家自己合法持有的游戏副本；不要分发原版 JAR、游戏源码或修改后的完整游戏 JAR。公开发布转换器前应取得 Fractal Softworks 的许可。
- 本目录不包含游戏 JAR，也不包含反编译游戏源码；本地反编译参考源码仅放在分析工作区，不进入分发包。