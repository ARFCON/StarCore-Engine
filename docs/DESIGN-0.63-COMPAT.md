# 0.70.0 强兼容设计契约（原 0.63 开发线）· 环境自动配置 / 重叠优化 Mod 自动关闭 / 升级清理 / 公开 Mod 适配接口（W6）

> Stale: 2026-12-23 已复核 ｜ 状态：0.70.0 发布准备中（0.63 开发线特性归入 0.70.0；未发布/未部署；启动验证由用户最后自做，我方未实机启动）：**C4 已补全（B7：55/55；T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45 项计划全覆）**，最新 Zulu25 全量构建 EXIT=0、TESTS 224/0、CT 93/93（API jar 21 class/major 61）；**C1–C3 已实现**（w6b + B1–B7：统一入口 + 6 模块 Plan 408/Apply 464/Verify 89/Transforms 405/Compat 141/Common 358 行；26 条迁移/清理规则（20 执行型+4 映射+2 只报告）；`-Strict`/`--strict`、`-Consent/-Confirm`、退出码 0/2/3/10/11/12/20/21/22、stale txn 崩溃恢复、`-AfterSelfUpdate` 自更新联动、在线 JDK `file://` 夹具、FirstRun 同步闭环含 patch-jar、DryRun 动作/不变量、启动链只读告警+vmparams 去重；离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；基线 PS5.1 145.8s / pwsh7 ≥190s；B2–B7 已完成）；C# 编译 0 错 0 警；用户配置/参数逐键逐字节保留；托管 agent 顺序统一；未实机；残余见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5；发布前待独立复验）。
> 单一源入口：[INDEX.md](../INDEX.md)
> 依据：[DESIGN-0.63.md](DESIGN-0.63.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)、[MOD-COMPAT-API.md](MOD-COMPAT-API.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)、[COMPLIANCE.md](COMPLIANCE.md)。

## 1. 需求真源、边界与基线

- 用户 2026-12-22 强兼容需求（由 维护者 当日转述；本文件的需求原文）：
  1. 自动配置/修改玩家全部环境；
  2. 自动关闭功能重叠的优化 Mod；
  3. 重旧版升级或安装新版后自动剔除废弃/有害/不需要的配置与功能；
  4. 留 Mod 适配接口（方便其他人与 Mod 作者接入我们的优化）。
- 与既有设计契约（D63）的衔接：D63-1～D63-5（JDK25 换装/探测/回滚）、D63-6～D63-9（组件许可与内化）、D63-10/11（免烘焙启动与安全边界）、D63-12～D63-17（探针/合批/A/B/验收/发布）、D63-18（Combat Turbo 0.9.5 源码内化）见 [DESIGN-0.63.md](DESIGN-0.63.md)。**W6 只新增兼容自动化，不替代既有 D63 决策，不擅自改变 W4 的功能默认值或 W1 的 JDK 选型。**
- 基线（0.62，真实分母，见 [DESIGN-0.63.md](DESIGN-0.63.md) §6）：TESTS 151/151、agent smoke 5/5、最坏安装 33/33、verify-packaging 87/87（main=88/mod=13/bundled=13）、本地部署 15 项校验 PASS、Parser PS5.1/PS7 0 错；**0.62 历史未实机启动游戏**，92 Mod/旧存档/战斗/GPU 均未验。上列是 0.62 基线，不是 0.70.0 已通过。
- 范围硬边界：不修改 `saves/**`、`screenshots/**`、游戏 `settings.json`/按键/Java Preferences 注册表（见 [GAME-CONFIG.md](GAME-CONFIG.md) §7）、第三方 Mod 目录/文件、未知来源路径、游戏本体日志与 `starsector-core/` 非白名单文件；不删除任何用户 Mod 文件；`starfarer_obf.jar` 只经 converter 的 restore/patch 操作。
- 授权边界：0.70.0 实现/实机 A/B/发布/部署需 维护者 与用户明确授权；0.62 发布授权不延展到 0.70.0；本轮不改 live、不覆盖备份、不运行构建/测试/游戏。

## 2. D63-C 编号需求（W6）

| 编号 | 用户要求 | 本设计要求（摘要） | 状态 |
|---|---|---|---|
| D63-C1 | ① 自动配置/修改玩家全部环境 | 统一入口 + 契约单一真源 + 事务/备份/回滚/dry-run/幂等/并发锁 + 首次启动/安装/升级/卸载全收敛 | 已实现（B2/B3/B5/B6；FirstRun 同步闭环、schema/不变量、`-Strict`、exit 21/22/12、stale txn、在线 JDK `file://`；离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；残余见 §7/UNFINISHED §5；发布前待独立复验） |
| D63-C2 | ② 自动关闭功能重叠优化 Mod | 注册表（id+版本+规则）驱动，只改 `enabled_mods.json`，不删文件/存档，可恢复，未证只告警 | 已实现（5 条硬冲突自动禁用 + warnOnly + managed 永不禁用 + consent exit 22/`-Consent`；离线夹具覆盖；未实机；发布前待独立复验） |
| D63-C3 | ③ 升级/安装新版后自动剔除废弃/有害/不需要项 | `config/migrations.json` 白名单托管项 + 事务清理 + removed/kept/skipped 报告 + 幂等/回滚/不可触碰守卫 | 已实现（26 条规则：20 执行型 + 4 映射 + 2 只报告；B4/MG 覆盖；未实机；发布前待独立复验） |
| D63-C4 | ④ 留公开 Mod 适配接口 | `perf.galaxy.api` + `GalaxyCompatAdapter` SPI + ServiceLoader + `galaxy-compat.json` + apiVersion 协商 + 异常隔离 | **已补全（B7：55/55；T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45/45 计划全覆；最新 Zulu25 TESTS 224/0；真实游戏 E2E/T9 实机未证）** |

### 2.1 D63-C1 强兼容环境自动配置（事务、备份、回滚、dry-run、幂等）

