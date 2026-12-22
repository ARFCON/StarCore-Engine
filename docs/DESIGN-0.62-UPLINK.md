# 0.62 控制台 · 保底与可视链路设计契约

> Stale: 2026-12-21 已复核 ｜ 0.62.0 已本地部署（live/package，15 项校验 PASS），已发布 GitHub v0.62.0、未实机；最终大小/SHA256 以 本地验证记录 与 `SHA256SUMS.txt` 为准。本页是 0.62 需求对照与 UI 契约（D62-1～D62-30）。
> 单一源入口：[INDEX.md](../INDEX.md)

## 1. 用户反馈与需求对照（单一真源）

| 编号 | 用户原话 / 反馈 | 当前实现问题 | 0.62 交付 |
|---|---|---|---|
| D62-1 | 0.61.5 启动报 `Unknown -XX:ShenandoahGCMode option` | `JvmArgumentSanitizer` 用 `PrintFlagsFinal` 判断支持，但该 flag 在 JDK28 与 `UseShenandoahGC` 组合运行时仍被拒 | 净化器增加“候选参数实际运行校验”，逐轮移除运行时报未知的参数；覆盖 ShenandoahGCMode；探针失败仍走静态/运行时报错兜底 |
| D62-2 | 总览显示「最新 未知 / 已安装 0.61.5 + 旧版 / 发现新版本」 | 版本只读外部文件；安装文件与包文件不一致未识别；GitHub 比较把未知当 0 | 版本注入 EXE 常量回退；安装态对比 agent/mod/launcher hash 判定旧版/未覆盖；未知不参与“发现新版本” |
| D62-3 | 安装/修复失败：`jdk28-extract\jdk-28+13` 访问被拒绝 | 固定解压目录/只读或残留文件导致清理/移动失败；提示是原始英文异常 | 唯一临时目录 + 清只读/重试清理 + 权限/占用中文指引；旧目录失败可恢复；安装器同样加固 |
| D62-4 | Mod 界面错误缺少对应 Mod 名称 | 兼容性消息只写 `Mod 0.98a-RC7 / 当前 0.98a-RC8` | 每条问题带 `Mod 名称 (id)` 前缀；重复 ID 也带名称 |
| D62-5 | 添加启动申请管理员启动功能 | 只有普通/优先启动 | 面板与总览增加「管理员启动」，`runas` 拉起启动器/回退 bat，UAC 取消给中文提示 |
| D62-6 | 主页增加一键烘焙，弹出全中文同风格弹窗，列出所有烘焙功能与小白提示 | 组件工坊页直接勾选安装，弹窗是系统 MessageBox | 首页「一键烘焙」→ 全中文主题弹窗（FR/Hypernova/Miko+JDK28/Vram/内置优先/官方最新/画质档/小白步骤），确认后沿用现有烘焙步骤 |
| D62-7 | 左侧小面板用数据线连到主菜单，可拖动，数据线保持连接，底部放启动按钮；显示 Mod 提示、回退/未启用报告、一键复制错误日志、全部功能状态 | 无浮层面板；功能状态分散 | 左侧可拖拽「星核上行链路」浮层，贝塞尔发光数据线（动画）连到主菜单；显示模块/功能/回退/未启用/错误，底部「启动游戏」+「管理员启动」；TopMost 常驻置顶；可拖到屏幕任意位置、原生缩放并记忆位置/大小/折叠状态（`uplink-state.txt` v=2）；折叠为圆形星芒球 |
| D62-8 | 拖到是拖动；本程序只能同时存在一个；点任务栏播放系统动画最小化，再点恢复 | 无单实例；`MinimizeBox=false` 可能禁用任务栏切换动画 | `Mutex` 单实例并激活旧窗口；保留 `WS_MINIMIZEBOX`/`ShowInTaskbar`，任务栏点击走系统最小化/恢复动画 |
| D62-9 | 安装和更新合并为一个按钮（已安装不重复安装） | 首页两个按钮都直接跑安装器 | 单一「一键安装 / 更新」：未安装→安装；版本/组件不一致→更新修复；已是最新→提示并跳过，不重复安装器 |
| D62-10 | Mod 界面错误带 Mod 名称；所有程序内系统 UI 换成我们风格 | MessageBox/系统 Form/原生控件混用 | 新增 `ConsoleDialog` 体系替换 MessageBox/Prompt/卸载/许可确认/更新提示；烘焙/卸载/输入/确认统一深色玻璃风格；仅系统目录选择器作为最后兜底，若时间允许也换主题选择器 |
| D62-11 | 所有激进与优化功能直观看到和使用 | 只有激进开关和少量高级开关 | 面板/总览显示全部功能状态（正常/未启用/错误回退/异常）；高级页加功能总表与开关；关键开关可写回配置 |
| D62-12 | CPU 核心上限自动识别并改配置（核心数调高）；适配所有配置，含旧 CPU、P 核/物理核绑定、GPU/内存/驱动兼容 | maxWorkers 默认 24；AMD/统一拓扑可能选到 SMT 线程；旧 CPU 回退 | `CpuAutoTune` 按逻辑核自动计算并写入（`max(24, logical)`，上限 64，`parallelThreads=auto`，运行时 logical-1）；launcher 优先 P 核、物理核/主线程，旧系统/多处理器组/无 P/E 信息安全回退；GPU/内存/驱动只做只读兼容检测与提示，不写驱动/注册表 |
| D62-13 | JDK28 和组件单独打一个压缩包（7z 尽量小） | 全部塞进 final zip | 新增 `scripts/New-ReleasePackage.ps1`：主程序 zip（**不含 bundled**）+ `bundled.7z`（JDK28+四组件，LZMA2 最高压缩）+ mod zip + 清单/哈希；**已把 INDEX.md + `docs/**`（除 `本地验证记录`）打入 final.zip 且生成 README 顶行链 INDEX**；最终大小/SHA256 以 本地验证记录 与 `SHA256SUMS.txt` 为准（维护者 最终重打后写入，文档不写死） |
| D62-14 | 优化精简所有文档/README，优化精简记忆，记得留索引 | 文档/索引停在 0.60 口径，内容冗余 | docs 成员统一精简：README/CHANGELOG/CHANGELOG-HUMAN/FLAGS/BAKING/TESTING/LIMITATIONS/IMPLEMENTATION-INDEX 并做记忆整理 |
| D62-15 | 各种极端情况都要想到（未真正覆盖/旧版绕过/未知参数/旧 Java/占用） | 部分已有 0.61.4 保底但仍有缺口 | 覆盖旧 Launcher/Core、Miko_Rouge 绕过、hash 不一致、未知 -XX、探针失败、exe 占用 `.new`、JDK 残留/只读/空格路径、单实例重复启动 |
| D62-16 | 拖动数据线面板；旧任务/未完成事项要标记在文档；记得留索引 | 无未完成清单；索引停在 0.60 | `docs/UNFINISHED-0.62.md` 记录历史任务与 0.62 未完成/未证项；`docs/IMPLEMENTATION-INDEX.md` 与 README 增加 0.62 入口与文件索引 |
| D62-17 | 做了自动识别远行星号目录没有 | 只查 exe 相邻/父级 | `GameRootLocator` 自动查程序相邻、Steam 库、常见路径、固定磁盘浅扫；总览加「自动识别目录」与来源日志，保存指针仍优先 |
| D62-18 | 小白提示做得亮眼一点 | 普通灰字卡片 | 总览「✦ 小白提示」高亮渐变金边卡片 + 烘焙弹窗高亮提示面板 |
| D62-19 | 自动识别我们 java 和组件打包的压缩包；识别后提示可安装；安装成功后自动卸载压缩包 | 无 | `BundledArchiveService` 扫描程序目录/父目录/游戏目录/下载/桌面 `*bundled*.7z`；启动提示可安装、总览显示「安装组件包」、烘焙弹窗勾选解压；解压→安装→**全部组件安装成功后自动移除压缩包**（失败保留）；主程序包不含 bundled，另出 bundled.7z（`New-ReleasePackage.ps1`） |
| D62-20 | 有一些 UI 字体还是有一些重叠的 | 多处固定坐标/长文本 | 统一用 DPI 测量与换行/安全距；收紧按钮行与卡片文案；实机截图逐页核查并修正重叠 |
| D62-21 | UI 多做收纳和简洁显示，大方简洁得体并有动效 | 总览按钮散、无页面动效 | 总览收为两行 + 可折叠「更多操作」；页面滑入动效、数据线脉冲、滚动条平滑滚动、悬浮按钮反馈 |
| D62-22 | 帧率上限默认显示器最高刷新率（口径已更正） | 默认 360 硬编码 | **默认显示器最高刷新率 = 本控制台程序自己的刷新率上限**（`UiFrameClock`/`UiSettings`，范围 **30–500Hz**，默认取 `DisplayCapabilities` 最高刷新率）；**不是游戏 FPS**；游戏 `ScreenValues.Fps` 默认仍为 **360**；已有配置不强制覆盖；高级页新增「填入显示器最高刷新率」 |
| D62-23 | 本屏幕有其它应用全屏/最大化时自动关闭自动播放动效 | 无感知 | `UiMotionPolicy` 每 400ms 仅检测本窗口所在屏的前台窗口；触发时暂停自动播放动效（数据线脉冲/页面滑入/平滑滚动改即时绘制，可恢复）；**程序刷新率不变，游戏 FPS 配置与刷新逻辑不变** |
| D62-24 | 内存推荐改为动态（最终口径：硬上限取消，仅超过提示） | 固定推荐/显示不直观/旧硬上限 | 推荐按总内存+可用+保留量动态计算：**一般 8G 够用、推荐上限约 12G**（8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调）；**修改不设硬上限**（无 12G/128G 上限），超过 12G 写入前 `ConsoleDialog` 确认/警告：**取消则不写，确认则写并 `log.Warn`**，不阻止写入；界面数值范围已放大（int MB 安全值内），**≥512MB 保留**；UI 默认 **G**、圆形单位按钮循环 **G→MB→KB→G**；内存不足退出时启动器弹窗提示；高级页「采用推荐内存并应用」 |
| D62-25 | 左侧星核链路面板（最终） | 面板小、固定位置、信息少 | `TopMost` 常驻置顶；默认 440×640；原生拖动到屏幕任意位置、右下握把原生缩放、记住位置/大小/折叠（`uplink-state.txt` v=2）；折叠圆形星芒球 81×81@150%（拖动/点击展开）；显示 26 项优化/4 组件/内存/CPU/系统兼容/未做 TODO/错误回退/上次闪退缓存；复制日志（含「发给开发者」提示）+ 底部「启动游戏」「管理员启动」；主页状态卡 198 逻辑像素（状态行 152） |
| D62-26 | 按键映射独立新页面 | 按键混在游戏配置页 | 独立按键映射页（无边框、双列、只显示本地论坛汉化中文名称）；点击一行后直接按键盘改键，冲突提示；`KeybindChineseNames.cs` 覆盖 controls1+2 共 220 绑定键=110 动作（genir harness 125/125 PASS，页面实截图为双列纯中文、独立无边框页） |
| D62-27 | 全界面字号加大、暗底高对比、重新排版 | 字号偏小、对比不足、布局旧 | 全界面字号加大、暗底高对比（主题色调整、自绘复选框/列表）；主页与所有界面重新排版；Mod 页面两栏 + 更高对比 |；主页状态卡加高至 198 逻辑像素（状态行 152）
| D62-28 | 极端情况与验证口径 | 可能遗漏边界 | 最终验证已回填（见 CHANGELOG/TESTING）；验证缺口：未实机启动游戏/92 Mod/旧存档/战斗 A/B；UAC 未实际授权；真实闪退/OOM 未触发（合成崩溃缓存）；自更新真实大包未端到端；GPU 渲染无游戏内 A/B；不编造 |

