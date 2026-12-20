> Stale: 2026-12-19 已复核

### 0.60 启动器 argfile 修复（待发布，随 0.60 一起发布）

- 修复直接运行完整包根目录/`dist` 的 `GalaxyKernelLauncher.exe` 或游戏缺 Miko 参数时只报 `launcher failed: argfile not found`：启动器现在会自动在自身/上级目录、`galaxy-kernel-game-root.txt`、`Starsector*` 目录定位游戏根，并记录解析出的 root/argfile。
- 参数文件回退链：`Miko_Simple.txt` → `Miko_Lite.txt` → 含 `StarfarerLauncher` 的 `Miko_*.txt`；缺少 Miko 前置或游戏根无效时给出明确中文提示。
- 控制台启动/优先启动前检查 Miko 参数；安装器在缺少 Miko 参数时输出 `WARN_MIKO_ARGFILE_MISSING`；完整包根目录不再放启动器（只留控制台），启动器仅由安装器放到游戏根。
- 待验证后构建发布。

### 0.50.5 找不到 pwsh 的安装修复（已发布）

- 发布产物：完整包 `StarCore-Engine-v0.50.5-final.zip` SHA256 `0632AB73297D79D6E4B35373633141C8AD9ACA8C632737C4CC1FB846CC06EA27`；仅 Mod 包 SHA256 `988FD4D3668815D0F7643C43FDE74CAB507E3D430DE45474F263E24C08415792`。
- 部署后：live=`34A33BD46B53035F39D8D554E4F79D2FE0DD8093DCFFD5EB2984C47F125CAD55`；agent=`24C217BE92DBE3EB43DD5E50C5701931804656A5323CF92B7506AD880224C711`；core=`423B87302D00ADAA27332C7A4801D5A49524EFC8AD91657260A77D0249529EF3`；launcher=`1E7109EF00795D42EA7DC8840F9D01191228897A2C3CA8CCCD3F538269ABDFB3`。

- 修复部分用户点一键安装/修复到 90% 报「系统找不到指定的文件」：此前 C# 硬编码启动 `pwsh.exe`（PowerShell 7），未安装时直接 Win32Exception；现优先使用系统内置 Windows PowerShell 5.1，缺失时回退 pwsh。
- 安装器/卸载器调用转换器改为当前宿主 PowerShell；新增转换脚本、galaxy-converter.jar、Java 预检，给出明确缺失项。
- Windows PowerShell 5.1 已实测：安装器在隔离游戏目录 exit=0，PATCHED_GAME_JAR / INSTALL_DONE；脚本 PS5 解析 0 错。

### 0.50.4 安装器热修正式发布

- 安装器：SAME_LAUNCHER 跳过同哈希、STAGED_LAUNCHER_UPDATE 占用时写 .new、继续完成 Mod/JAR/agent 安装；解决一键安装/修复 exit 1。
- 重新打包完整/Mod 包，GitHub Release v0.50.4 替换 v0.50.3。
- 发布产物：完整包 `StarCore-Engine-v0.50.4-final.zip` SHA256 `38E06A6734A5984D49B9EB4491073C66AFCAE580C1753C9E2DF2EF1AD3222EB0`；仅 Mod 包 SHA256 `4107819EA3FA0D81A733BDC1DD26870D7D42F83A3C300BBDB80FD0FD5D335A25`。
- 部署后：live=`41F02AD0AD3C489B7C3195FF14D290DBBB6D2A27F5DC237BE90A7D6BB894BDD7`；agent=`07578AC895ADDAD93F3B348730CCD4F5C44FC4FF3B6F9A0D3A54A245E0DAA1AC`；core=`F4E54567AF16979B1F6A8770AE4C082570CC999AD3E288B75DC0E0E7317089B0`；launcher=`04548B75DAB269574AD325F27D02A7348B0F9432AA32C29C8E2CAF884D730978`。

### 0.50.3 UI 布局修复（已发布 + 安装器热修）

- 安装器热修：一键安装/修复时不再因覆盖正在运行的 GalaxyKernelCore.exe 失败；同哈希跳过（SAME_LAUNCHER），不同哈希且被占用时写为 `.new`（STAGED_LAUNCHER_UPDATE）并继续完成 Mod/JAR/agent 安装。

- 文档热修：恢复 README「支持作者 / 请我喝一瓶可乐」支付宝/微信二维码区块，二维码资源恢复至 `docs/assets/`；完整包重新打包并替换 GitHub Release 附件（新 SHA256 `D9E0E9304C562077D2C5711D020B6A9D3E9BD9ECC370241C808646240FE9B84F`）；Mod 包不变。