- **C1.1 统一入口与所有入口收敛**：新增薄入口 `scripts/Configure-GalaxyEnv.ps1` + 模块 `scripts/lib/GalaxyEnv.{Contract,Detect,Plan,Apply,Verify}.psm1`（单一执行引擎）；`scripts/Install-GalaxyKernel.ps1`、`scripts/Uninstall-GalaxyKernel.ps1`、`scripts/Apply-SelfUpdate.ps1` 保留文件名/旧参数兼容但改为转发；控制台「一键安装/修复」与 launcher 首次启动/启动前预检只调用这个入口；C# 侧只读同一契约（`shared/EnvContract.cs`）并展示计划/报告。模式 `Auto|Install|Upgrade|Repair|FirstRun|Uninstall`（可含 `Cleanup` 动作）；参数 `-DryRun`、`-Json`、`-Silent`、`-NoAutoDisable`（见 C2）、`-NoEnable`、`-SkipJarPatch`。退出码：0 成功/`ENV_NOOP`；2 dry-run 有待执行；3 dry-run 无事可做；10 预检/规则错误（未写）；11 失败且回滚成功；12 失败且回滚不完整；20 锁未获取；21 游戏/文件占用或只读；22 `-Silent` 遇到需确认项。
- **C1.2 契约单一真源 `config/env-manifest.json`（新）**：JDK 契约（major=25、目录 `jdk-25`、archive `bundled/jdk25.zip`、`acceptMinMajor`、legacyDirs 含 `jdk-28+13`、官方 SHA256/在线源）、mod id/目录/包清单、owned agent 行与 legacy owned 模式、launch 文件分类与发现规则、备份后缀与保留数、compat 规则文件指针（`config/migrations.json`）。PS 与 C# 读同一文件，缺失时回退内置默认并断言一致；W1 选型（主选 Zulu 25.0.5.1、备选 Temurin 25）落定后回填。**消除现存多真源**：参数净化两处（`shared/JvmArgumentSanitizer.cs:26-29` 与 `scripts/Install-GalaxyKernel.ps1:219-228`）、旧 Java 拒绝三处（`launcher/GalaxyKernelLauncher.cs:254`、`core/ComponentManager.cs:457`、`scripts/Install-GalaxyKernel.ps1:381-397`）、launch 文件发现四处（launcher 预检、`core/ComponentManager.cs:513-528`、`scripts/Install-GalaxyKernel.ps1:208-217,406-413`、`scripts/Uninstall-GalaxyKernel.ps1:53-63`）。
- **C1.3 游戏根探测**：`core/GameRootLocator.cs:18-34`（marker `starsector-core/starfarer_obf.jar`；近邻→Steam→常见路径→浅扫，现只返回首个候选）；`core/PathOptions.cs:16-38`（优先级 `--game-root` > 已保存 `galaxy-kernel-game-root.txt` > 自动探测）；`PathOptions.cs:67-81` 近邻回退。改为新增全候选列表（根+来源）供多安装选择/确认；显式 `--game-root` 最高优先；绝不写入未选中的根；无效根拒绝（exit 10）。
- **C1.4 JDK25 探测/安装/替换/回滚**：`core/PathOptions.cs:34-35,43` 现硬编码 `jdk-28+13`；`core/ComponentManager.cs:313-376` EnsureJdk28、`:441-460` VerifyJava28（`:457` 用版本字符串子串匹配，不健壮）。改为读契约目录/zip/在线源；版本用 major 解析（禁止子串，避免 `1.8.0_25` 误判）；安装前置校验游戏未运行/文件未占用/磁盘余量；来源顺序 bundled → 在线（SHA256 校验，缺哈希视为 blocker，不静默接受）；解压到事务暂存→找 `bin/java.exe`→`-version` 校验 major≥25→旧目录移备份→原子移入→回读校验，失败恢复旧目录；旧目录 `.bak-galaxykernel-*` 按保留数清理；`jcmd` 若裁剪需评估保留（launcher 线程绑定依赖；未证）。
- **C1.5 启动文件行级托管**：统一分类与优先级：`vmparams`、`fr.vmparams`、`Miko_Simple.txt`/`Miko_Lite.txt`、其它含 `StarfarerLauncher` 的 `Miko_*.txt`、其它根目录同时含 `StarfarerLauncher` 与 `-classpath|-cp|--class-path` 的 `*.txt`（仅告警不写）；不扫子目录。`vmparams`/`fr.vmparams` 只移除 owned（`galaxy-kernel-agent.jar`）与 legacy owned/注册表允许的 agent 行，不添加；`Miko_*` 先移除所有 owned/legacy 行再在首个 `-javaagent`/classpath/`StarfarerLauncher` 定位点前插入恰 1 条 owned 行（定位不到 → blocker）；保留未知行/顺序/注释/空行，保留 BOM 与逐行 EOL（现 `Remove-GalaxyAgentLines`/`Add-AgentLine` 用 `[Environment]::NewLine` 会改动原始 EOL，`scripts/Install-GalaxyKernel.ps1:331-352`）；不自动改 `-Xms/-Xmx/-Xss/-XX/-D/--add-opens` 等非 owned 行（`-Xmx` 只能由用户主动在内存页修改）；启动时临时净化原文件不回写（`JvmArgumentSanitizer` 规则收敛为单一规则集）；`Miko_Rouge.bat` 仅当为我方生成模板时把 `jdk-28+13` 迁到契约目录，用户自定义 bat 只告警（`scripts/Install-GalaxyKernel.ps1:299-329` 现只在文件不存在时生成）。
- **C1.6 enabled_mods 与 mods 放置**：官方语义（[MOD-MANAGER.md](MOD-MANAGER.md) §5）：`enabledMods` 数组、按 `mod_info.json` 的 `id` 精确匹配（区分大小写、不 trim，存在尾随空格 id）、未知/未安装 id 静默忽略、重复 id 只启用一次、加载时按 Mod `name` 重排（文件顺序不保留）、解析失败按空列表处理、官方保存形如 `toString(2)`（首键内联、数组每行 2 空格、无尾随换行）。设计要求：新写入口保留未知顶层字段与未知 id、保留现有顺序（用户主动排序才调用官方排序）、缺失/坏 JSON 分别 blocker、写前备份并原子替换（`FileTransaction.WriteAllTextAtomic`），**游戏/启动器运行时禁止写入**（MOD-MANAGER L85）。现状缺陷：`core/Game/EnabledModsStore.cs:11-34` 只读写 `enabledMods`（丢未知顶层字段）；安装器 `scripts/Install-GalaxyKernel.ps1:673-682` 用 `ConvertFrom-Json/ConvertTo-Json` 重排追加且 `:425-431` 强制要求 `enabledMods` 存在；`ComponentManager.EnsureEnabledMod`（`core/ComponentManager.cs:554-563`）在事务外直接备份/改写。mods 放置仅操作 `mods/galaxy-kernel`；旧目录移入事务备份；配置合并复用 `Merge-PropertiesText`（`scripts/Install-GalaxyKernel.ps1:77-95`）并保留用户未知文件/键；`galaxy_kernel` 缺失时追加，不重排。
- **C1.7 事务/备份/回滚/dry-run/幂等/崩溃恢复**：流水线 `preflight（只读快照）→ Plan（确定性排序+planHash）→ [DryRun 零写入并退出] → TxnBegin（journal/plan/backup-manifest）→ Apply（备份→写临时→原子替换→记账）→ Verify（逐动作后置条件+全局不变量）→ Commit（清事务目录、按保留数清旧备份、写 starcore-data/env/last-apply.json）→ 失败：逆序回滚（恢复旧 JDK/旧 mod/旧 enabled/旧 launch 文件，删新建文件）`。**必须修复的现存缺陷**：`-DryRun` 分支 `scripts/Install-GalaxyKernel.ps1:498-534` 实际执行 `New-Item`、解压 JDK、移动旧 JDK 为 `.bak`、移动新 JDK、`Remove-OldJdkBackups` 并删除旧备份（DryRun 非只读）。备份：单文件 `<file>.bak-galaxykernel-<stamp>[-<rand6>]`（`Install:120-127`）；目录/大项移事务目录或 `starcore-data/backups/<stamp>-compat/`；默认每目标保留最近 2 份；只清我方命名模式。并发锁 `<gameRoot>/.galaxy-kernel-tmp/env.lock`（PID/时间；存活性检查，stale 接管需记日志）；dry-run 不建锁不写文件；崩溃残留 `env-*`/`*.tmp.<hex>` 识别为 `STALE_TXN`，默认仅报告/归档，`-RecoverStaleTxn` 才按 journal 回滚。Verify 不变量：每个改后文件回读通过、owned agent 行恰 1 条（Miko）或 0 条（vmparams/fr.vmparams）、未知行/字节 diff 恰等于计划、`saves/**` 文件列表+mtime/哈希不变、`starcore-data/**` 不丢文件；第二次 apply 必须 `ENV_NOOP` 且 0 写入。
- **C1.8 触发与失败回退**：控制台「一键安装/修复/更新」→ Install/Auto 模式（先展示计划）；启动前/首次启动 → `FirstRun`（launcher 启动前，或控制台启动时）：环境完整则 `ENV_NOOP` 零写入直接启动；不完整在事务内自动应用，失败**不阻断游戏**：写 `ENV_AUTO_CONFIG_FAILED` + CrashCache/StarCoreAlert 提示，并用现有净化参数回退尝试启动，下次幂等重试；提供 `--no-auto-config` 调试/关闭开关。`Apply-SelfUpdate.ps1` 在包更新成功后调用 `-Mode Upgrade`；失败则回滚包（保持旧环境）。`Uninstall-GalaxyKernel.ps1` 改走统一入口 `-Mode Uninstall`，删除项先入事务备份，保留 `saves` 与 `starcore-data`，`-DryRun` 零写入。
- **C1.9 与 W1/W3 的边界**：C1 只提供 `patch-jar`/`ensure-jdk`/`ensure-mod`/`edit-launchfile`/`edit-enabled-mods`/`cleanup` 动作与首次启动事务接口；免烘焙纹理缓存与后台 worker 归 W3 设计；JDK 版本/选型/授权归 W1；W6 不重复实现 W3/W1 算法。首次启动 `FirstRun` 不强制在每次启动执行重活；是否/何时后台生成缓存由 W3 接入。

