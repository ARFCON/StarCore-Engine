# 已知限制与验证缺口（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 验证见 [TESTING.md](TESTING.md) ｜ 开关见 [FLAGS.md](FLAGS.md)

## Vulkan B（Mesa Zink）
- **实验方案**：启动器与游戏内对话均标记 Vulkan B 为实验；默认 `renderFabric` 在 FR 存在或 Vulkan B 时关闭；不保证所有 Mod/场景兼容。
- **透明修复保留**：`OpaqueSwapGuard` 仅在 Zink 启动注册，在 `swapBuffers` 前把默认帧缓冲 alpha 清为 1.0；启动器与游戏 UI 不再半透明。配置 `opaquePresent=true`（默认）；关闭会让 Vulkan B 下 UI 重新半透明，仅用于诊断。
- **战斗性能 A/B（2026-12-26，D 实机用户验证）**：关闭 `opaquePresent` 与之前差不多；关闭 `genirBatch` 差不多/主观略顺（未证明）；临时移除 FR 后明显更卡 → **保留 FR、透明守卫与默认优化（`genirBatch=true`、`opaquePresent=true`）**。剩余轻微战斗卡顿更可能来自 Zink GL→Vulkan 翻译/管线开销；尚无 GPU 帧时基准。
- **署名**：自研 Vulkan B 模块署名与借鉴要求见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)；借鉴/复制/改写请保留署名与来源链接。

## 通用限制
- **不捆绑 Java**：需自备任意 Java 17+（JRE/JDK）；不下载、不安装 Java。
- **组件可选**：FR / Hypernova / VramOptimizer 默认不勾选、不强制安装、不随包分发；仅组件工坊手动下载或本地 zip 导入；兼容性归各自上游；VramOptimizer DDS/BC7 需手动运行外部 `DDSCreator.exe`。
- **不自动发布/部署**：本仓库文档不承诺自动发布；实际发布以 GitHub Release 为准。
- **验证缺口**：完整游戏流程、旧存档/92 Mod 全量回归、真实网络组件下载、GPU 帧时/CPU 占用 A/B、4K 截图等未全部实测；游戏内体验由用户实机确认。
- **不包含游戏本体**：非 Fractal Softworks 官方项目；不包含/重新分发 Starsector 本体与商业资源；不随包分发 Mesa Zink 本地载荷。
