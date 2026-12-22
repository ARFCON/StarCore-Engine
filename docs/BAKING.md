# 组件工坊与组件后端（0.70.0 现状 · 0.60/0.62 历史基线）

> Stale: 2026-12-23 已复核 ｜ 状态：0.70.0 两件套发布版（0.63 开发线特性归入 0.70.0；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署；启动验证由用户最后自做，我方未实机启动）｜ 最终大小/SHA256 以发布页与 `SHA256SUMS.txt` 为准 ｜ 相关：[DESIGN-0.63.md](DESIGN-0.63.md)、[0.63-LICENSE-INVENTORY.md](0.63-LICENSE-INVENTORY.md)、[UNFINISHED-0.70.md](UNFINISHED-0.70.md)、[DESIGN-0.62-UPLINK.md](DESIGN-0.62-UPLINK.md)、[UNFINISHED-0.62.md](UNFINISHED-0.62.md)、[COMPLIANCE.md](COMPLIANCE.md)、[LIMITATIONS.md](LIMITATIONS.md)、[MOD-PACKAGING.md](MOD-PACKAGING.md)
> 单一源入口：[INDEX.md](../INDEX.md)

## 0.70.0 现状（0.63 开发线归入；两件套发布版）

### 0.70.0.1 术语校正与「一键烘焙」真相

- **0.62「一键烘焙」= 组件安装/校验 + 5 文件快照**（`mods/enabled_mods.json`、`Miko_Simple.txt`、`Miko_Lite.txt`、`vmparams`、`fr.vmparams`），**0 行纹理编码**；真实 DDS/BC7 由外部 GUI `DDSCreator.exe` 手工 `ProcessMods` 生成，不是星核内置或自动化（`core/Baking/VramOptimizerBridge.cs` 标注 `IsBuiltIn=false`、`SupportsAutomatedBake=false`）。
- **F10 按源码修正（历史）**：旧稿「`BuildBakeSteps` 后台直读 UI 复选框」不成立；`StartBake()` 在 UI 线程先 `CaptureBakeRequest()`，`BakeJob`/`BuildBakeSteps(job, request)` 只消费已捕获的 `BakeRequest`。

### 0.70.0.2 W3 免烘焙设计结论（仅设计，未实现/未验证）

- **主方案 R1「零烘焙默认路径 + 持久资源包/索引缓存」**：默认启动不要求「一键烘焙」、不运行 `DDSCreator.exe`；首启正常读取并后台建立持久资源包（类似 FR Resource Cache 的 pack+index），后续启动少开小文件；复用 Hypernova 的 fileIndex/Janino 缓存/法线图缓存/运行期预取；SSO 纹理转换缓存/后台 BC 压缩仅候选；JDK25 AppCDS/AOT 延后、不进默认路径。
- **BC7 可选、默认关**：不默认安装/运行 `DDSCreator`；可选后台 BC7 默认关闭；旧 `mods/DDSCache` 作为 legacy 只读保留，不擅自删除/改写。
- **G0 先导实测前不承诺收益**：所有收益数字为第三方自述/他人基准，我方 0 次复跑；PASS 判据/耗时预算均为未验证默认值（0 项实测）；必须先跑 G0（独立副本、JDK25 + FR 1.0.10 + FRRC 0.6.1）检查 hook 成功、`resources.pack` 非 0/index/order、冷/热启动耗时；若 pack 仍 0B 或耗时无改善，R1 不得作为已承诺卖点。**G0/B00–B07 全部未跑**。
- **归口**：W3 仅设计/体验/验收；R1 实现与测量未开始。

### 0.70.0.3 当前实现状态（2026-12-23 实据）