- 修复 Mod 配置页预设按钮行与右侧 COMPATIBILITY // ALL 卡片重叠：预设行下移到 y=588，状态 y=642，提示 y=704；卡片 y=400..570 不再被覆盖。
- Mod 详情描述截断到 96 字符，避免详情文字溢出到兼容性区域。
- 按用户确认构建、应用到游戏目录并发布 0.50.3。
- 发布产物：完整包 `StarCore-Engine-v0.50.3-final.zip` SHA256 `D9E0E9304C562077D2C5711D020B6A9D3E9BD9ECC370241C808646240FE9B84F`；仅 Mod 包 SHA256 `6EED397BD605436492242895B283C01B92633B41BDC7D6D6397D2B954A3E6725`。
- 部署后：live=`ECB840BE7EB66EA3A3D8FD1DAA8F5D6C068A87FAC2A9BB8D75A14601CC0517EE`；agent=`9DC41FCF255CB1281962DEB07875B1AF275E5A02786B557A1352A0C804CC0C3F`；core=`BC27C3829A18BC2389D629F99BA7814E04676A08610B86348CC17744D0BFD804`；launcher=`6C95C7AA3DFBBE939219E457B3E8AE5763AE25498CFF1011538240827AE06502`。

### 0.50.2 UI 升级（已发布）

- 按钮触感：弹性缩放下沉、按下渐变、点击涟漪、悬停光晕/描边，15ms 帧驱动；纯视觉，无音效。
- 高级玻璃：GlassPanel 圆角半透明渐变/高光/网格/标题栏；页面、顶栏、侧栏、日志、Mod 卡片多层玻璃；保持 Tokyo Night 深蓝紫。
- Mod 配置菜单：左侧 Mod 列表（owner-draw）；右侧 MOD DETAIL 完整信息（ID/名称/版本/Game/作者/描述/依赖/冲突/Jars/Plugin/启用状态）+ 该 Mod 兼容性提示；下方 COMPATIBILITY // ALL。
- 保留 17 键设置、烘焙、预设、备份中心；未做键盘/音效交互。
- 发布产物：完整包 `StarCore-Engine-v0.50.2-final.zip` SHA256 `04BA3E4F45EBEB8A8D4CB0D28A7DE6287BE95500E91E8D5F6BEADAEE1D003147`；仅 Mod 包 `StarCore-Engine-v0.50.2-mod.zip` SHA256 `4DCEB39B390E84BA7311054E82109FE0676EFB707B36C9BEF0911E4E0C53EEA2`。
- 部署后：live=`6C3C262E63E63DB3682D8D08380D396731B89A228EDA7D63BFF0C3DF0CA3DF5F`；agent=`C90824ED1DA815AFC6DF0F382C155B4EC78D5862D53660875451F1A817CCBB40`；core=`96643733944FBEA69D950C1229F34974F592B13DB8D15433C94FBD8243079A96`；launcher=`9240ECBC4814193CEE3F4140CEA843E65BF83050DFBEE8CC3741C5FFA8D66146`。

### 0.50.1 UI 可读性修复 + 玻璃 UI 正式发布

- 去掉窗口系统边框后仍可边缘拖拽：Form Padding 6px + NCHITTEST 7px 边缘；自绘最小化/全屏/默认/退出保留。
- 字体模糊：嵌入 DPI aware/per-monitor V2 manifest；字体改 Consolas + Microsoft YaHei UI；AutoScaleMode=Dpi。
- 配色改为 Tokyo Night 深蓝紫：背景 #101218、面板 #171A24、强调 #7AA2F7、成功 #9ECE6A、警告 #E0AF68、危险 #F7768E。
- 程序化玻璃 UI：GlassPanel 圆角半透明渐变面板/网格、页面玻璃层、表单面板渐变、圆角渐变按钮、Mod 列表 owner-draw + 详情面板、Tokyo Night 深蓝紫配色。
- 按用户明确指示构建、应用到游戏目录并发布 0.50.1。
- 程序化玻璃 UI：GlassPanel 圆角半透明渐变面板/网格、页面玻璃层、表单面板渐变、圆角渐变按钮、Mod 列表 owner-draw + 详情面板、Tokyo Night 深蓝紫配色。
- 验证：C# 0 错 0 警；全页 UI 冒烟 0；docs=17。
- 发布产物：完整包 `StarCore-Engine-v0.50.1-final.zip` SHA256 `0657C54DD483E7ED36E76983E7869EC189E5904724A500B0782296A39C51A93F`；仅 Mod 包 `StarCore-Engine-v0.50.1-mod.zip` SHA256 `BE0EFA12FD69DBE30A315B9287AA4561F3379A248EFA82E0E90B79B9B9F50D46`。
- 部署后：live=`EE4206A0BC3A2A0994B97CFDC9285C1777DDE7FD9BF5F773EBEE1BC1A3DEEFAB`；agent=`D01839ADFDBBCEABC2213821F34F470B8C3578C92B7C2DEC1B6A22828A0F3DB1`；core=`70DE875581F57DC7BA759CCD5D0018858CCC258A5F8E4D2D6BDA397E3D582A99`；launcher=`9E2A2761C7E902FC71FFD1975A0C52AD06F0CC641E8C0E2C7678F118D359C645`。

### 0.50.0 正式发布