| D62-29 | 系统/硬件兼容检查要全面且只读 | 只显示 GPU/内存/驱动提示，信息不完整 | `core/SystemInfoService.cs` 只读读取 Windows 10/11 x64（本机 build 26300）、CPU P=6/E=8/logical=20→maxWorkers=24/实际 19、32GB（可用约 13GB）、多显卡（MuMu Virtual Display / Intel Iris Xe / NVIDIA RTX 4060 Laptop）及驱动版本；状态「正常」；接入链路面板「系统兼容」、功能页、高级页；**不改系统/驱动/注册表/超频** |
| D62-30 | 发布区/工作区整理与 Release 位置 | `发布区` README 与旧包/中间产物混杂 | **已完成**：三个 0.62.0 包直接放 `发布区` 根；`Reference`→`_archive\reference\CombatTurbo-0.9.3`；`StarCore-Engine` 0.61.5 快照→`_archive\StarCore-Engine-0.61.5`；根只保留 `Starsector`、`GalaxyKernel`、`_archive`、`README.md`、三个 0.62.0 发布包；旧 0.61.4/`PACKAGE-README`/`package\build` 已清；`_archive\backup-pre-0.60...` 1.77GB 保留；`发布区 README.md` 指向 INDEX.md |

## 2. UI 契约（make-ui-not-ai）