### 2.2 D63-C2 功能重叠优化 Mod 自动关闭

- **C2.1 注册表与规则**：数据落在 `config/migrations.json.conflictMods`（单一真源，见 §3/§2.3；字段：`id`、别名/目录名、检测线索（mod id / 路径 / `-javaagent` 模式）、版本约束、能力标签、`kind` = `hard-conflict|overlap|redundant`、`action` = `auto-disable|warn|managed`、`requiresConsent`、`optOut`、`reason`、`evidence`、`since`）。`galaxy_kernel` 永不进入禁用集。**只有星核自有注册表可以自动禁用其他 Mod；Mod 自己的 `galaxy-compat.json` 冲突声明只进 `CompatReport`/告警（`DISABLE_OTHER`/`HALT` 在 v1.0 不直接禁用他人，见 §2.4 与 `MOD-COMPAT-API.md` §4）。**
- **C2.2 执行语义**：只编辑 `mods/enabled_mods.json` 的 `enabledMods`：命中 `action=auto-disable` 且版本区间匹配、Mod 已安装且启用、无依赖保护冲突 → 移除该 id（保留其余 id/顺序/未知字段），写前备份 `.bak-galaxykernel-<stamp>`，记录 `starcore-data/disabled-mods.json`（modId、version、ruleId、原索引、时间、备份路径）供一键恢复。**不删除/移动任何 Mod 目录、文件、存档。**依赖保护：若任一保持启用的 Mod 的 `dependencies` 引用被禁用 id，则不自动禁用，降级 `warn`（`ModInfo` 已解析冲突/依赖字段，`docs/MOD-MANAGER.md` §3-§5）。版本无法解析/重复 id/版本字段缺失 → 只告警不禁用；未知优化 Mod → 只告警；`action=warn`/`managed` 不自动禁用。默认 `autoDisableOverlap=true` 仅对已复核的硬冲突/明确重叠；`requiresConsent=true` 或可疑项需用户确认；`-NoAutoDisable` 或 `compat.autoDisableOverlap=false` 可全局关闭；`-DryRun` 输出将禁用的 id/版本/原因。重复执行幂等（已禁用 → `skipped:NOT_ENABLED`）。启动链检测优先：`detect` 先读所有已知启动入口（`Miko_Simple.txt`/`Miko_Lite.txt`/`vmparams`/`fr.vmparams`/`fr.bat`/`Miko_Rouge.bat`/`starsector.bat`）的 `-javaagent:` 与 `-Dhypernova.*`/`-Dstarsector.galaxy.*`，再读 `enabled_mods.json` 与 `mod_info.json`（`.bak` 目录标为备份、不启用）。
- **C2.3 首批注册表（以 0.70.0 只读盘点 2026-12-22 为准；live 92 个唯一启用 id 中未安装下列外部冲突项）**：

| 分组 | Mod/检测线索 | 规则建议 | 证据/备注 |
|---|---|---|---|
| auto-disable（硬冲突/明确重叠） | 独立 Combat Turbo `starsector_combat_turbo` 0.9.5（含 `combat-turbo-agent.jar` 启动行）；SSOptimizer `ssoptimizer` 0.3.3；`StarsectorParallel`；MixinFR/MixinLib（mod id `MixinLib`，含 FR 0.9.5）；`active-stats` 1.0（`active-stats*.jar`/`-javaagent`） | 检测到即自动关闭对应 mod id（若存在/启用）+ 移除冲突 `-javaagent` 行（备份）；SSOptimizer 原帖要求与星核/FR/Hypernova/Mikohime/VramOptimizer 二选一（强警告）；MixinFR/MixinLib 自动关闭 + 强告警，**绝不并入/不拷贝源码**；active-stats 关闭/提示移除 | CT README:12,225-232 + `docs/0.63-LICENSE-INVENTORY.md:41-42`；`docs/MOD-PACKAGING.md:80`；`docs/archive/SSOptimizer 历史记录:12,147`；`探针历史记录:18,54-75`；`docs/0.63-LICENSE-INVENTORY.md:22,36`；上游/原帖冲突说明未由我方复跑 |
| managed（星核托管组件，不按重叠关闭） | `hypernova_infinite_engine`、`VramOptimizer`（有 mod id）；FR（`starsector-core/fr.jar`，无 mod id）；Mikohime（`mikohime/`+`jdk-28+13`，无 mod id） | 由组件管理/升级同步与去重；不自动关闭；版本漂移由升级流程统一；重复旧备份目录（如 `mods/hypernova_infinite_engine.bak-*`，同 id）标为备份、移出 `mods/` 需用户同意，不静默删除 | `docs/BAKING.md:20-23`、`core/ComponentManager.cs:67-81,115`、`docs/0.63-LICENSE-INVENTORY.md:20,34`；live FR 1.0.10/bundled 1.0.8、HN 1.9.11/bundled 1.9.10 版本差 |
| warn-only（只告警） | `shaderLib`（GraphicsLib）、`BoxUtil`、`particleengine`、`aitweaks`、`speedUp`、`Clean_Sector` 及框架/内容 Mod | 永不自动关闭；FR 已知不兼容项（BoxUtil ≥1.6.0 与 FR 需 GL4.5；Particle Engine 大战斗偶发崩溃）只告警；AITweaks/SpeedUp/Clean_Sector 非同类优化 | `docs/MOD-PACKAGING.md:80`、`docs/COMPLIANCE.md:23-32`；`fr.readme.txt:27-28`；0.70.0 只读盘点 |
| 未知优化 Mod | 其他 | 只告警（`warn`），不自动禁用 | 一律未证 |

- **C2.4 报告与恢复**：输出 `COMPAT_OVERLAP disabled=<ids> warned=<ids> kept=<ids> backup=<file>`；JSON 报告含 ruleId/版本/原索引；恢复命令/按钮按 `disabled-mods.json` 原索引回插并保留备份；未命中/已禁用/依赖保护/版本不可解析全部有原因码。

### 2.3 D63-C3 升级/安装新版后自动剔除废弃/有害/不需要的配置与功能

- **C3.1 单一真源 `config/migrations.json`（新，schemaVersion=1）**：顶层 `product`、`minEngineVersion`、`retention`、`neverPaths`、`managedRoots`（game/package/temp）、`retiredKeys`、`rules[]`、`conflictMods[]`（C2：`action=auto-disable|warn|managed` + 检测线索）、`modAdapters{descriptorFile:"galaxy-compat.json",...}`（C4）；由 `config/env-manifest.json` 的 `compat.rulesFile` 指向。分项设计中的 `config/cleanup-rules.json`、`config/overlap-mod-rules.json` **不落盘**（避免平行真源）；`galaxy-compat.json` 为唯一 Mod 声明文件名（不使用 `starcore-compat.json`/`starcore.compat.json`）。`New-ReleasePackage.ps1` 需把新配置纳入 `mainRequired` 与复制清单（现 `:281,:396-410` 只复制 `engine-version.txt`/`galaxy-kernel.properties` 与资源图）。规则 `evidence` 字段只许写仓库相对路径或公开来源，禁止个人绝对路径/内部工作目录/人员信息（公开包会包含该配置）。
- **C3.2 白名单规则首批（3 类，全部可回滚；完整清单以实现卡合入为准）**：

