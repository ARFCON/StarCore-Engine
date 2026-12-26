<p align="right"><a href="QUICKSTART.md">简体中文</a> | <a href="en/QUICKSTART.md">English</a></p>

# 快速开始（0.80.4 修复版文档）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md)
> 版本说明：**0.80.4 修复版（当前，2026-12-26）**：修复 0.80.3 实机打开 Refit 面板闪退（并行脚本预分类新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；实际策略覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）。0.80.4 本地验证：构建 exit 0、`TESTS passed=321 failed=0`、C# 18 夹具 334/0（`UiMotionTests` 71/0、`compileWarnings=0`）、FastVerify 65.32s（PS5.1 500/0 + pwsh7 500/0）；详见 [TESTING.md](TESTING.md) §2。**0.80.4 已发布 GitHub Release `v0.80.4`（id 498519634）并部署 D/A；资产与 SHA256 见 `SHA256SUMS.txt`；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）；用户 0.80.4 完整发布包实机复测待完成；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.2 为更早历史。** Vulkan B 仍为实验方案；完整游戏流程/GPU 帧时基准/旧存档与 92 Mod 全量回归未全证（见 [LIMITATIONS.md](LIMITATIONS.md)）。

## 你需要准备
- Windows 10/11（64 位）。
- Starsector **0.98a-RC8** 游戏根目录（包含 `starsector-core` 文件夹）。
- 任意厂商的 **Java 17+**（JRE 或 JDK）。星核不下载、不安装、不捆绑 Java。
- 如需可选组件（FR / Hypernova / VramOptimizer），需能访问 GitHub。

## 三步完成
1. **获取程序**：从 GitHub Release `v0.80.4`（SHA256 见 GitHub Release 资产与 `SHA256SUMS.txt`） 下载 `StarCore-Engine-v0.80.4-final.zip` 和/或 `mod.zip`，校验 SHA256 后解压到任意目录（不要解压到游戏 `starsector-core` 内）。0.80.0/0.71 仅为历史开发版本，无单独发布包或下载链接。
2. **选择游戏目录并安装**：运行 `GalaxyKernelCore.exe`，点击「选择 / 识别目录」定位到含 `starsector-core` 的游戏根；确认本机有 Java 17+ 后点击「一键安装 / 更新」。安装/修复前会备份，失败会回滚。
3. **启动游戏**：点击「启动游戏」（或高级里的「优先启动」）。启动器会自行构造参数并保留 4 个校验关闭标志与 `useLegacyMergeSort`；启动前只读兼容检查写入 `COMPAT_OK`/`COMPAT_WARN` 日志，提醒但不阻塞。

## 0.80.2 起保留的体验变化（0.80.4 当前；0.80.2 已发布历史）
- **0.80.4 修复**：打开 Refit 面板闪退修复（`ScriptThreadPolicy` 新增 API UI/Input/CampaignUI/CombatUI 前缀、父类/接口引用扫描与同代码源 helper 扫描；覆盖 848 脚本 = 771 main / 77 parallel；helper 扫描是主要保守代价；长跑/帧耗实机未证）；0.80.4 已发布并部署 D/A，用户 0.80.4 完整包实机复测待完成；D/A live 已升级为 0.80.4（2026-12-26 22:46 部署完成，stamp 20261226-224646-f92681）。
- **Java 自动检测/切换**：后台扫描本机 Java 并缓存结果，低版本（<17）给出提示/标记不可用；主页显示当前 Java，弹窗列出候选（版本/厂商/路径），可切换并保存 `javaPath`、恢复自动、重新检测或浏览 `java.exe`；所选失效会回退自动顺序；不下载、不安装 Java。
- **主页整合**：总览 3 个主操作（一键安装/更新、启动游戏、选择/识别目录）+ 3 张状态卡（游戏目录/Java/可选组件）+ 6 个常用磁贴（Java 管理器/组件工坊/Mod 管理器/游戏配置/功能与优化/备份与回滚）；1280×920 不滚动、1000×680 可滚动、无重叠；低频/危险操作收进更多/高级。
- 0.80.2 于 2026-12-26 发布（历史，本地离线/场景验收与用户实机 A/B 已通过）；0.80.3 为上一正式版历史（已发布并部署 D/A）；0.80.4 修复 Refit 闪退，本地构建/测试通过，已发布并部署 D/A；用户实机复测待完成。完整游戏流程/GPU 帧时基准/旧存档全量未证；已实现内容与未证边界见根 [README](../README.md) 与 [LIMITATIONS.md](LIMITATIONS.md)。
- **折叠小球与窗口**：只移除窗口置顶（`TopMost=false`/Owner），保留折叠小球并修复启动即折叠的图形；外置置顶 Swing 渲染模式对话框（r11）与游戏内 `InteractionDialog` 提供模式选择/推荐。
- **Vulkan B（Mesa Zink，实验）**：在启动器/控制台选择后保存进度并完全退出，再用星核启动器重启；游戏内 `InteractionDialog` 给出 5 步引导。`opaquePresent=true`、`genirBatch=true`（79 键）可在 `mods/galaxy-kernel/config/galaxy-kernel.properties` 做 A/B，改后需重启。
- **保留 FR 与默认优化**：A/B 实测临时移除 `fr.jar` 明显更卡 → 保留 FR、透明守卫与默认优化；Vulkan B 仍实验，轻微卡顿更像 Zink 翻译/管线开销，GPU 帧时基准未测。不要删除 FR。
- **并行与参战**：六项激进并行默认开启（owner 分区锁/会话级回退）；玩家舰船 `crewComposition` 保留修复可参战；HUD 显示 `FPS + AllCore Idle`；`RENDER_FABRIC` 在 FR 存在或 Vulkan B 时默认关闭。
- **署名**：自研 Vulkan B 模块署名 `StarCore Engine / ARFCON`，借鉴/复制/改写/再分发须保留署名与来源链接并遵守 MIT；详见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。

## 组件（可选）
- FR / Hypernova / VramOptimizer 默认都不安装、不强制；不要为了启动游戏而安装它们。
- 需要时在「组件工坊」手动勾选，由星核从 GitHub 官方 Releases 渠道下载；VramOptimizer 按当前游戏版本匹配兼容发行版（0.80.2 起已提供，0.80.4 保留；真实网络 Resolve 3/3，限额余 36；真机/更多版本未全证），其 DDS 转换仍需手动运行自带的 `DDSCreator.exe`。

## 备份与回滚
- 安装/更新/修复/兼容修复均先备份；失败自动回滚；不会删除 `saves` 与用户配置。
- 星核自身的配置在 `mods/galaxy-kernel/config/`，修改前可先备份；不要把旧 `Miko_Simple.txt`/`vmparams` 当作星核 0.70.1+ 的启动参数。

## 常见问题
- 启动提示找不到 Java/版本低于 17、启动失败、Moci 崩溃说明等：见 [FAQ.md](FAQ.md) 与 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)。
- 安装/卸载细节：见 [INSTALL.md](INSTALL.md)；许可与限制：见 [COMPLIANCE.md](COMPLIANCE.md)、[LIMITATIONS.md](LIMITATIONS.md)。

