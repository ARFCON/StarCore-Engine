# 星核引擎 · 单一源索引

> Stale: 2026-12-23 已复核 ｜**0.70.0 两件套发布版**：本地发布目录与 **GitHub Releases v0.70.0（tag v0.70.0）** 资产/SHA 以发布页与 `SHA256SUMS.txt` 为准（本页不写死）；**本地 live 保持 0.62.0 未部署**；启动验证由用户最后自做（我方未实机启动）。**两件套 = `StarCore-Engine-v0.70.0-final.zip`（内嵌 `bundled/` 15 文件：FR v1.0.10 + FRRC v0.6.1、Hypernova 1.9.11、VramOptimizer 1.0.51；不含 `jdk25.zip`）+ `mod.zip`，不再有 `bundled.7z`；JDK 25（Zulu 25.0.5.1）首次安装时自动在线下载并校验 SHA256**；JDK25 换装（Azul Zulu 25.0.5.1）+ 去 Mikohime + 组件更新（FR 1.0.10/FRRC 0.6.1/Hypernova 1.9.11/VramOptimizer 1.0.51）、Combat Turbo 0.9.5 近全量源码并入（92/93 + 1 adapter；shaded ASM 9.9.1 二进制）、W4 探针/合批修复与安全模式、用户配置/参数保留、C4 Mod 适配接口（55/55）；W3 免烘焙仅设计；W6 C1–C3 已实现（6 模块、26 条清理规则、`-Strict`/FirstRun 闭环/退出码 21/22/12/stale txn 恢复/自更新联动、离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s）；B2–B7 已完成；离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；Full5 墙钟 95.21s）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；B2–B7 已完成；未实机）；W7 全面优化推迟到 0.70.0 之后。
> 最终包大小/SHA256 以本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）发布页、发布记录与 `SHA256SUMS.txt` 为准（本页不写死）。
> 本页是唯一单一源入口：只做导航，不复制版本表/长说明/验证数字。

## 先看这里
- 用户入口：[README.md](README.md) ｜ 文档总目录：[docs/README.md](docs/README.md)
- 公开文档子集与收录边界：[docs/README.md](docs/README.md)
- 发布记录与最终包哈希：以发布页/本地发布目录发布记录与 `SHA256SUMS.txt` 为准（不写死）

## 当前状态与验证
- 变更记录：[docs/CHANGELOG.md](docs/CHANGELOG.md) ｜ 人话版：[docs/CHANGELOG-HUMAN.md](docs/CHANGELOG-HUMAN.md)
- 测试验证：[docs/TESTING.md](docs/TESTING.md) ｜ 未完成/验证缺口（0.70.0）：[docs/UNFINISHED-0.70.md](docs/UNFINISHED-0.70.md) ｜ 0.62 历史：[docs/UNFINISHED-0.62.md](docs/UNFINISHED-0.62.md)
- 已知限制：[docs/LIMITATIONS.md](docs/LIMITATIONS.md) ｜ 开关默认值：[docs/FLAGS.md](docs/FLAGS.md) ｜ 合规/许可：[docs/COMPLIANCE.md](docs/COMPLIANCE.md)

## 0.70.0 设计与实现（0.63 开发线特性归入 0.70.0；两件套发布版）
- 总设计/许可：[docs/DESIGN-0.63.md](docs/DESIGN-0.63.md) ｜ [docs/0.63-LICENSE-INVENTORY.md](docs/0.63-LICENSE-INVENTORY.md)
- 强兼容/公开接口：[docs/DESIGN-0.63-COMPAT.md](docs/DESIGN-0.63-COMPAT.md) ｜ [docs/MOD-COMPAT-API.md](docs/MOD-COMPAT-API.md)
- 组件/烘焙/打包：[docs/BAKING.md](docs/BAKING.md) ｜ [docs/MOD-PACKAGING.md](docs/MOD-PACKAGING.md)
- 游戏配置：[docs/GAME-CONFIG.md](docs/GAME-CONFIG.md) ｜ 文件索引：[docs/IMPLEMENTATION-INDEX.md](docs/IMPLEMENTATION-INDEX.md)
- 0.70.0 验证状态摘要：最新 Zulu 25 全量构建通过（EXIT=0、**TESTS 224/0**、6 项 agent smoke、`PATCH_DUMP_OK`；CT 93/93、shaded ASM 9.9.1 二进制）；W1-2 硬化 **259 PASS/0 FAIL**（12 组，RUN_EXIT=0）；W1-4 真实 Zulu25 Shenandoah @argfile exit 0/25.0.5.1；JDK28 非备份残留 52 文件/170 行、生产版本判断 0；W4 探针/合批修复；C4 接口 **55/55**（T5 6/6、T6 5/5、T7 4/4、T8 5/5、T9 1/1 离线）；W6 C1–C3 离线夹具 **359/359**（PS5.1 359/0 + pwsh7 359/0 = 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果）；B2–B7 已完成；6 模块、26 条清理规则、`-Strict`/FirstRun 闭环/退出码 21/22/12/stale txn/自更新联动；配置/参数逐键逐字节保留；托管 agent 顺序统一；未实机）；W3 两件套组件打包改版完成（final.zip 内嵌 FR 1.0.10/FRRC 0.6.1/HN 1.9.11/Vram 1.0.51 共 15 文件，不含 jdk25.zip；mod.zip；JDK25 首次安装在线下载 2 源；dry-run 99/99 PASS，dry-run final.zip 98 条目/66,464,189 B 仅参考；真实整包 HTTPS 下载未跑）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）；**启动验证由用户最后自做；我方未实机启动**；完整游戏/92 Mod/旧存档/性能 A/B、真实安装器/卸载/自更新端到端未验；W3 免烘焙未实现；W7 全面优化推迟到 0.70.0 之后；外部 JDK 路径 `CompilerDirectivesFile` 探针缺陷已修复（FileOptions 加入该文件；维护者最终复跑通过（EXIT=0、failures=0）；LIMITATIONS）。
- 验证/审计材料（内部记录，不随公开包）：由项目本地保留；公开包只含公开文档子集。

## 0.62 基线（历史发布 v0.62.0）
- 需求/UI 契约：[docs/DESIGN-0.62-UPLINK.md](docs/DESIGN-0.62-UPLINK.md)
- 历史：[docs/UNFINISHED-0.62.md](docs/UNFINISHED-0.62.md) ｜ [docs/RELEASE-READY-0.61.md](docs/RELEASE-READY-0.61.md)

## Mod 与历史
- Mod 前端入口：[mod/galaxy-kernel/README.md](mod/galaxy-kernel/README.md)
- 历史归档：[CHANGELOG-2026-legacy.md](docs/archive/CHANGELOG-2026-legacy.md) ｜ [LIMITATIONS-HISTORY.md](docs/archive/LIMITATIONS-HISTORY.md)