| 类别 | 规则 ID（首批） | 匹配/动作 | 依据/约束 |
|---|---|---|---|
| deprecated | `DEP-CT-RETIRED-5KEYS`、`DEP-CT-DIAG-KEYS` | 从 `galaxy-kernel.properties`/`combat_turbo.properties` 删除 5 个 CT 0.9.5 退役实验键（`patch.render-sprite-batch`、`patch.render-engine-flame-batch`、`patch.campaign-pattern-cache`、`patch.campaign-reach-economy-cache`、`patch.campaign-fleet-broadphase`）与 2 个退役诊断键（`patch.method-timing.enabled`、`telemetry.enabled`）；先备份、报告行号 | 本地 `config/galaxy-kernel.properties:37-38,88-92`、`mod/galaxy-kernel/config/combat_turbo.properties:37-38,88-92` 仍存在；CT 0.9.5 README:146-148 明示 5 项退役、普通配置忽略并告警；0.9.5 下本地 `true` 属失效残留；`core/RuntimeReportService.cs:94` 仍按两键报告「精灵/火焰合批」→ 假阳性，需同步修 |
| deprecated | `DEP-JDK28-OLD-DIR` | 仅当 `jdk-25` 可用且 `-version` 通过后，把 `jdk-28+13` 移入 `starcore-data/backups/<stamp>-compat/`（保留 1 代）；JDK25 失败则 `skipped:CONDITION_FALSE` 保留 | `core/PathOptions.cs:34` 硬编码、`scripts/Install-GalaxyKernel.ps1:188-198` 只清 `jdk-28+13.bak-*`；W1 |
| deprecated | `DEP-OLD-CONFIG-KEYS`、`DEP-OLD-PACKAGE-DIR`、`DEP-FR-VMPARAMS-AGENT`、`DEP-MIKO-OLD-MARKER` | 退役 GK/CT 键表；旧包目录 `<exeDir>/../GalaxyKernel/package`、`<gameRoot>/../GalaxyKernel/package` 移至备份（仅当当前有效包存在）；组件退役后清理对应 agent 行/我方生成标记文件 | `core/PathOptions.cs:83-98` 旧包回退顺序；`docs/0.63-LICENSE-INVENTORY.md:20,34`；后两条**条件依赖 W2 组件去留**，未定前不执行 |
| harmful | `HARM-DUP-JAVAAGENT`、`HARM-CONFLICT-AGENT`、`HARM-STALE-NEW`、`HARM-BROKEN-TMP`、`HARM-DUP-PROP-KEYS` | 同一 `-javaagent:<jar>` 重复归一（保留首个）；注册表冲突 agent（如 `combat-turbo-agent.jar`）行移除并标 conflict；目标存在且 >10 分钟的 `.new`/中断残留事务目录/`*.tmp.<32hex>` 清理；我方两份 properties 重复键保留最后一条（Properties 语义）并入备份 | `scripts/Install-GalaxyKernel.ps1:253-269,331-352`（现只在 vmparams/fr.vmparams 清 agent、Miko 去重）；`scripts/Uninstall-GalaxyKernel.ps1:99-105`；`core/Infrastructure/FileTransaction.cs:10-23`；`Install:77-95` 后者覆盖语义 |
| harmful | `HARM-BAD-AGENT-PATH`（收紧）、`HARM-ORPHAN-MOD-ENABLE`（收紧）、`HARM-CONFLICT-MOD` | `-javaagent` 指向不存在 jar：**仅**当路径匹配 owned/注册表/托管目录时移除，否则 `kept:UNKNOWN` 告警；启用但目录不存在的 id：**仅**当属于我方已退役组件/注册表条目时移除，其余告警保留；`HARM-CONFLICT-MOD` 与 C2 同一执行器（`enabled_mods.json`，永不删 Mod 文件） | 防误删用户 Mod/路径；与 C2 共用规则与备份；`docs/MOD-MANAGER.md:74` 未知 id 官方静默忽略 |
| harmful | `HARM-HYPERNOVA-FRAMEPROBE`、`HARM-DUP-MODID-BACKUP`、`HARM-LAUNCH-CHAIN-INCONSISTENT` | 移除启动链中的 `-Dhypernova.frameProbe=true`（星核托管组件参数，备份；按 D63-14 风险项默认关，待 W4/维护者 确认）；含重复 mod id 的旧备份目录（如 `mods/hypernova_infinite_engine.bak-*`）扫描时标为备份、移出 `mods/` 需用户同意不静默删除；启动文件 agent 链不一致（如 `vmparams` 仅 hypernova agent、`fr.vmparams` 仅 fr.jar、`Miko_Simple` 4 agent、`starsector.bat` 无 agent）时按**实际启动入口**探测→统一或阻断并提示（不静默改所有文件） | 0.70.0 只读盘点 2026-12-22；`docs/FLAGS.md:51-52`、`docs/BAKING.md:20-23`；`scripts/Install-GalaxyKernel.ps1:253-269`；`docs/0.63-LICENSE-INVENTORY.md:34` |
| unneeded | `UNN-BACKUP-RETENTION`、`UNN-BAKE-BACKUP-RETENTION`、`UNN-MOD-BACKUP-DIRS`、`UNN-TEMP-UPDATE-DIRS`、`UNN-OLD-DOWNLOAD-ZIP`、`UNN-OLD-BUNDLED-ARCHIVE`、`UNN-OUR-LOGS`、`UNN-ORPHAN-DDSCACHE`、`UNN-STALE-CACHE-GENS` | 我方 `.bak-galaxykernel-*`（每目标留最近 2 份且 >30 天）、`starcore-data/backups/*-bake`（留 2 份）、组件旧备份目录、`%TEMP%/galaxy-kernel-update-*` 等 >7 天、用户下载旧 zip（user 域默认只报告）、旧 `bundled` 包/退役 zip（`bundled/` 已齐且 >7 天）、我方日志（>14 天或 >5MB 轮转）、孤立 DDSCache/旧缓存代（W3 落地后） | 阈值/期限为建议值，**未获用户确认**；`saves`/Mod 目录/游戏日志/现役 DDSCache/第三方配置永不进规则；user 域 `dryRunOnly` |

- **C3.3 明确永不自动处理**：`saves/**`（硬编码前缀、规范化路径比较，含 `saves/common/combat_turbo_user.properties.data`）；`mods/<任意 Mod>/**`（仅允许 `mods/enabled_mods.json` 与 `mods/galaxy-kernel/`）；用户未知配置键、未知 agent/参数行、第三方 Mod config、根目录未知 `.zip`/内部工作目录/日志、`jre/`、`starsector-core/` 非白名单文件、现役 79 个 DDSCache 目录、`starfarer_obf.jar` 本体（只经 converter）。
- **C3.4 触发/执行/报告**：与 C1 同一事务引擎执行；触发点为安装后置校验之后、提交之前；自更新 staging 复制/配置验证后、提交之前；首次启动（快速只读扫描；重活只在安装/更新/后台或用户确认后执行；用状态 `(engineVersion, schemaVersion, rulesSha256)` 去重，正常启动不反复调 PS/扫描）；控制台手动「清理与迁移」预览+二次确认；卸载可选 `-CleanCompatArtifacts`。每规则声明式执行：`scan → plan → backup → apply → verify → report`。报告（JSON+文本）：`{stamp, trigger, engineVersion, schemaVersion, rulesSha256, dryRun, removed:[{ruleId,category,path,bytes,backupPath,detail}], kept:[{path,reason}], skipped:[{ruleId,path,reason}], totals:{removed,kept,skipped,backupBytes}}`；日志行 `MIGRATIONS removed=N kept=N skipped=N backup=<dir>`；状态写 `starcore-data/migrations-state.json`，报告写 `starcore-data/logs/compat-<stamp>.json`。
- **C3.5 幂等/安全守卫**：`dryRun` 0 写入（前后全树哈希一致，不建目录/锁/备份）；第二次 apply `removed=0` 且不产生新备份目录；规则文件缺失/JSON 错/未知 schemaVersion/重复 id/未知 kind/路径越界 → 拒绝执行并 0 写入（校验脚本 `tools/audit/check-migrations.mjs` 或构建内断言，计划新增）；路径规范化后必须仍在 `GameRoot`/`PackageRoot`/`%TEMP%` 内且无 `..`/符号链接穿越；任意 `saves` 落点 → `FORBIDDEN_PATH`；游戏/进程占用或只读 → `BUSY`/`WRITE_DENIED` 跳过且不部分写入；单次备份总量超过阈值（建议 500MB）停止并 `LIMIT_EXCEEDED`；规则必须带 `reason` 与 `evidence`。
- **C3.6 「功能」清理的边界**：W6 只清理退役键、冲突 agent/Mod 启用项、旧组件残留与我方临时产物；**不静默改变 W4 的功能开关默认值**（探针/合批等默认值由 W4 决策与 `FLAGS.md` 统一）；用户主动设置且未退役的功能键一律 `kept` 并报告；`-Dcombatturbo.dev.allowRetiredExperimental=true` 不得由星核自动设置。