### 2.1 层级顺序（从底到顶）
1. 主窗体背景/页头/左侧导航/内容页/日志区（现状）。
2. 外置无边框透明数据线层（owned layered window，点击穿透，不抢焦点、不出任务栏）。
3. 可拖拽「星核上行链路」浮层面板（子控件置顶，底部启动按钮）。
4. 主题模态弹窗（`ConsoleDialog`，覆盖全窗体，Esc=取消、Enter=主操作）。
5. 系统 UAC / 文件夹选择器（仅在用户显式触发管理员启动/选择目录时出现）。

### 2.2 安全区
- 浮层面板（最终）：默认 440×640 逻辑像素；可原生拖动到屏幕任意位置、缩放；折叠圆形星芒球 81×81@150%；记录位置/大小/折叠（`uplink-state.txt` v=2）；内边距 14；标题区 34；正文行高 20；按钮高 34；底部启动区 82。`TopMost` 常驻置顶。
- 数据线：从左侧导航栏右缘/「CONTROL DECK」连接点出发，到面板最近端口；线宽 2 + 外层 6 发光；控制点随拖动平滑更新，不穿到标题栏/日志区外。
- 模态弹窗：宽度 ≤ 主窗体宽-80（上限 720），最大高度 ≤ 主窗体高-80，内容可滚动；标题/正文/按钮留 20 安全距。
- 文本：中文按当前 DPI 测量，禁止省略号截断关键提示；长日志/路径放可滚动区域，按钮文字全部完整显示。

