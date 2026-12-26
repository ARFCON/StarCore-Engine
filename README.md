<p align="right"><a href="README.md">简体中文</a> | <a href="README.en.md">English</a></p>

# 星核引擎 · StarCore Engine

![Release](https://img.shields.io/badge/release-v0.80.1%20stable-blue) ![Starsector](https://img.shields.io/badge/Starsector-0.98a--RC8-2f6f8f) ![Java](https://img.shields.io/badge/Java-17%2B%20user--provided-orange)

> **版本与发布状态**：当前正式版 **0.80.1**，已发布 [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1)。0.80.1 整合 0.80.0 十轮与 r11/r12 热修，并加入 Vulkan B 战斗性能 A/B 诊断与配置开关、自研 Vulkan B 署名文档。上一正式版 v0.70.1 为历史。
> 完全免费、开源（MIT）；非 Fractal Softworks 官方项目；不包含游戏本体或任何 Java 运行时；不随包分发 FR / Hypernova / VramOptimizer 组件或 Mesa Zink 载荷。

星核引擎是面向 **Starsector 0.98a-RC8（Windows）** 的可视化性能与兼容控制台：安装/更新、Java 17+ 选择、启动参数构造、JAR 与运行时优化、兼容修复、Mod 管理、游戏设置、备份回滚、可选组件工坊和自研 Vulkan B（Mesa Zink）渲染模式，都集中在一个窗口里。

## 核心特性

| 状态 | 能力 | 说明 |
|---|---|---|
| 0.80.1 | Java 17+ 自备 | 不捆绑、不下载、不安装 Java；按 `--java` → 配置 `javaPath` → 游戏 `jre` → `JAVA_HOME` → `PATH` 解析。 |
| 0.80.1 | 启动参数自建 | 启动器自行构造 classpath、主类、`--add-opens`、agents、`--safe-mode`、内存参数；不读取/生成旧 Miko 与 `vmparams` 启动参数。 |
| 0.80.1 | 兼容修复与回滚 | LunaLib `frfix` 类注入、过期字体 DDS 缓存清理、旧 `Miko_Rouge.bat` 备份改写、VIC 兼容修复；先备份、支持回滚。 |
| 0.80.1 | 可选组件工坊 | FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制安装；仅手动勾选后从官方 Releases 渠道下载或本地 zip 导入。 |
| 0.80.1 | Vulkan B（Mesa Zink） | 实验方案：启动器事务暂存 Mesa DLL、`GALLIUM_DRIVER=zink`、游戏内 `InteractionDialog` 推荐与 5 步引导；`OpaqueSwapGuard` 修复 UI 半透明；保留 FR（A/B 实测去掉 FR 明显更卡）。 |
| 0.80.1 | 并行与战斗优化 | 六项激进并行默认开启、`ParallelLocks` 分区锁、会话级回退；玩家舰船参战修复；HUD 显示 `FPS + AllCore Idle`。 |
| 0.80.1 | 折叠小球 / 外置弹窗 | 保留星核链路折叠小球，仅移除窗口置顶（`TopMost=false`）；渲染模式改为外置置顶 Swing 对话框（r11）。 |

## 0.80.1 主要变化

- **Vulkan B 透明修复保留**：`OpaqueSwapGuard` 仅在 Zink 启动加载，在 `ContextGL.swapBuffers()` 前把默认帧缓冲 alpha 清为 1.0，RGB/GL 状态恢复；修复启动器与游戏 UI 半透明。
- **Vulkan B 战斗性能 A/B 结论（D 实机）**：A 关闭 `opaquePresent` 与之前差不多；B 关闭 `genirBatch` 差不多/主观略顺（未证明）；C 临时移除 FR 后**明显更卡** → 保留 FR、透明守卫与默认优化，不删除组件。Vulkan B 仍为实验方案，轻微战斗卡顿更可能来自 Zink GL→Vulkan 翻译开销。
- **新增配置开关**：`opaquePresent=true`、`genirBatch=true`（`mods/galaxy-kernel/config/galaxy-kernel.properties`，当前 79 键）；默认建议保持开启；关闭 `opaquePresent` 会让 Vulkan B 下 UI 重新半透明，仅用于诊断。
- **自研 Vulkan B 署名**：`ZinkDriver`/`ZinkPreload`/`ZinkProbe`/`RenderBackendState`/`BattleRenderMode`/`BattleRenderGuidance`/`OpaqueSwapGuard` 等文件头已署名 StarCore Engine / ARFCON；新增 [VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)，**如需借鉴、复制、改写或再分发请保留署名与来源链接**（https://github.com/ARFCON/StarCore-Engine ）。
- **0.80.0 十轮与热修**：折叠小球仅去 `TopMost` 并修复启动折叠图形；游戏内对话推荐 Vulkan B + 5 步；六项并行默认开启、分区锁/会话级回退；玩家舰船参战修复；外置 `DesktopModeDialog`。

## 本地验证（0.80.1）

- 构建 `build.ps1` EXIT=0：`TESTS passed=309 failed=0`、`TEST_COMPILE_OK sources=100`、`CORE_EXE_OK bytes=440832`。
- C# 核心夹具 **17/17，263 通过 / 0 失败**；`Test-GalaxyEnv` **497/0**；安装/启动器/卸载 **15/15**；UI **35/35**；`Run-FastVerify -Full -Shards 6` **ps51 500/0 + pwsh7 500/0**。
- Vulkan B 启动器/游戏 UI 不透明与战斗体感由用户实机确认；完整游戏流程、GPU 帧时基准与性能量化 A/B 未测（详见 [docs/LIMITATIONS.md](docs/LIMITATIONS.md) 与 [docs/TESTING.md](docs/TESTING.md)）。

## 安装 / 启动

1. 从 [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1) 下载 `StarCore-Engine-v0.80.1-final.zip`（或仅 Mod 用 `-mod.zip`）并解压到独立目录；本机需自备任意 Java 17+。
2. 运行 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根目录，点「一键安装 / 更新」；完成后点「启动游戏」或运行 `GalaxyKernelLauncher.exe`。
3. Vulkan B 为实验渲染模式：首次选择后需保存进度、完全退出并用星核启动器重启；若战斗卡顿，可对比 GL 模式或调整 `genirBatch`（详见 [docs/FLAGS.md](docs/FLAGS.md)）。
4. 组件为可选：仅在组件工坊手动勾选后下载；默认不安装、不强制。升级保留用户已有配置值。

## 文档与支持

- 单一源索引：[INDEX.md](INDEX.md) ｜ 文档总目录：[docs/README.md](docs/README.md)
- 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md) ｜ 人话版：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 限制/验证缺口：[docs/LIMITATIONS.md](docs/LIMITATIONS.md) ｜ 测试：[docs/TESTING.md](docs/TESTING.md) ｜ 开关：[docs/FLAGS.md](docs/FLAGS.md)
- 合规/许可：[docs/COMPLIANCE.md](docs/COMPLIANCE.md) ｜ 自研 Vulkan B 署名与借鉴声明：[docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)
- 捐献（自愿，不影响功能）：见 [支持与捐献](docs/INSTALL.md)／仓库 `docs/assets/` 赞赏码。

## 许可与署名

- 星核自有代码 MIT，Copyright (c) 2026 StarCore Engine Contributors（ARFCON/StarCore-Engine）。
- 自研 Vulkan B 模块署名与借鉴要求见 [docs/VULKAN-ATTRIBUTION.md](docs/VULKAN-ATTRIBUTION.md)：**借鉴、复制、改写或再分发请保留「StarCore Engine / ARFCON」与来源链接并遵守 MIT**。
- Mesa 3D / Zink（26.3.3）为第三方 MIT 本地载荷，不随仓库/发布包分发；FR / Hypernova / VramOptimizer 为可选第三方组件，归各自作者并适用各自许可。
- 非 Fractal Softworks 官方项目；不包含或重新分发游戏本体与商业资源。