### 2.4 D63-C4 公开 Mod 适配接口

- **C4.1 契约与交付物**：公开契约见 [MOD-COMPAT-API.md](MOD-COMPAT-API.md)（单一真源）；交付物：`galaxy-api-1.0.0.jar`（稳定包 `perf.galaxy.api`，`--release 17`，无第三方/游戏类依赖）、`GalaxyCompatAdapter` SPI（`id/version/apiVersion/yields/requires/conflicts/parallelPolicy/batchPolicy/renderPolicy/patchPolicy` + 可选生命周期/hook）、`ServiceLoader` 加载、Mod 根目录 `galaxy-compat.json` 声明式文件（`schemaVersion/id/name/version/apiVersion/adapterJar/yields/requires/conflicts/parallel/batch/render/patches`）、`apiVersion` 协商（`GalaxyApi.VERSION="1.0"`，宿主 major=1 且 adapter minor ≤ host minor，双声明须一致）、适配器异常隔离（累计 3 次错误自动 disable + 保守回退）、示例/文档/测试。
- **C4.2 实现状态（初版 2026-12-22；B7 2026-12-23 补全为 55/55；Zulu25）**：`api/perf/galaxy/api` 17 源（`dist/galaxy-api-1.0.0.jar` 与 `mod/galaxy-kernel/api/galaxy-api-1.0.0.jar` 21 class、仅 `perf/galaxy/api`、major 61、SHA256 相同 `9bdb684a1510e486197df796f31263e7e6c15a2c7baed5d04ca6a765f73a76d8`）、`src/perf/galaxy/compat` 9 文件、`CompatTransformerPolicy.java`、`ConverterCompat.java`、`test/perf/galaxy/compat` 4 文件（55 条）；`build.ps1` EXIT=0、TESTS 224/0（C4 55/55：T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op）、`TEST_COMPILE_OK sources=76`、6 项 AgentSmoke 全 OK、`PATCH_DUMP_OK`；写操作 grep 仅读 `enabled_mods`；B7 覆盖多 provider/上限/生命周期、逐 item ParallelPolicy、真实 Frame/premain、T9 离线微基准；真实游戏 E2E 未证。C1–C3 已实现（6 模块；26 条规则；`-Strict`/FirstRun/退出码/恢复/自更新；离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；残余见 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) §5）。
- **B7 补全（2026-12-23，Zulu25）**：C4 55/55（T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45 项计划全覆）；关闭 T5 逐 item ParallelPolicy、T6 `mergeMarketSuggestion` 仅建议、T7 真实 Frame/premain、T9 离线微基准；新增多 provider 全加载/256 清单/64 adapter/8MiB jar 上限/生命周期；最新 Zulu25 全量构建 TESTS 224/0、TEST_COMPILE_OK sources=76、CT 93/93；真实游戏 E2E/T9 实机热路径未证。
- **C4.3 模式/语义（已测）**：`off` 不读声明；`default` 标准校验；`safe` 仍应用 JSON 声明但绝不加载 adapter 代码；`strict` 任意声明 warning/error 整份停用；未知模式→`default`；`enabled_mods` 缺失/无效 fail-open（告警并跳过全部声明/适配器）；`requires` 仅门控 adapter（JSON-only 仍生效）；`conflicts` 仅双方启用时生效，`DISABLE_SELF` 让路、`DISABLE_OTHER`/`HALT` 降级告警；adapter 异常累计 3 次仅禁用 adapter contribution 并发布新不可变快照（JSON 声明保留）；hook 仅宿主主线程调用，worker 上返回 DEFAULT 并记 `COMPAT_WORKER_HOOK_IGNORED`。

## 3. 统一架构与文件名收敛（W6 关键裁决；C4 已补全 55/55，C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；残余见 UNFINISHED §5））

| 关注点 | 单一真源/单一执行器（本总设计口径） | 说明 |
|---|---|---|
| 环境契约 | `config/env-manifest.json`（新） | JDK/agent 行/launch 文件/备份策略/mod id/包清单；PS 与 `shared/EnvContract.cs` 同读 |
| 清理/重叠/适配规则 | `config/migrations.json`（新） | `rules[]` + `conflictMods[]` + `modAdapters`；`env-manifest.compat.rulesFile` 指向它 |
| 不落盘的中间文件名 | `config/cleanup-rules.json`、`config/overlap-mod-rules.json`、`starcore-compat.json`、`starcore.compat.json` | 分项设计里的中间名/别名，由本总设计收敛；实现前以 维护者 批准为准 |
| 执行引擎 | `scripts/Configure-GalaxyEnv.ps1` + `scripts/lib/GalaxyEnv.*.psm1` | 安装/升级/修复/首启/卸载/清理都走它；不再另建 C# 清理执行器（C# 仅契约/只读状态/UI/报告；若 launcher 完全不接受 PS 依赖，再以同一契约/计划模型移植，属开放决策） |
| 旧入口 | `Install-GalaxyKernel.ps1`、`Uninstall-GalaxyKernel.ps1`、`Apply-SelfUpdate.ps1` | 保留文件名/旧参数兼容，改薄壳转发；事务/发现/写入逻辑迁入模块，避免双实现 |
| 备份/锁/写 | 现有 `core/Infrastructure/{OperationLock,BackupStore,FileTransaction}.cs` 范式 + `.bak-galaxykernel-*` / `starcore-data/backups/` | 单文件备份保留数、目录/大项移事务或 compat 备份；`saves/**` 硬拒绝 |
| 状态 | `starcore-data/env/last-apply.json`、`starcore-data/migrations-state.json`、`starcore-data/disabled-mods.json` | 幂等去重、恢复与审计；不放个人路径/人员信息 |
| API 制品/报告 | `galaxy-api-1.0.0.jar`（`perf.galaxy.api` 包）；`CompatReport`；`-Dstarsector.galaxy.compat=off|safe|strict|default` | API 只读报告供环境/清理事务消费；不直接写 `enabled_mods.json`；`off` 可整体回退 |

执行顺序固定：`preflight（只读）→ Plan（确定性）→ [DryRun] → 备份 → 应用（原子写）→ Verify → Commit / Rollback → 报告`。所有入口先做占用/权限/锁/磁盘/多候选根检查；失败在任何写入前阻断（exit 10/20/21）或完整回滚（exit 11/12）。

## 4. 实施阶段范围与建议写集（最终以 维护者 工作项为准）