### 2.3 文字包含表
| 区域 | 必须包含 |
|---|---|
| 浮层标题 | `STAR UPLINK // 星核链路` |
| Mod 提示 | `请启用优化 Mod：Galaxy Kernel 多核无损性能优化 (galaxy_kernel)` + 状态（已启用/未启用） |
| 功能状态 | 全部 26 项优化（可用/异常/回退）；4 组件烘焙（已安装/未安装/未更新）；内存、CPU、系统兼容（只读）、未做 TODO、错误回退、上次闪退缓存与可用性 |
| 报告 | `错误回退` 与 `未启用` 数量及最近条目（无则明确“无”） |
| 操作 | `复制错误日志`（含「发给开发者」提示）、`打开 Mod 管理`、底部 `启动游戏` + `管理员启动`；折叠/展开星芒球 |
| 一键烘焙弹窗 | 标题 `一键烘焙`；四项组件；内置优先/官方最新；画质档；小白提示；`开始烘焙`/`取消` |
| 主题弹窗按钮 | `确定` / `取消` / `继续` 等中文动词；错误弹窗显示可复制文本与日志路径 |

## 2.4 0.62 口径补充（2026-12-21 最新用户要求，优先级最高）

- **刷新率≠游戏帧率**：程序自己的刷新率上限由 `UiSettings`/`UiFrameClock` 控制（30–500Hz，默认取显示器最高刷新率）；游戏 `ScreenValues.Fps` 默认仍 360；同屏其它应用全屏/最大化只暂停自动动效，程序刷新率与游戏 FPS 都不变。
- **内存口径（最终）**：推荐上限约 12G（8G 够用/12G 建议上限动态推荐；8G→4–5、12→6–7、16→8–9、24→8–10、32/64/128→8–12，低可用<4G 下调）；**修改不设硬上限**（无 12G/128G 上限），超过 12G 仅弹确认/警告提示：写入前 `ConsoleDialog` 确认，取消不写、确认写入并 `log.Warn`；界面范围放大到 int MB 安全值、≥512MB 保留；UI 默认 G、圆形单位按钮 G→MB→KB→G；内存不足退出时启动器弹窗提示；高级页一键采用推荐内存。
- **面板/按键/UI 重排**：星核链路面板默认更大、可拖到屏幕任意位置、右下握把调大小并记住关闭位置与大小；显示 Mod/功能/组件烘焙/运行内存/CPU/TODO/回退/日志 + 复制日志 + 启动/管理员启动；按键映射独立无边框双列页面（本地论坛汉化名、点行改键、冲突提示）；全界面字号加大、暗底高对比、Mod 两栏。
- **自动识别与独立组件包**：游戏目录自动识别（程序相邻/Steam 库/常见路径/浅扫，总览「自动识别目录」）；`*bundled*.7z` 自动识别/解压安装/全部成功后删包；主程序 zip 不含 bundled，另出 bundled.7z（`New-ReleasePackage.ps1`，发布工程 fixture 67/67）。
- **系统兼容只读检查**：`SystemInfoService` 读取 OS/CPU/内存/多显卡驱动版本，状态「正常」，不改系统/驱动/注册表。
- **发布区（已完成）**：三个 0.62.0 包直接放 `发布区` 根；`Reference`→`_archive\reference\CombatTurbo-0.9.3`、`StarCore-Engine` 0.61.5 快照→`_archive\StarCore-Engine-0.61.5`；旧 0.61.4/`PACKAGE-README`/`package\build` 已清；`发布区 README.md` 指向 INDEX.md；0.62.0 已本地部署（15 项校验 PASS）。

