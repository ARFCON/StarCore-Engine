# 星核引擎 0.50 烘焙与组件后端（Phase 0/1）

> Stale: 2026-12-19 已复核 ｜ 更新时间：2026-12-19 ｜ 命名空间：`GalaxyKernelCore.Baking`
>
> 写集：`core/Baking/**`、`docs/BAKING.md`；未改 UI、`core/GalaxyKernelCore.cs`、`core/ComponentManager.cs`、`dist`、`public`、`StarCore-Engine`，未构建/部署/发布，编译与夹具仅在临时目录验证。

## 1. 审计范围与结论

只读审计来源：`core/ComponentManager.cs`、`core/ComponentTab.cs`、`core/GalaxyKernelCore.cs`、`core/GameConfig.cs`、`core/PathOptions.cs`、`scripts/Install-GalaxyKernel.ps1`、`docs/ARCHITECTURE-V2.md`、`docs/IMPLEMENTATION-INDEX.md`，以及已安装游戏目录中 `mods/VramOptimizer` 的 `README.md` / `mod_info.json` 与 FR、Hypernova、Miko、JDK 28 的版本标记。

| 组件 | 下载源 / 资产匹配 | 版本检测（现状） | 安装/入口（现状） | `ComponentManager` 依赖 |
|---|---|---|---|---|
| FR / Fast Rendering | GitHub `Halke1986/starsector-render`，资产匹配 `.zip` | `starsector-core/fr.version.txt`（trim） | 解压 zip，复制 `fr.jar` 所在目录到 `starsector-core`；向 `Miko_Simple.txt` 写 `-javaagent:fr.jar`、`-javaagent:fr-resource-cache-agent.jar`；就绪判定含 `Miko_Simple.txt` 含 `fr.jar` | `Latest`、`InstallFr`、`InstalledFr`、`Status`；UI：`ComponentTab.CheckUpdates/InstallComponents` |
| Hypernova Infinite Engine | GitHub `f25h-233/Hypernova-Infinite-Engine`，`.zip` | `mods/hypernova_infinite_engine/mod_info.json` 的 major/minor/patch | 复制 mod 目录（旧目录改名备份），写 agent 行 `-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar`（插到 fr 行之前），启用 `hypernova_infinite_engine` | `Latest`、`InstallHypernova`、`InstalledHypernova`、`EnsureAgent`、`EnsureEnabledMod` |
| Miko / Mikohime | GitHub `GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator`，资产匹配 `Windows.zip` | `mikohime/galaxy-kernel-component-version.txt`；否则存在 `Miko_Info.txt` 或 `mikohime` 目录即返回“已安装” | 复制 `mikohime.properties`、`miko_jxp.properties`、`.rouge_owo`、windows DLL，并触发 `EnsureJdk28` | `Latest`、`InstallMiko`、`InstalledMiko`、`EnsureJdk28`、`Status` |
| VramOptimizer | GitHub `DeCEll-1/VramOptimizer`，资产匹配 `win-x64-sc.zip` | `mods/VramOptimizer/galaxy-kernel-component-version.txt`；否则 `mod_info.json` 的 version；就绪判定含 `bin/DDSCreator.exe` | 解压并复制到 `mods/VramOptimizer`（旧目录改名备份），启用 `VramOptimizer`；**不调用 DDSCreator** | `Latest`、`InstallVram`、`InstalledVram`、`Status`；UI：`ComponentTab.OpenBakeTool` 仅启动 GUI |
| JDK 28（Adoptium） | Adoptium API `/v3/binary/latest/28/{ga,ea}/windows/x64/jdk/hotspot/normal/eclipse`（GA 先、EA 后） | 仅判断 `jdk-28+13/bin/java.exe` 是否存在（未解析 `java -version`） | 解压，定位 `bin/java.exe`，把 JDK 根移动到 `jdk-28+13`；清理 zip/解压目录 | `EnsureJdk28`；`GalaxyKernelCore.InstallJava28` 内有重复实现（现在也走 `TlsBootstrap.DownloadFile`） |

补充审计结论：

