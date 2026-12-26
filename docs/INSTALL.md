# 安装、升级与卸载（0.80.1 正式版）

> Stale: 2026-12-26 已复核 ｜ 入口：[README.md](../README.md) ｜ 开关：[FLAGS.md](FLAGS.md)

## 下载与解压
- **控制台/启动器程序**：把 `StarCore-Engine-v0.80.1-final.zip` 解压到任意独立目录（例如游戏目录外）。这是程序包目录（`PackageRoot`），后续更新软件继续使用。
- **Mod 包**：`StarCore-Engine-v0.80.1-mod.zip` 顶层为 `galaxy-kernel/`，可解压到游戏 `mods/` 或由安装器安装。
- 本机需自备任意 Java 17+（JRE/JDK）；星核不捆绑、不下载、不安装 Java。

## 安装 / 升级
1. 运行解压目录的 `GalaxyKernelCore.exe`，选择包含 `starsector-core` 的游戏根。
2. 点「一键安装 / 更新」；升级会先备份并保留用户已有配置值（含 `opaquePresent`、`genirBatch` 等）。
3. 完成后点「启动游戏」或运行 `GalaxyKernelLauncher.exe`；不要直接运行 `starsector.exe`。
4. 可选组件在组件工坊手动勾选后从官方 Releases 渠道下载，或用本地 zip 导入；默认不安装。

## 卸载 / 回滚
- 卸载默认保留用户配置、存档与 starsector core 备份；`-PurgeUserConfig` 可显式清除用户配置。
- 兼容修复（`frfix` 注入、字体 DDS 清理、`Miko_Rouge.bat` 改写、VIC 修复）先备份并支持回滚。
- `starfarer_obf.jar` 的 `.bak`/`.state` 保留在 `starsector-core/`；JAR 状态不匹配时会自动重打补丁。