- **W2 去 Mikohime + 自有 JDK25 启动参数**：Mikohime 已从组件目录/启动器/UI/脚本/配置/bundled 移除；当前 `bundled/manifest.json` 无 mikohime；`bundled/mikohime.zip`、`Mikohime-SOURCE-NOTE.txt` 不在包内；Miko_Simple/Miko_Lite 不再改写；新增 `shared/Jdk25LaunchProfile.cs`（`jdk25-v1`：G1、`-Xss4m`、MemoryAdvisor 堆、UseCompactObjectHeaders、UseStringDeduplication、ReservedCodeCacheSize=256m、反射阈值、14 条 `--add-opens`、`--enable-native-access`、`-Djdk.xml.maxElementDepth=300`、`-Dhypernova.frameProbe=false`；移除 HotCodeHeap/`--enable-final-field-mutation`/`--enable-preview`/ZGenerational/BytecodeVerification* 等）。本地 csc/ProfileHarness/真实 Zulu 25 参数接受/launcher 安全模式 CLI+config/vmparams 回退通过；未跑完整游戏/安装器端到端/GUI 实点（**启动验证由用户最后自做，我方未实机启动**）。
- **W3 两件套组件打包（final.zip 内嵌 bundled/ 15 文件；JDK25 在线下载；已完成）**：FR **v1.0.10** + FR Resource Cache **v0.6.1**（`fr.zip` 918,343 B，SHA256 `8fb190d6c97e1a64d34ea2be2ac8f5419adc84f7aca38916b97e99b6cd373b39`；9 文件，含 2 个标注非上游的旧兼容文件）、Hypernova **1.9.11**（`hypernova.zip` 11,623,943 B，SHA256 `1512fa2f6b429e47a034461c527f45a59871fe3187e425dbf86ab53eae8a583b`；73 文件）、VramOptimizer **v1.0.51**、JDK25 **25.0.5.1**（本地/离线输入；公开 final.zip 不内嵌，首次安装在线下载）；`manifest.json` 5 条目（fr/frResourceCache/hypernova/vramoptimizer/jdk25，SHA256 `4eecffc7c0cc72750997a5709944d746ab54d2c95238493a3fedbb44407ac7ba`）；`NOTICE.txt` 更新；`LICENSES/` 10 文件；Mikohime 无残留。上游三资产按 GitHub Release API digest 校验 3/3；独立离线校验 78/78 PASS；两脚本 Parser PS5.1/PS7 0 error；**公开 final.zip 内嵌 bundled/ 15 文件（fr.zip/hypernova.zip/vramoptimizer.zip + manifest.json 5 条目 + NOTICE.txt + LICENSES/ 10），不含 jdk25.zip，不再生成 bundled.7z**；mod.zip 14 条目；`New-ReleasePackage.ps1` dry-run **99/99 PASS**（dry-run final.zip 98 条目/66,464,189 B 仅参考，非最终包尺寸/哈希；本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署）。**在线 JDK25 离线夹具**：Plan `ensure-jdk=online(2 URL)` + 3 组件；Apply（`file://` 原始 zulu zip，SHA `01C1C4CF…20845E`，`-SkipJarPatch`）EXIT=0 actions=15，`jdk-25/java.exe` 25.0.5.1、`fr.jar`/`fr.exe`/`FR_SS.ico`/`fr.noterminal.bat`、Hypernova/VramOptimizer markers 落地、`jdk-28+13` 已迁移；修复 Verify FR 附加文件白名单与 BundledArchiveService 内嵌组件短路；C# 新 `GalaxyKernelCore.exe` SHA256 `2324fa2831491072d956bb1c87343e432c7a448e475ffb845f5636d9b331f17d`（以最终构建为准）；**真实整包 HTTPS 在线下载未跑**（仅 Azul HEAD 200/230,212,748B、Adoptium 302→GitHub 与 file:// 夹具）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）。**FRRC 0.6.1 与 FR 1.0.10/JDK25 运行时兼容、FRRC agent 行顺序（要求位于 `-javaagent:fr.jar` 之前）、`resources.pack` 0B 根因均未验证**。
- **W2 CT 0.9.5（近全量源码并入）**：上游源码编译 92/93（236 class）+ 1 adapter 覆盖（`CombatWorkerPool`）= 93/93 覆盖；CFR/Vine 回退 0/93；Vineflower 1.11.1 接手 46 个文件（24 个人工小修正）；mod 4/4→8 class；仅 shaded ASM 9.9.1（143 类）保留二进制（BSD-3）；unshaded ASM 9.11.1 78 类；最终 最新 Zulu25 B7 构建 agent jar 1,648,521 B SHA256 `65e690616878390ecc20551b59af7b5ba52d071d0fc36d11e2aab270eb3ddb53`、mod jar 25,265 B SHA256 `8a036f8add9c158327b99486b805c86401b1c52ca09783fc3d9f9a345f1e8f8c`；MIT 更新至 0.9.5、ASM 双声明入 jar；最新 Zulu25 全量构建 EXIT=0、TESTS 224/0、CT smoke 11/11/31/0/0（20 安全类，非完整游戏）；JDK17 本轮未单独复跑；**未跑 live/完整游戏/性能 A/B；用户报告 18/7/16/32、19 skipped、0.98.5a 16/16 未复跑**。
- **W4 探针/合批**：诊断指标默认关、5 个 CT 退役键删除（仅注释）、`safeMode=false`/`--safe-mode` 13 项、`hotspotProbe` 行为/诊断拆分、`frameBatch=false` 真关；本地 harness/csc/测试通过；未实机 A/B。
- **W6/W7**：C4 适配接口已补全（55/55 在最新 224/0 内；T5 6/6、T6 5/5、T7 4/4、T8 5/5、T9 1/1 离线）；C1–C3 已实现（离线夹具 359/359（PS5.1+pwsh7 各 359/0，合计 718/0；墙钟 95.21s，维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；Full5 结果））；B2–B7 已完成；6 模块；26 条清理/迁移规则；`-Strict`/`--strict`、FirstRun 同步闭环、退出码 21/22/12、stale txn 恢复、`-AfterSelfUpdate` 自更新联动、在线 JDK `file://` 夹具；用户配置/参数保留；agent 顺序统一；未实机、真实安装器/真实网络/GUI/TTY 未测；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120））；W7 全面优化推迟到 0.70.0 之后。
- **未实施/未验证**：W3 R1/BC7 代码未实现、G0/B00–B07 未跑、收益不承诺；组件运行时兼容未实机；完整游戏/安装器/卸载/自更新/92 Mod/旧存档/性能 A/B 未跑；**真实整包 HTTPS 在线 JDK 下载未跑**；0.70.0 两件套发布版（本地发布目录与 GitHub Releases v0.70.0（tag v0.70.0）资产/SHA 以发布页与 `SHA256SUMS.txt` 为准；本地 live 保持 0.62.0 未部署）；两件套后全量快速验证 EXIT=0（PS5.1 359/0 + pwsh7 359/0 = 718/0，totalWall 107.88s，run 20261223-015120）；夹具 Apply EXIT=0 actions=15（jdk-25 25.0.5.1、FR/Hypernova/VramOptimizer 落地、jdk-28+13 迁移）；dry-run 99/99 PASS、dry-run final.zip 98 条目/66,464,189 B 仅参考，非正式包尺寸/哈希。

