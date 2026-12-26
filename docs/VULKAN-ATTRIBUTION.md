# 星核自研 Vulkan B 模块署名与借鉴声明

> Stale: 2026-12-26 已复核 ｜ 单一源入口：[INDEX.md](../INDEX.md) ｜ 相关：[COMPLIANCE.md](COMPLIANCE.md)、[FLAGS.md](FLAGS.md)、[CHANGELOG.md](CHANGELOG.md)

## 1. 署名

- **模块名称**：星核引擎 Vulkan B（Mesa Zink 集成、渲染后端选择与回退、Vulkan 引导界面、`OpaqueSwapGuard` 呈现守卫）。
- **开发者 / 版权**：StarCore Engine / 星核引擎（GitHub：`ARFCON/StarCore-Engine`），Copyright (c) 2026 StarCore Engine Contributors。
- **项目地址**：https://github.com/ARFCON/StarCore-Engine
- **许可**：星核自有代码 MIT；本模块以 MIT 许可提供，同时适用本声明。

## 2. 如需借鉴需署名

欢迎参考与学习本自研 Vulkan B 模块；**如你借鉴、引用、复制、改写或再分发本模块的代码、设计或文档（含 `ZinkDriver`/`ZinkDriverCli`/`ZinkPreload`/`ZinkProbe`/`RenderBackendState`/`BattleRenderMode`/`BattleRenderGuidance`/`RenderModePanel`/`OpaqueSwapGuard` 等），请务必保留署名**：

1. 在源码文件头、项目 README 或发布说明中注明「StarCore Engine / ARFCON」；
2. 附上来源链接 https://github.com/ARFCON/StarCore-Engine ；
3. 保留 MIT 许可与版权声明，不删除本声明。

建议署名格式：`Vulkan B integration inspired by / borrowed from StarCore Engine (ARFCON/StarCore-Engine), Copyright (c) 2026 StarCore Engine Contributors.`

## 3. 范围（本声明覆盖的自研文件）

- `src/perf/galaxy/render/ZinkDriver.java`、`ZinkDriverCli.java`、`ZinkPreload.java`、`ZinkProbe.java`、`RenderBackendState.java`
- `src/perf/galaxy/render/BattleRenderMode.java`、`BattleRenderGuidance.java`、`RenderModePanel.java`、`ModeDialogSurface.java`
- `src/perf/galaxy/render/OpaqueSwapGuard.java`、`src/perf/galaxy/agent/OpaquePresentTransformer.java`
- `src/perf/galaxy/mod/DesktopModeDialog.java`、`RenderModeSelectDialog.java`、`BattleModePromptPlugin.java`

## 4. 第三方与边界

- **Mesa / Zink**：Mesa 3D 26.3.3（含 Zink、`opengl32.dll`、`libgallium_wgl.dll`）为第三方开源驱动（上游声明 MIT），仅作为本机 Vulkan B 可选本地载荷（`starcore-data/vulkan/zink`），**不随本仓库或发布包分发**；其版权归 Mesa 上游作者，具体以上游发布包 LICENSE 为准。
- **FR / Hypernova / VramOptimizer**：可选第三方组件，归各自作者并适用各自许可；星核不随包分发，也不主张其版权。
- **Starsector**：非 Fractal Softworks 官方项目；不包含或重新分发游戏本体与商业资源。
- Vulkan B 仍为实验方案；性能与兼容性边界见 [LIMITATIONS.md](LIMITATIONS.md)。
