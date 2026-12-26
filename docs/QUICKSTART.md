# 快速开始（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 入口：[README.md](../README.md) ｜ 索引：[INDEX.md](../INDEX.md)

## 三步开始
1. 从 [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1) 下载 `StarCore-Engine-v0.80.1-final.zip`（只装 Mod 可另下 `-mod.zip`），解压到独立目录；本机自备任意 Java 17+。
2. 运行 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根，点「一键安装 / 更新」。
3. 点「启动游戏」或运行 `GalaxyKernelLauncher.exe`；首次启动前可按需选择 Java 路径与内存。

## 0.80.1 体验变化
- 折叠小球保留但不置顶；启动即折叠图形已修复；渲染模式选择改为外置置顶对话框（r11）。
- 游戏内 `InteractionDialog` 推荐 Vulkan B（实验）并给出 5 步；普通遭遇先保存固定临时档 `save_StarCoreBattleTemp`。
- 六项激进并行默认开启，带分区锁与会话级回退；玩家舰船可正常参战；HUD 显示 `FPS + AllCore Idle`。
- Vulkan B `OpaqueSwapGuard` 修复 UI 半透明；`opaquePresent`/`genirBatch` 默认 `true`（79 键配置）。
- **Vulkan B 战斗卡顿 A/B 结论**：关守卫无差异；关 FR 合批主观略顺（未证明）；**去掉 FR 明显更卡** → 保留 FR；Vulkan B 仍实验，轻微卡顿更像 Zink 翻译开销。
- 如需借鉴/复制自研 Vulkan B 模块，请保留署名与来源链接（见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)）。

## 组件与限制
- FR / Hypernova / VramOptimizer 可选、默认不勾选、不强制；仅在组件工坊手动下载或本地 zip 导入。
- 不捆绑/不下载/不安装 Java；不包含游戏本体；详见 [LIMITATIONS.md](LIMITATIONS.md)。
