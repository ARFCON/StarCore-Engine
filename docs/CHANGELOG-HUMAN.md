# 更新日志 · 人话版

> Stale: 2026-12-25 已复核 ｜ 当前版本 **0.70.1**：已发布 GitHub Release v0.70.1（tag v0.70.1）；本地验证、本地打包并已部署本机 live 与本地发布区；已用新启动器在 D 新装实机启动到 Starsector 主菜单并截图（中文正常），C 更新后也可正常进入游戏（用户确认）；完整游戏流程由用户自行验证；0.70.0 与 0.62.0 历史见下文。
> 单一源入口：[INDEX.md](../INDEX.md)

这里只说每个版本改了什么、对你有什么影响。0.50/0.60 旧细节归档在 [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)。

## 0.70.1（已发布 GitHub Release v0.70.1；本地验证、本地打包并已本地部署）

- **装/修/更新时自动修两处兼容问题（2026-12-24 增量，版本仍 0.70.1）**：如果已装 LunaLib 需要 `frfix` 而核心 JAR 缺类，星核会先备份，再把项目自带的 `frfix/CsvFix.class` 注入 `starfarer_obf.jar`（不改原版 LunaLib）；如果 `mods/DDSCache` 的字体缓存与源 PNG 尺寸不符或缺失，会自动备份并清理过期字体条目（D 故障重放自动修 12 条 + 注入 frfix；C 首次启动 Hypernova 转 HD 字体后自动清 11 条）。启动前只读检查，发现问题写 `COMPAT_WARN` 提醒但仍允许启动、不改文件。- **Java 不用装星核的包了**：不再强制安装 Java 25，也不下载、不捆绑任何 Java；只要你电脑上已有任意 Java 17+（JRE/JDK、任意厂商）就行。启动器会按 `--java` → 设置里的 `javaPath` → 游戏目录 `jre\bin\java(w).exe` → `JAVA_HOME` → `PATH` 自动找；低于 17 会提示并阻止启动。
- **启动参数由星核自己拼好直接传给 Java**：不再读或写 `Miko_Simple.txt`、`Miko_Lite.txt`、`vmparams`、`fr.vmparams` 和 argfile；内存从设置里写入 `galaxy-kernel.properties` 的 `memoryMinMb`/`memoryMaxMb`；安全模式也直接传参。`jcmd.exe` 只有 Java 同目录真有才启用。
- **新安装启动失败修复**：全新 0.98a-RC8 的 `StarfarerLauncher` 里有 Java 17+ 校验器不接受的混淆方法名，原版启动会带 `-noverify` 和两条 `BytecodeVerification` 关闭参数；启动器界面还会因缺少 `-Djava.util.Arrays.useLegacyMergeSort=true` 在 `DisplayManager.detectResolutions` 报 `Comparison method violates its general contract!`。0.70.1 启动器初版漏了这 5 个参数，现已补齐。D 新装的旧 `vmparams` 残留也已备份并还原为原版单行内容（星核启动器本身不读它）。
- **旧 `Miko_Rouge.bat` 会被备份后改写**：安装/修复时发现旧版调用（如 `jdk-25`、`Miko_Simple`），先备份成 `Miko_Rouge.bat.bak-galaxykernel-时间戳`，再改写为调用 `GalaxyKernelLauncher.exe`；其它旧启动文件不动、不删。
- **组件包不要了**：发布包不再带 `bundled/` 组件包；FR / Hypernova / VramOptimizer 三个组件仍是可选项、默认不勾选、不强制安装。星核只保留官方最新版下载渠道与提示：组件工坊里「检查官方最新版」只提示；需要时手动勾选再点「下载并安装选中组件（官方最新版）」，由 GitHub 官方发布下载。一键安装/更新默认只装 Mod 和启动器。
- **VIC 兼容修复**：检测到 `id=vic` 且缺 `alcoholism` 时，备份并删掉 `special_items.csv` 中的 `AlcoholItemPlugin` 行；重复运行不会重复改。
- **两处崩溃/误判修复**：修复「功能与优化」页点击按钮时 `ButtonRowTo` 闭包索引越界崩溃；修复星核把自己程序（`GalaxyKernelCore.exe`、启动器等）或转换器当成游戏进程而阻止安装/更新的问题。
- **已部署到本机**：live 与核心管理器包/本地发布区已升级 0.70.1；旧 `Miko_Rouge.bat` 已备份改写，旧 `Miko_Simple/Miko_Info/vmparams` 与已装组件保留；旧内存 10240/10240 迁到 `memoryMinMb`/`memoryMaxMb`；新版启动器只读参数检查通过（Java 17）。
- **控制台状态兼容修复**：0.70.1 安装后 JAR 状态是 JSON，控制台以前只认旧 `profile=all`，会误报「旧组件/未完全覆盖」；现已同时识别两种状态并重新打包。
- **一个已知升级注意**：从 0.62 旧 JAR 状态首次升级会先失败并自动回滚，再安装一次即可成功；后续版本会修正「先恢复原始 JAR 再重打补丁」的流程。
- **验证结果**（2026-12-24 最终版）：构建通过（226 项单测全过、C# 0 错，`FRFIX_CLASS_OK bytes=4006`）；环境夹具 374/0；分片快速验证 PS5.1 374/0 + pwsh7 374/0 = 748/0（51.59s）；安装/启动器/卸载场景 15/15。D 实机到 Starsector 主菜单并截图（中文正常）；C 自动清理字体缓存后由用户确认可正常进入游戏。C/D 存档/战斗完整流程、真实安装器/卸载/自更新端到端、真实组件联网下载和 GUI 全页人工点击未验；后续已发布 GitHub Release v0.70.1。

