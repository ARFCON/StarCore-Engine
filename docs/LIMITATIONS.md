<p align="right"><a href="LIMITATIONS.md">简体中文</a> | <a href="en/LIMITATIONS.md">English</a></p>

# 已知限制与验证缺口（0.80.4 修复版文档）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 验证见 [TESTING.md](TESTING.md) ｜ 未完成见 [UNFINISHED-0.70.1.md](archive/UNFINISHED-0.70.1.md)
> 版本说明：**0.80.4 修复版（当前，2026-12-26）**：修复 0.80.3 实机打开 Refit 面板闪退（并行脚本预分类新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；实际策略覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）。0.80.4 本地验证：构建 exit 0、`TESTS passed=321 failed=0`、C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；详见 [TESTING.md](TESTING.md) §2。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.2 为更早历史。** Vulkan B 仍为实验方案；完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未全证（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## A. 0.80.4 当前限制（含 0.80.2/0.80.3 保留边界与 0.70.1 边界）
- **Java 由用户自备**：不捆绑、不下载、不安装 Java；需自备任意厂商 Java 17+（JRE/JDK）。低于 17 阻止启动；找不到 Java 仅提示并阻止启动，不自动修复。0.80.2 起已提供本机 Java 检测/切换界面（0.80.4 保留）（后台扫描、缓存、低版本提示），但仍不下载、不安装 Java。
- **启动参数自建**：启动器自行构造 classpath、主类、`--add-opens`、agents、safe mode 与内存参数；不再读取/生成 `Miko_Simple.txt`、`Miko_Lite.txt`、`Miko_Info.txt`、`vmparams`、`fr.vmparams` 或 argfile。
- **旧启动文件**：仅旧 `Miko_Rouge.bat` 会备份为 `.bak-galaxykernel-<时间戳>` 并改写为调用 `GalaxyKernelLauncher.exe`；其它旧启动文件不读取/不改写/不删除；旧 JDK 目录不自动清理。
- **通用组件不随包**：不提供 `bundled/`；FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制；仅在组件工坊手动勾选后从 GitHub 官方 Releases 下载；组件运行时兼容性未实机验证。
- **VIC 兼容修复**：`id=vic` 且缺 `alcoholism` 时备份并删除 `special_items.csv` 中的 `AlcoholItemPlugin` 行（幂等）；未在真实 VIC 环境端到端验证。
- **占用检测**：安装/更新/配置写入前检测游戏进程与只读文件；星核自身 exe 与转换器 Java 不计为游戏进程；真实并发场景未实测。
- **未实机边界**：完整游戏流程/92 Mod/旧存档/战斗/GPU 帧时/GC/4K/性能 A/B 未验；真实安装器/卸载/自更新端到端未验；WinForms 全页人工点击未验；组件真实网络下载与运行时兼容未验。

## B. 0.80.2 起保留项与未证边界（0.80.4 当前；0.80.2 已发布历史；本地离线/场景验收与用户实机 A/B 通过）
- **0.80.4 并行覆盖与残余**：Refit 闪退已修复；实际策略覆盖 848 脚本 = 771 main / 77 parallel（0.80.3 为 479/369；新增 main 292 = direct/hierarchy 223 + helper-only 69；helper 扫描是主要保守代价）；同轮其它并行风险（`UW_MarketRiggerScript` NPE、`PortsideBarData` CME 等）由单脚本隔离兜底，未逐一修复；Refit 修复后长跑/帧耗/间接引用长期隔离/真实 Mod 组合未证。
- **Java 自动检测/切换**：已实现——后台扫描本机已有 Java 并缓存结果，候选去重、低于 17 给出低版本提示/标记不可用；主页显示当前 Java，可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`，失效时回退自动顺序；不下载不安装。C# 夹具 17/17、263/0 含 JavaDiscovery/JavaPreferences 用例；真实多 Java 环境/用户环境未全证。
- **主页与菜单整合**：已实现——3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（游戏目录/Java/可选组件）+ 6 个常用磁贴（Java 管理器/组件工坊/Mod 管理器/游戏配置/功能与优化/备份与回滚）；更多/高级收纳与左侧导航分组；1280×920 不滚动、1000×680 可滚动、无重叠；UI verify 35/35（`smoke-pages`/`uninstall`/`java`、两种分辨率 dump 与截图）；真机/人工全页点击未全证。
- **FleetCounts 及同类缓存回退**：已实现 fail-open——无法安全计算（空成员/空 `stats`/空成员列表/预期数据异常）时失效并回退原版、不复用旧值；`fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；同类缓存（FleetStrength/TacticalModuleStrength/advance 钩子等）一并加固；TestMain 313/0 通过；0.70.1 不包含此修复；真机/用户环境未全证。
- **VO 版本匹配**：已实现按游戏版本匹配官方 VramOptimizer 发行版并完成真实网络 Resolve 3/3（`0.98a-RC8 → v1.0.48`、`0.98.5a-RC3 → v1.0.51`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36）；C# 夹具 17/17、263/0 含 VramVersionSelection 用例；无兼容版明确报错；真机/更多版本/网络条件未全证；DDS 转换仍需手动 `DDSCreator.exe`。
- **Moci RenderGuard**：已实现（本地离线验证）——仅对已确认的 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常涉及的 `render`/`cleanup`/`deleteGpu` 做 fail-open 兜底；首次 `Throwable` 捕获后禁用该渲染器并仅记录一次日志，后续 `render` 直接返回；不修复渲染根因、不修改用户 Mod、不修改其它类/方法；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 313/0 含 2 项新测；是否由 FR 线程触发仍待确认；用户环境未实机验证，不保证所有用户环境。详见 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)。
- **卸载改动（S10，0.80.2）**：已实现并通过本地离线/场景验收——`-RemoveFr` 移除 9 个 FR 活动文件（备份与 `fr-resource-cache` 保留，仅 `-PurgeUserConfig` 清缓存）；`-RemoveModFolder` 仅删 `mods/galaxy-kernel` 与 enabled id；`-RemoveEngine` 完整清理并在星核改写签名+备份存在时恢复最新 `Miko_Rouge.bat`（`restore-miko-bat`/`UNINSTALL-MIKO-BAT`，事务+回滚）；UI 恢复 JAR 联动与文案更新；`Test-GalaxyEnv -SkipPwsh` 497/0、FastVerify 500/0 × 2、UI verify 35/35 通过；真机端到端未全证。
- **发布边界**：0.80.4 为当前修复版（Refit 闪退修复）；本地构建/离线测试/独立只读复核通过（build exit 0、TESTS 321/0、C# 334/0、FastVerify 65.32s）；**0.80.4 已发布、资产已上传并部署 D/A；用户 0.80.4 完整发布包实机复测待完成；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）**；0.80.3（2026-12-26 已发布并部署 D/A）与 0.80.2（2026-12-26 已发布）为历史；Refit 修复后长跑、同轮其它并行风险、完整游戏流程、GPU 帧时基准、旧存档/92 Mod 全量回归、真实卸载/自更新端到端、组件真实网络下载未证；Vulkan B 仍为实验方案（见下节 B.1）。

