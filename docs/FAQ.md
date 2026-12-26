# 常见问题（FAQ · 0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 入口：[README.md](../README.md) ｜ 限制：[LIMITATIONS.md](LIMITATIONS.md)

**Q1：现在最新版本是什么？**
- 最新正式版是 **v0.80.1**，从 [GitHub Release v0.80.1](https://github.com/ARFCON/StarCore-Engine/releases/tag/v0.80.1) 下载 `StarCore-Engine-v0.80.1-final.zip` / `-mod.zip`；上一正式版 v0.70.1 为历史。

**Q2：Vulkan B 战斗有点卡，是透明守卫或 FR 的锅吗？**
- A/B 实测：关闭 `opaquePresent` 没区别；关闭 `genirBatch` 差不多/主观略顺（未证明）；临时去掉 FR 反而**明显更卡**。所以保留 FR 与透明守卫；轻微卡顿更可能来自 Zink 的 GL→Vulkan 翻译/管线开销，Vulkan B 仍是实验方案。可先用 GL 模式或按需调 `genirBatch`。

**Q3：为什么 Vulkan B 启动器/UI 之前会半透明？**
- Zink 将后缓冲 alpha 交给 DWM 合成；`OpaqueSwapGuard` 在每次换缓冲前将 alpha 清为 1.0（RGB 不变），只在 Zink 启动加载。若手动设 `opaquePresent=false` 会恢复半透明（仅诊断用）。

**Q4：能不能借鉴你们的自研 Vulkan B 模块？**
- 可以学习和参考；**如需借鉴、引用、复制、改写或再分发，请保留署名「StarCore Engine / ARFCON」、注明来源 https://github.com/ARFCON/StarCore-Engine 并遵守 MIT**；详见 [VULKAN-ATTRIBUTION.md](VULKAN-ATTRIBUTION.md)。

**Q5：Java/组件要自己装吗？**
- Java 17+ 自备；FR / Hypernova / VramOptimizer 为可选组件，默认不勾选、不随包分发，仅在组件工坊手动下载或本地 zip 导入。

**Q6：为什么不用 `starsector.exe` 或旧 `Miko_Rouge.bat`？**
- 它们不会加载星核自建的 agent、`--add-opens`、内存参数与转换后的 live JAR；请通过 `GalaxyKernelCore.exe` 或 `GalaxyKernelLauncher.exe` 启动。
