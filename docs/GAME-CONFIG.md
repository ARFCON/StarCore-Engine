> Stale: 2026-12-26 已复核（0.70.1 / 0.71 七轮复核：设置映射不变；0.62 基线审计中的 `jdk-28+13`/JDK 源码仅为历史来源说明，0.70.1 由用户自备任意 Java 17+，星核不捆绑/不下载/不安装 Java；启动参数由星核启动器自建）
> 单一源入口：[INDEX.md](../INDEX.md)

# 游戏设置/按键后端审计（Starsector 0.98a-RC8）

日期：2026-12-19  
状态：只读审计结论；`GameSettingsDocument`/`KeybindDocument` 的 `core/Game/**` 纯逻辑实现未在本文件交付，由后续集成接手。本文只记录已确认事实、来源、写入风险与未证项。

## 1. 审计来源

- 反编译源码：`<反编译参考目录>\decomp\com\fs\starfarer\launcher\ooOO.java`（设置读写与偏好键常量）、`launcher\opengl\GLLauncher.java`（启动器显示/声音设置读写，约 450-460、1047-1055 行）、`loading\LoadingUtils.java`。
- JDK 源码：`<游戏根>\jdk-28+13\lib\src.zip`（0.62 审计基线；0.70.1 由用户自备 Java 17+，不再绑定 Zulu/JDK 版本）内 `java.prefs/java/util/prefs/WindowsPreferences.java` 与 `Base64.java`（Java Preferences 的 Windows 注册表编解码）。
- 运行样本：本机 `<游戏根>`；通过 JDK 17 `Preferences.userRoot().node("com/fs/starfarer")` 只读导出 Java 解码后的键/值，并与 `HKCU\Software\JavaSoft\Prefs\com\fs\starfarer` 原始注册表值对照（只读，未写入）。
- 配置基线：`<游戏根>\starsector-core\data\config\settings.json`（只读抽查：`defaultBattleSize=2000`、`autosaveEnabledByDefault=true`、`autosaveDefaultIntervalMinutes=30f`、`maxAASamples=16`、`cjkMode=true`、`localeOverride="en_US"`、`legacyLauncher=false`、`enableLauncherWarnings=true`）。

## 2. 核心结论（已确认）

- 0.98a-RC8 的显示/音频/玩法/按键**用户设置不是独立 JSON 文件**：`ooOO` 使用 `Preferences.userRoot().node("/com/fs/starfarer")` 读写，Windows 上落盘为当前用户注册表 `HKCU\Software\JavaSoft\Prefs\com\fs\starfarer`（本机已用 Java API 与注册表只读对照确认）。
- `starsector-core\data\config\settings.json` 是游戏基线/可 mod 配置（`StarfarerSettings` 读取，`LoadingUtils` 路径形式支持覆盖），**不是**用户设置写入目标；用户设置由 `ooOO` 写入 Java Preferences。
- 本机审计未发现存放显示/音频/玩法/按键用户设置的独立 JSON 文件；若未来版本或第三方启动器新增文件式设置，需重新审计。
- 启动器/游戏偏好键分三类（`ooOO.java` 常量与静态列表）：
  - 字符串偏好：`gameplaySettings`、`controlsVersion`、`controls1`、`controls2`、`enabled_mods`（历史常量，ModManager 实际用 `mods/enabled_mods.json`）、`resolution`、`continue`、`numAASamples`、`screenScale`、`memory`。
  - 布尔偏好：`fullscreen`、`sound`、`canSkipTutorial`、`firstGameRun`、`memoryAuto`、`memoryDisabled`、`memoryCustom`。
  - 其它：`serial`（主序列号，禁止读写）、`.launching`（`ooOO` 静态标记字符串）；本机还观察到未识别非 ASCII 偏好键与值（必须原样保留，不得丢弃或重编码覆盖）。

## 3. 本机观测到的偏好值（样本，不代表其他机器默认值）

| Java 偏好键 | 本机值（Java API 解码后） |
|---|---|
| `resolution` | `2560x1440` |
| `fullscreen` | `false` |
| `screenScale` | `1.55` |
| `numAASamples` | `0` |
| `controlsVersion` | `6.3` |
| `controls1` / `controls2` | 均存在；注册表原始编码值长度 5787 / 5799 字节；拼接后为控制映射 JSON |
| `gameplaySettings` | JSON 字符串（394 字符，键集合见下节） |
| `memory` / `memoryAuto` / `memoryDisabled` / `memoryCustom` | `1024` / `false` / `true` / `false` |
| `canSkipTutorial` / `firstGameRun` | `true` / `false` |
| `sound` | 本机当前无该键（`ooOO` 代码支持该布尔偏好；读取默认值由启动器逻辑决定） |
| `serial` / `continue` | 存在（前者为序列号，后者为存档路径；本审计不记录其值） |
| 未识别非 ASCII 键 | 存在（值 `true`）；必须保留 |

## 4. gameplaySettings JSON 结构（已确认）

由 `ooOO.class()` 在保存设置时写入 `gameplaySettings`，`ooOO.class.super()` 在加载时读取。对象共 17 个已知键：

