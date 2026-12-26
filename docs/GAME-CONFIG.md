# 游戏设置与按键映射（GAME-CONFIG）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md)、[LIMITATIONS.md](LIMITATIONS.md)

本文记录 Starsector 0.98a-RC8 设置/按键的存储结构与当前实现边界。当前实现位于 `core/Game/GameSettingsService.cs`、`core/Game/KeybindDocument.cs` 与 `core/UI/ConsoleShell.GameConfig.cs`、`ConsoleShell.Keybinds.cs`、`ConsoleKeybindEditor.cs`，相关测试包含在 C# 核心夹具中（当前累计 18/18 夹具 334/0）。

## 1. 存储位置（已确认）

- 显示/音频/玩法/按键的用户设置**不是独立 JSON 文件**：游戏启动器/游戏通过 Java `Preferences.userRoot().node("/com/fs/starfarer")` 读写，Windows 上落盘于 `HKCU\Software\JavaSoft\Prefs\com\fs\starfarer`。
- `starsector-core\data\config\settings.json` 是游戏基线/可 mod 配置（`StarfarerSettings`/`LoadingUtils` 读取），**不是**用户设置写入目标；不要把它当设置写回目标（会与 Mod 覆盖/版本更新冲突且不改变用户偏好）。
- 已知偏好键：字符串 `gameplaySettings`、`controlsVersion`、`controls1`、`controls2`、`enabled_mods`、`resolution`、`continue`、`numAASamples`、`screenScale`、`memory`；布尔 `fullscreen`、`sound`、`canSkipTutorial`、`firstGameRun`、`memoryAuto`、`memoryDisabled`、`memoryCustom`；另有 `serial`（禁止读写）与 `.launching`。未识别的非 ASCII 偏好键与 `serial`/`continue` 等无关值必须原样保留。

## 2. `gameplaySettings`（17 键 JSON）

- 由游戏 `ooOO` 读写，完整对象含 17 个已知键；读取缺失键使用默认值，未知键被忽略且**游戏下次保存时只写这 17 键，未知扩展键会丢失**。
- 键与默认值：`enableShipExplosionWhiteout=true`、`uiNoise=true`、`damageFloaties=true`、`disabledFloaties=true`、`autoturnMode=false`、`strafeLock=false`、`musicVolume=0.5`、`soundVolume=1.0`、`battleSize=settings.defaultBattleSize`、`tooltipDelay=0.3`、`pauseAfterBattles=false`、`pauseAfterOther=false`、`pauseAfterMap=true`、`speedupToggle=false`、`campaignDiff="normal"`、`autosaveOn=settings.autosaveEnabledByDefault`、`autosaveDur=settings.autosaveDefaultIntervalMinutes`。
- 保存时音量/延迟/自动存档间隔以 `(double)` 浮点写出；数值可带浮点尾数（如 `0.30000001192092896`）；键顺序不固定，不依赖顺序，按键名解析/合并。

## 3. 按键 `controls1` / `controls2` / `controlsVersion`

- 控制映射整体是一个 JSON 对象字符串，`controls1`（缺省 `"{"`）+ `controls2`（缺省 `"}"`）拼接读取；写入时把完整字符串按长度 `n/2` 切成两半（`substring(0, n/2)` → `controls1`，其余 → `controls2`），并单独保存 `controlsVersion`（本机样本为 `6.3`）。
- 顶层键为动作 ID（如 `SHIP_STRAFE_KEY_1`、`CMENU_INTERCEPT_1`），值对象含 `c`（数字字符串，`-1` 为样本中的未绑定惯例）与 `f`（字符串，常见空串或 `c` 等）。`c` 的完整键码空间、`f` 的确切语义与 `controlsVersion=6.3` 兼容规则未在反编译输入/控制代码中完全追溯。
- 修改任一按键必须输出完整 JSON 并重新按 `n/2` 拆分，保留所有未见动作条目、未知字段与 `controlsVersion`；不能只改一半或只重写部分条目。

## 4. Windows 注册表编码（Java Preferences，写入必需）

- 注册表路径：`HKCU\Software\JavaSoft\Prefs\com\fs\starfarer`；全部值为 REG_SZ 字符串（布尔也存 `"true"`/`"false"`）。
- 名称编码 `toWindowsName`：控制/非 ASCII → `/!` + altBase64（UTF-16BE）；否则 `\`→`//`、`/`→`\`、大写 `A-Z`→`/`+字母；其余原样。值编码 `toWindowsValueString`：控制/非 ASCII → `/u` + 4 位十六进制；否则 `\`→`//`、`/`→`\`、大写 `A-Z`→`/`+字母。解码为逆向规则，`/!` 先做 altBase64 解码。
- 必须保留未知键的原始编码名与原始编码值，不能经有损解码后重编码覆盖；直接写入未编码名称/值（如 `gameplaySettings`）会生成游戏读不到的错误项。

## 5. 写入风险与安全约束

- 写入前备份 `HKCU\Software\JavaSoft\Prefs\com\fs\starfarer` 或至少待改键值；失败按原值恢复并回读校验；文件式事务不适用于注册表。只对用户显式修改的键做最小写入。
- 游戏/启动器运行时不得写入（`GLLauncher`、游戏内设置对话框会回写 Preferences，尤其 `gameplaySettings`、`resolution`、`fullscreen`、`controls1/2`）；写入前要求游戏与启动器已关闭，写后提示重启生效。
- 显示值必须校验（`resolution` 须为当前系统/驱动支持模式；`screenScale`、`numAASamples` 在合理范围；`fullscreen` 为布尔字符串）；不得修改系统显示驱动设置。
- 修改 `controls1` 必须同步重算并写入 `controls2` 且保留 `controlsVersion`；`gameplaySettings` 扩展键会在游戏下次保存时丢失，不能依赖其持久化。

## 6. 未证项

- 未执行真实/参考注册表写入或游戏内设置保存后的回读生效验证；编码规则来自 JDK 源码与本机注册表只读对照；altBase64 全字符集往返未实测。
- `c` 键码完整映射空间、`f` 字段含义、`controlsVersion=6.3` 兼容规则与游戏内设置对话框/`StarfarerSettings` 的全部 Preferences 读写点未逐行审计。
- 未全量核对 `starsector-core\data\config\settings.json` 的键与 Mod 覆盖规则；未审计 Mod 专属设置与 `saves/common` 下所有文件；未确认其他本地化/第三方启动器是否引入额外设置文件。