| 域 | 建议文件 | 改动摘要 |
|---|---|---|
| 契约/规则 | 新 `config/env-manifest.json`、`config/migrations.json`；`scripts/New-ReleasePackage.ps1`（`:281,:396-410`） | 单一真源与打包校验；规则 evidence 去敏 |
| PS 引擎/旧脚本 | 新 `scripts/Configure-GalaxyEnv.ps1`、`scripts/lib/GalaxyEnv.*.psm1`；`scripts/Install-GalaxyKernel.ps1`、`Uninstall-GalaxyKernel.ps1`、`Apply-SelfUpdate.ps1` | 收敛入口；修 DryRun 写盘、EOL/BOM、JSON 保真、卸载回滚；自更新后调 Upgrade |
| C# 契约/核心 | 新 `shared/EnvContract.cs`；`core/PathOptions.cs:16-38,67-81`、`core/GameRootLocator.cs:18-34`、`core/ComponentManager.cs:313-460,513-563`、`core/Game/EnabledModsStore.cs:11-34`、`core/Game/ModManagerService.cs:25-52`、`core/Game/ModRegistry.cs`/`ModInfo.cs`、`core/RuntimeReportService.cs:94` | 去硬编码/去重复发现；保真写 enabled_mods；统一事务写；修 CT 假阳性状态 |
| launcher/UI | `launcher/GalaxyKernelLauncher.cs`（预检/启动前）、`core/UI/ConsoleShell.{Actions,Mods,Launch,Uninstall,Backup,Settings}.cs` | 首启 `FirstRun`、计划/报告展示、清理入口、确认流 |
| Java/API | 新 `api/perf/galaxy/api/*`、`galaxy-api-1.0.0.jar`；新 agent/converter 兼容层（`CompatManager`/`CompatSnapshot`/`CompatReport`/`GalaxyCompatRegistry` 等，具体类名以实现卡为准）；改 `agentsrc/perf/galaxy/agent/GalaxyCombinedAgent.java:11-27`、`src/perf/galaxy/agent/GalaxyAgent.java:32-139`、`src/perf/galaxy/parallel/PerfRuntime.java`、`src/perf/galaxy/batch/FrameBatch.java`、`src/perf/galaxy/agent/GenirBatchTransformer.java`、`src/perf/galaxy/convert/GalaxyJarConverter.java`；`build.ps1` 打包 API/服务文件 | SPI/ServiceLoader/声明解析/规则消费/有效状态/converter PatchPolicy；依赖 CT 0.9.5 源码合入 |
| 测试/验收 | `test/perf/galaxy/api/*`、安装/卸载/自更新/首启夹具、`tools/acceptance/` 扩展（维护者本地验证入口，本地开发脚本，不随公开发布包/公开仓库携带）、独立副本实机 A/B（仓库外、维护者 批准后） | 见 §6；新分母实现后回填 |
| 文档 | docs/README.md 登记；`MOD-COMPAT-API.md`；后续由维护者分派 BAKING/COMPLIANCE/FLAGS/TESTING/CHANGELOG 更新 | W5 文档审计已更新全部 0.70.0 公开文档（W1/W6/B7 数字与 B2–B7 状态已回填、公开扫描通过） |

**C4 已落地范围（2026-12-22 初版；B7 2026-12-23 补全为 55/55；最新 Zulu25 全量 TESTS 224/0）**：`api/perf/galaxy/api`（17）、`src/perf/galaxy/compat`（9）、`CompatTransformerPolicy.java`、`ConverterCompat.java`、`test/perf/galaxy/compat`（4 文件、55 条）；修改 `build.ps1`/`GalaxyAgent`/`GenirBatchTransformer`/`FrameBatch`/`PerfRuntime`/`GalaxyJarConverter`/`TestMain`（改前备份 7/7，本地保留）。C1/C2/C3 的 `config/env-manifest.json`、`config/migrations.json`、PS 引擎（6 模块）、C# 契约、launcher/UI **已实现并交付（B2–B7 已完成；离线夹具 359/359；未实机；发布前待独立复验）**。

## 5. 回滚方案

| 项目 | 触发 | 回滚 | 证据 |
|---|---|---|---|
| 环境自动配置 | 任一动作/校验失败、启动失败 | 事务逆序回滚（旧 JDK/旧 mod/旧 launch 文件/旧 enabled_mods）；保留 txn/journal；exit 11/12 区分完整/不完整 | `scripts/Install-GalaxyKernel.ps1:145-180,735-740` 现有模式；新 `env.lock` + journal |
| 重叠 Mod 禁用 | 误禁/用户要求恢复 | 由 `.bak-galaxykernel-*` 或 `starcore-data/disabled-mods.json` 原索引恢复 `enabled_mods.json`；Mod 文件从未被删，无需还原 | C2；备份由 C1 事务生成 |
| 升级清理 | 误删/规则错误 | `starcore-data/backups/<stamp>-compat/` + `manifest.json`（原路径/SHA256/前后大小）逐项恢复；规则 schema 异常/路径越界直接拒绝 0 写入 | C3；`BackupStore` 范式 `core/Infrastructure/BackupStore.cs:34-108` |
| 自更新 | 新包环境重配失败 | 调用现有 `Restore-StagedFiles` 恢复旧包与旧环境；旧 `bundled` 清理仅在成功后提交 | `scripts/Apply-SelfUpdate.ps1:91-139,233-319` |
| 首次启动自动配置 | 配置失败/UAC 拒绝/文件占用 | 不阻断游戏：记录 `ENV_AUTO_CONFIG_FAILED` + CrashCache/StarCoreAlert，用净化参数回退启动；`--no-auto-config` 跳过；下次幂等重试 | C1.8；`docs/BAKING.md:6-12` 现有预检/回退 |
| Mod 适配接口 | 适配器误判/崩溃/兼容问题 | `-Dstarsector.galaxy.compat=off` 整体关闭；删除该 Mod 的 `galaxy-compat.json`/适配器 jar；适配器无持久化写入 | C4；`MOD-COMPAT-API.md` 失败策略 |
| 回退 0.62 | 0.63 实现/部署失败 | 保留 0.62 发布包/本地备份；恢复 `bundled` 与旧安装器/launcher/JDK28 备份；未获授权不部署不发布 | `DESIGN-0.63.md` §5；交接文档路径不写入本文件 |

## 6. 验收判据（带分母；C4 55/55，C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机））

| 编号 | 判据 | 建议分母/场景数 | 0.62 基线（真实） | 状态 |
|---|---|---|---|---|
| D63-C1 | 环境自动配置：dry-run 零写入、全新安装、升级（0.62 同构副本）、幂等、文件保真（BOM/EOL/未知行）、enabled_mods 边界、JDK 失败回滚、launcher 占用、只读/可写边界、saves 不变量、自更新联动、首启自动配置/回退、并发锁、多安装根、卸载事务、PS5.1/PS7 Parser、W1 联动、W6 重叠/清理联动 | 19/19 类场景（环境分项设计测试清单 1–19），每例 PASS/FAIL + before/after manifest hash + exit code + 日志行；GAP=0 | 0.62 最坏安装 33/33、Parser 0 错、部署 15/15；0.63 新分母待实现后回填 | 已实现（B2/B3/B5/B6；FirstRun 同步闭环、schema/不变量、`-Strict`、exit 21/22/12、stale txn、在线 JDK `file://`；离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；残余见 §7/UNFINISHED §5；发布前待独立复验） |
| D63-C2 | 重叠 Mod 自动关闭：硬冲突禁用+备份+记录；软重叠仅告警；未证/版本不可解析仅告警；未安装无动作；依赖保护；恢复/撤销；dry-run 零写入且 Mod 文件哈希不变；`galaxy_kernel` 永不禁用+二次运行幂等 | 8/8 用例 | `docs/MOD-PACKAGING.md:80` 仅有互斥记载，无自动关闭实现 | 已实现（5 条硬冲突自动禁用 + warnOnly + managed 永不禁用 + consent exit 22/`-Consent`；离线夹具覆盖；未实机；发布前待独立复验） |
| D63-C3 | 升级清理：dry-run 零写入；apply 后幂等（removed=0、无新备份）；7 个 CT 退役键删除且用户键保留；重复/冲突 agent 归一/移除；冲突 Mod/孤儿 id 按规则且 Mod 文件哈希不变；失败回滚；崩溃残留恢复；`saves/**` 前后哈希全等（含规则被篡改指向 saves 仍被硬守卫拒绝）；unknown 路径/根 `.zip`/日志/第三方配置 kept 不变；旧包陷阱；旧 JDK28 归档条件；自更新联动；规则篡改校验拒绝；打包含 migrations 且校验 PASS；进程占用 skipped；只读/目录缺失不部分写 | 16/16 场景（清理分项设计 A1–A16） | 0.62 无清理器；live 只读发现 22 个 `.bak-*`、2 份 bake 备份、1 个 HN 备份目录、7 个退役键 | 已实现（26 条规则：20 执行型 + 4 映射 + 2 只报告；B4/MG 覆盖；未实机；发布前待独立复验） |
| D63-C4 | Mod 适配接口：声明校验、apiVersion 协商、ServiceLoader 隔离、异常隔离/熔断、功能 yield 与有效状态、AI allow/deny/主线程、冲突/依赖/能力查询、无声明无操作、示例编译 | 45/45（计划；见 `MOD-COMPAT-API.md` §11 的 T1–T9；逐项 PASS/FAIL） | 0.62 无 API/JAR/适配器（C4 前） | **已补全（B7：55/55；T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op；45/45 计划全覆；最新 Zulu25 TESTS 224/0；真实游戏 E2E/T9 实机未证）** |
| D63-C1～C4 约束 | 编译 0 错 0 警、Critical 0、文档检查 PASS、发布包去敏 0 命中、用户明确同意 | 全部必须满足 | 0.62 基线：编译 0 错 0 警、TESTS 151/151、agent smoke 5/5、verify-packaging 87/87；0.62 历史未实机 | **基本完成/待发布门禁**：最新 Zulu25 build EXIT=0、TESTS 224/0、AgentSmoke 6 项 OK、C4 55/55；C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机）；W1-2 259/0；W1-4 Shenandoah/JDK28 生产判断 0；verify-packaging 新分母/打包/去敏/用户同意待发布前完成 |