本页覆盖：组件元数据/下载/版本判定；控制台组件工坊（`core/UI/ConsoleShell.Bake.cs`）；内置预置组件包（`bundled/`）；选择式卸载（`core/UI/ConsoleShell.Uninstall.cs`）；VramOptimizer 真实入口；以及验证/未证边界。

## 1. 组件与来源（0.60/0.62 历史基线；0.70.0 现状见 §0.70.0）

| 组件 | 下载源/资产匹配 | 版本检测 | 安装入口（在线 / 内置） | 备注 |
|---|---|---|---|---|
| FR / Fast Rendering | GitHub `Halke1986/starsector-render`，`.zip` | `starsector-core/fr.version.txt` | `ComponentManager.InstallFr`（`:186-191`）/ `InstallBundledFr`（`:193-199`），共用 `InstallFrZip`（`:201-211`） | 复制 `fr.jar` 所在目录到 `starsector-core`；`EnsureAgent` 遍历全部 `Miko_*.txt` 写 `-javaagent:fr.jar`、`-javaagent:fr-resource-cache-agent.jar`（0.60 修复，`ComponentManager.cs`） |
| Hypernova Infinite Engine | GitHub `f25h-233/Hypernova-Infinite-Engine`，`.zip` | `mods/hypernova_infinite_engine/mod_info.json` | `InstallHypernova`（`:213-218`）/ `InstallBundledHypernova`（`:220-226`），共用 `InstallHypernovaZip`（`:228-242`） | 旧目录改名为 `.bak-galaxykernel-<stamp>`；写 agent 行（全部 `Miko_*.txt`）并启用 `hypernova_infinite_engine` |
| Miko / Mikohime | GitHub `GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator`，`Windows.zip` | `mikohime/galaxy-kernel-component-version.txt`；否则 `Miko_Info.txt`/`mikohime` 目录回退“已安装” | `InstallMiko`（`:244-249`）/ `InstallBundledMiko`（`:251-257`），共用 `InstallMikoZip`（`:259-272`） | 复制 `mikohime.properties`/`miko_jxp.properties`/`.rouge_owo`/windows DLL；写标记；调用 `EnsureJdk28`；**不生成 Miko 启动参数** |
| VramOptimizer | GitHub `DeCEll-1/VramOptimizer`，`win-x64-sc.zip` | `mods/VramOptimizer/galaxy-kernel-component-version.txt`；否则 `mod_info.json` | `InstallVram`（`:87-92`）/ `InstallBundledVram`（`:94-100`），共用 `InstallVramZip`（`:102-116`） | 旧目录改名为 `.bak`；启用 `VramOptimizer`；**不调用 DDSCreator** |
| JDK 28 | Adoptium API `latest/28/ga` 先、`ea` 后 | 仅 `<GameRoot>/jdk-28+13/bin/java.exe` 存在性；下载解压后用 `VerifyJava28`（java -version 校验 28） | `EnsureJdk28`（`:293-330`）：先下载、解压、校 java 版本，旧 JDK 改名 `.bak-galaxykernel-<stamp>`，移动失败恢复旧目录，finally 清理 zip/extract | 下载仍无独立离线哈希/签名校验；**不在 bundled 包内** |

