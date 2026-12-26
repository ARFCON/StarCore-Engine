<p align="right"><a href="FAQ.md">简体中文</a> | <a href="en/FAQ.md">English</a></p>

# 常见问题（FAQ · 0.80.4 修复版文档）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：**0.80.4 修复版（当前，2026-12-26）**：修复 0.80.3 实机打开 Refit 面板闪退（并行脚本预分类新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；实际策略覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）。0.80.4 本地验证：构建 exit 0、`TESTS passed=321 failed=0`、C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；详见 [TESTING.md](TESTING.md) §2。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.2 为更早历史。** Vulkan B 仍为实验方案；完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未全证（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 基础
**Q1：现在最新能下载的版本是什么？0.80.4 发布了吗？**
- 最新修复版是 **v0.80.4**（2026-12-26，修复 0.80.3 的 Refit 面板闪退）；下载见 GitHub Release `v0.80.4` 与 `SHA256SUMS.txt`（已发布）；0.80.3 为上一正式版历史；0.80.0/0.71 为历史开发名，不再单独提供下载；不要从非官方渠道下载旧开发包。

**Q2：星核收费吗？**
- 完全免费，自有代码 MIT；没有付费版或功能限制。赞助完全自愿，不影响任何功能（见 [README](../README.md) 捐献区）。

**Q3：需要自己装 Java 吗？**
- 需要。0.70.1 不捆绑、不下载、不安装 Java；请自备任意厂商 **Java 17+**（JRE/JDK）。0.80.2 起已提供本机 Java 自动检测/切换界面（0.80.4 保留），但仍不下载、不安装 Java。

**Q4：星核会改存档或删我的配置吗？**
- 安装/更新/修复/兼容修复先备份，失败自动回滚；不会删除 `saves` 与用户配置；卸载默认保留用户配置、`saves` 与 `starcore-data` 备份，只有显式 `-PurgeUserConfig` 才清除用户配置。

