# StarCore Engine 开发者文档

> 版本：0.49 ｜ 内部代号 Galaxy Kernel

| 文档 | 用途 |
|---|---|
| [OPTIMIZATION-INDEX.md](OPTIMIZATION-INDEX.md) | 优化总索引：ID / 配置键 / 目标 / 状态 |
| [OPTIMIZATIONS.md](OPTIMIZATIONS.md) | 已实现优化：目标、做法、开关、验证、限制 |
| [HOOKS.md](HOOKS.md) | ASM 注入与钩子索引 |
| [FLAGS.md](FLAGS.md) | 运行时开关与默认值 |
| [TESTING.md](TESTING.md) | 离线测试、构建标记、验证缺口 |
| [JAR-CONVERTER.md](JAR-CONVERTER.md) | JAR 转换器范围、用法与限制 |
| [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md) | 分核、阶段屏障与市场/星系调度设计 |
| [MOD-PACKAGING.md](MOD-PACKAGING.md) | Mod/agent/JAR 打包与兼容 |
| [COMPLIANCE.md](COMPLIANCE.md) | 许可、分发边界与第三方组件 |
| [LIMITATIONS.md](LIMITATIONS.md) | 已知限制与验证边界 |
| [LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt) | SSOptimizer MIT 许可 |

## 构建

```powershell
pwsh -NoProfile -File .\build.ps1 -GameRoot <游戏根> -JdkHome <JDK28>
```

## 约定

- 实现细节只在一处展开，其他文档用链接；不重复维护第二份口径。
- 未验证内容标注「验证缺口」；数字与哈希以构建/测试输出为准。