## 3. 模块与文件边界

| 模块 | 文件 | 负责人 |
|---|---|---|
| 设计/索引/集成/UI | docs/DESIGN-0.62-UPLINK.md、core/UI/Console*.cs、core/App/Program.cs、core/UI/ConsoleShell.*.cs | 维护者 |
| JVM/安装器保底 | shared/JvmArgumentSanitizer.cs、launcher（净化段）、core/ComponentManager.cs（JDK 解压）、scripts/Install-GalaxyKernel.ps1 | 兼容性工程 |
| CPU 自动调优/绑定 | core/CpuAutoTune.cs、core/CpuTopology.cs、launcher（选择/绑定段） | 性能审计 |
| 版本/Mod 错误归属 | core/EngineVersion.cs、core/Game/CompatibilityChecker.cs、core/UI/ConsoleShell.GitHub.cs、build.ps1（版本注入） | 引擎工程 |
| 发布打包脚本 | scripts/New-ReleasePackage.ps1（新）、scripts/Prepare-BundledComponents.ps1（如需） | 发布工程 |
| 文档/记忆 | README.md、docs/*、记忆空间 | 文档审计 |

## 4. 验收判据
- 编译 0 错 0 警；Java 测试全 PASS；AGENT smoke 全 OK；UI smoke 退出 0；installer/打包脚本 Parser 0 错。
- 用 JDK28 实测：含 `-XX:+UseShenandoahGC -XX:ShenandoahGCMode=iu` 的 argfile 启动校验退出 0，且 `ShenandoahGCMode` 被移除；`--check-argfile` 输出 removed>0。
- 版本状态：删除外部 `config/engine-version.txt` 时仍显示嵌入版本；安装目录 agent/mod/launcher 与包不一致时显示旧版/未覆盖；GitHub 最新不存在时不误报。
- JDK 解压：模拟只读文件/残留 `jdk28-extract`/含空格路径，安装不再抛“访问被拒绝”，或给出可执行中文指引。
- Mod 兼容性：版本不匹配/缺依赖/冲突/重复 ID 均在全局列表与详情带 Mod 名称。
- 单实例：第二次启动不产生新窗口并激活已有窗口；任务栏外观正常且最小化/恢复走系统动画（实机 UI 核验）。
- 浮层面板可拖拽、数据线实时连接、位置在窗口内、按钮可点；一键烘焙弹窗全中文；复制日志到剪贴板内容非空。
- 发布脚本产出 main zip、bundled 7z、mod zip；7z 含 jdk28+四组件与清单；体积/hash 报告落盘。
- **验证结果（维护者 实测最终）**：build-final7 BUILD_EXIT=0（sources=159、CORE_EXE_OK bytes=364032、TESTS 151/151 PASS、TEST_COMPILE_OK sources=61、5 项 agent smoke PASS、PATCH_DUMP_OK）；真实 JDK28 `--check-argfile` exit 0、removed=4，JDK28 强化综合 **184 PASS / 0 FAIL**、`Run-Jdk28Hardening -IncludeInstaller` failures=0；UI smoke 带/无连接器 exit 0、单实例/任务栏；本地部署 **15 项校验 PASS**（回滚路径实测生效）；最坏安装模拟 33/33 PASS（GAP 0/FAIL 0）、verify-packaging 87/87 PASS（main=88/mod=13/bundled=13）、Parser PS5.1/PS7 0 错；MemoryAdvisorHarness 51/51、CoreCpu 33/33、LauncherCpu 28/28、2560 组合法；连接器/按键/组件/目录 harness 通过；SystemInfoService 重复 CPU 文案与状态判定已修。**已发布 GitHub v0.62.0、未实机启动游戏**；缺口：未实机启动游戏、UAC 未实际授权、真实闪退/OOM 未触发、自更新真实大包未端到端、GPU 渲染无游戏内 A/B；最终包重打与 `SHA256SUMS.txt` 由 维护者 写入。