## 0.80.2 起保留功能（0.80.4 当前；0.80.2 已发布历史；本地离线/场景验收与用户实机 A/B 通过）
**Q5：0.80.2 的“Java 自动检测/切换”怎么用？**
- 已实现：后台扫描 `JAVA_HOME`、`PATH`、游戏 `jre`、注册表（JavaSoft/Adoptium/Microsoft/Zulu/BellSoft/Corretto 等）、常见安装目录与用户 toolchain/`.jdks`，结果缓存并去重，列出候选的版本/厂商/路径；低于 17 给出低版本提示并标为不可用。
- 主页显示当前 Java，点击「更换 Java」可保存 `javaPath`、恢复自动、重新检测、浏览 `java.exe`/JDK 目录；所选失效会提示并回退自动顺序。0.80.2 起已提供本机 Java 自动发现/切换界面（0.80.4 保留）；仍按 `--java` → `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 解析。C# 夹具 17/17、263/0 含 JavaDiscovery/JavaPreferences 用例；真机/用户环境/真实多 Java 未全证。

**Q6：0.80.2 的主页会变吗？**
- 已实现：总览 3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（GAME 游戏目录、JAVA 启动环境、COMPONENTS 可选组件）+ 6 个常用磁贴（Java 管理器、组件工坊、Mod 管理器、游戏配置、功能与优化、备份与回滚）；管理员启动、优先启动、更新软件、卸载、激进并行收进「更多/高级」；左侧导航分组。布局已验证：1280×920 不滚动、1000×680 可滚动、无重叠，UI 35/35（`-SkipScreenshots`，核对 `TopMost` 与页面文案；两种分辨率布局已验证）；真机/人工全页点击未全证。

**Q7：FleetCounts 是什么？0.80.2 修了什么？**
- 星核为舰队传感器/强度提供运行时缓存。0.70.1 中该缓存在 `member.getStats()` 为空等情况下可能抛 NPE（空指针），导致崩溃。
- **0.80.2 起已提供（0.80.4 保留）**：缓存无法安全计算（空成员、空 `stats`、空成员列表、预期数据异常）时 fail-open，标记不可用/签名不可用并回退原版 `CampaignFleet.updateCounts()`；失效后不复用旧 base 值；`fleetCacheMetrics`（默认 `false`）控制观测计数与限频失败日志（`fleet-cache-metrics.log`，每进程最多 64 行、每 5 秒 1 行）；同类缓存（FleetStrength、TacticalModuleStrength、advance 钩子等）一并加固；本地测试 313/0 通过；0.80.2 起已包含该修复（0.70.1 不含）；真机/用户环境未全证。

**Q8：VramOptimizer（VO）版本匹配是什么？**
- 组件工坊选择 VramOptimizer 时，星核读取当前游戏版本，从 GitHub 官方 Releases 中筛选兼容的 `win-x64-sc.zip` 发行版（过滤 draft/prerelease，并按 `mod_info.json` 目标游戏版本匹配）；无兼容版会给出明确错误，不静默装错版本。
- 0.80.2 起已提供（0.80.4 保留）并完成真实网络 Resolve **3/3**：`0.98a-RC8 → v1.0.48（0.98a-RC5）`、`0.98.5a-RC3 → v1.0.51（0.98.5a-RC3）`、`0.99a → 无兼容版错误`（当次 GitHub API 限额余 36）；C# 夹具 17/17、263/0 含 VramVersionSelection 用例；真机/更多游戏版本/网络条件未全证；VramOptimizer 的 DDS 转换仍需手动运行它自带的 `DDSCreator.exe`。

**Q9：Moci 的崩溃是怎么回事？星核修好了吗？**
- **已确认事实**：用户反馈 Moci Hi-V 光剑击中风险矿业余晖纳米疫群护盾时，触发 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常，最终 `CombatMain` 退出码 1。Moci 公开仓库 `erenamochizuki/Moci-ShipPack` 的 `src/data/scripts/weapons/melee/Moci_MeleeHitEffects.java` 中，`SparkRenderer.render` 直接使用 LWJGL；`initGpu` 捕获了异常，但 `render` 的 `finally` 仍调用 `ARBVertexArrayObject.glBindVertexArray(oldVao)`（用户日志栈第 757 行），无上下文时异常逃出并导致整局退出。是否由 FR 渲染线程触发仍在排查，尚未定论。
- **0.80.2 起已提供（0.80.4 保留；本地离线验证，不宣称修复渲染根因）**：Moci RenderGuard 仅对 `Moci_MeleeHitEffects$SparkRenderer` 的 `render`/`cleanup`/`deleteGpu` 方法做 fail-open 兜底——首次 `Throwable` 捕获后禁用该渲染器并只记录一次日志（`MOCI_RENDER_GUARD disabled=true ...`），后续 `render` 直接返回；不修改用户 Mod、不修改其它类/方法、不修复渲染根因；可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；离线 TestMain 313/0 含 2 项新测。是否由 FR 渲染线程触发仍待确认。
- **用户环境未实机验证**；不保证所有用户环境，不把兜底视为已修复渲染问题的承诺。临时规避可查看 [TROUBLESHOOTING.md](TROUBLESHOOTING.md) 的 Moci 小节。

## 使用与组件
**Q10：为什么启动后没有 FR/Hypernova/VramOptimizer？**
- 0.70.1 起组件均为可选、默认不勾选、不强制安装，星核不再提供 `bundled/` 组件包；需要时在组件工坊手动勾选，由星核从官方 Releases 下载，或使用本地 zip 导入。未安装可选组件不影响基本启动；组件运行时兼容性未实机验证。0.80.2 A/B 实测临时移除 `fr.jar` 明显更卡，**建议保留 FR**，不要删除。

**Q11：之前用 Miko/JDK25，旧启动文件怎么办？**
- 0.70.1 启动器自建参数，不读取/不生成 `Miko_Simple.txt`、`Miko_Lite.txt`、`Miko_Info.txt`、`vmparams`、`fr.vmparams` 或 argfile；只会把旧 `Miko_Rouge.bat` 备份为 `.bak-galaxykernel-*` 后改写为调用 `GalaxyKernelLauncher.exe`；旧 JDK 目录不会自动删除。0.80.2 起已提供（0.80.4 保留）：卸载并勾选「星核引擎本体」（`-RemoveEngine`）时，若当前 `Miko_Rouge.bat` 为星核改写版且存在备份，会恢复最新备份（纳入事务/回滚）；仅删除 Mod 文件夹（`-RemoveModFolder`）不会恢复，详见 [BAKING.md](BAKING.md)。

**Q12：如何校验下载包？**
- 用 Release 资产页或仓库 `SHA256SUMS.txt` 对照；PowerShell 可运行 `Get-FileHash .\StarCore-Engine-v0.80.4-final.zip -Algorithm SHA256`。不要从非官方渠道下载所谓 0.80.4 或历史开发包。

**Q13：Vulkan B（Mesa Zink）是什么？为什么 UI 会半透明/战斗有点卡？**
- Vulkan B 是 0.80.2 起提供（0.80.4 保留）的**实验性**渲染后端：通过本地 Mesa Zink 载荷（Mesa 26.3.3，不随仓库/发布包分发）把 GL 调用翻译到 Vulkan；首次选择后需保存进度、完全退出并用星核启动器重启，游戏内 `InteractionDialog` 会给出 5 步引导。
- **UI 半透明修复**：`OpaqueSwapGuard` 仅在 Zink 启动时注册，在 `ContextGL.swapBuffers()` 前把默认帧缓冲 alpha 清为 1.0（RGB 不变、恢复裁剪/颜色掩码/FBO）；独立探针约 3–6µs/帧，RGBA 正确性验证通过；普通 GL 不受影响。若仍透明，确认使用 0.80.4、`render-backend` 为 vulkan、`opaquePresent=true`，保存退出重启；仍有问题请切回 GL 并保留日志。
- **卡顿 A/B（用户实机）**：关 `opaquePresent` 与之前差不多（UI 变半透明为预期）；关 `genirBatch` 也差不多/主观顺一丢丢（未证明）；临时移除 `fr.jar` **明显更卡** → **保留 FR、守卫与默认优化（`opaquePresent=true`、`genirBatch=true`）**；剩余轻微卡顿/CPU 上升更像 Zink 翻译/管线开销，尚无 GPU 帧时基准。
- 配置键共 79 个，位于 `mods/galaxy-kernel/config/galaxy-kernel.properties`；改后需重启。Vulkan B 仍为实验方案，不能按正式 GL 路径作性能承诺。

**Q14：0.80.2 起（0.80.4 保留）的折叠小球、并行、玩家舰船与署名有什么变化？**
- **折叠小球**只移除窗口置顶（`TopMost=false`/Owner），保留小球并修复启动即折叠的图形；外置置顶 Swing `DesktopModeDialog`（r11）与游戏内对话框提供模式选择。
- **六项激进并行默认开启**（campaign/market/manager/entity/script/mergeMarketPhases），`ParallelLocks` 按依赖 owner 分区、会话级回退与旧回退日志归档；出现异常可回退原版路径，但完整流程/92 Mod 全量未测。
- **玩家舰船** `crewComposition` 保留修复可参战；HUD 显示 `FPS + AllCore Idle`；`RENDER_FABRIC` 在 FR 存在或 Vulkan B 时默认关闭。
- **自研 Vulkan B 署名与借鉴要求**：14 个自研相关文件头已加入 `StarCore Engine / ARFCON` 署名（Copyright (c) 2026 StarCore Engine Contributors，来源 https://github.com/ARFCON/StarCore-Engine ，MIT）；**借鉴、引用、复制、改写或再分发请保留署名与来源链接并遵守 MIT**；详见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。

## 许可与支持
- 星核自有代码 MIT；第三方声明（Combat Turbo 0.9.5、ASM 等）见 [COMPLIANCE.md](COMPLIANCE.md)；非 Fractal Softworks 官方，不包含游戏本体。
- **自研 Vulkan B 署名与借鉴要求**：署名 `StarCore Engine / ARFCON`，来源 https://github.com/ARFCON/StarCore-Engine ，借鉴/复制/改写/再分发须保留署名与来源链接并遵守 MIT；详见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。Mesa Zink 为第三方 MIT 本地载荷，不随包分发。
- 赞助自愿、不影响功能：见根 [README](../README.md#支持与捐献) 的支付宝/微信赞赏码；图片位于 `docs/assets/donate-alipay.jpg`、`docs/assets/donate-wechat.png`。