| 键 | 类型 | 加载默认值 |
|---|---|---|
| `enableShipExplosionWhiteout` | bool | `true` |
| `uiNoise` | bool | `true` |
| `damageFloaties` | bool | `true` |
| `disabledFloaties` | bool | `true` |
| `autoturnMode` | bool | `false` |
| `strafeLock` | bool | `false` |
| `musicVolume` | double（写入 `(double) float`） | `0.5` |
| `soundVolume` | double（写入 `(double) float`） | `1.0` |
| `battleSize` | int | `settings.defaultBattleSize`（本机 `2000`） |
| `tooltipDelay` | double | `0.3` |
| `pauseAfterBattles` | bool | `false` |
| `pauseAfterOther` | bool | `false` |
| `pauseAfterMap` | bool | `true` |
| `speedupToggle` | bool | `false` |
| `campaignDiff` | string | `"normal"` |
| `autosaveOn` | bool | `settings.autosaveEnabledByDefault`（本机 `true`） |
| `autosaveDur` | double | `settings.autosaveDefaultIntervalMinutes`（本机 `30`） |

- 读取使用 `optBoolean`/`optDouble`/`optInt`/`optString`，缺失键取上表默认值；未知键被忽略。
- 保存时 `ooOO.class()` 新建 `JSONObject` 并只写入上述 17 键（`gameplaySettings` 字符串）；因此 **`gameplaySettings` 中任何未知扩展键在下一次游戏内保存设置时会被丢弃**。
- 本机解码后的 `gameplaySettings` 键顺序与 `class()` 写入顺序不同（实测按 `damageFloaties`、`tooltipDelay`、`uiNoise`、`pauseAfterBattles`、`autosaveDur`、`autoturnMode`… 排列），说明内部使用非有序 Map；不要依赖键顺序，应按键名解析/合并。
- 音量/延迟/自动存档间隔在保存时以 `(double)` 写出（可能带浮点尾数，如观测到 `tooltipDelay=0.30000001192092896`）；读取接受 JSON 数字。
- 本机未观察到独立 `musicVolume`/`soundVolume` 偏好键：音量实际位于 `gameplaySettings` JSON 内（`ooOO` 读写确认）。

## 5. 按键设置 controls1 / controls2 / controlsVersion（已确认）

- 控制映射整体是一个 JSON 对象字符串；`ooOO` 通过 `while()` 读取时返回 `controls1`（缺省 `"{"`）+ `controls2`（缺省 `"}"`）拼接；写入方法把完整字符串按长度 `n/2` 切成两半：`substring(0, n/2)` → `controls1`，`substring(n/2)` → `controls2`。
- `controlsVersion` 单独存字符串偏好（本机 `6.3`）；`controls1`/`controls2` 的拆分估计是为了避开 Java Preferences 单个值长度上限（`ooOO` 源码有 `80`/`8192` 数字打印，对应 Preferences 键/值长度约束；当前单半原始编码长度约 5.8KB < 8192）。
- 当前样本结构：顶层对象键为动作 ID（如 `SHIP_STRAFE_KEY_1`、`SHIP_STRAFE_KEY_2`、`CMENU_INTERCEPT_1`、`CORE_ABILITY_4_1`），值对象含 `c`（数字字符串，如 `"-1"`、`"42"`）与 `f`（字符串，常见 `""`，部分为 `"c"` 等）。`c=-1` 表示未绑定是观察到的惯例；键码空间与 `f` 的确切语义未在反编译输入代码中追溯（见未证项）。
- 编辑约束：修改任一按键仍需输出完整 JSON 字符串并重新按 `n/2` 拆回 `controls1`/`controls2`；应保留所有未见动作条目与未知字段（按键 JSON 是动作映射整体，不能只重写部分条目）；JSON 对象键顺序在本机样本中并非固定字典序，解析后应保留/重建完整映射而非依赖顺序。

## 6. Java Preferences 的 Windows 注册表编码（已确认，写入必需）

来自 JDK 28 `WindowsPreferences.java` / `Base64.java`，并用本机原始注册表值对照：

- 注册表路径：`HKCU\Software\JavaSoft\Prefs\com\fs\starfarer`；Java 偏好节点 `/com/fs/starfarer`；全部偏好为 REG_SZ 字符串（布尔也存 `"true"`/`"false"`）。
- 名称编码 `toWindowsName`：若含控制字符或非 ASCII 字符 → `/!` + altBase64（UTF-16BE 字节）；否则 `\`→`//`、`/`→`\`、大写字母 `A-Z`→`/`+字母，其余原样。本机佐证：`controlsVersion`→`controls/Version`、`gameplaySettings`→`gameplay/Settings`、`screenScale`→`screen/Scale`、`numAASamples`→`num/A/A/Samples`。
- 值编码 `toWindowsValueString`：控制/非 ASCII 字符 → `/u` + 4 位十六进制；否则 `\`→`//`、`/`→`\`、大写 `A-Z`→`/`+字母。本机佐证：解码值 `gameplaySettings` 的 JSON 键 `damageFloaties` 在原始注册表值中为 `damage/Floaties`；`continue` 路径中的大小写字母前被插入 `/`。
- 解码为逆向规则（`/uXXXX`→字符、`/A-Z`→大写、`//`→`\`、`\`→`/`；名称 `/!` 前缀先做 altBase64 解码）；altBase64 使用 JDK `Base64` 的自定义字母表（`!"#$%&'(),-.:;<>@[]^`_{|}~` + 小写字母 + 数字）。
- 本机原始注册表存在未识别非 ASCII 键（`/!` 前缀 altBase64 编码），Java API 解码为乱码但仍可读；写入实现必须保留未知键的**原始编码名与原始编码值**，不能经有损解码后重编码覆盖。

