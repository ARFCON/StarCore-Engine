# Galaxy Kernel 多核无损性能优化（Mod 前端）

> Stale: 2026-12-23 已复核
> 单一源入口：[INDEX.md](../../INDEX.md)

本目录是 **Galaxy Kernel** 的 Starsector Mod 前端：包含由 `galaxy-converter` 写入 `starfarer_obf.jar` 的战役 JAR 补丁，以及内化/合并的上游 Combat Turbo 0.9.5 前端与 agent（MIT；shaded ASM 9.9.1 + unshaded ASM 9.11.1；统一入口 `GalaxyCombinedAgent`）。

- 上游 Combat Turbo 0.9.5 源码/二进制内化与 fork 说明见仓库 `upstream/combat-turbo-0.9.5/` 与 `PROVENANCE.md`；当前为**近全量源码并入**：上游 92/93 源文件编译（236 类）+ 1 adapter 覆盖（`CombatWorkerPool`）= 93/93 覆盖；CFR 回退 0；仅上游 shaded ASM 9.9.1（143 类）保留二进制（BSD-3，许可证保留）；mod 前端 4/4 源文件→8 类。
- 组合 agent 通过 own-bundle 守卫避免与自身 `galaxy-kernel` 路径/属性误冲突，同时保留外部独立 CT / SSOptimizer 冲突拒绝；`GalaxyBvhGuard` 只认证实际启用的 BVH 路径（`TurboRuntime.replaceWave4RequiredId`），不伪造 `collision-grid` 状态。
- 保留 `Ctrl+Shift+F7` 游戏内状态面板；`GalaxyBvhGuard` / CT 入口状态写入 `galaxy-agent.log`，CT 补丁详情写入 `config/log.path`（默认 `logs/combat-turbo.log`）。
- 当前版本 0.70.0（发布准备中；未发布/未部署）；启动验证由用户最后自做，我方未实机启动。

## 文档入口
- **单一源入口**：[INDEX.md](../../INDEX.md)
- 用户入口：[README.md](../../README.md)
- 上游原始文档（v0.9.5，随 MIT 合并保留、正文未改写）：[README-UPSTREAM.md](README-UPSTREAM.md)、[CHANGELOG-UPSTREAM.md](CHANGELOG-UPSTREAM.md)
- 许可与合规：[COMPLIANCE.md](../../docs/COMPLIANCE.md)

## 许可（摘要）
- 上游 Combat Turbo 0.9.5：MIT（`LICENSE-COMBAT-TURBO-MIT.txt`）；内嵌重定位 OW2 ASM 9.9.1（`THIRD-PARTY-ASM.txt`），另含未重定位 OW2 ASM 9.11.1（BSD-3-Clause）。
- 本目录修改了 Mod 元数据、目录组织、构建合并、统一 agent 入口与安装整合；完整许可/边界/安装步骤见 [COMPLIANCE.md](../../docs/COMPLIANCE.md) 与 [INDEX.md](../../INDEX.md)。
- 最终包大小/SHA256 以官方发布页与 `SHA256SUMS.txt` 为准（文档不写死）。
- Mikohime 已从 0.70.0 组件/打包移除（历史 0.62 发布包的许可风险说明见 [COMPLIANCE.md](../../docs/COMPLIANCE.md)）。
