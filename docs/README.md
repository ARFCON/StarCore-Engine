# 星核引擎 · 文档索引

> Stale: 2026-12-19 已复核

## 入口

| 文档 | 用途 |
|---|---|
| [ACCEPTANCE-0.50.md](ACCEPTANCE-0.50.md) | 0.50 验收报告（预发布）与验证缺口 |
| [ARCHITECTURE-V2.md](ARCHITECTURE-V2.md) | 0.50 分层、数据流、写入锁与回滚 |
| [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md) | 0.50 任务/文件索引与已确认口径 |
| [BAKING.md](BAKING.md) | 组件入口审计与烘焙后端边界 |
| [MOD-MANAGER.md](MOD-MANAGER.md) | 官方启动器兼容性/Mod 列表规则审计 |
| [GAME-CONFIG.md](GAME-CONFIG.md) | 0.98a-RC8 游戏设置/按键存储审计 |
| [OPTIMIZATION-INDEX.md](OPTIMIZATION-INDEX.md) | 唯一优化总索引：ID/配置键/目标/来源/状态 |
| [OPTIMIZATIONS.md](OPTIMIZATIONS.md) | 优化实现总览：目标/做法/开关/验证/限制 |
| [HOOKS.md](HOOKS.md) | ASM 注入/钩子索引 |
| [FLAGS.md](FLAGS.md) | `-Dstarsector.galaxy.*` 开关与默认值 |
| [TESTING.md](TESTING.md) | 测试清单、构建标记、验证缺口 |
| [JAR-CONVERTER.md](JAR-CONVERTER.md) | JAR 转换器范围、用法与限制 |
| [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md) | 分核、阶段屏障与市场/星系调度设计 |
| [MOD-PACKAGING.md](MOD-PACKAGING.md) | Mod/agent/JAR 打包、ASM/JDK28 兼容 |
| [COMPLIANCE.md](COMPLIANCE.md) | 许可、分发边界与第三方组件 |
| [LIMITATIONS.md](LIMITATIONS.md) | 已知限制与验证边界 |
| [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md) | 人话版更新日志（GitHub README 蓝色按钮入口） |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |
| [../README.md](../README.md) | 项目入口、构建与交付 |

## 归档


## 写作规则

1. 索引只做导航；实现细节只在一处展开，其他文档用链接。
2. 一个文档一个职责；目标/做法/开关/验证/限制固定分节。
3. 新文档前 8 行写 `> Stale: YYYY-MM-DD 已复核` 并登记本页；超过 90 天复核或移入 archive。
4. 单篇超过约 500 行或 50KB 时拆分；不在文末追加流水账。
5. 修改后运行：`node docs-maintenance.mjs --root <工程根> --check`。