- **镜像与传输**：`DownloadFast` 仅对含 `github.com` 的 URL 先尝试 4 个镜像再直连，1 MiB 测速选最快；Adoptium 直链不走镜像（`ComponentManager.cs:126-184`）。所有下载走 `TlsBootstrap`（TLS1.2、运行时保护 TLS1.3、禁用不安全协议、超时/重试/重定向、`.part`、Content-Length 校验、可读错误；不绕过证书校验）。
- **内置标记**：`InstallBundled*` 在包内 zip 不存在时返回 `false`；存在时写入标记 `bundled`（Miko/Vram）或沿用 zip 内版本文件。`Install*Zip` 的临时目录在 `<GameRoot>/{fr,hypernova,mikohime,vramoptimizer,jdk28}-extract`，正常路径末尾 `Cleanup`（`ComponentManager.cs:430-434`），异常会残留临时目录/在线 zip。`EnsureAgent` 现遍历全部 `Miko_*.txt`（`MikoArgFiles`，`:388-429`）；`EnsureEnabledMod` 改用 `EnabledModsStore.Load/Save` JSON 解析（`:431-440`）；控制台安装/卸载/烘焙已接入 `OperationLock`（`Actions.cs:46`、`Uninstall.cs:62`、`Bake.cs:38`）。

## 2. 控制台组件工坊（`core/UI/ConsoleShell.Bake.cs`）