## B.1 Vulkan B（Mesa Zink）与 0.80.2 起保留限制（未证边界）
- **Vulkan B 仍为实验方案**：战斗时可能轻微卡顿/CPU 上升，更可能来自 Zink GL→Vulkan 翻译/管线开销；用户实机 A/B 显示关 `opaquePresent` 无差异（UI 半透明为预期）、关 `genirBatch` 差不多/主观略顺（未证明）、临时移除 `fr.jar` **明显更卡** → 保留 FR、透明守卫与默认优化。A/B 为主观体感，不是仪器化基准；**无真实游戏 GPU 帧时/CPU 量化基准**，不承诺性能收益。
- **透明守卫边界**：`OpaqueSwapGuard` 在 Zink 下把默认帧缓冲 alpha 清为 1.0（RGB 不变）；独立探针约 3–6µs/帧，RGBA（64,127,191,127→…255）与原生/Zink 正确性验证通过；用户确认默认启动器/游戏 UI 不透明。未覆盖所有 Mod/自定义 GL 后处理/全部分辨率与 GPU 驱动（实测环境为 RTX 4060 Laptop、Mesa 26.3.3）；`opaquePresent=false` 会重新半透明（仅诊断用）。
- **Mesa 载荷不随包分发**：Vulkan B 依赖本地 Mesa Zink 载荷，不包含在仓库/发布包中；不同 GPU/驱动/其他 Mesa 版本未验证；Vulkan B 不能等同于正式 GL 路径作兼容承诺。
- **配置键**：`opaquePresent=true`（Vulkan B 透明守卫）、`genirBatch=true`（FR 命令合批），0.80.2 起共 79 键（0.80.4 保留）；修改后需重启游戏；`genirBatch=false` 的主观略顺未证明。
- **折叠小球/UI**：只移除窗口置顶（`TopMost=false`/Owner），保留小球并修复启动折叠图形；UI 35/35 使用 `-SkipScreenshots`（核对 `TopMost` 与页面文案），未重跑全部人工点击/4K 截图；外置 Swing 对话框（r11）实机全流程未全证。
- **并行/参战**：六项激进并行默认开启（owner 分区锁/会话级回退/旧回退日志归档），本地测试与用户实机 A/B 有限；完整战役/92 Mod 全量/旧存档回归未测；玩家舰船 `crewComposition` 保留修复在用户环境仅有限验证。
- **游戏内推荐/临时存档**：`InteractionDialog` 的 Vulkan B 推荐与 5 步引导已实现；普通遭遇使用 `save_StarCoreBattleTemp`，战役任务/直接战斗/模拟战跳过；真实存档兼容/完整流程未全证。
- **署名/借鉴合规**：自研 Vulkan B 模块署名 `StarCore Engine / ARFCON`（ARFCON/StarCore-Engine），借鉴/复制/改写/再分发须保留署名与来源链接 https://github.com/ARFCON/StarCore-Engine 并遵守 MIT；详见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。Mesa Zink 为第三方 MIT 本地载荷；未做法律审查。

## C. 底层不变式与历史坑
- **不可改写 `BaseCampaignEntity`**：其字节码含非法方法名，代理改写会触发 `ClassFormatError`；`TagIndex` 只做帧级缓存并保留 shadow 对照。
- **钩子不调用 `CampaignEngine.getInstance()`**：可能触发懒构造；`CampaignEntityIdMap` 通过反射读取静态字段，为空时跳过。
- **绕过 hooks 的写入**：直接改内部集合可能让 ID/tag 缓存短暂过期；新增路径必须有 shadow/重建与回归。
- 历史 0.50–0.62 限制与踩坑原文见 [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md)（仅追溯）。