## 0.70.0（历史；0.70.1 已改为 Java 17+ 自备、组件包移除；本地 live 保持 0.62.0 未部署）

- **换成 Java 25**：内置运行时改为 **Azul Zulu OpenJDK 25.0.5.1**，不再用 JDK28；启动参数改由星核自己的 JDK25 配置生成（内存、XML 深度等自动配好），ASM 升到 9.11.1。**Mikohime 已移除**，不再需要它生成或改写启动文件。**你原来的 GC/堆参数会保留**：真实 Zulu 25 接受 `-XX:+UseShenandoahGC -Xms… -Xmx…`（exit 0/25.0.5.1）；已退役的 `ShenandoahGCMode=iu` 等会被清理。**JDK25 适配测试 259 项全过（0 失败，12 组）**；仓库里提到 JDK28 的地方共 52 文件/170 行，均为迁移规则、历史注释、测试夹具或旧运行脚本，**生产版本判断为 0**（旧 `runtime/generated/*.bat` 与部分审计工具默认路径建议后续清理，不进公开包）。
- **下载包改成两件套**：只需 `StarCore-Engine-v0.70.0-final.zip`（Fast Rendering **v1.0.10** + FR Resource Cache **v0.6.1**、Hypernova **1.9.11**、VramOptimizer **v1.0.51** 已内嵌在 `bundled/`，共 15 文件；**不再有 `bundled.7z`**）和 `mod.zip`；**JDK 25（Zulu 25.0.5.1）不随包携带，首次安装时自动在线下载并校验 SHA256**（env-manifest 2 个在线源；也可手动把 `jdk25.zip` 放到主程序包根 `bundled/` 离线安装）；打包清单仍记录 fr/frResourceCache/hypernova/vramoptimizer/jdk25 5 个条目（无 Mikohime），许可证/NOTICE 同步更新。**两件套 dry-run 99/99 PASS；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；在线 JDK 仅 `file://` 夹具验证，真实整包 HTTPS 下载未跑；这些组件组合的运行时兼容还没实机验证**。
- **Combat Turbo 0.9.5 近全量源码并入**：上游 93 个源文件里 92 个已编译成源码（236 类），最后 1 个由星核自己的 `CombatWorkerPool` 适配覆盖，合计 93/93 覆盖；CFR/Vine 反编译回退 **0**；只有它自带的 shaded ASM 9.9.1 仍保留二进制（BSD-3 许可保留）。合并后的 agent 自带 own-bundle 守卫、`GalaxyBvhGuard` 不伪造状态；MIT 许可与 0.9.5 原文保留。
- **探针/合批修复（W4）**：诊断类指标（`parallelMetrics`/`fleetCacheMetrics`）默认关闭，5 个 CT 已退役的合批/缓存键删除（只留注释）；新增**安全模式**（`--safe-mode` 或设置里勾选）一次关掉 13 项探针/并行/合批；`hotspotProbe` 拆成行为键与诊断键（行为优化照常、计时探针默认关）；`frameBatch=false` 现在真正完全关闭；修复重试失败项误入 gate、worker 异常未记录等问题。
- **你的配置和游戏参数会保留**：默认模板从 68 键变 72 键（新增 4 个 FighterAI 键，默认开；CT 侧 3 个战役键默认关（market/memory/entity 均 false）；旧键兼容保留）。安装/升级保留你已有的值和未知键、只补缺失键，**不覆盖用户配置**（W6 离线夹具 **359/359**（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）已验证：9 个用户/存档文件逐字节不变、用户键/未知键保留、旧托管键迁移并备份、卸载默认保留配置、`-PurgeUserConfig` 才清除）；安全模式只改临时参数文件，不改原 argfile。
- **Mod 适配接口 v1.0（C4）**：第三方 Mod 可以用 `galaxy-compat.json` + `galaxy-api-1.0.0.jar` 声明让路/并行/批次/渲染策略并注册适配器；**C4 55 项测试全部通过**（T5 逐 item 并行策略、T6 合批建议、T7 渲染/启动真实字节码、T9 空 mods 热路径离线微基准 9.88 ns/op；真实游戏 E2E 未跑）。**C1–C3 已实现**（w6b + B1–B7）：统一入口 + 6 个模块（Plan 408/Apply 464/Verify 89/Transforms 405/Compat 141/Common 358 行）、**26 条清理/迁移规则**（旧 jdk28/Mikohime 标记/旧 `.new`/临时探针/重复属性键/旧备份/旧日志/孤儿 DDSCache/旧缓存代等，移入 compat 备份，未知用户文件保留；2 条 user/temp 范围只报告）、`-Strict`/`--strict`（有告警→exit 10 不写盘）、`-Consent/-Confirm`（未确认→exit 22）、只读/占用预检 exit 21、stale txn 崩溃恢复（失败 exit 12）、`-AfterSelfUpdate` 自更新联动与失败回滚、在线 JDK 仅 `file://` 夹具验证、FirstRun 首次运行同步闭环（含 patch-jar，失败回滚可重试）、启动链只读告警 + vmparams 去重、DryRun 动作 before/after/diff/不变量；离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；基线 PS5.1 145.8s / pwsh7 ≥190s）、**B2–B7 已完成**、C# 编译 0 错 0 警、ProfileHarness failures=0；卸载默认保留用户配置；托管 agent 统一顺序 galaxy→hypernova→fr-cache→fr，自定义顺序/参数保留；**尚未实机、真实安装器/真实自更新端到端/真实网络下载/真实 TTY 与 GUI 未跑**；残余见 [UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)。
- **W7 全面优化推迟**：按用户 2026-12-23 指令，W7 全面优化放到 0.70.0 之后；本版只做两件套改版/发布卫生（打包内嵌组件、在线 JDK25、排除/暂存去敏）等必要收尾（dry-run 99/99 PASS）。
- **已做的验证**：最新 Zulu 25 全量构建通过（EXIT=0、**224 项测试全过**、6 项 agent 冒烟、`PATCH_DUMP_OK`、8 项 behavior/shadow；CT 93/93 覆盖；CT smoke 20 个安全类 APPLIED=11/DISABLED=11/WAITING=31/SKIPPED_STRUCTURAL=0/FAILED_VERIFY=0；`Ct095GuardTest` 6 项通过）；C4 55/55；W6 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）；W1-2 硬化 259/0；W1-4 真实 Zulu25 Shenandoah @argfile exit 0/25.0.5.1；组件离线校验 78/78；打包脚本 Parser 0 错；**两件套改版验证：dry-run 99/99 PASS（dry-run final.zip 98 条目/66,464,189 B 仅参考）；Plan 在线 JDK 2 源 + 3 组件、Apply（`file://` 原始 zulu zip）EXIT=0 actions=15、`jdk-25/java.exe` 25.0.5.1、FR/Hypernova/VramOptimizer markers、`jdk-28+13` 迁移通过；C# 新 `GalaxyKernelCore.exe` SHA256 `2324fa28…`（以最终构建为准）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）**；JDK17 本轮未单独复跑。
- **还没验的**：**启动验证由用户最后自做；我方未实机启动**；没有实机跑过完整游戏/92 Mod/旧存档/战斗/GPU 帧时/性能 A/B；真实安装器/卸载/自更新端到端、真实游戏新 agent 顺序、WinForms GUI、真实整包 HTTPS 在线 JDK 下载（仅 `file://` 原始 zulu zip 夹具通过）、真实 TTY 交互 consent、真实自更新包替换/重启、`-PurgeUserConfig` 后手工恢复均未跑；CT 的 19 类 `SKIPPED_STRUCTURAL` 完整清单、用户报告的 18/7/16/32 与 0.98.5a 16/16 没有复跑；`CampaignFleet` 在无 agent 的 Zulu 25 上会因点号方法名 `class.String` 抛 ClassFormatError（已记录，不归因补丁，smoke 排除）；**外部 JDK 路径下 `CompilerDirectivesFile` 探针误拒已修复（`FileOptions` 已加入 `CompilerDirectivesFile`；修复后维护者最终复跑通过（EXIT=0、failures=0）；此前 W1-2 以 cwd 适配夹具通过）**；W3 免烘焙只有设计（R1/BC7 未实现、G0 未跑）；C4 真实游戏 E2E/T9 实机未跑；JDK28 旧运行 bat 与审计工具默认路径尚未清理；W7 推迟；0.70.0 两件套发布版；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署（dry-run 99/99 PASS；dry-run final.zip 98 条目/66,464,189 B 仅参考）；本地 live 保持 0.62.0 未部署。
- **相关文档**：[CHANGELOG.md](CHANGELOG.md)、[UNFINISHED-0.70.1.md](UNFINISHED-0.70.1.md)、[COMPLIANCE.md](COMPLIANCE.md)、[LIMITATIONS.md](LIMITATIONS.md)。
## 0.62.0（本地已部署；已发布 GitHub v0.62.0、未实机）