- **入口**：组件页（高级）勾选 FR/Hypernova/Miko+Vram 与 `autoLatestBox`（标签「内置预置包优先，随后检查官方最新版（GitHub API，自动选择最快镜像）」，默认勾选；`ConsoleShell.Settings.cs:45-60`）。「下载并安装选中组件」与「开始烘焙（只安装，不启动）」调用同一 `InstallComponents → StartBake`（`Settings.cs:54-55,129`）；质量档下拉映射 `BakeProfile.Safe/Balanced/Extreme`（`Bake.cs:33`）。
- **前置**：`StartBake` 先查 `GameRunning()`（只查 java/javaw 窗口标题含 `Starsector` 的启发式，`Settings.cs:106-116`；覆盖所有后台动作仍不足）；至少勾选一个组件；状态/进度真实写入 `BakeJobRunner`（`Bake.cs:28-48`）。
- **内置优先 + 官方最新**（`Bake.cs:85-212`）：每个步骤先 `if (Installed* == null && InstallBundled*(paths))` 安装内置包（仅缺失时）；若 `autoLatestBox.Checked`，再调用对应 `TryUpdate*`：GitHub `Latest` 取最新 tag，`Installed == null || IsNewer(installed, latest)` 时下载并安装官方包；**官方/网络异常时**：若组件仍未安装则抛出，否则记录「官方最新 X 获取失败，保留内置/现有版本」并继续保留内置/现有版本。Miko 步骤在安装前若 `JavaExe` 缺失会先调用 `EnsureJdk28`（`Bake.cs:154`）；Vram 步骤只安装/校验，不自动运行 DDSCreator（`:182-192`）。
- **失败/取消回滚**：外层 `BackupStore` 快照 `mods/enabled_mods.json`、`Miko_Simple.txt`、`Miko_Lite.txt`、`vmparams`、`fr.vmparams`（`Bake.cs:60-66`）；步骤失败/取消时 `snapshot.Restore()` 并 Warn「组件二进制文件未自动回滚（使用组件自身备份或重新安装）」（`:41-45`）。组件文件的旧目录 `.bak-galaxykernel-<stamp>`/单文件 `.bak` 仅作为手动恢复线索，不自动回滚。
- **取消/重试/并发**：取消只在步骤边界/显式检查点生效（`Bake.cs:148-152,232-236`；活动网络下载无中断）；「重试上次烘焙」实际按当前勾选重跑（`:24`）；**F10 已按当前源码修正**：`StartBake()`（UI 线程，`:31-33`）先 `CaptureBakeRequest()`（`ConsoleShell.BakeDialog.cs:24-31`）读取复选框/档位，`BakeJob`（`:41`）与后台 `BuildBakeSteps(job, request)`（`:61,107-115`）只消费已捕获的 `BakeRequest`，不再后台直读 UI 复选框；旧稿所述「后台读复选框导致 `job.ComponentIds` 与步骤不一致」不成立（见 §0.63.0）。
- **烘焙成功判据**：`BakeJobRunner` 返回 `Succeeded`、进度 100；缺失组件错误如「FR 未安装且无内置预置包/官方源不可用」（`:92,124,189`）。**注意**：完成判定只看 `Installed* != null`（FR 不查 agent 行）；`EnsureAgent` 已覆盖全部 `Miko_*.txt`，但无任何 Miko 参数文件时不写 agent 行（步骤仍可能成功）；`Status` 当前无调用者。

## 3. 内置预置组件包（`scripts/Prepare-BundledComponents.ps1` + `bundled/`）

- 脚本生成（只读审计 `scripts/Prepare-BundledComponents.ps1:1-44`）：输入 `-GameRoot`（必填）、`-OutDir`（默认工程根）；输出 `<OutDir>/bundled/`，含 `fr.zip`（从 `starsector-core/fr*` 与 `FR_SS.ico` 打包）、`hypernova.zip`（`mods/hypernova_infinite_engine`）、`vramoptimizer.zip`（`mods/VramOptimizer`）、`mikohime.zip`（`mikohime`）、`manifest.json`（`format=1`，记录 FR 版本与四个归档名）、`NOTICE.txt`、`LICENSES/`。
- 消费路径：`ComponentManager` 固定读 `<PackageRoot>/bundled/{fr,hypernova,mikohime,vramoptimizer}.zip`（`ComponentManager.cs:96,195,222,253`）；UI 的 `InstallBundled*` 只在组件缺失时调用。维护者 称交付包为 `package/bundled/`；（0.60 审计时工程根未发现 `bundled/`；2026-12-22 当前工程已有 `bundled/`：`jdk25.zip`、`fr.zip`、`hypernova.zip`、`vramoptimizer.zip`，无 `mikohime.zip`；见 §0.63.2）0.62.0 独立 `bundled.7z` 已在 `build/release-pkg` 生成（发布记录），真实 0.61.5 bundled.7z 已在 harness 验证解压 5 zip→装完删包。
- **许可与合规（重要）**：脚本 `NOTICE.txt` 标注 FR=Unlicense、Hypernova=Apache-2.0、VramOptimizer=MIT，**Mikohime 的 GitHub API license=`NOASSERTION`（未声明）**，并写明“review before public redistribution”（`:31-42`）；`LICENSES/` 复制 VramOptimizer `LICENSE`、FR `fr.readme.txt`、Hypernova `README-install.txt`，并尝试在线抓取 Hypernova `LICENSE`（**失败静默忽略**，`:24-28`），不含 Mikohime 许可证文件。**公开再分发前必须复核许可并取得/确认授权；未确认前不得公开分发含 `mikohime.zip` 的预置包**，详见 [COMPLIANCE.md](COMPLIANCE.md)。
- **验证现状**：0.62.0 已打包 `bundled.7z`（大小/SHA256 以发布报告为准）；`BundledArchiveService` harness 用真实 0.61.5 bundled.7z 识别/解压 5 个 zip 到 `bundled/`、IsFullyInstalled=False→True、成功后删包、HARNESS_FAIL=0（维护者 实测）。0.60 隔离验收 本地验证记录（12:24）22/22 PASS（历史，本审计未复跑/未实机）；未实机游戏内验证。

