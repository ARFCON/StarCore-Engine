# 星核引擎 · StarCore Engine 0.50.3

> 2026-12-19 已发布 0.50.3 ｜ 内部代号 Galaxy Kernel ｜ Starsector 0.98a-RC8 Windows

终端风格可视化性能控制台：JAR 转换器 + Java agent/ASM + 统一 Mod + 新版控制台。

## 快速使用

1. 运行 `GalaxyKernelCore.exe`。
2. 选择游戏根目录（包含 `starsector-core`）。
3. 「一键安装 / 修复」后启动游戏。

## 0.50.3 内容

- 唯一入口 `ConsoleShell`：终端风格 GUI、无边框自绘窗口（最小化/全屏/默认/退出）、DPI 感知、圆角玻璃面板/渐变按钮/梯度背景
- 0.50.3：Mod 配置页布局修复（预设行下移，不覆盖兼容性卡片；详情描述限制 96 字符）
- 0.50.2：按钮弹性按压/涟漪/光晕动效；页面、侧栏、顶栏、日志、Mod 卡片多层玻璃；Mod 配置菜单左侧列表 + 右侧完整详情与兼容性（只读）
- 烘焙工作台：组件管理 + BakeJobRunner 进度/取消/重试/配置回滚
- Mod 管理：启停、预设 CRUD、完整恢复（启用列表+性能+游戏设置）、兼容性提示
- 游戏配置：17 个 gameplaySettings + 显示 + 按键完整 JSON，diff/备份/应用/回滚
- 备份中心：文件/偏好/JAR 恢复
- 旧 MainForm/UiTheme/ComponentTab 已删除
- 默认性能档保持保守：profile=all / marketDivisor=4 / maxWorkers=24 / minParallelItems=256 / auto 60%

## 验证

- 本地构建：115 PASS / 0 FAIL
- C# 夹具：51 PASS / 0 FAIL
- UI 全页冒烟：0
- 临时游戏副本：fresh patch → 覆盖安装 restore→patch → restore，哈希恢复一致
- 未做真实 AMD/旧 .NET/真实注册表读写实机验证；组件二进制未自动回滚

## 构建

```powershell
pwsh -NoProfile -File .\build.ps1 -JdkHome <JDK28>
```

## 文档

- [docs/ARCHITECTURE-V2.md](docs/ARCHITECTURE-V2.md)
- [docs/ACCEPTANCE-0.50.md](docs/ACCEPTANCE-0.50.md)
- [docs/IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md)
- [docs/OPTIMIZATION-INDEX.md](docs/OPTIMIZATION-INDEX.md)
- [docs/TESTING.md](docs/TESTING.md)
- [docs/LIMITATIONS.md](docs/LIMITATIONS.md)


## 支持作者

**本项目完全免费！**

下面为请我喝一瓶可乐的方式：

| 支付宝 | 微信支付 |
|:---:|:---:|
| <img src="docs/assets/donate-alipay.jpg" width="260" alt="支付宝"> | <img src="docs/assets/donate-wechat.png" width="260" alt="微信支付"> |

## 许可

- 自有代码 MIT，Copyright (c) 2026 ARFCON
- Combat Turbo 0.9.3（MIT）、SSOptimizer（MIT, KasumiNova）、ASM 9.11.1 声明保留
- 发布包不含游戏本体 JAR、反编译源码或游戏资源
