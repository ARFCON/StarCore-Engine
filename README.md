# 星核引擎 · StarCore Engine

星核引擎是面向 **Starsector 0.98a-RC8（Windows）** 的开源性能控制台与 Mod 整合包：安装/更新、JAR 转换、Java agent / ASM 优化、Mod 与组件管理、游戏设置、按键映射、备份回滚都在一个深色控制台窗口内完成。

> 当前版本：**0.62.0** ｜ 支持系统：Windows 10/11 x64 ｜ 游戏：Starsector 0.98a-RC8

## 下载与安装

1. 从 [GitHub Releases](https://github.com/ARFCON/StarCore-Engine/releases) 下载：
   - `StarCore-Engine-v0.62.0-final.zip`：主程序包（控制台 / Mod / 脚本）；
   - `StarCore-Engine-v0.62.0-bundled.7z`：JDK 28 与组件包（FR / Hypernova / Mikohime / VramOptimizer）；
   - `StarCore-Engine-v0.62.0-mod.zip`：仅 Mod 包（可选）。
2. 解压 `final.zip` 到任意目录，把 `bundled.7z` 放在同一目录（程序会自动识别并提示安装）。
3. 运行 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根目录。
4. 点击「一键安装 / 更新」→ 按需完成组件烘焙 → 使用「启动游戏」或「管理员启动」。

## 0.62.0 主要更新

- **星核链路面板**：常驻置顶，可拖动/缩放并记住位置与尺寸；折叠为圆形星芒球；显示全部优化的可用性、组件烘焙、内存/CPU/系统兼容、回退与上次闪退缓存；一键复制日志给开发者。
- **兼容性加固**：Mod 兼容性错误带名称与 ID；JDK 28 参数实际运行校验/冲突净化；旧 Java / 旧启动器 / 未完整组件识别；只读系统与显卡驱动检查。
- **JDK 28 与安装安全**：参数预检、中文错误、超时保护、安装器事务备份/失败回滚、配置合并保留、组件包解压成功后自动清理。
- **全 CPU / 内存**：自动 CPU 拓扑与 P/E 核调度（`maxWorkers=clamp(max(logical,24),4,64)`，`parallelThreads=auto`）；动态运行内存推荐（一般 8G 够用、推荐上限约 12G）；内存修改不设硬上限，超过 12G 仅弹确认提示。
- **UI 与交互**：整体字号/对比度/DPI 自适应、主页重排、独立双列纯中文按键映射页、文件夹选择与主题弹窗、单实例、任务栏最小化/恢复、程序刷新率时钟。
- **文档与索引**：[docs/README.md](docs/README.md) 为文档目录；0.62 更新见 [docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md) 与 [docs/CHANGELOG.md](docs/CHANGELOG.md)。

## 功能概览

- 一键安装 / 更新 / 修复 / 选择性卸载，备份与回滚；
- 星核 Mod 集成（自有 JAR + 合并的 Starsector Combat Turbo 0.9.3 类，统一 agent 入口）；
- 原版 / 组件工坊（FR、Hypernova、Mikohime、VramOptimizer、JDK 28）；
- Mod 管理器（启用列表、预设、兼容性检查、写前备份）；
- 游戏设置（性能、内存、帧率、按键、其他开关）与按键映射；
- 备份与回滚、系统兼容只读检查、日志复制。

## 文档

- 文档总目录：[docs/README.md](docs/README.md)
- 更新日志：[docs/CHANGELOG.md](docs/CHANGELOG.md) ｜ 人话版：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 许可与来源：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)
- 架构说明：[docs/ARCHITECTURE-V2.md](docs/ARCHITECTURE-V2.md)

## 许可与致谢

- 本项目自有代码采用 MIT License（见 [LICENSE](LICENSE)）。
- 合并的上游 **Starsector Combat Turbo v0.9.3**（MIT，作者 yaoshi / Starsector Combat Turbo Contributors）保留原始署名、README 与许可文件（`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`）。
- 组件（Mikohime、FR、Hypernova、VramOptimizer、JDK 28）来自各自上游，许可见 [docs/COMPLIANCE.md](docs/COMPLIANCE.md) 与组件包内 `LICENSES`。

## 支持作者

本项目完全免费；如果它帮到了你，可以通过下面的收款码支持作者：

| 支付宝 | 微信支付 |
|---|---|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |

## 链接

- [GitHub 仓库](https://github.com/ARFCON/StarCore-Engine)
- [GitHub Releases](https://github.com/ARFCON/StarCore-Engine/releases/latest)
- [问题反馈](https://github.com/ARFCON/StarCore-Engine/issues)