## 7. 写入风险与安全约束

- **不是文件事务可覆盖的范围**：显示/音频/玩法/按键写回是注册表操作；写入前必须导出/备份 `HKCU\Software\JavaSoft\Prefs\com\fs\starfarer`（或至少待改键值），失败后按原值恢复并回读校验；文件式 FileTransaction 不适用于注册表。
- **必须使用精确编码**：直接 `Registry.SetValue` 写入未编码名称/值（如 `gameplaySettings` 或未编码 JSON）会生成错误注册表项，Java 游戏读不到；C# 实现需移植 `toWindowsName`/`toWindowsValueString` 及其逆向，并逐键核对本机样本。
- **未知值保护**：`serial`、`continue`、未识别非 ASCII 键、非本次修改的 `controls1/2` 等不得读写覆盖；只对用户显式修改的键做最小写入。
- **游戏/启动器运行时不得写入**：`GLLauncher` 启动与设置界面、游戏内 `TitleScreenState` 设置对话框会读写/回写 Preferences（尤其 `gameplaySettings`、`resolution`、`fullscreen`、`controls1/2`），并发写会相互覆盖；进入写入流程前要求游戏与启动器已关闭，写后提示重启生效。
- **`gameplaySettings` 整体覆盖风险**：游戏保存设置时新建 17 键对象，丢弃未知键；自研写入应只更新完整 17 键并保留现有已知字段，若加入自研扩展键必须接受其会在游戏下次保存时丢失。
- **按键拆分一致性**：修改 `controls1` 时必须同步重算并写入 `controls2`（按完整字符串 `n/2` 切分），并保留 `controlsVersion`；只改一半会拼出损坏 JSON。
- **显示值校验**：`resolution` 必须是当前系统/驱动支持的模式；`screenScale`、`numAASamples` 为非负/合理范围字符串；`fullscreen` 为布尔字符串；不得修改系统显示驱动设置，不得写入不支持的显示模式。
- **`settings.json` 不要当作设置写回目标**：它是基线配置（mod 的 `replace` 可涉及；`ModManager` 会把以 `settings.json` 结尾的替换项放到 `fullOverrides`），修改它会与 Mod 覆盖/版本更新冲突，且不改变用户偏好注册表；用户设置以 Preferences 为准。

## 8. 对 `GameSettingsDocument` / `KeybindDocument` 纯逻辑的结论性边界

- `GameSettingsDocument`（若后续实现）应表达逻辑层：`gameplaySettings` 17 键 + 默认值；显示/音频偏好（`resolution`、`fullscreen`、`sound`、`screenScale`、`numAASamples` 等）以解码后的 Java 偏好映射表示；未知偏好键以原始编码形式旁路保存；不直接写注册表，不自行执行文件事务。
- `KeybindDocument` 应表达：完整动作→`{c,f}` 映射与未知字段保留、`controlsVersion` 旁路、以及 `SplitForPreferences`/`JoinForPreferences`（n/2 切分）；不假设 `c`/`f` 的按键语义，不做部分条目的无上下文重写。
- 显示器/音频/玩法/按键 UI 不得只绑定 `starsector-core/data/config/settings.json`；注册表编解码与备份/恢复应由基础设施层实现并在测试副本上验证（真实写入必须用户确认）。

## 9. 未证项

- 未执行任何真实/参考注册表写入或游戏内设置保存，未验证“编码后的值被游戏正确读取并生效”；编码规则来自 JDK 源码与本机注册表只读对照。
- 未验证 altBase64 全字符集编码的完整往返（仅从 JDK 源码抄录规则；本机未知非 ASCII 键只读观察，未写回）。
- `controls` 中 `c` 数字键码的完整映射空间、`f` 字段含义、`controlsVersion=6.3` 对应兼容规则未在反编译输入/控制代码中追溯；`-1` 为未绑定仅基于样本值。
- 未逐行审计游戏内设置对话框（`title\TitleScreenState.showSettingsDialog`）与 `StarfarerSettings` 对 Preferences 的全部读写点；本次以 `launcher\ooOO.java` 与 `GLLauncher.java` 为主。
- 未全量核对 `starsector-core\data\config\settings.json` 的全部键与 mod 覆盖规则；只抽查与本次设置相关的默认值。
- 未审计 Mod 专属设置（第三方库/Mod 设置文件）与 `saves/common` 下所有文件；不在本结论覆盖范围。
- 未确认其他本地化/Launcher 版本（如 Miko/第三方启动器）是否引入额外设置文件或不同偏好节点。