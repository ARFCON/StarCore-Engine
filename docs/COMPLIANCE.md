# 合规、第三方许可与分发边界（0.70.1）

> Stale: 2026-12-23 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[BAKING.md](BAKING.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)

## 1. 0.70.1 分发范围

- **星核自有代码**：MIT。
- **不捆绑 Java**：0.70.1 不打包、不下载、不安装任何 Java/JDK/JRE；用户自备的 Java 17+ 适用其自身许可。发布包不包含 `jdk25.zip` 或任何 Java 运行时文件。
- **不提供组件包**：发布包不包含 `bundled/`、不包含 FR / FR Resource Cache / Hypernova / VramOptimizer 的 zip 或二进制、不包含相关组件许可文本（因为不再分发组件）。FR、Hypernova、VramOptimizer 仅在用户在组件工坊手动选择后，由用户设备直接通过 GitHub 官方最新版渠道下载，适用其各自上游许可。
- **Combat Turbo 0.9.5**：随 Mod 分发；MIT（`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`）与内嵌重定位 OW2 ASM 9.9.1（`THIRD-PARTY-ASM.txt`）、另含未重定位 OW2 ASM 9.11.1（BSD-3-Clause）。上游来源与修改说明见 [MOD-PACKAGING.md](MOD-PACKAGING.md) 与 Mod 目录。

## 2. 可选第三方组件许可（仅在用户自行从官方渠道下载时适用）

| 组件 | 上游 | 许可 | 备注 |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | 官方最新版 v1.0.10 及以后；玩家自行下载 |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | 非 FR 官方附加组件，与 FR 作者/Fractal Softworks/Starsector 开发者无关联；兼容性未实机验证 |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0（保留 LICENSE/NOTICE） | 由用户从官方 Releases 下载 |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | DDS/BC7 转换需外部 `DDSCreator.exe` 手动执行 |

- 星核只提供官方 Releases 的查询与提示/手动下载入口，不重新分发组件二进制；不承诺第三方组件与游戏版本/其他 Mod 的兼容性。
- 若未来需要随包分发第三方组件，必须先恢复单独的许可清单与 NOTICE，并逐项复核许可文本与来源。

## 3. Starsector / Fractal Softworks 边界

- 不包含、不重新分发 Starsector 游戏本体与任何商业资源。
- 修改 `starfarer_obf.jar` 前先保留 `.bak` 与 `.state`；`restore` 可恢复原生 JAR。仅对用户本机安装副本做运行时优化，不提供游戏本体下载。
- 公开分发前须复核 Fractal Softworks 的修改/分发许可边界。

## 4. 历史说明（0.62 已发布包 / 0.70.0 历史）

- 0.62 已发布的 `bundled.7z` 曾包含 `mikohime.zip`（GitHub API license 曾为 `NOASSERTION`）；旧包不重分发、不擅自下架，风险未处置。0.70.0 起 Mikohime 与 JDK25 已从新包移除；0.70.1 进一步移除 `bundled/` 组件包与 Java 分发。
- 0.70.0 历史发布版的包内组件/许可清单不作为 0.70.1 现状依据；如需追溯见 CHANGELOG 的 0.70.0 历史小节。

