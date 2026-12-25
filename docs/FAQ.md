<p align="right"><a href="FAQ.md">简体中文</a> | <a href="en/FAQ.md">English</a></p>

# 常见问题（FAQ · 0.71 开发版文档）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：`main` 开发版 **0.71.0（占位）**；**0.71 开发版已实现并通过本地离线/场景验收**；Release 未发布、最新正式版仍为 **[v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1)**；真机/用户环境/真实网络未全证；不自动发布。

## 基础
**Q1：现在最新能下载的版本是什么？0.71 发布了吗？**
- 最新正式版是 **v0.70.1**，下载只用 [GitHub Release v0.70.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.70.1) 的 `final.zip` / `mod.zip`。0.71 是 `main` 开发版（版本号 0.71.0 占位），已实现并通过本地离线/场景验收；**Release 未发布、没有下载链接**，不会自动发布或部署。

**Q2：星核收费吗？**
- 完全免费，自有代码 MIT；没有付费版或功能限制。赞助完全自愿，不影响任何功能（见 [README](../README.md) 捐献区）。

**Q3：需要自己装 Java 吗？**
- 需要。0.70.1 不捆绑、不下载、不安装 Java；请自备任意厂商 **Java 17+**（JRE/JDK）。0.71 开发版已实现本机 Java 自动检测/切换界面，但仍不下载、不安装 Java。

**Q4：星核会改存档或删我的配置吗？**
- 安装/更新/修复/兼容修复先备份，失败自动回滚；不会删除 `saves` 与用户配置；卸载默认保留用户配置、`saves` 与 `starcore-data` 备份，只有显式 `-PurgeUserConfig` 才清除用户配置。

## 0.71 开发版已实现功能（本地离线/场景验收通过；Release 未发布）
**Q5：0.71 的“Java 自动检测/切换”怎么用？**
- 已实现：后台扫描 `JAVA_HOME`、`PATH`、游戏 `jre`、注册表（JavaSoft/Adoptium/Microsoft/Zulu/BellSoft/Corretto 等）、常见安装目录与用户 toolchain/`.jdks`，结果缓存并去重，列出候选的版本/厂商/路径；低于 17 给出低版本提示并标为不可用。
- 主页显示当前 Java，点击「更换 Java」可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`/JDK 目录；所选失效会提示并回退自动顺序。当前 0.70.1 只能填写路径，按 `--java` → `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 解析。C# 夹具 8/74/0 含 JavaDiscovery/JavaPreferences 用例；真机/用户环境/真实多 Java 未全证。

**Q6：0.71 的主页会变吗？**
- 已实现：总览 3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（GAME 游戏目录、JAVA 启动环境、COMPONENTS 可选组件）+ 6 个常用磁贴（Java 管理器、组件工坊、Mod 管理器、游戏配置、功能与优化、备份与回滚）；管理员启动、优先启动、更新软件、卸载、激进并行收进「更多/高级」；左侧导航分组。布局已验证：1280×920 不滚动、1000×680 可滚动、无重叠，UI verify 15/15（smoke-pages/uninstall/java、两种分辨率 dump 与截图）；真机/人工全页点击未全证。

