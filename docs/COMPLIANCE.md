# 合规、第三方许可与分发边界（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)、[0.70.1-LICENSE-INVENTORY.md](0.70.1-LICENSE-INVENTORY.md)

## 1. 分发范围
- **星核自有代码**：MIT，Copyright (c) 2026 StarCore Engine Contributors（ARFCON/StarCore-Engine）。
- **自研 Vulkan B 模块署名与借鉴要求**：自研 Vulkan B（Mesa Zink 集成、渲染后端选择/回退、Vulkan 引导、`OpaqueSwapGuard` 呈现守卫）以 MIT 提供；**如需借鉴、引用、复制、改写或再分发，请保留署名「StarCore Engine / ARFCON」并注明来源 https://github.com/ARFCON/StarCore-Engine**。完整声明见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。
- **不捆绑 Java**：不打包、不下载、不安装任何 Java/JDK/JRE；用户自备的 Java 17+ 适用其自身许可。
- **组件不随包分发**：FR / Fast Rendering、Hypernova Infinite Engine、VramOptimizer 为可选、默认不勾选、不强制安装；仅用户手动勾选后从官方 Releases 渠道下载或本地 zip 导入才安装。安装/更新/修复/启动不自动安装，也不自动移除已有组件。
- **Mesa Zink（Vulkan B 本地载荷）**：Mesa 3D 26.3.3 release-msvc 仅作为本机 B 模式本地驱动载荷（`starcore-data/vulkan` 或 `STARCORE_ZINK_DIR`），由上游 Mesa 许可约束；**Mesa/Mesa-dist-win 二进制不随仓库/发布包分发**；上游声明 MIT，具体以上游发布包 LICENSE 为准。
- **Combat Turbo 0.9.5**：随 Mod 分发；MIT（`mod/galaxy-kernel/LICENSE-COMBAT-TURBO-MIT.txt`）与内嵌 ASM（见 `THIRD-PARTY-ASM.txt`）；上游来源与修改说明见仓库 `docs/MOD-PACKAGING.md`。

## 2. 第三方组件许可（手动可选、不随包分发）
| 组件 | 上游 | 许可 | 备注 |
|---|---|---|---|
| FR / Fast Rendering | `Halke1986/starsector-render` | Unlicense | 可选；官方 Releases/本地 zip 导入 |
| FR Resource Cache | `GaiusCassiusL/Starsector_FR-Resource-Cache` | Unlicense | 非 FR 官方附加组件；启动器不加载其 agent |
| Hypernova Infinite Engine | `f25h-233/Hypernova-Infinite-Engine` | Apache-2.0（保留 LICENSE/NOTICE） | 可选；官方 Releases/本地 zip 导入 |
| VramOptimizer | `DeCEll-1/VramOptimizer` | MIT | 可选；DDS/BC7 需外部 `DDSCreator.exe` |

## 3. Starsector / Fractal Softworks 边界
- 不含或重新分发游戏本体与商业资源；非 Fractal Softworks 官方项目；不提供游戏本体下载。
- 修改 `starfarer_obf.jar` 前保留 `.bak` 与 `.state`；提供 `restore`/备份回滚；仅对用户本机安装副本做运行时优化。
