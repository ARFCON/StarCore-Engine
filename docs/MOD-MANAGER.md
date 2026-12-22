> Stale: 2026-12-21 已复核（0.62.0 本地包复核；历史文档口径见正文）
> 单一源入口：[INDEX.md](../INDEX.md)

# Mod 管理与预设后端审计（Starsector 0.98a-RC8）

日期：2026-12-19  
状态：只读审计结论已确认；`core/Game/**` 纯逻辑实现未在本文件交付，由后续集成接手。本文只记录已确认事实、来源与未证项。

## 1. 审计来源

- 反编译源码：`<内部工作目录>\decomp\com\fs\starfarer\launcher\ModManager.java`、`opengl\GLModPickerV2.java`、`opengl\GLLauncher.java`、`Version.java`、`loading\LoadingUtils.java`。
- 运行时类：`<游戏根>\starsector-core\starfarer_obf.jar`（`ModManager$oo` 枚举已用 `javap` 核对）；JSON 方言实测使用 `starsector-core\json.jar`（`org.json`）。
- 只读样本：`<游戏根>\mods\` 下 99 个目录、97 个 `mod_info.json`、`mods\enabled_mods.json`。
- 未运行游戏或官方启动器 UI；未写入任何 Mod/游戏文件。

## 2. 文件与目录（已确认）

- Mod 根目录：`<game>/mods/`；每个 Mod 为子目录，含 `mod_info.json`。无 `mod_info.json` 的子目录被官方忽略（本机 2 个：`DDSCache`、`Looted_Sector_骤雨扩展 - v0.1 - 0.98`）。
- 启用列表文件：`<game>/mods/enabled_mods.json`（`ModManager.getFilename()`）。
- `mod_info.json` 与 `enabled_mods.json` 均经 `LoadingUtils` 读取：先按行剔除 `#` 注释（双引号内不剔除，引号奇偶在行尾重置），再交给游戏内 `org.json.JSONObject` 解析。
- 实测游戏 `json.jar` 接受的方言：标准双引号 JSON、`#` 行注释（`LoadingUtils` 预处理后）、尾随逗号（对象/数组）、单引号字符串、未加引号的对象键；**不接受** `//` 与 `/* */` 注释（实测解析失败）。97/97 个 `mod_info.json` 与 `enabled_mods.json` 在上述预处理后全部解析成功。
- `getString` 对数字/布尔可强转：实测 `{"major":1}` 的 `getString("major")` 返回 `"1"`；`optBoolean` 接受字符串 `"true"`/`"false"`（实测 `"false"` → `false`）。

## 3. mod_info.json 字段规则（ModManager.ModSpec / loadModSpec）

| 字段 | 官方处理 |
|---|---|
| `description`、`id`、`name` | 必需，缺失/非字符串可强转时抛错，该 Mod 目录加载失败（异常被抛为 RuntimeException；不进入 availableMods） |
| `version`、`gameVersion` | `VersionInfo`：字符串或对象 `{major,minor,patch}`；缺失得到未设置版本 |
| `requiredMemoryMB` | `optInt`，默认 0 |
| `dependencies` | 数组，元素为对象：`id` 必需；`name` 缺省取 `id`；`version` 可选 |
| `modPlugin`、`author` | 可选字符串 |
| `replace` | 可选字符串数组；以 `settings.json` 结尾的条目被分离进 `fullOverrides`，其余进 `replace` 列表 |
| `jars` | 可选字符串数组 |
| `totalConversion`、`utility` | `optBoolean`，默认 false |
| `sortString` | 可选字符串（已被解析；官方 `availableMods` 排序未使用它） |

- 未知字段被官方忽略。本机 97 个 `mod_info.json` 顶层键统计：`author`/`description`/`gameVersion`/`id`/`name`/`version` 97，`dependencies` 70，`jars` 85，`modPlugin` 83，`utility` 31，`totalConversion` 7，`replace` 6，`source` 1（非官方字段，值被忽略）。
- 本机样本未发现顶层 `conflicts`、`sortString`、`requiredMemoryMB` 字段；未发现重复 `id`。
- 两个样本使用单引号/注释/尾随逗号/对象版本：`MagicLib`（`version` 为对象且 major/minor/patch 为单引号数字、`#` 注释、尾随逗号）与 `amazigh锻船厂`（对象数字版本、单引号对象版本、尾随逗号）；严格 JSON 解析会失败，游戏内 `json.jar` 解析成功。
- 目录枚举与重复 ID：`ModManager.updateList` 用 `listFiles` 顺序遍历子目录，先到者进 `availableMods`，同 `id` 的后续目录被静默忽略（无警告）；随后 `availableMods` 按 `ModSpec.getName()` 的 `String.compareTo`（大小写敏感字典序）排序。

