# 星核引擎 · 文档总目录

> Stale: 2026-12-23 已复核
> 单一源入口：[INDEX.md](../INDEX.md)

本页只做文档导航；**当前状态、最终包 hash 口径与首选入口一律见 [INDEX.md](../INDEX.md)**。0.70.1 已发布 GitHub Release v0.70.1（tag v0.70.1），本地验证、本地打包并已部署本机 live 与本地发布区（上一发布版 v0.70.0 为历史；启动验证由用户自行完成，我方未在正常流程实机进入游戏）；最终包大小/SHA256 以 GitHub Release 资产与 `SHA256SUMS.txt` 为准。

## 公开文档子集（0.70.1 发布包 / GitHub 公开仓库口径）

公开文档范围：根 `README.md` / `INDEX.md`、本页、下列 33 篇 docs 公开文档（含本页）+ `docs/LICENSE-SSOPTIMIZER-MIT.txt` 与 `docs/assets/` 两张收款码，以及 `mod/galaxy-kernel/README.md`（Mod 上报文另含上游 `README-UPSTREAM.md`/`CHANGELOG-UPSTREAM.md` 与许可文件）。公开文档只写公开可复现的构建/验证事实，按发布口径去敏。

### 0.70.1 当前文档
- [CHANGELOG.md](CHANGELOG.md)：变更记录（0.70.1 当前；0.70.0/0.62.0/0.61.5 历史）
- [CHANGELOG-HUMAN.md](CHANGELOG-HUMAN.md)：人话版更新日志（0.70.1：Java 17+ 自备、组件包移除、官方渠道提示、两处修复）
- [FLAGS.md](FLAGS.md)：功能开关与默认值（0.70.1：Java 17+ 选择顺序、启动参数自建、组件默认不勾选、安全模式、18 条迁移规则）
- [TESTING.md](TESTING.md)：测试与验证（0.70.1 最终版：构建 TESTS 226/0、环境 374/0、分片 ps51 374/0 + pwsh7 374/0、场景 15/15、未证边界）
- [DOCS-MAINTENANCE.md](DOCS-MAINTENANCE.md)：文档/skill 时效维护报告（docs-maint 生成）
- [LIMITATIONS.md](LIMITATIONS.md)：已知限制与坑（0.70.1 当前限制 + 历史坑）
- [UNFINISHED-0.70.md](UNFINISHED-0.70.md)：0.70.1 未完成/验证缺口汇总
- [COMPLIANCE.md](COMPLIANCE.md)：合规、第三方许可与分发边界（0.70.1 不分发 Java 与组件包）
- [BAKING.md](BAKING.md)：组件工坊与可选组件（0.70.1 无 bundled 组件包，仅官方最新版渠道与提示）
- [DESIGN-0.63.md](DESIGN-0.63.md)：0.70.0/0.63 设计契约历史（顶部含 0.70.1 取代说明；D63-1～D63-18）
- [DESIGN-0.63-COMPAT.md](DESIGN-0.63-COMPAT.md)：强兼容设计契约历史（C1–C4；顶部含 0.70.1 取代说明；未实机）
- [0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)：许可与组件盘点（0.70.1 现状：无 Java/组件包分发）
- [MOD-COMPAT-API.md](MOD-COMPAT-API.md)：公开 Mod 适配接口 v1.0（C4 已补全 55/55）
- [MOD-PACKAGING.md](MOD-PACKAGING.md)：Mod、安装/卸载与可选组件整合（0.70.1）
- [GAME-CONFIG.md](GAME-CONFIG.md)：游戏设置映射与配置保留（0.70.1 复核）
- [IMPLEMENTATION-INDEX.md](IMPLEMENTATION-INDEX.md)：0.70.1 公开实现与文档索引
- [MEMORY-INDEX.md](MEMORY-INDEX.md)：长期知识/文档主题索引（0.70.1 公开版）

### 历史基线文档（仅追溯，不作 0.70.1 现状依据）
- [DESIGN-0.62-UPLINK.md](DESIGN-0.62-UPLINK.md)：0.62 基线需求/UI 契约（D62-1～D62-30）
- [UNFINISHED-0.62.md](UNFINISHED-0.62.md)：0.62 基线历史缺口
- [RELEASE-READY-0.61.md](RELEASE-READY-0.61.md)：0.61.5 发布基线历史记录
- [ACCEPTANCE-0.50.md](ACCEPTANCE-0.50.md)：0.50 基线验收
- [ARCHITECTURE-V2.md](ARCHITECTURE-V2.md)：0.60 架构基线
- [HOOKS.md](HOOKS.md)：ASM 注入/补丁目标参考
- [JAR-CONVERTER.md](JAR-CONVERTER.md)：JAR 转换器说明
- [MOD-MANAGER.md](MOD-MANAGER.md)：Mod 管理/启用项语义
- [OPTIMIZATION-INDEX.md](OPTIMIZATION-INDEX.md)：优化目录（历史状态）
- [OPTIMIZATIONS.md](OPTIMIZATIONS.md)：优化实现说明（历史）
- [PARALLEL-DESIGN.md](PARALLEL-DESIGN.md)：0.60 并行设计与线程契约

### 公开历史归档（仅追溯）
- [archive/ARCHITECTURE-legacy.md](archive/ARCHITECTURE-legacy.md) ｜ [archive/CHANGELOG-2026-legacy.md](archive/CHANGELOG-2026-legacy.md) ｜ [archive/LIMITATIONS-HISTORY.md](archive/LIMITATIONS-HISTORY.md) ｜ [archive/TESTING-0.50.md](archive/TESTING-0.50.md) ｜ [archive/RUNTIME-TEST.md](archive/RUNTIME-TEST.md)
- 根入口：[../README.md](../README.md) ｜ [../INDEX.md](../INDEX.md) ｜ Mod 前端：[../mod/galaxy-kernel/README.md](../mod/galaxy-kernel/README.md)
- 公开附件：[LICENSE-SSOPTIMIZER-MIT.txt](LICENSE-SSOPTIMIZER-MIT.txt)、[assets/donate-alipay.jpg](assets/donate-alipay.jpg)、[assets/donate-wechat.png](assets/donate-wechat.png)

## 公开文档写作规则

1. **单一源**：当前状态与最终 hash 口径只由 [INDEX.md](../INDEX.md) 入口与发布记录/`SHA256SUMS.txt` 承载；各专题文档不复制状态表/hash。
2. 每个活跃文档顶部须有 `Stale: YYYY-MM-DD 已复核` 与 `单一源入口：[INDEX.md](../INDEX.md)`（按所在目录调整相对路径）；新文档同时登记本页。
3. 索引只做导航；已发布/本地已部署/未实机项不得写成已通过；0.70.0 验证缺口以 [UNFINISHED-0.70.md](UNFINISHED-0.70.md) 与 [TESTING.md](TESTING.md) 为准。
4. 历史归档只保留原文并加归档/Stale 说明，不重写内容；超过 90 天复核或移入 archive。
5. 公开文档只写公开可复现的构建/验证事实与仓库相对路径；不写工作目录名、人员名、本地绝对路径或非公开流程记录。修改后运行 docs-maintenance 与公开敏感扫描。

