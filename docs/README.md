# 星核引擎 · 文档索引

> Stale: 2026-12-19 已复核

## 入口

| 文档 | 用途 |
|---|---|
| [OPTIMIZATION-INDEX.md](OPTIMIZATION-INDEX.md) | 唯一优化总索引：ID/配置键/目标/来源/状态 |
| [OPTIMIZATIONS.md](OPTIMIZATIONS.md) | 优化实现总览：目标/做法/开关/验证/限制 |
| [HOOKS.md](HOOKS.md) | ASM 注入/钩子索引 |
| [FLAGS.md](FLAGS.md) | `-Dstarsector.galaxy.*` 开关与默认值 |
| [TESTING.md](TESTING.md) | 测试清单、构建标记、验证缺口 |
| [RUNTIME-TEST.md](RUNTIME-TEST.md) | 游戏内 shadow/JFR/A-B 与回滚步骤 |
| [JAR-CONVERTER.md](JAR-CONVERTER.md) | JAR 转换器范围、用法与限制 |
| [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md) | 分核、阶段屏障与市场/星系调度设计 |
| [MOD-PACKAGING.md](MOD-PACKAGING.md) | Mod/agent/JAR 打包、ASM/JDK28 兼容 |
| [AUDITS.md](AUDITS.md) | 全量审计结论与 archive 入口 |
| [COMPLIANCE.md](COMPLIANCE.md) | 许可、分发边界与第三方组件 |
| [LIMITATIONS.md](LIMITATIONS.md) | 已知限制与验证边界 |
| [MAINTENANCE.md](MAINTENANCE.md) | 修改流程与必须保留的约束 |
| [MAINTENANCE-INDEX.md](MAINTENANCE-INDEX.md) | 代码/模块维护入口 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更记录 |
| [DOCS-MAINTENANCE.md](DOCS-MAINTENANCE.md) | 文档时效报告（工具生成） |
| [../README.md](../README.md) | 项目入口、构建与交付 |
| [../ARCHITECTURE.md](../ARCHITECTURE.md) | 架构与数据流 |
| [../BASELINE.md](../BASELINE.md) | 只读基线、哈希与备份 |

## 归档

`docs/archive/` 保存逐文件审计、团队身份卡与历史映射；不作为现状依据。入口见 [AUDITS.md](AUDITS.md)。

## 写作规则

1. 索引只做导航；实现细节只在一处展开，其他文档用链接。
2. 一个文档一个职责；目标/做法/开关/验证/限制固定分节。
3. 新文档前 8 行写 `> Stale: YYYY-MM-DD 已复核` 并登记本页；超过 90 天复核或移入 archive。
4. 单篇超过约 500 行或 50KB 时拆分；不在文末追加流水账。
5. 修改后运行：`node docs-maintenance.mjs --root <工程根> --check`。