- 0.62 基线回归（实现后必须在独立副本复跑并登记新分母）：TESTS 151/151、agent smoke 5/5、最坏安装 33/33、verify-packaging 87/87、本地部署 15/15、JDK28 强化 184 PASS/0 FAIL（0.62 历史；0.70 当前 W1-2 = 259/0）、Parser 0 错（`docs/DESIGN-0.63.md:82-102`、`docs/FLAGS.md:12`）。**0.62 历史未实机启动游戏**；92 Mod、旧存档、战斗 A/B、UAC、真实 OOM/闪退、GPU 渲染 A/B 均未验，继续列为验证缺口（`docs/DESIGN-0.63.md:99-102`）。
- C4 实测（B7，2026-12-23，Zulu25）：最新全量构建 EXIT=0、TESTS 224/0（C4 55/55：T1 10/T2 13/T3 6/T4 4 覆盖 5/T5 6/T6 5/T7 4/T8 5/T9 1 离线 9.88 ns/op）、TEST_COMPILE_OK sources=76、AgentSmoke 6 项全 OK、PATCH_DUMP_OK；C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；6 模块；26 条规则；`-Strict`/FirstRun/退出码/恢复/自更新；未实机；残余见 UNFINISHED §5）；JDK17 本轮未单独复跑 B7；真实游戏 E2E/T9 实机热路径未证。

## 7. 未证清单

1. 0.63 分项只读调研已于 2026-12-22 产出；C4 已补全（55/55；T1–T9 全覆），C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；发布前待独立复验）；口径差异见第 12 条。
2. C4 已补全（API jar 17 源→21 class、适配器/消费点、55 条测试；最新 Zulu25 全量构建 EXIT=0、TESTS 224/0、TEST 76）；C1–C3（环境引擎/6 模块/26 条规则/C# 契约/清理/重叠关闭）已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；残余见 UNFINISHED §5；发布前待独立复验）；原设计分母 19/8/16 与 26 条规则/夹具逐项映射待复核；C4 计划 45 项全部覆盖（T5/T6/T7/T9 缺口关闭；真实游戏 E2E/T9 实机未证）；0.70.0 未实机、未发布/部署；W1-2 259/0、W1-4 Shenandoah/JDK28 生产判断 0、W6 离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s；B2–B7 已完成）；完整游戏/实机/安装器未跑。
3. live 0.62 只读观察与 bundled 版本存在差异（如 FR/Hypernova 的 live 版本高于 bundled 版本，见组件只读调研）→ 自动关闭/清理的版本匹配与 92 Mod 实况未在实机核对；本文件不把 live 观察当 0.63 结果。
4. CT 0.9.5 近全量源码并入（92/93 源 + 1 adapter = 93/93 覆盖；CFR/Vine 回退 0/93；Vineflower 1.11.1 接手 46 个原 CFR 文件、24 个人工小修正；mod 4/4→8 class；仅 shaded ASM 9.9.1 保留二进制；own-bundle fork；`GalaxyBvhGuard` 改用 `TurboRuntime.replaceWave4RequiredId`；ASM 9.9.1 shaded + 9.11.1 unshaded 双声明；MIT 更新至 0.9.5；最新 Zulu25 全量构建 EXIT=0、TESTS 224/0（JDK17 本轮未单独复跑）、AGENT_CT095_SMOKE 11/11/31/0/0（20 安全类，非完整游戏启动）、Ct095GuardTest 6 项（required_ok 16/16 仅 seam 单测））；**仍未证**：live/真实战斗/性能 A/B（启动验证由用户最后自做，我方未实机启动）；用户报告 18/7/16/32、19 skipped、0.98.5a certified=true required_ok=16/16 未复跑；完整游戏 Zulu25 下 CT 19 类 `SKIPPED_STRUCTURAL` 实机清单未复现；`CampaignFleet` 无 agent 的 Zulu25 ClassFormatError 已记录不归因补丁；shaded ASM 9.9.1 仍为二进制；Vineflower 人工修正未逐类证明字节码等价；与 FR/Hypernova 组合兼容未证（见 `docs/0.63-LICENSE-INVENTORY.md` §4）。
5. C4 已离线验证 ServiceLoader 加载、safe 模式不加载 adapter、异常隔离、`enabled_mods.json` 无效时 fail-open、模式/阈值等；**真实游戏 JVM、ModClassLoader 双份类、agent premain 读取 `enabled_mods.json` 的时机/权限、converter 独立加载器行为未在真实游戏验证**；热路径耗时/缓存未压测（T9 未测）；`galaxy-compat.json` 已实现（`CompatManager`/`CompatDeclaration`/`StrictJson`）。
6. 官方 ModManager 的写入/排序/未知 id 行为来自反编译静态核对（`docs/MOD-MANAGER.md:89-92`），未启动官方启动器/游戏观察；游戏运行时写 `enabled_mods.json` 的行为未实测。
7. 首次启动自动配置在 UAC/权限不足/PS 执行策略受限/Windows 路径含中文空格/多游戏安装/启动器被占用等场景未实测；launcher 是否接受 PS 依赖为开放决策。
8. 清理阈值（每目标 2 份、30 天、>7 天、日志 14 天/5MB 等）为建议值，未获用户确认；旧包归档、DDSCache 孤立缓存清理依赖 W3；Mikohime 不再公开分发与旧 `bundled` 内 `mikohime.zip` 的处置待用户/维护者决策（`docs/0.63-LICENSE-INVENTORY.md:34,48`）。
9. 公开文档按公开子集白名单随包；`New-ReleasePackage.ps1` 打包前须按公开子集清单排除非公开 docs，并复核无本地路径/人员信息。
10. 分项清理规则的 `evidence` 字段使用仓库相对路径/公开来源，不得含本地绝对路径或非公开记录名。
11. 0.62 已发布 `StarCore-Engine-v0.62.0-bundled.7z` 含 `mikohime.zip` 的合规风险仍未处置（`docs/0.63-LICENSE-INVENTORY.md:48`）；W6 不擅自下架/删除/再分发。
12. 开放决策（待维护者/用户确认，影响实现）：① `migrations.json` 作为清理/重叠/适配挂点唯一规则文件（分项环境/清理报告曾提议 `cleanup-rules.json`/`overlap-mod-rules.json` 与 C# `CleanupService`；本总设计收敛为单一 PS 引擎，是否接受待定）；② 第三方清单的 `DISABLE_OTHER`/`HALT` 在 v1.0 仅报告/不直接禁用（分项 API 设计列出动作枚举，是否允许用户显式 opt-in 待定）；③ `-Dstarsector.galaxy.compat=safe` 语义已定（应用 JSON 声明但不加载 adapter 代码）并测试；API jar 已落 `dist/galaxy-api-1.0.0.jar` 与 `mod/galaxy-kernel/api/galaxy-api-1.0.0.jar`（sha256 相同）；构造器/签名以 `api/perf/galaxy/api` 源码为准；热注册 API 未实现（v1.0 不承诺）；④ `hypernova.frameProbe=true` 与常开探针/指标默认值属 W4/D63-14，W6 是否清理/关闭以 W4 结论为准；⑤ 清理保留阈值（2 份/30 天等）与 Mikohime 旧副本处理待用户确认。
13. 0.63 live 只读基线为 92 个唯一启用 id；`SSOptimizer`/`StarsectorParallel`/`MixinLib`/MixinFR/独立 CT/`active-stats` 未安装/未启用，上述自动关闭规则为「检测到即处理」策略，已实现并离线覆盖；不是现状实测结果（0.70.0 只读盘点，2026-12-22）。
14. **C4 残余（B7 后）**：① 逐 item ParallelPolicy 已实现并测（6 个 Aggressive*Batch + CT DualLaneGate/ParallelAiRuntime）；② Genir denyBatchClasses 已由真实 Frame 字节码测试（flush+rawAdd）；③ 多 provider 全加载/同 id 后续 `DUPLICATE_ID` 跳过；④ ≤256 清单/≤64 adapter/≤8MiB jar 上限已实现并测；⑤ 生命周期已接 `onRegister`/初始化期 `onGameSessionStart`/`onUnregister`，v1 无热加载；⑥ T5/T6/T7/T9 缺口已关闭（T9 仅离线微基准 9.88 ns/op）；真实游戏启动/渲染/Mod 生态/性能 A/B 未跑；⑦ W1-2 259/0、W1-4 Shenandoah/JDK28 生产判断 0、W6 离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）、最新 Zulu25 build EXIT=0/TESTS 224/0；完整游戏/实机/安装器未跑。
15. **CT 0.9.5 默认配置事实（W6 约束）**：默认模板 68→72 键（+4 FighterAI 键，0 删除；CT campaign 3 键关闭：market/memory true→false、entity false 保持；StarCore 68 键与旧键兼容保留）；**W6 安装/升级必须保留用户已有值/未知键并补缺合并，不得覆盖**（用户 `mods/galaxy-kernel/config/{galaxy-kernel,combat_turbo}.properties`）。

