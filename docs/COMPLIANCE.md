<p align="right"><a href="COMPLIANCE.md">简体中文</a> | <a href="en/COMPLIANCE.md">English</a></p>

# 合规、第三方许可与分发边界（0.71 开发版文档）

> Stale: 2026-12-25 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[BAKING.md](BAKING.md)、[0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)
> 版本说明：`main` 开发版 **0.71.0（占位）**；**0.71 开发版已实现并通过本地离线/场景验收**；Release 未发布、最新正式版 **v0.70.1**；真机/用户环境/真实网络未全证。本文同时说明 0.70.1 分发事实与 0.71 开发版边界；不自动发布。

## 1. 分发范围（0.70.1 已发布事实；0.71 开发版分发边界不变）
- **星核自有代码**：MIT。
- **不捆绑 Java**：不打包、不下载、不安装任何 Java/JDK/JRE；用户自备的 Java 17+ 适用其自身许可。发布包不包含 JDK、`jdk25.zip` 或任何 Java 运行时文件；0.71 开发版的 Java 自动检测/切换只扫描本机已有 Java（后台扫描、缓存、低版本提示），不下载、不安装。
- **不提供组件包**：发布包不含 `bundled/`、不含 FR / FR Resource Cache / Hypernova / VramOptimizer 的 zip 或二进制，也不含这些组件的许可文本（不再分发）。仅在用户在组件工坊手动选择后，由用户设备直接通过 GitHub 官方 Releases 下载，适用其各自上游许可。
- **Combat Turbo 0.9.5**：随 Mod 分发；MIT（`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`）与内嵌重定位 OW2 ASM（`THIRD-PARTY-ASM.txt`，BSD-3-Clause 等）；来源与修改说明见 [MOD-PACKAGING.md](MOD-PACKAGING.md) 与 Mod 目录许可文件。
- **不包含游戏本体**：不包含或重新分发 Starsector 游戏本体与商业资源；仅对用户本机安装副本做运行时优化，修改 `starfarer_obf.jar` 前保留备份并支持恢复。

## 2. 可选第三方组件许可（仅用户自行从官方渠道下载时适用）
| 组件 | 上游 | 许可 | 备注 |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | 玩家自行从官方渠道下载；Moci 无 OpenGL 上下文异常已由 0.71 开发版 RenderGuard 仅对 `SparkRenderer` 做本地兜底（不修渲染根因、不改用户 Mod；真机/用户环境未全证）；是否由 FR 版本/线程触发仍未确认 |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | 非 FR 官方附加组件，与 FR 作者/Fractal Softworks 无关联；兼容性未实机验证 |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0（保留 LICENSE/NOTICE） | 由用户从官方 Releases 下载 |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | 0.70.1+ 按当前游戏版本匹配官方兼容发行版；0.71 开发版已实现真实网络 Resolve 3/3（当次限额余 36）与 C# 夹具（8/74/0）；真机/更多版本/网络条件未全证；DDS/BC7 转换仍需手动运行 `DDSCreator.exe` |

- 星核只提供官方 Releases 查询/提示与手动下载入口，不重新分发组件二进制；不承诺第三方组件与游戏版本/其他 Mod 的兼容性。
- 若未来需要随包分发第三方组件，必须先恢复独立许可清单与 NOTICE 并逐项复核。

## 3. Starsector / Fractal Softworks 边界
- **非 Fractal Softworks 官方项目**，与 Starsector 官方及第三方组件作者无隶属关系。
- 不提供游戏本体下载；修改 `starfarer_obf.jar` 前先备份（`.bak`/状态记录），`restore` 可恢复原生 JAR。
- 公开分发前须复核 Fractal Softworks 的修改/分发许可边界。

## 4. 0.71 开发版兼容保护与合规边界（已实现并通过本地离线/场景验收；Release 未发布，真机/用户环境/真实网络未全证）
- **Moci RenderGuard**：仅对公开可确认的 `Moci_MeleeHitEffects$SparkRenderer` 无 OpenGL 上下文异常涉及的 `render`/`cleanup`/`deleteGpu` 做 fail-open 兜底；首次异常后禁用该渲染器并仅记录一次日志，可用 `-Dstarsector.galaxy.mociRenderGuard=false` 关闭；不修改用户 Mod、不修改其它类/方法、不修复渲染根因；离线 TestMain 218/0 含 2 项新测；用户环境未实机验证，不保证所有用户环境，详见 [TROUBLESHOOTING.md](TROUBLESHOOTING.md)。
- **历史说明**：0.62 已发布 `bundled.7z` 曾包含 `mikohime.zip`（GitHub API license 当时为 `NOASSERTION`）；旧包不重分发、不擅自下架，风险未处置。0.70.0 起移除 Mikohime 与 JDK25；0.70.1 起移除 `bundled/` 与 Java 分发。
- 公开文档/发布包不含本地绝对路径、成员名、内部工作记录；公开包中用户可保留收款码图片（自愿赞助，不影响功能）。

## 5. 许可摘要
- 星核自有代码：MIT；完整许可与来源见仓库根 `LICENSE`（如随包提供）、Mod 目录许可文件及 [0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)。
- 第三方名称与许可归各自权利人；如有遗漏或疑问请通过仓库 Issue 联系。

