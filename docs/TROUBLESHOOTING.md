<p align="right"><a href="TROUBLESHOOTING.md">简体中文</a> | <a href="en/TROUBLESHOOTING.md">English</a></p>

# 故障排查（0.80.4 修复版文档）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：**0.80.4 修复版（当前，2026-12-26）**：修复 0.80.3 实机打开 Refit 面板闪退（并行脚本预分类新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；实际策略覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）。0.80.4 本地验证：构建 exit 0、`TESTS passed=321 failed=0`、C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；详见 [TESTING.md](TESTING.md) §2。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.2 为更早历史。** Vulkan B 仍为实验方案；完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未全证（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 0. 先做这四件事
1. 确认游戏根目录正确（包含 `starsector-core`）且关闭了游戏与官方启动器。
2. 确认本机有 Java 17+；记录 Java 路径/版本（`java -version`）。
3. 备份 `mods/galaxy-kernel/config`、`saves` 与 `starcore-data`（如存在）。
4. 保留日志与报错：`starsector.log`、启动器/控制台日志、`starcore-data/backups` 最新备份目录；不要只发截图不带日志。

## 1. Java 相关
**现象：提示找不到 Java 或版本低于 17。**
- 0.70.1 按 `--java` → 配置 `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 选择；低于 17 阻止启动。安装任意厂商 JRE/JDK 17+，或在设置中填写 `javaPath`（留空自动）。
- `jcmd.exe` 仅当它与所选 Java 同目录时启用，否则日志记录跳过，不影响启动。
- **0.80.2 起已提供（0.80.4 保留）**：主页显示当前 Java 与检测数量；「更换 Java」后台扫描并缓存本机候选（低版本 <17 给出提示/标记不可用），可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`；所选失效提示并回退自动顺序；C# 夹具 17/17、263/0 含相关用例；真机/用户环境/真实多 Java 未全证。

## 2. 启动失败（ClassFormatError / DisplayManager）
- 0.70.1 已补回启动参数：`-noverify`、`-XX:+UnlockDiagnosticVMOptions`、`-XX:-BytecodeVerificationLocal`、`-XX:-BytecodeVerificationRemote` 与 `-Djava.util.Arrays.useLegacyMergeSort=true`。
- 若出现 `ClassFormatError: Illegal method name "new.super"` 或 `Comparison method violates its general contract!`，请确认使用 v0.80.4，不要用旧版启动器或旧 `Miko_Rouge.bat`；保留旧 `Miko_Rouge.bat.bak-galaxykernel-*` 备份。
- 原版 `starsector.exe` 的 `vmparams` 不由星核读取；如它被旧工具改坏，可备份后恢复为原版单行内容。

## 3. LunaLib frfix / 字体 DDS 缓存
- 0.70.1 在安装/修复/更新时：若 LunaLib 引用 `frfix.CsvFix` 而核心 JAR 缺类，会先备份核心 JAR 与状态再注入 `frfix/CsvFix.class`；若 `mods/DDSCache` 存在过期/缺失字体缓存，会先备份再清理让游戏重建。
- 如启动前日志出现 `COMPAT_WARN`，为只读提醒，不阻止启动、不改文件；若自动修复失败或回滚，保留 `starcore-data/backups` 与日志并反馈。

## 4. Moci 无 OpenGL 上下文崩溃（仅已证实事实）
**现象/确认**：用户反馈 Moci Hi-V 光剑命中风险矿业余晖纳米疫群护盾时触发 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常，最终 `CombatMain` 退出码 1。
- 公开源码 `erenamochizuki/Moci-ShipPack` → `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java`：`SparkRenderer.render` 直接使用 LWJGL；`initGpu` 捕获了异常，但 `render` 的 `finally` 仍调用 `ARBVertexArrayObject.glBindVertexArray(oldVao)`（用户日志栈第 757 行），无上下文时异常逃出导致整局退出。
- 是否由 FR 渲染线程触发**仍在排查**，尚无定论。
- **0.80.2 起已包含（0.80.4 保留；本地离线验证，不宣称修复渲染根因）**：Moci RenderGuard 仅对 `Moci_MeleeHitEffects$SparkRenderer` 的 `render`/`cleanup`/`deleteGpu` 方法做 fail-open 兜底——首次 `Throwable` 捕获后禁用该渲染器并只记录一次日志（`MOCI_RENDER_GUARD disabled=true ...`），后续 `render` 直接返回；不修改用户 Mod、不修改其它类/方法、不修复渲染根因；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 313/0 含 2 项新测。是否由 FR 渲染线程触发仍待确认，不提供 FR 版本/加载检测或安全回退承诺。
- **用户环境未实机验证**；不保证所有用户环境。临时规避建议：更新 Moci 与 FR 到官方最新版本；避免触发该组合；如崩溃涉及该栈，备份后可以安全模式启动或先暂时停用相关 Mod/组件，再向对应 Mod/组件作者反馈（不要删除用户存档；不要随意改游戏 JAR）。