## 4. 选择式卸载 / 清理（`core/UI/ConsoleShell.Uninstall.cs` + `scripts/Uninstall-GalaxyKernel.ps1`）

- **对话框**：总览页「一键卸载」（选择性卸载对话框）（`ConsoleShell.Settings.cs:58` → `ConsoleShell.Uninstall.cs:12-53`）；先 `GameRunning()` 检查（启发式），勾选项：星核引擎本体（默认勾选）、恢复游戏 JAR（默认勾选）、删除星核生成的 `Miko_Simple.txt`/`Miko_Rouge.bat`（默认勾选）、FR、Hypernova、Mikohime+JDK28、VramOptimizer（默认不勾）；至少一项；提示「不删除 saves 和 starcore-data 备份」「勾选 Mikohime/JDK28 会删除 mikohime 与 jdk-28+13，保留星核时需重新安装 Java」。
- **脚本开关**（`scripts/Uninstall-GalaxyKernel.ps1:1-139`）：`-RemoveEngine`、`-RestoreJar`、`-RemoveGeneratedMiko`、`-RemoveFr`、`-RemoveHypernova`、`-RemoveMiko`、`-RemoveVram`、`-DryRun`；旧开关 `-RemoveModFolder` 映射为 `-RemoveEngine`；无任何组件开关且无 `-RestoreJar` 时默认 `-RemoveEngine`。UI 调用超时 120s（`ConsoleShell.Uninstall.cs:74-85`）。
- **行为**：`-RemoveEngine` 移除 `galaxy-kernel-agent.jar`/`combat-turbo-agent.jar` agent 行、从 `enabled_mods.json` 移除 `galaxy_kernel`、删除 `mods/galaxy-kernel`、`GalaxyKernelCore.exe`/`GalaxyKernelLauncher*.exe` 及 `.new`、`galaxy-kernel-game-root.txt`、`galaxy-launcher.log`；`-RemoveFr` 移除 FR 文件/`fr-resource-cache` 与其 agent 行；`-RemoveHypernova`/`-RemoveVram` 移除目录、启用项与 agent 行；`-RemoveMiko` 删除 `mikohime` 与 `jdk-28+13`；`-RestoreJar` 调用 converter restore；`-RemoveGeneratedMiko` 只删除带生成标记的 `Miko_Simple.txt`（首行含 `Galaxy Kernel generated`）与 `Miko_Rouge.bat`（含 `Galaxy Kernel Launcher`），用户自备文件输出 `SKIP_USER_MIKO` 保留；`DryRun` 只打印 `WOULD_*`/`DRY_RUN_DONE`。`saves`/`starcore-data` 不在脚本引用内（保留）。
- **回滚/备份边界**：agent 行修改前写 `.bak-galaxykernel-<stamp>`；`enabled_mods.json` 修改前写 `.bak-galaxykernel-<stamp>`（`Uninstall:64-98`）；**组件目录/文件删除无备份、无自动回滚**；脚本仅在 `-RestoreJar` 时锁检查 JAR（`:48`），不做进程检测（仅 UI 的窗口标题启发式）；非 JAR 文件被占用/权限失败会中途停止；不勾选 `-RestoreJar` 时 live JAR 保持已 patch；`-RemoveEngine` 不删除 `galaxy-kernel-launcher-update.log`。
- **验证现状**：0.62.0 已打包 `bundled.7z`（大小/SHA256 以发布报告为准）；`BundledArchiveService` harness 用真实 0.61.5 bundled.7z 识别/解压 5 个 zip 到 `bundled/`、IsFullyInstalled=False→True、成功后删包、HARNESS_FAIL=0（维护者 实测）。0.60 隔离验收 本地验证记录（12:24）22/22 PASS（历史，本审计未复跑/未实机）；未实机游戏内验证。