- 按用户明确指示应用到本机游戏目录并打包发布。
- 发布产物：完整包 `StarCore-Engine-v0.50.0-final.zip` SHA256 `27B215AC8EAD3027DB045B312803A66BF2DE3D1D4E819370A05F49B0E51F3476`；仅 Mod 包 `StarCore-Engine-v0.50.0-mod.zip` SHA256 `BF6413038E17CE9E08EE2551DB36FC3D90F5C9A21072DCACC3993B69308A36A6`。
- 部署后 live=`75B6342CD7AFE525F85F493E1CE5D1104DAEC88077BC083434E445D6B78DFEA7`；agent=`0C856EC1B09ADC972A06CD9618BF5E6622A05F23969C19EBE865E4C8CD351C1E`；core=`3BC79AF8B357A6315DAE5CBD2C94B1DA2C2F0C6D3035714237D5D1540FD2F75D`；launcher=`D49A86A14E398C8D60E9C9C3271ACD7F3E9B91C7FA6B0CCA8ACC893D0F1EDEA4`。
- 0.50 控制台 UI（终端风格可视化 GUI）：唯一入口 ConsoleShell；无边框自绘窗口（最小化/全屏/默认/退出）；旧 UI 已删除。
- 烘焙工作台、Mod 管理/预设/完整恢复、17 个 gameplaySettings+显示+按键、diff/备份/应用/回滚、统一备份中心。
- 本地构建 115 PASS；C# 夹具 51 PASS；UI 全页冒烟 0；临时游戏副本更新/回滚哈希一致。

### 0.50 大版本（实现记录）

- 目标：现代暗色控制台 UI；小白一键 + 高级菜单；烘焙工作台；Mod 管理/预设/兼容性；游戏配置/按键；备份回滚；性能/架构/文档精简。
- 已冻结架构与索引：`docs/ARCHITECTURE-V2.md`、`docs/IMPLEMENTATION-INDEX.md`。
- 构建脚本 C# 源列表改为递归通配 `core/**/*.cs`、`launcher/**/*.cs`，支持新分层目录。
- 新增基础设施：`Json`、`PathLayout`、`FileTransaction`（原子写）、`BackupStore`（清单/恢复）、`JobLog`、`ConsoleTheme`。
- C# 基础设施夹具：6 PASS / 0 FAIL（JSON 中文往返、原子写、备份恢复、manifest、JobLog）。
- Mod/预设后端：`core/Game` 5 文件（ModInfo/ModRegistry/EnabledModsStore/CompatibilityChecker/PresetStore）+ `LooseJson`；官方 JSON 方言支持；C# 夹具 13 PASS / 0 FAIL。
- 官方规则审计：`docs/MOD-MANAGER.md`（版本枚举/自动移除/enabled_mods 按 name 重建）；`docs/GAME-CONFIG.md`（设置/按键存 HKCU Java Preferences，非 JSON）。
- 烘焙/组件后端：ComponentCatalog/BakeProfile/BakeJob/VramOptimizerBridge 等 8 文件 + docs/BAKING.md；审计结论：VramOptimizer 只有交互 GUI（DDSCreator.exe），无公开无头 CLI，桥标注 ExternalInteractiveGui、SupportsAutomatedBake=false，不伪称内置。
- 未构建、未部署、未发布；任何构建/发布须先征得用户同意。

### 0.49.3 覆盖更新修复

- `Install-GalaxyKernel.ps1`：已有 JAR state 时不再直接跳过，改为 `restore -> patch`，确保新版本的转换器/配置/helper 生效；Mod 目录先完整移除再复制，避免旧文件残留；`-DryRun` 输出 `WOULD_RESTORE_AND_REPATCH_GAME_JAR`。
- 公开完整包可直接解压覆盖旧目录后运行 `GalaxyKernelCore.exe` 一键安装/修复，完成替换更新；旧存档/Mod 不迁移。
- 115 PASS；未在旧版本实机存档上做覆盖更新 A/B（脚本 dry-run 已验证路径）。

### 0.49.2 TLS 下载修复 + AMD CPU 适配

- TLS：新增 `core/TlsBootstrap.cs`，所有 GitHub API / Release / 镜像 / Adoptium 下载统一走 TLS1.2（TLS1.3 按运行时保护），保留重试/超时/镜像回退/Content-Length 校验与原子替换；修复“请求被中止: 未能创建 SSL/TLS 安全通道”。
- AMD：新增 `core/CpuTopology.cs`，识别 AMD 后不再按 Intel P/E 分类，显示物理核/逻辑核/统一架构；launcher 在 AMD 上从全部逻辑核（含多 group/64 核边界）选择最低负载核；`CpuStats.RemainingPercent` 改用 GetSystemTimes。
- 结构：C# 构建改为 `core/*.cs`、`launcher/*.cs` 通配；CpuStats/CpuTopology/Launcher 均在 500 行内。
- 115 PASS / 0 FAIL；Intel 主机 launcher probe：`selected cpu=1 efficiency=1 load=0.000 P=6 E=8`；未启动游戏。

### 0.49.1 默认配置回退原档

- 撤回 0.49 激进默认：恢复 `marketDivisor=4`、`maxWorkers=24`、`minParallelItems=256`；`parallelThreads=auto` 恢复 60% 逻辑核、保留 2 核、上限 24；并行粒度恢复 8。
- 115 PASS / 0 FAIL；live/agent 重新部署；GitHub/公开包后续同步 0.49.1。

> Stale: 2026-12-19 已复核