**Q7：FleetCounts 是什么？0.71 会修什么？**
- 星核为舰队传感器/强度提供运行时缓存。0.70.1 中该缓存在 `member.getStats()` 为空等情况下可能抛 NPE（空指针），导致崩溃。
- **0.71 开发版已实现**：缓存无法安全计算（空成员、空 `stats`、空成员列表、预期数据异常）时 fail-open，标记不可用/签名不可用并回退原版 `CampaignFleet.updateCounts()`；失效后不复用旧 base 值；`fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；同类缓存（FleetStrength、TacticalModuleStrength、advance 钩子等）一并加固；TestMain 218/0 通过；真机/用户环境未全证；0.70.1 不包含该修复。

**Q8：VramOptimizer（VO）版本匹配是什么？**
- 组件工坊选择 VramOptimizer 时，星核读取当前游戏版本，从 GitHub 官方 Releases 中筛选兼容的 `win-x64-sc.zip` 发行版（过滤 draft/prerelease，并按 `mod_info.json` 目标游戏版本匹配）；无兼容版会给出明确错误，不静默装错版本。
- 0.71 开发版已实现并完成真实网络 Resolve **3/3**：`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`（当次 GitHub API 限额余 36）；C# 夹具 8/74/0 含 VramVersionSelection 用例；真机/更多游戏版本/网络条件未全证；VramOptimizer 的 DDS 转换仍需手动运行它自带的 `DDSCreator.exe`。

**Q9：Moci 的崩溃是怎么回事？星核修好了吗？**
- **已确认事实**：用户反馈 Moci Hi-V 光剑击中风险矿业余晖纳米疫群护盾时，触发 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常，最终 `CombatMain` 退出码 1。Moci 公开仓库 `erenamochizuki/Moci-ShipPack` 的 `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` 中，`SparkRenderer.render` 直接使用 LWJGL；`initGpu` 捕获了异常，但 `render` 的 `finally` 仍调用 `ARBVertexArrayObject.glBindVertexArray(oldVao)`（用户日志栈第 757 行），无上下文时异常逃出并导致整局退出。是否由 FR 渲染线程触发仍在排查，尚未定论。
- **0.71 开发版已实现（本地离线验证，不宣称修复渲染根因）**：Moci RenderGuard 仅对 `Moci_MeleeHitEffects$SparkRenderer` 的 `render`/`cleanup`/`deleteGpu` 方法做 fail-open 兜底——首次 `Throwable` 捕获后禁用该渲染器并只记录一次日志（`MOCI_RENDER_GUARD disabled=true ...`），后续 `render` 直接返回；不修改用户 Mod、不修改其它类/方法、不修复渲染根因；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 218/0 含 2 项新测。是否由 FR 渲染线程触发仍待确认。
- **用户环境未实机验证**；不保证所有用户环境，不把兜底视为已修复渲染问题的承诺。临时规避可查看 [TROUBLESHOOTING.md](TROUBLESHOOTING.md) 的 Moci 小节。

## 使用与组件
**Q10：为什么启动后没有 FR/Hypernova/VramOptimizer？**
- 0.70.1 起组件均为可选、默认不勾选、不强制安装，星核不再提供 `bundled/` 组件包；需要时在组件工坊手动勾选，由星核从官方 Releases 下载。未安装可选组件不影响基本启动；组件运行时兼容性未实机验证。

**Q11：之前用 Miko/JDK25，旧启动文件怎么办？**
- 0.70.1 启动器自建参数，不读取/不生成 `Miko_Simple.txt`、`Miko_Lite.txt`、`Miko_Info.txt`、`vmparams`、`fr.vmparams` 或 argfile；只会把旧 `Miko_Rouge.bat` 备份为 `.bak-galaxykernel-*` 后改写为调用 `GalaxyKernelLauncher.exe`；旧 JDK 目录不会自动删除。0.71 开发版已实现：卸载并勾选「星核引擎本体」（`-RemoveEngine`）时，若当前 `Miko_Rouge.bat` 为星核改写版且存在备份，会恢复最新备份（纳入事务/回滚）；仅删除 Mod 文件夹（`-RemoveModFolder`）不会恢复，详见 [BAKING.md](BAKING.md)。

**Q12：如何校验下载包？**
- 用 Release 资产页或仓库 `SHA256SUMS.txt` 对照；PowerShell 可运行 `Get-FileHash .\StarCore-Engine-v0.70.1-final.zip -Algorithm SHA256`。不要从非官方渠道下载所谓 0.71 包。

## 许可与支持
- 星核自有代码 MIT；第三方声明（Combat Turbo 0.9.5、ASM 等）见 [COMPLIANCE.md](COMPLIANCE.md)；非 Fractal Softworks 官方，不包含游戏本体。
- 赞助自愿、不影响功能：见根 [README](../README.md#支持与捐献) 的支付宝/微信赞赏码。

