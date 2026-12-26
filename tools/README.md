# 开发辅助工具

本目录仅保留两项可选开发辅助源码（不参与游戏运行时加载，构建也不依赖它们）：

- `AsmRelocate.java`：将 ASM 类重定位到 shaded 包路径的辅助工具（用于历史/替换升级 ASM 时的离线处理）。
- `JfrHotspots.java`：读取 JFR 采样并打印热点方法的诊断工具（需 JDK 17+，`--add-modules jdk.jfr`）。

历史使用说明见公开归档中的 `docs/archive/`。
