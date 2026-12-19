# 星核引擎 0.50.4 验收报告

> Stale: 2026-12-19 已复核 ｜ 状态：已发布 0.50.4（安装器热修）

## 1. 范围

本轮目标：终端风格可视化 GUI、烘焙工作台、Mod 管理/预设/兼容提示、游戏配置/按键、备份回滚、架构/文档/离线验证。

## 2. 已交付

| 模块 | 文件/入口 | 状态 |
|---|---|---|
| 控制台 UI | `core/UI/ConsoleShell*.cs`、`core/UI/ConsoleTheme.cs` | 默认且唯一入口；无边框自绘窗口 |
| 基础设置页 | 性能/屏幕/内存/组件 | 已迁移 |
| 烘焙工作台 | `ConsoleShell.Bake.cs`、`core/Baking/*` | 进度/取消/重试/配置回滚；VramOptimizer 外部 GUI |
| Mod 管理 | `ConsoleShell.Mods.cs`、`core/Game/Mod*` | 启停/保存/预设/兼容确认 |
| 游戏设置 | `ConsoleShell.GameConfig.cs`、`GameSettingsService` | 显示/玩法/音量/按键 diff/备份/回滚 |
| 备份中心 | `ConsoleShell.Backup.cs`、`BackupStore` | 文件/偏好/JAR 恢复 |
| 旧 UI 清理 | 删除 MainForm/UiTheme/ComponentTab | 已完成 |
| 架构文档 | `docs/ARCHITECTURE-V2.md`、`docs/IMPLEMENTATION-INDEX.md` | 已建立 |

## 3. 离线验证

- 游戏设置：17 个 `gameplaySettings` 键全部可编辑，显示 diff、备份、应用、失败回滚；按键完整 JSON 拆合。

- C# 夹具 51 PASS / 0 FAIL（基础设施 6、Mod/预设 13、Java Preferences 11、游戏设置 8、ModManagerService 6、GameSettingsService 7）。
- Java 离线测试：115 PASS / 0 FAIL（本地完整构建）。
- 临时游戏副本全链路：fresh patch -> 再次安装（RESTORED -> PATCHED）-> restore；恢复哈希与原始 JAR 一致（`restored_equal=True`）；临时目录已清理。
- 隐私扫描：活跃 docs/core/test/scripts 无个人目录、用户名、团队标识残留。
- core C# 编译 0 错 0 警；全页 UI 冒烟 exit=0。
- 安装器 `-DryRun`：MOD 完整替换、`WOULD_RESTORE_AND_REPATCH_GAME_JAR`。
- 文档门禁通过（缺省/过期/未登记为 0）。

## 4. 验证缺口

- 未在真实 AMD 硬件、旧 .NET、受限代理环境实机验证。
- 未对真实注册表执行写入/回滚端到端验证（仅内存夹具 + 只读样本）。
- 未做真实 GitHub/Adoptium 下载端到端烘焙；VramOptimizer 无公开无头 CLI，仍为外部 GUI。
- 组件二进制文件未自动回滚；仅启动配置/enabled_mods 回滚。
- 未运行游戏/启动器；Java 115 项测试本轮未复跑（未改 Java）。
- 已发布 0.50.4；0.50.3 已被替换。
- 发布产物：`StarCore-Engine-v0.50.4-final.zip` SHA256 `38E06A6734A5984D49B9EB4491073C66AFCAE580C1753C9E2DF2EF1AD3222EB0`；仅 Mod 包 SHA256 `4107819EA3FA0D81A733BDC1DD26870D7D42F83A3C300BBDB80FD0FD5D335A25`。
- 部署后 live=`41F02AD0AD3C489B7C3195FF14D290DBBB6D2A27F5DC237BE90A7D6BB894BDD7`；agent=`07578AC895ADDAD93F3B348730CCD4F5C44FC4FF3B6F9A0D3A54A245E0DAA1AC`。
- 发布产物：`StarCore-Engine-v0.50.3-final.zip` SHA256 `D9E0E9304C562077D2C5711D020B6A9D3E9BD9ECC370241C808646240FE9B84F`；仅 Mod 包 SHA256 `6EED397BD605436492242895B283C01B92633B41BDC7D6D6397D2B954A3E6725`。
- 部署后 live=`ECB840BE7EB66EA3A3D8FD1DAA8F5D6C068A87FAC2A9BB8D75A14601CC0517EE`；agent=`9DC41FCF255CB1281962DEB07875B1AF275E5A02786B557A1352A0C804CC0C3F`。
- 发布产物：`StarCore-Engine-v0.50.2-final.zip` SHA256 `04BA3E4F45EBEB8A8D4CB0D28A7DE6287BE95500E91E8D5F6BEADAEE1D003147`；仅 Mod 包 SHA256 `4DCEB39B390E84BA7311054E82109FE0676EFB707B36C9BEF0911E4E0C53EEA2`。
- 部署后 live=`6C3C262E63E63DB3682D8D08380D396731B89A228EDA7D63BFF0C3DF0CA3DF5F`；agent=`C90824ED1DA815AFC6DF0F382C155B4EC78D5862D53660875451F1A817CCBB40`。
- 发布产物：`StarCore-Engine-v0.50.1-final.zip` SHA256 `0657C54DD483E7ED36E76983E7869EC189E5904724A500B0782296A39C51A93F`；仅 Mod 包 SHA256 `BE0EFA12FD69DBE30A315B9287AA4561F3379A248EFA82E0E90B79B9B9F50D46`。
- 部署后 live=`EE4206A0BC3A2A0994B97CFDC9285C1777DDE7FD9BF5F773EBEE1BC1A3DEEFAB`；agent=`D01839ADFDBBCEABC2213821F34F470B8C3578C92B7C2DEC1B6A22828A0F3DB1`。
- 真实注册表写入后由游戏读取仍未做端到端验证。

## 4.1 发布产物

- 完整包：`StarCore-Engine-v0.50.0-final.zip`，SHA256 `27B215AC8EAD3027DB045B312803A66BF2DE3D1D4E819370A05F49B0E51F3476`。
- 仅 Mod 包：`StarCore-Engine-v0.50.0-mod.zip`，SHA256 `BF6413038E17CE9E08EE2551DB36FC3D90F5C9A21072DCACC3993B69308A36A6`。
- 已部署 live JAR：`75B6342CD7AFE525F85F493E1CE5D1104DAEC88077BC083434E445D6B78DFEA7`；agent：`0C856EC1B09ADC972A06CD9618BF5E6622A05F23969C19EBE865E4C8CD351C1E`。

## 5. 发布门槛

1. 用户明确批准发布；
2. 运行完整 Java 离线测试与构建；
3. 更新 CHANGELOG、README、公开包与 GitHub Release；
4. 生成最终包并复核哈希/隐私扫描；
5. 未获批准前不部署、不发布。