- **部署完成**：`游戏安装目录` 与 `GalaxyKernel\package` 已更新到 0.62.0（15 项校验通过；备份 `发布区归档目录/backup-pre-0.62.0-20261221-231641`）；部署中两次自动回滚恢复 0.61.5、第三次修复后通过，回滚路径实测生效。GitHub 当时发布 v0.62.0（tag v0.62.0 / commit aeed73a）。
- **内存口径（更新）**：推荐上限约 **12G**（一般 8G 够用；推荐值动态计算：8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调）。**修改不设硬上限**——超过 12G 只弹确认/警告，不阻止写入：取消则不写，确认则写并记录警告；界面数值范围已放大（int MB 安全值内），≥512MB 保留，无 128G 上限；默认按 G 显示、圆形单位按钮 G→MB→KB→G；高级页有「采用推荐内存并应用」。
- **刷新率说清楚**：默认的「显示器最高刷新率」是**控制台程序自己画面的刷新上限**（30–500Hz），不是游戏帧率；游戏 FPS 默认仍是 360。别的应用在你当前屏幕全屏/最大化时，程序会自动暂停花哨动效（数据线、滑入、平滑滚动），但程序刷新率和游戏 FPS 都不变。
- **自动找游戏目录/组件包**：总览新增「自动识别目录」（程序旁边、Steam 库、常见位置、浅扫磁盘）；程序还能自动认出 `*bundled*.7z` 组件包并提示安装，全部装好后自动删掉压缩包（失败保留）。主程序包不再塞 bundled，另出 `bundled.7z`；三个 0.62.0 包直接放在 `发布区` 根目录，最终大小/SHA256 以发布报告与 `SHA256SUMS.txt` 为准。
- **左侧星核链路面板更好用**：常驻置顶，可原生拖到屏幕任意位置/缩放并记住位置、大小与折叠状态；折叠成一颗可拖动的圆形星芒球，点一下展开；显示 26 项优化、组件烘焙（未安装/未更新）、内存/CPU、系统兼容只读检查（重复 CPU 文案与状态判定已修）、TODO、回退/闪退缓存与日志；可一键复制日志（含「发给开发者」提示），底部有「启动游戏」「管理员启动」。
- **按键映射单独一页**：无边框双列，只显示本地论坛汉化中文名（`KeybindChineseNames` 已覆盖 220 绑定键=110 动作，genir 125/125 通过）；点一行直接按键盘改键，有冲突会提示。
- **界面更清楚**：全界面字号加大、暗底高对比，主页和各页重新排版，Mod 页两栏更清晰；弹窗、复选框、列表统一成主题风格；单实例、任务栏最小化/恢复动画、管理员启动、一键烘焙弹窗、安装/更新合并、CPU 自动调优、JDK28 参数净化、版本/旧版识别、Mod 错误带名称等保底继续完善。
- **JDK28/安装/打包加固**：JDK28 净化器与启动器预检强化，综合 184 PASS / 0 FAIL；最坏安装模拟 33/33 PASS（GAP 0/FAIL 0），verify-packaging 87/87 PASS（main=88/mod=13/bundled=13），PS5.1/PS7 Parser 0 错；安装失败回滚/`.new` 超时/旧 JDK 恢复等安全事务修复。
- **验证结果**：build-final7 BUILD_EXIT=0（159 源、核心 exe 364,032 字节、151 项测试全过、61 项测试编译通过、5 项 AGENT 冒烟全过）；UI 冒烟（带/无连接器）退出 0，单实例/任务栏通过；连接器、按键、内存（51/51、33/33、28/28、2560 组合法）、组件包、系统兼容 harness 通过。
- **还没验的**：没有真正启动游戏（92 Mod/旧存档/战斗实机 A/B）；管理员启动 UAC 没有实际授权；真实闪退/内存不足没有触发（合成崩溃缓存夹具）；自更新 0.61.5→0.62.0 真实大包下载/覆盖未端到端；GPU 渲染没有游戏内帧率 A/B；同屏全屏暂停动效、全页人工截图等未逐项记录。
- **目录整理**：`Reference`→`_archive\reference\CombatTurbo-0.9.3`；`StarCore-Engine` 0.61.5 快照→`_archive\StarCore-Engine-0.61.5`；根目录只保留 `Starsector`、`GalaxyKernel`、`_archive`、`README.md`、三个 0.62.0 发布包；旧 0.61.4/`PACKAGE-README`/`package\build` 已清；`backup-pre-0.60...` 1.77GB 保留；`发布区 README.md` 指向 INDEX.md。