## 4. 版本兼容性规则（VersionInfo / ModManager.Oo / GLLauncher）

- `VersionInfo.setFromString`：`string.split("\\.|a-RC|a")`（尾随空串丢弃）；含 `-RC` 时 `minorIsRC=true`；长度 2/3/4 分别按 0.x 与普通语义拆 `major/minor/patch`。示例（当前游戏 `0.98a-RC8` 解析为 `major=0.98, minor=8, patch="", minorIsRC=true`）：
  - `0.98a-RC5`/`-RC6`/`-RC7`/`-RC8`：major 相同，当前与目标均 `minorIsRC=true` 时跳过 minor 比较，patch 均为空 → `COMPATIBLE`。
  - `0.98a`、`0.98`、`0.98.a`：major 相同，minor 不同（`8` vs `""`）→ `MINOR_MISMATCH`。
  - `0.98.5a-RC3`：major=`0.98`, minor=`5`, patch=`3`, minorIsRC=true → 跳过 minor、patch 不同（`""` vs `3`）→ `PATCH_MISMATCH`。
  - 其他 major（如 `0.97*`）→ `MAJOR_MISMATCH`；缺失/空 `gameVersion` → `VERSION_UNSPECIFIED`。
- 兼容等级枚举顺序（低→高）：`COMPATIBLE(0)`、`PATCH_MISMATCH(1)`、`MINOR_MISMATCH(2)`、`MAJOR_MISMATCH(3)`、`VERSION_UNSPECIFIED(4)`、`MODULE_MISSING(5)`；`Oo` 总状态取游戏版本等级与所有依赖等级的最大 ordinal。
- 当前游戏版本在代码中为 `Version.versionInfoForMods = "0.98a-RC8"`。
- `ModManager.Oo` 依赖检查：
  - 依赖安装判断只查 `availableMods`（是否安装），**不检查该 Mod 是否启用**。
  - 依赖不在 `availableMods` → `MODULE_MISSING`。
  - 仅当依赖声明了已设置的 `version` 时才做版本比较：先 `dep.version.getCompatLevel(installed.version)`；若已安装依赖的 `gameVersion` 非空，再计算 `installed.gameVersion.getCompatLevel(currentGame)`，仅当该结果属于 `VERSION_UNSPECIFIED` 或 `MAJOR_MISMATCH` 且 ordinal 大于当前依赖等级时才升级依赖等级。依赖未声明版本时跳过全部版本与 gameVersion 检查。
  - 依赖集合由 `getAllDependencies` 递归展开（传递依赖），按 id 去重。
- 启动器弹窗文案（GLModPickerV2 源码）：游戏版本未标明/ major 不符为错误（不可启用），minor/patch 不符为警告（仍可运行）；依赖缺失、依赖版本 major 不符、依赖未标明所需版本为错误；minor/patch 警告。
- 启动期自动禁用（GLLauncher 初始化 Mod 列表段，行 481-490）：对已启用 Mod 计算 `Oo` 总状态，仅当状态为 `VERSION_UNSPECIFIED`、`MAJOR_MISMATCH`、`MODULE_MISSING` 三者之一时从 `enabledMods` 移除并置 `needToShowModsWarning`；若移除过任意 Mod，立即调用 `saveEnabledModList()` 重写 `enabled_mods.json`。`PATCH_MISMATCH`/`MINOR_MISMATCH` 保留启用并可进入游戏。
- 官方启动器/`ModManager` 没有 `conflicts` 字段解析，也没有加载顺序重排 UI（见下节）。

## 5. enabled_mods.json 读写与顺序语义（已确认）

- 格式：JSON 对象 `{"enabledMods": ["<mod id>", ...]}`；匹配使用 `mod_info.json` 的 `id` 精确相等（区分大小写，**不能 trim**）。本机样本存在带尾随空格的 id：`"ALICE "`、`"Witch_Citadel "`，并原样出现在 enabled 列表中。
- 本机当前 `enabled_mods.json`：92 个条目、92 个唯一值；文件为 CRLF，格式为手写/第三方风格（首键另起一行），与官方 `ModManager.saveEnabledModList()` 的 `JSONObject.toString(2)` 输出不同；官方读取不依赖空白格式。
- 官方 `saveEnabledModList` 使用 `new JSONObject().put("enabledMods", array).toString(2)` 写入 UTF-8。实测游戏 `json.jar` 的 `toString(2)` 精确形状为：首键内联，数组元素每行 2 空格缩进，无尾随换行：

