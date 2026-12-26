# 故障排查（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 入口：[README.md](../README.md) ｜ 开关：[FLAGS.md](FLAGS.md) ｜ 限制：[LIMITATIONS.md](LIMITATIONS.md)

## Vulkan B 战斗偏卡 / CPU 偏高
- 先确认 FR 组件存在（`starsector-core/fr.jar`）；A/B 实测临时移除 FR 会明显更卡，不要删 FR。
- 可试：`mods/galaxy-kernel/config/galaxy-kernel.properties` 中 `genirBatch=false`（主观可能略顺，非保证）；`opaquePresent` 保持 `true`。
- `opaquePresent=false` 仅用于诊断，会让启动器/UI 重新半透明；测试后改回 `true`。
- 仍不满意可切回 GL 渲染模式（原版/方式 A）；Vulkan B 目前为实验方案，轻微卡顿更可能来自 Zink 翻译开销。

## 启动器/UI 半透明
- 确认使用星核启动器（Vulkan B 已暂存 Mesa DLL）且 `opaquePresent=true`；查看 `starsector-core/galaxy-agent.log` 是否有 `OPAQUE_PRESENT switch=true transformer=REGISTERED`；若 `OPAQUE_PRESENT disabled reason=...` 请反馈该行。

## 游戏无法启动 / 闪退
- 确认通过 `GalaxyKernelCore.exe` 或 `GalaxyKernelLauncher.exe` 启动，不是 `starsector.exe` 或旧 `Miko_Rouge.bat`。
- 需要排查优化影响时可用启动器安全模式（`--safe-mode` 或配置 `safeMode=true`）关闭探针/合批/激进并行。
- 查看 `starsector-core/galaxy-agent.log`、`starsector.log`、`aggressive-errors.log` 与 `galaxy-launcher.log`。

## 组件与 Java
- Java 17+ 需自备；低于 17 会阻止启动。
- FR / Hypernova / VramOptimizer 可选；未安装不影响本体运行；VramOptimizer 的 DDS/BC7 需手动运行外部 `DDSCreator.exe`。
- 兼容修复先备份可回滚；不要手动删除 `starsector-core/*.bak-galaxykernel-*` 备份。