- **镜像逻辑**：`ComponentManager.DownloadFast` 仅在 URL 含 `github.com` 时依次尝试 4 个镜像（`gh-proxy.com`、`gh.moeyy.xyz`、`ghfast.top`、`ghproxy.net`），再直连；每个候选做 1 MiB 范围测速，选最快；最快源失败回退直连。Adoptium 直链不套镜像。`ComponentCatalog.BuildDownloadCandidates` 保留同一顺序/规则。
- **下载传输**：统一走 `core/TlsBootstrap.cs`（TLS 1.2、按运行时保护 TLS 1.3、禁用不安全协议、Expect100Continue=false、超时/重试/重定向、`.part` 原子替换、中文可读错误；不绕过证书校验）。
- **现有 `ComponentManager` 依赖**：静态工具类，直接读 `PathOptions`（`GameRoot`/`PackageRoot`/`JavaHome`/`JavaExe`/`Installer`）并写游戏根临时 zip、`mods`、`Miko_Simple.txt`、`enabled_mods.json`；`ComponentTab` 调用 `Latest/Installed*/Install*/Status/IsNewer/EnsureJdk28` 并接收 `Progress` 回调；`GalaxyKernelCore` 调用 `ComponentManager.Progress`，并保留独立的 `InstallJava28`。Baking 后端不反向依赖 UI 或 `ComponentManager`。

## 2. VramOptimizer 真实入口审计结论

- 真实入口：`<GameRoot>/mods/VramOptimizer/bin/DDSCreator.exe`（Linux 对应二进制），安装后位于 `mods/VramOptimizer`。
- 已安装 `mods/VramOptimizer/README.md` 的安装步骤明确为：进入 `mods/VramOptimizer/bin/`，运行 `DDSCreator.exe`，**在交互式菜单中检查/编辑启用的 mod，再选择 ProcessMods 生成 DDS 贴图**；README 仅声明依赖 `CommandLineParser`，**未发现公开的无头/批量 CLI 契约**（无参数表、退出码或批处理示例）。
- 现有 UI 的「打开 Vram 烘焙工具」用 `UseShellExecute=true` 启动该 GUI；「开始烘焙（只安装，不启动）」实际只安装/校验组件，不调用 `DDSCreator.exe`。
- 结论：`VramOptimizerBridge` 只做**外部交互工具**的定位与启动描述（`IsBuiltIn=false`、`SupportsAutomatedBake=false`、`RealEntryMode=ExternalInteractiveGui`），**不内置 DDS 烘焙、不伪称自动化**；后续若发现官方 CLI/无头契约，再以新证据升级桥能力。

## 3. 后端交付（纯逻辑，无 UI/网络/写盘/进程启动）

| 文件（`core/Baking/`） | 职责与约定 |
|---|---|
| `ComponentSpec.cs` | `ComponentKind`、`VersionSourceKind`、`ComponentSpec`（只读元数据：仓库/资产匹配/直链、版本探测路径、入口文件、agent token/行、启用 mod id、说明、`IsBuiltIn`、`SupportsAutomatedBake`）、`ComponentInstallState`（版本/入口/agent/就绪/摘要） |
| `ComponentCatalog.cs` | 5 个组件元数据（`All/Find`）、版本读取与就绪判定（与 `ComponentManager.Status` 语义对齐：FR=标记+agent；Hypernova=mod_info+agent jar+agent 行；Miko=标记/目录回退+JDK 可执行+目录；Vram=标记/mod_info+DDSCreator；JDK=可执行存在）、`IsNewerVersion`、镜像候选构造、直链获取；无网络/无写盘 |
| `BakeProfile.cs` | 质量档 `Safe/Balanced/Extreme`，映射现有配置 profile：`safe→safe`、`balanced→aggressive`、`extreme→all`（默认极限/推荐，对齐 UI 默认索引 2 与文档默认 `profile=all`）；支持 `Parse/FromTier/All/ToPropertyLine` |
| `VramOptimizerBridge.cs` | 真实入口常量与审计结论、`IsAvailable/LocateEntry/CreateLaunchRequest`（返回 `VramToolLaunchRequest`：FileName、WorkingDirectory、Arguments 为空、UseShellExecute=true、Mode） |
| `BakeEvents.cs` | `BakeStage`（Validate/Download/Install/Verify/ExternalTool/Rollback/Complete）、`BakeJobStatus`（Pending/Running/Succeeded/Failed/Canceled）、`BakeProgressEventArgs`（JobId/Sequence/UTC 时间/阶段/步骤/组件/消息/百分比/IsError + `ToLogLine`） |
| `BakeJob.cs` | 任务状态、组件列表、取消标志、进度单调管理、事件日志与 `ProgressChanged` 回调；线程安全（锁内改状态/追加事件，锁外派发事件）；无实际 I/O |
| `BakeStep.cs` | 注入式步骤（Name/Stage/ComponentId/Execute/Rollback/MaxAttempts/Weight≥1）与 `BakeStepContext`（Report/ReportError/Log/ThrowIfCancellationRequested） |
| `BakeJobRunner.cs` | 同步确定性执行器：步骤重试（按 `MaxAttempts`）、取消检查（步骤间与步骤内）、进度单调（完成步骤按权重累计，最终 100）、失败/取消时按**已完成步骤逆序**回滚（回滚失败记录事件不中断其余回滚）；空步骤/null 步骤失败并给出中文原因 |