```
{"enabledMods": [
  "a",
  "b"
]}
```

- 加载顺序语义：`ModManager.loadEnabledModList()` 先读文件和 id 列表，然后遍历已按 `name` 排序的 `availableMods`，把 id 命中的 Mod 依次加入 `enabledMods`；因此**文件中的启用顺序不被保留**，未知/未安装 id 被静默忽略，重复 id 等价只启用一次。`availableMods` 排序键是 `ModSpec.getName().compareTo`（非 `sortString`、非文件夹名）。
- `GLModPickerV2` 保存时按 `availableMods` 显示顺序写启用列表；官方启动器无拖拽/顺序编辑。预设若记录自定义顺序，需明确官方重启后会按 name 重排。
- 加载异常处理：`enabled_mods.json` 解析异常被捕获并记录 `Error loading enabled mod list`，随后按空启用列表处理（不崩溃）。
- `ooOO.java` 中另有历史偏好键常量 `enabled_mods`（Java Preferences），但 `ModManager` 实际使用 `mods/enabled_mods.json`；本机偏好中未见该键。

## 6. 对星核 Mod 管理/预设/兼容性后端的结论性约束

- `ModInfo` 解析器必须支持官方 JSON 方言：`#` 注释、尾随逗号、单引号字符串、未引号键/未引号 token、数字/布尔到字符串的 `getString` 强转、`optBoolean` 接受字符串 `"true"`/`"false"`；不接受 `//`/`/* */` 时与官方一致。
- 必须按 `id` 精确匹配启用列表，不 trim、不忽略大小写；保留重复条目检测能力并记录首赢（官方按目录枚举顺序，非确定性；自研扫描应固定目录排序并在文档/UI 中说明与官方差异）。
- 官方已强制规则（红=启动器自动移除）：`gameVersion` 未标明、major 不符、依赖缺失；警告（黄=可运行）：gameVersion minor/patch 不符、依赖版本 minor/patch 不符；依赖仅查已安装不查已启用。自研若增加“依赖已安装但未启用/冲突声明/重复 id/启用但未安装”等本地规则，必须明确标注为本地扩展（`conflicts` 不是官方字段，官方忽略未知字段），并提供“允许确认继续”。
- 版本比较必须复用官方方向与 `minorIsRC` 特例（当前版本调用 `getCompatLevel(modGameVersion)`；依赖版本检查是 `depVersion.getCompatLevel(installedVersion)`，依赖 gameVersion 检查是 `installedGameVersion.getCompatLevel(currentGame)`）。
- 预设/启用列表写回：写官方 `toString(2)` 形态，UTF-8 无 BOM；通过临时文件+原子替换+备份恢复落盘；禁止在游戏/启动器运行时写入（GLLauncher 启动段会回写 `enabled_mods.json` 并删除它判定的不兼容条目）。未知字段在 enabled 文件中官方只写 `enabledMods`；若自研保留未知字段需自行承担官方下次保存会丢弃的差异。
- 预设快照应保存启用 id 列表与顺序，但 UI 需提示：官方启动器按 `name` 排序重建启用顺序，因此预设顺序仅对自研加载器生效；Mod 设置/游戏设置/性能配置快照格式未在本次 Mod 审计范围内确认。
- 预设文件不得包含个人/团队信息；预设标识需限制为安全文件名（禁止路径分隔符与 `..`），导入需校验结构版本与重复 id。

## 7. 未证项

- 未启动官方启动器或游戏，未观察弹窗/自动移除/回写的实际运行时表现；上述规则来自反编译源码与 jar 静态核对。
- 未核对 `decomp` 快照与当前 `starfarer_obf.jar` 的完整字节级一致性；仅确认 `Version.java` 中版本字符串为 `0.98a-RC8`、`ModManager$oo` 枚举与 `json.jar` 行为来自本机运行库。
- 未验证 `replace` 中 `settings.json` 的 `fullOverrides` 在游戏运行时的具体使用路径（仅确认解析与分离逻辑）。
- 未审计官方启动器对其他字段/文件（如 `requiredMemoryMB`、`jars`、`modPlugin` 加载实现）的运行时行为；仅确认 `ModManager` 解析与兼容性/启用列表规则。
- 未验证 0.98a-RC8 是否在官方启动器之外存在其他会修改 `enabled_mods.json` 的组件；未对任何真实 Mod 文件执行写入。