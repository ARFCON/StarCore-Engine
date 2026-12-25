# 0.70.1 未完成 / 验证缺口

> Stale: 2026-12-25 已复核 ｜ 状态：0.70.1 已发布 GitHub Release v0.70.1（tag v0.70.1）、本地验证/打包并已部署本机 live、本地发布区与 D 新装；上一发布版 v0.70.0（历史）。本页只列未完成/未证项，不把设计或未测写成通过。
> 单一源入口：[INDEX.md](../INDEX.md) ｜ 依据：[TESTING.md](TESTING.md)、[LIMITATIONS.md](LIMITATIONS.md)、[COMPLIANCE.md](COMPLIANCE.md)。

## 1. 未完成功能

- **W7 全面性能优化**：继续推迟到 0.70.0 之后，0.70.1 未实施 W7 P0/P1/P2 优化项。
- **W3 免烘焙**：仅设计，未实现；R1/BC7 未做，G0/B00–B07 未跑，收益不承诺。
- **组件包移除后的官方渠道安装**：Core 只保留 GitHub Releases API 官方最新版下载；真实网络下载/代理/超时/安装成功路径未端到端验证（仅保留源码与既有组件管理器逻辑）。

## 2. 未实机 / 未端到端

- 已用修复后的启动器在 D 新装实机启动到 Starsector 启动器主界面并关闭（12s，未进入存档/战斗）；完整游戏/读档验证仍由用户自行完成。
- 本地部署校验中旧版 `GalaxyKernelLauncher.exe --print-args` 被误识别为普通启动，短暂打开游戏启动器界面后自行退出；未进入存档/战斗，`saves` 无新写入、旧文件哈希未变。
- 未跑完整游戏、92 Mod、旧存档、战斗、GPU 帧时、GC、CPU 有效占用、4K、截图等价与独立副本 A/B。
- 真实安装器/卸载/自更新端到端、真实整包 HTTPS 下载、真实 TTY 交互 consent、WinForms 全页人工点击未验。
- `ButtonRowTo` 闭包越界修复仅经源码修改与编译；未在真实 UI 人工点击复现。
- 占用误判修复经离线夹具（伪造 `GalaxyKernelCore.exe` / `GalaxyKernelLauncher*.exe` 进程）与源码静态断言验证；未在真实运行的星核程序/游戏并发下实测。
- VIC 兼容修复经合成 `special_items.csv` 夹具验证；未在真实 VIC Mod 环境端到端运行。
- 旧 `Miko_Rouge.bat` 备份/改写经夹具与验收脚本验证；未在真实旧安装环境端到端执行。
- 启动器 Java 解析用真实 JRE17 与 Zulu25 做 `--print-args` 只读实测；校验关闭参数用真实游戏 JRE 17.0.10 在 D 启动到启动器主界面验证，未完整进游戏/读档。
- D 新装未安装可选 FR 组件：`galaxy-agent.log` 记录 `GENIR_BATCH kinds=ERROR java.lang.NoClassDefFoundError: com/genir/renderer/bridge/interfaces/GLCommand` 与 hypernova `FR missing; scripts cache disabled`，仍能启动到启动器界面；未在 D 验证 FR 组件安装。
- **升级旧 JAR 状态（本地部署发现，未修）**：从 0.62 等旧版 properties 状态首次升级到 0.70.1 时，`GalaxyEnv.Plan.psm1` 未识别旧状态而计划 `patch-jar`，转换器以 `backup or state already exists; run restore first` 拒绝并自动回滚（回滚把 live JAR 还原为原始并删除 `.state`）；本次回滚后第二次安装成功，live 状态现为 JSON。后续版本需让 Plan 识别旧状态并先 restore 再 patch；控制台对 0.70.1 JSON 状态的识别已在本轮修复并重新打包。

## 3. 组件与许可

- 组件不再随包分发；FR / Fast Rendering、FR Resource Cache、Hypernova、VramOptimizer 的官方最新版运行时兼容性未实机验证；VramOptimizer 的 DDS/BC7 仍需外部 `DDSCreator.exe` 手动操作。
- 0.62 已发布 `bundled.7z` 含 `mikohime.zip` 的历史许可风险（GitHub API license=`NOASSERTION`）仍未处置；旧包不重分发/不擅自下架；详见 [COMPLIANCE.md](COMPLIANCE.md)。
- 公开分发前仍需复核 Fractal Softworks 与第三方许可边界。

## 4. 历史

- 0.70.0 的验证记录与未证项保留在 [CHANGELOG.md](CHANGELOG.md) 的 0.70.0 历史小节；0.62 历史缺口见 [UNFINISHED-0.62.md](archive/UNFINISHED-0.62.md)。