## 5. FleetCounts / 运行时缓存崩溃
- 0.70.1 中 `FleetCounts` 缓存在 `member.getStats()` 为空等情况下可能抛 NPE。
- **0.80.2 起已提供（0.80.4 保留）**：无法安全计算时 fail-open 并回退原版 `CampaignFleet.updateCounts()`，不复用旧 base 值；同类缓存（FleetStrength、TacticalModuleStrength、advance 钩子等）一并加固；TestMain 313/0 含空成员/空 stats/异常/恢复等回归用例；`fleetCacheMetrics`（默认 `false`）可开启观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）。0.70.1 不包含该修复；真机/用户环境未全证；如遇相关日志栈，保留崩前日志与存档备份后反馈。

## 6. 组件 / VramOptimizer
- FR / Hypernova / VramOptimizer 为可选、默认不安装；组件工坊手动勾选后从 GitHub 官方 Releases 下载，网络失败/限流时保留现有可用版本，不阻塞已安装星核的启动。
- VramOptimizer 按当前游戏版本选择兼容的 `win-x64-sc.zip`；0.80.2 起已提供（0.80.4 保留）并完成真实网络 Resolve **3/3**（`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`；当次 GitHub API 限额余 36）；C# 夹具 17/17、263/0 含 VramVersionSelection 用例；真机/更多版本/网络条件未全证。无兼容版或下载失败会明确报错；DDS 转换需手动运行 `DDSCreator.exe`。

## 7. 安装/升级/卸载问题
- 安装/更新前关闭游戏与启动器；若提示占用，检查星核自身程序与转换器进程不被误判（0.70.1 已修）；真实并发场景未实测。
- 从旧版 properties 状态首次升级 0.70.1 曾出现 `patch-jar` 失败并自动回滚；保留 `starcore-data/backups` 后重试，并记录日志。
- 卸载修复（S10，0.80.2 起已提供（0.80.4 保留）并通过本地离线/场景验收（整合 0.80.0 十轮与 r11/r12 热修））：`-RemoveFr` 移除 9 个 FR 活动文件（备份与 `fr-resource-cache` 保留）；`-RemoveModFolder` 仅删 mod 文件夹与 enabled id；`-RemoveEngine` 完整清理并在星核改写签名+备份存在时恢复最新 `Miko_Rouge.bat`（事务+回滚）；UI 恢复 JAR 联动与文案更新。`Test-GalaxyEnv -SkipPwsh` 497/0、FastVerify 500/0 × 2、UI verify 35/35 通过；真机端到端未全证。如遇卸载残留，请保留日志与备份，按 [INSTALL.md](INSTALL.md) 的卸载开关选择相应选项（`-DryRun` 可先预演）。

## 8. Vulkan B（Mesa Zink）/ 折叠小球 / 并行安全回退
- **UI 半透明**：确认使用 0.80.4、`render-backend` 为 `mode=vulkan`/`backend=vulkan`，`mods/galaxy-kernel/config/galaxy-kernel.properties` 中 `opaquePresent=true`；保存进度、完全退出并用星核启动器重启。0.80.2 起（0.80.4 保留）的 `OpaqueSwapGuard` 会在 Zink 下把默认帧缓冲 alpha 清为 1.0（RGB 不变），独立探针与 RGBA 验证通过；若仍透明，切回 GL 并把日志/配置附到反馈。不要用旧版启动器或直接运行 `starsector.exe`。
- **战斗轻微卡顿/CPU 升高**：Vulkan B 仍为实验方案，剩余卡顿更像 Zink GL→Vulkan 翻译/管线开销；A/B 实测关 `opaquePresent` 无差异、关 `genirBatch` 差不多/主观略顺（未证明）、临时移除 `fr.jar` **明显更卡** → **保留 FR、透明守卫与默认优化**，不要删除 `fr.jar`；可自行用 `genirBatch=false` 做 A/B（改后重启），但无 GPU 帧时基准，不承诺性能收益。
- **折叠小球/置顶异常**：确认使用 0.80.4；折叠小球只移除 `TopMost`（应为 `TopMost=false`/Owner），保留小球并修复启动折叠图形；渲染模式对话框为外置置顶 Swing（r11）。若仍异常，记录 `uplink-no-topmost`/UI 日志并反馈。
- **并行安全回退**：六项激进并行默认开启，`ParallelLocks` 按依赖 owner 分区、会话级回退并归档旧回退日志；出现异常/回退时保留日志与存档备份并反馈。普通遭遇临时档为 `save_StarCoreBattleTemp`，战役任务/直接战斗/模拟战跳过，不覆盖用户进度档。
- **署名**：自研 Vulkan B 模块署名与借鉴要求见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。

## 9. 如何反馈
- 提供：游戏版本、星核版本（0.80.4，必要时附构建/日志版本）、复现步骤、`starsector.log` 相关栈、星核日志/备份目录列表、已装 Mod 与可选组件版本。
- 不要上传个人隐私或完整游戏本体；不要在公开 issue 中粘贴带本地用户名的完整路径（可替换为占位符）。
- 更多问答见 [FAQ.md](FAQ.md)；版本边界见 [LIMITATIONS.md](LIMITATIONS.md)。