## 4. 与现有实现的关系与后续接线（Lead/Phase 2）

- 现有 UI 仍使用 `ComponentManager`（本阶段未改）；Baking 后端是独立只读目录/任务内核，后续可将 `ComponentManager.Latest/Installed*/Status` 的元数据与探测逐步迁移到 `ComponentCatalog`，下载仍走 `TlsBootstrap`，安装写入走 `Infrastructure` 的 `FileTransaction`/`BackupStore`（架构 V2）。
- 已核对 `build.ps1` 第 177 行已改为 `core` 目录 `-Recurse` 收集 `*.cs`，`core/Baking/**` 会被后续构建自动纳入（本阶段未执行项目构建/部署，只在临时目录编译验证）。
- `docs/IMPLEMENTATION-INDEX.md` 已有 `bake-workbench` 行；`docs/README.md` 对新文档的登记不在本任务写集内，需由 Lead 登记本文件（`docs-maintenance --check` 在登记前会提示未登记）。

## 5. 验证与未证

已验证（临时目录，未写项目 build/dist/public/live）：

- `.NET Framework 4.0 csc`（`/warn:4`）编译 `core/Baking/*.cs` 8 个文件为临时 `Baking.dll`：0 错 0 警；与当时全量 `core/**/*.cs`（26 文件，含并行新增的 `core/UI`）一起编译为临时 winexe：0 错（`core/UI` 的 2 个未赋值字段警告非 Baking 引入）。
- 临时 C# 夹具 127 项断言通过（重构前全量）+ `BakeJobRunner.Run` 拆小重构后 25 项 Runner 回归通过：目录元数据/大小写查找/仓库与 API、镜像候选顺序与直链、版本比较、5 组件版本探测与就绪（含 FR agent、Hypernova mod_info、Vram 标记优先/mod_info 回退、Miko 目录回退/标记、JDK 可执行存在）、3 质量档映射/解析、Vram 桥真实入口/启动请求/审计结论、`BakeJobRunner` 成功/重试/失败逆序回滚/取消回滚/空步骤/null 步骤、事件序号与进度单调、回调计数。
- 临时夹具与测试目录已清理；未改动 `core/ComponentManager.cs`、`core/GalaxyKernelCore.cs` 及 UI 文件。

未证 / 待补：

- 未做真实下载/安装/回滚端到端（Phase 0/1 为纯后端，无网络与写盘调用）；未在真实游戏中执行 VramOptimizer GUI 或验证其 CLI 是否存在（结论仅基于已安装 README/mod 信息与现有代码，未见公开无头契约）。
- `core/Baking` 未运行项目正式 `build.ps1`/部署（按任务要求只用临时编译与夹具）；全量 `core/UI` 当前有 2 个 CS0649 警告待 UI 轨处理。
- 版本检测完全复刻现有字段/路径/正则：GitHub API 资产匹配仍依赖 `browser_download_url` 前 2500 字符内 `name` 的现状；未接入 JSON 解析或 release 资产校验。
- 未改 `config/`、未发布；`docs/README.md` 登记与 `build.ps1` 递归纳入待 Lead 处理。
- 未运行项目全量构建/115 项既有 Java 测试（按任务要求只做临时编译与夹具验证；本任务未触碰 Java 侧文件）。