## 8. 依据行号索引（仓库相对/公开来源）

| 文件:行 | 事实 |
|---|---|
| `docs/DESIGN-0.63.md:82-102` | 0.62 基线分母与 0.63 验收要求；0.62 历史未实机/92 Mod 等未证 |
| `docs/DESIGN-0.63.md:19-54` | D63-0～D63-18 编号与范围（W6 需避让编号） |
| `docs/0.63-LICENSE-INVENTORY.md:16-24,32-44,46-56` | 组件许可/CT 硬冲突/CFLH 19 类/Mikohime 0.62 包合规 |
| `docs/MOD-MANAGER.md:61-87` | `enabled_mods.json` 语义：精确 id、排序、未知 id、解析失败、官方写入格式与备份/运行中禁写 |
| `docs/MOD-PACKAGING.md:34-44,57-62,80` | 现有安装 DryRun/备份/JAR/回滚边界、卸载不清回滚、已知互斥 |
| `docs/FLAGS.md:14-19,21-54,56-67` | 配置读取优先级、CT 退役/冲突键、`frameBatch`/`genirBatch`/`hotspotProbe` 等默认值 |
| `docs/BAKING.md:6-12,20-23,29-43` | 一键烘焙/组件安装/自动识别/JDK28/许可边界 |
| `docs/COMPLIANCE.md:18,23-32` | SSOptimizer 仅借鉴 BVH；Mikohime/Apache/Unlicense 边界 |
| `scripts/New-ReleasePackage.ps1:281,283-284,405-406` | 发布包必含清单、`docs` 排除内部工作目录断言、`docs/**` 打入最终包 |
| `core/GameRootLocator.cs:18-34,36-64` | 游戏根 marker/自动探测顺序/近邻 |
| `core/PathOptions.cs:16-38,67-81,83-98` | 显式参数/保存路径/探测优先级、`jdk-28+13` 硬编码、旧包回退 |
| `core/ComponentManager.cs:313-376,441-460,513-528,554-563` | JDK28 安装/校验、Miko 文件发现、事务外 `EnsureEnabledMod` |
| `core/Game/EnabledModsStore.cs:11-34` | 只读写 `enabledMods`（未知顶层字段丢失） |
| `scripts/Install-GalaxyKernel.ps1:77-95,120-127,145-180,188-198,208-217,219-228,253-269,299-329,331-352,425-431,498-534,584-608,673-682,735-740` | 配置合并、备份、事务回滚、旧 JDK 备份清理、发现/agent 行/净化双实现、DryRun 实际写盘、JDK 安装、enabled 追加与回滚 |
| `scripts/Uninstall-GalaxyKernel.ps1:28-30,42-47,53-63,68-98,99-133` | 卸载选项/删除/备份/发现/无整体回滚 |
| `scripts/Apply-SelfUpdate.ps1:91-139,200-240,233-266,301-319` | 暂存/回滚、配置合并、bundled 仅数量校验、配置保留 |
| `config/galaxy-kernel.properties:37-38,83,87-92`、`mod/galaxy-kernel/config/combat_turbo.properties:37-38,83,87-92` | CT 退役/诊断键仍存在；`campaign-entity-scripts-empty-guard=false`；本地 `true` 残留 |
| `src/perf/galaxy/agent/GalaxyAgent.java:36-46,108-134` | 探针/GenirBatch/FrameBatch/aggressive 开关与 transformer 注册 |
| `src/perf/galaxy/agent/GenirBatchTransformer.java:24-31,32-49,54-70` | GenirBatch 目标类/开关注释/异常静默回退 |
| `src/perf/galaxy/render/GenirCommandBatcher.java:32-61,63-77` | GL11 立即模式合批与 flush/回收 |
| `src/perf/galaxy/batch/FrameBatch.java:16,23-37,57-73` | FrameBatch 入口/begin/add/commit 契约 |
| `src/perf/galaxy/campaign/Aggressive*Batch.java`（如 `AggressiveFactionBatch.java:60-61`、`AggressiveMarketBatch.java:60,84`、`AggressivePeopleBatch.java:66-67`、`AggressiveEntityBatch.java:52,60`、`AggressiveFleetBatch.java:102,115`） | 直接调用 `FrameBatch`，说明 `frameBatch=false` 非真关闭 |
| `src/perf/galaxy/parallel/PerfRuntime.java:45-47,67-87,109-120` | worker 数/并行执行/`forEachCatching` 契约 |
| `agentsrc/io/combatturbo/agent/ai/CombatWorkerPool.java:27,35,51,61,72,82` | 战斗 AI 走统一 PerfRuntime；`ParallelAiRuntime.logFailure`（类在 vendor jar，无源码） |
| `agentsrc/perf/galaxy/agent/GalaxyCombinedAgent.java:11-27` | 合并 agent 入口顺序：CT AgentMain → GalaxyAgent → GalaxyBvhGuard |
| `src/perf/galaxy/convert/GalaxyJarConverter.java:40-47,52-70` | converter patch/check/restore 与版本常量 |
| `core/RuntimeReportService.cs:94` | 按两个已退役 render 键报告「精灵/火焰合批」假阳性 |
| `core/Infrastructure/FileTransaction.cs:10-23`、`core/Infrastructure/BackupStore.cs:34-108`、`core/Infrastructure/OperationLock.cs:15-27` | 原子写、备份恢复、操作锁范式 |
| 上游 Combat Turbo 0.9.5 参考包 `README.md:12,117,146-148,221-223`、`CHANGELOG.md`、`mod_info.json:2` | 与 StarCore 硬冲突、Wave4 认证门槛、5 项退役+2 诊断键、strict CFLH 19 类、独立 mod id `starsector_combat_turbo`（上游自报，未经我方复跑） |
| `docs/archive/SSOptimizer 历史记录:12,147` | SSOptimizer 与 CT 的 AI/市场批处理重叠（不是可叠加关系），仅借鉴碰撞 BVH |

## 9. 文档信息
- 新建：2026-12-22（marker 0.70.0 文档）；公开版本：2026-12-23（0.70.0）；C4 55/55、C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；B2–B7 已完成）；未实机；发布前待独立复验）。
- 本文件与 [MOD-COMPAT-API.md](MOD-COMPAT-API.md) 为公开契约；公开子集与登记见 [docs/README.md](README.md)；完整验证/未完成项见 [TESTING.md](TESTING.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)。