## 5. VramOptimizer 真实入口审计结论

- 真实入口：`<GameRoot>/mods/VramOptimizer/bin/DDSCreator.exe`；已安装 README 指示在 `mods/VramOptimizer/bin/` 运行 `DDSCreator.exe` 并在交互菜单选择 `ProcessMods`；README 仅声明依赖 `CommandLineParser`，**未发现公开无头/批量 CLI 契约**。
- 控制台「打开 VramOptimizer 烘焙工具」以 `UseShellExecute=false` 启动外部 GUI（`ConsoleShell.Actions.cs:144-154`）；「开始烘焙」只安装/校验，不调用 `DDSCreator.exe`。`core/Baking/VramOptimizerBridge.cs` 仍标注 `ExternalInteractiveGui`、`IsBuiltIn=false`、`SupportsAutomatedBake=false`；不伪称内置或自动化 DDS 烘焙。

## 6. 烘焙后端文件（`core/Baking/`，沿用 0.50 后端，8 文件）

| 文件 | 职责 |
|---|---|
| `ComponentSpec.cs` / `ComponentCatalog.cs` | （0.62 历史为 5 组件：FR/Hypernova/Miko/JDK/Vram；0.70.0 为 FR（含 FRRC）/Hypernova/VramOptimizer/JDK25）组件元数据、版本探测/就绪判定、镜像候选、`IsNewerVersion`；目录元数据与当前 `ComponentManager` 的路径/标记语义对齐（只读，无网络/写盘） |
| `BakeProfile.cs` | `Safe/Balanced/Extreme` ↔ `safe/aggressive/all`（UI 默认 `Extreme`/`all`） |
| `VramOptimizerBridge.cs` | 外部 GUI 定位/启动描述与审计结论（`IsBuiltIn=false`、`SupportsAutomatedBake=false`） |
| `BakeEvents.cs` / `BakeJob.cs` / `BakeStep.cs` / `BakeJobRunner.cs` | 阶段/状态/事件、进度单调与取消标志、步骤重试/权重、失败或取消时逆序回滚已完成步骤；纯逻辑无 I/O |

- 0.50 Round1/2 历史验证：临时 csc 编译 `core/Baking` 8 文件 0 错 0 警；夹具 127 项 + `BakeJobRunner` 拆分后 25 项回归通过（历史记录；0.60 未重跑）。

## 7. 验证与未证（0.60）

- 已核对：`dist/GalaxyKernelCore.exe`、`GalaxyKernelLauncher*.exe`、`galaxy-converter.jar`、`mod/galaxy-kernel/*.jar` 在 12:18 更新（构建产物存在，本审计未运行/未实机）。
- 已测（仅 维护者 报告/临时夹具，本审计未复跑）：4 个组件内置安装全 True；启动器文件锁释放后 helper 自动替换成功；选择性卸载保留 galaxy agent/enabled；整体卸载恢复 JAR 哈希并删除对应文件。
- 验收脚本/报告：维护者本地验证入口（本地开发脚本，不随公开发布包/公开仓库携带；`tools/acceptance/`）于 12:22–12:23 拆分（`AcceptanceCommon.ps1`、`Run-InstallerLauncherAcceptance.ps1`、`Scenarios-Install.ps1`、`Scenarios-Maintenance.ps1`）；本地验证记录（12:24）**22 PASS / 0 FAIL**（原 16 项 + G1 Miko 回退、H1 staged replace、U1–U3 选择式卸载、J1 内置组件）；执行前快照 package 到 `%TEMP%`、真实游戏目录只读（维护者 落盘，本审计未复跑、未实机）。
- 未证：真实游戏目录/真实游戏进程下的烘焙、内置包、自动替换、卸载（保存/Mod/旧存档、GL/线程）；`bundled/` 实际生成内容与 `LICENSES/` 完整性；公开再分发许可（尤其 Mikohime）；真实 92 Mod/旧存档/性能验收（见 [TESTING.md](TESTING.md)、0.60 指标口径（历史记录））；`core/Baking` 编译/夹具未在 0.60 重跑。