## 0.61.5（历史发布/当时已部署；最终口径）

- 激进并行（实验）默认开启（旧配置安装时迁移为 true）；可在总览页取消勾选；异常阶段自动回退并弹窗，错误写 `starsector-core/aggressive-errors.log`。
- 游戏异常退出（exit != 0）时启动器弹置顶错误窗，显示退出码与日志路径（未实机触发验证）。
- 总览「更新软件」：多源测速 + 最多 6 线程 Range 分块下载并校验后自动更新重启；真实 141MB 下载未端到端。
- 星域/市场/商品/舰队/实体并行与 Genir 渲染合批、缓存/探针修复已部署（159 源）；Java 151 PASS/TEST 61/UI 冒烟 0/preflight 12 PASS；**92 Mod、旧存档、800 生涯战斗、4K/截图像素等价、实机 FPS/GC 仍未验证**。

## 0.61.x / 0.60 / 0.50 摘要（详见归档）

- 0.61.2–0.61.4：动态过滤旧/未知 JDK28 参数；控制台先生成净化 argfile；安装器哈希校验与旧 bat 提示；窗口大小记忆；`-noverify` 兼容。
- 0.61.0：0.61 全栈性能重写起步（P0 基线/P1 并行池/P2 批次/P3 Genir/P4 缓存/保底修复）；部分目标未达。
- 0.60：统一并行底座方向、Miko 参数自动回退、启动器 `.new` helper 自动替换、内置预置组件包、选择式卸载、UI 4K/DPI 重设计、工具加固；Mikohime 许可 `NOASSERTION` 未解决。
- 0.50：终端风格控制台、组件工坊、Mod 管理/预设、17 项游戏设置与按键、备份回滚、玻璃界面与按钮动效。旧细节见 [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md)；完整技术记录见 [CHANGELOG.md](CHANGELOG.md)。
