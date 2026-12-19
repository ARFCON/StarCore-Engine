# 星核引擎 · StarCore Engine 0.50.3

内部代号 **Galaxy Kernel**。面向 Starsector 0.98a-RC8 Windows 的终端风格可视化性能控制台。

本项目完全免费；GitHub README 提供请作者喝一瓶饮料的方式。

## 安装

1. 解压完整包到任意目录。
2. 运行 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根目录。
3. 点击「一键安装 / 修复」，完成后点「启动游戏」或「优先启动」。

不要直接运行 `starsector.exe`；它不会加载 JDK28/Miko 参数、agent 和转换后的 live JAR。安装/更新前请关闭游戏与启动器。

## 0.50.3 新控制台（玻璃 UI + 弹性按钮）

- 终端风格现代暗色界面（GUI，按钮/表单/鼠标操作，不是命令行终端）
- 无边框窗口，自绘最小化、全屏、默认、退出按钮；DPI 感知清晰字体；圆角玻璃面板、渐变背景、圆角渐变按钮；按钮悬停发光、按下回弹与点击涟漪；Mod 列表自定义绘制 + 右侧详情面板
- 总览 / 安装与修复 / 烘焙工作台 / Mod 管理器 / 游戏配置 / 备份与回滚 / 高级
- 首页只保留：选目录、一键安装/修复、启动、优先启动

## 烘焙与组件

- FR、Hypernova、Miko/JDK28、VramOptimizer 的下载/安装/状态检查
- 烘焙进度、阶段日志、取消、重试，失败时恢复启动配置与 enabled_mods
- VramOptimizer 仍是外部交互式 `DDSCreator.exe`；exe 提供启动入口，不宣称无头自动烘焙

## Mod 管理器与预设

- 勾选启用/禁用，保存前检查兼容性；错误/警告确认后可继续
- 写入前备份 `enabled_mods.json`，按官方规则按名称排序
- 预设新建/重命名/删除/应用
- 应用预设恢复：启用列表、性能配置、游戏设置安全快照
- 兼容性提示：游戏版本、缺失依赖、依赖未启用、冲突、重复 ID

## 游戏配置与备份

- 全部 17 个 `gameplaySettings` 键、显示设置、完整按键 JSON
- 修改前 diff 预览；应用前备份 Java Preferences；失败自动回滚；可回滚历史备份
- 备份与回滚页：文件/状态备份、偏好备份、JAR 恢复

## 默认性能配置

```text
profile=all
marketDivisor=4
maxWorkers=24
minParallelItems=256
parallelThreads=auto（60% 逻辑核，保留 2 核，上限 24）
并行粒度=8
```

高级页可调整，但默认保持保守档。

## 验证与限制

- 离线 Java 测试：115 PASS / 0 FAIL；C# 夹具：51 PASS / 0 FAIL。
- 已在临时游戏副本完成 fresh patch → 覆盖安装（restore→patch）→ restore，恢复哈希一致。
- 未在真实 AMD 硬件、旧 .NET、受限代理、真实注册表写入后游戏读取环境做端到端验证。
- 组件二进制文件未自动回滚；VramOptimizer 无公开无头 CLI；旧独立 Combat Turbo 请勿同时启用。
- 发布包不含游戏本体 JAR、反编译源码或游戏资源；请自备正版游戏。

## 来源与许可

- GitHub: https://github.com/ARFCON/StarCore-Engine
- 自有代码 MIT，Copyright (c) 2026 ARFCON
- Starsector Combat Turbo 0.9.3：MIT（yaoshi / Starsector Combat Turbo Contributors）
- SSOptimizer：MIT（KasumiNova）
- ASM 9.11.1 声明随 Mod 分发

## 支持作者

**本项目完全免费！**

下面为请我喝一瓶可乐的方式：

| 支付宝 | 微信支付 |
|:---:|:---:|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |
