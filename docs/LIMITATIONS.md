# 已知限制与坑（0.70.1）

> Stale: 2026-12-23 已复核 ｜ 当前状态以 [INDEX.md](../INDEX.md) 为准 ｜ 验证见 [TESTING.md](TESTING.md) ｜ 未完成见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md)
> 单一源入口：[INDEX.md](../INDEX.md)

## 0.70.1 当前限制

- **Java 由用户自备**：星核不捆绑、不下载、不安装 Java；用户需准备任意 Java 17+（JRE/JDK，任意厂商）。低于 17 会阻止启动；找不到 Java 时只告警并阻止启动，不自动修复。
- **启动参数自建**：启动器自行构造 classpath、主类、`--add-opens`、agents、`--safe-mode` 与内存参数；内存读写 `mods/galaxy-kernel/config/galaxy-kernel.properties` 的 `memoryMinMb`/`memoryMaxMb`。不再读取或生成 `Miko_Simple.txt` / `Miko_Lite.txt` / `Miko_Info.txt` / `vmparams` / `fr.vmparams`，也不读取任何 argfile。
- **旧启动文件**：仅对旧 `Miko_Rouge.bat` 做备份（`.bak-galaxykernel-<时间戳>`）并改写为调用 `GalaxyKernelLauncher.exe`；其它旧启动文件不读取、不改写、不删除；旧 JDK 目录（如 `jdk-25`/`jdk-28+13`）也不会被自动清理。
- **组件不随包**：不提供 `bundled/` 组件包、不内置组件 zip；FR / Hypernova / VramOptimizer 均为可选、默认不勾选、不强制安装。仅在组件工坊手动勾选后，才通过官方最新版渠道（GitHub Releases API）下载安装；组件运行时兼容性未实机验证。
- **VIC 兼容修复**：在 `id=vic` 且缺少 `alcoholism` 时备份并删除 `special_items.csv` 中的 `AlcoholItemPlugin` 行（幂等）；未在真实 VIC 环境中端到端验证。
- **占用检测**：安装/更新/配置写入前会检测游戏进程和只读文件；星核自身 exe（`GalaxyKernel*`）与转换器 Java 不计为游戏进程。真实并发场景未实测。
- **`jcmd.exe` 线程绑定**：仅当所选 Java 同目录存在 `jcmd.exe` 时启用，否则日志记录跳过（不影响启动）。
- **未实机**：未启动真实游戏；完整游戏/92 Mod/旧存档/战斗/GPU 帧时/GC/4K/性能 A/B 未验；真实安装器/卸载/自更新端到端未验；WinForms 界面全页人工点击未验。
- **历史遗留**：0.70.0 及更早的旧启动文件、JDK25/JDK28 相关历史说明只保留在 CHANGELOG/归档中，不作为 0.70.1 现状依据；0.62 已发布包的第三方许可风险说明见 COMPLIANCE。

## 底层不变式与历史坑

- **不可改写 `BaseCampaignEntity`**：其字节码含非法方法名，代理改写会触发 `ClassFormatError`；`TagIndex` 只做帧级缓存并保留 shadow 对照。
- **钩子不调用 `CampaignEngine.getInstance()`**：可能触发懒构造；`CampaignEntityIdMap` 通过反射读取静态字段，为空时跳过。
- **绕过 hooks 的写入**：直接改内部集合可能使 ID/tag 缓存短暂过期；新增路径必须有 shadow/重建与回归。
- 历史 0.50–0.62 限制与踩坑原文见 [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md)（仅追溯，不作现状依据）。

