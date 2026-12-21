# Galaxy Kernel Mod 前端

本目录是 **Galaxy Kernel** 的 Starsector Mod 前端：包含由 `galaxy-converter` 写入 `starfarer_obf.jar` 的战役 JAR 补丁，以及合并的上游 Combat Turbo 0.9.3 前端/agent（MIT，ASM 9.11.1，统一入口 `GalaxyCombinedAgent`，保留 `Ctrl+Shift+F7` 游戏内状态面板）。

## 文档
- 项目总览：https://github.com/ARFCON/StarCore-Engine/blob/main/README.md
- 更新日志：https://github.com/ARFCON/StarCore-Engine/blob/main/docs/CHANGELOG-HUMAN.md
- 完整文档索引：https://github.com/ARFCON/StarCore-Engine/blob/main/docs/README.md
- 上游原始文档：[README-UPSTREAM.md](README-UPSTREAM.md)、[CHANGELOG-UPSTREAM.md](CHANGELOG-UPSTREAM.md)

## 许可（摘要）
- 上游 Combat Turbo 0.9.3：MIT（`LICENSE-COMBAT-TURBO-MIT.txt`）；内嵌重定位 OW2 ASM 9.11.1（`THIRD-PARTY-ASM.txt`）。
- 本目录修改了 Mod 元数据、目录组织、构建合并、统一 agent 入口与安装整合；Mikohime 组件许可 `NOASSERTION`，公开再分发前须复核。
- 完整许可/边界见 https://github.com/ARFCON/StarCore-Engine/blob/main/docs/COMPLIANCE.md ；本页不复制版本表、验证数字与 hash。
