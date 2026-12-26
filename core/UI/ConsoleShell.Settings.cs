using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;
using GalaxyKernelCore.Baking;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private NumericUpDown maxWorkersBox; private TextBox parallelThreadsBox; private NumericUpDown minParallelBox; private NumericUpDown marketDivisorBox;
        private CheckBox batchBox; private CheckBox marketBox; private CheckBox starBox; private CheckBox eventBox;
        private NumericUpDown fpsBox; private CheckBox vsyncBox; private NumericUpDown minMemoryBox; private NumericUpDown maxMemoryBox; private NumericUpDown refreshRateBox;
        private Label minMemoryLabel; private Label maxMemoryLabel; private Label memoryAdviceLabel; private ConsoleButton memoryUnitButton;
        private int memoryUnitIndex; private decimal memoryMinMb = 10240; private decimal memoryMaxMb = 10240;
        private static readonly string[] MemoryUnitNames = { "G", "MB", "KB" };
        private static readonly decimal[] MemoryUnitMbPer = { 1024M, 1M, 0.0009765625M };
        private CheckBox frBox; private CheckBox hypernovaBox; private CheckBox vramBox; private ConsoleSelect qualityBox;
        private TextBox javaPathBox; private Label javaStatusLabel;
        private bool uiLoaded;

        private void BuildAdvancedControls(Panel page)
        {
            SystemInfoSnapshot sysInfo = SystemInfoService.Detect();
            Label sysLabel = new Label(); sysLabel.Text = "硬件与兼容性（只读，不改系统/驱动/注册表）\r\n" + sysInfo.Summary; sysLabel.Font = ConsoleTheme.MonoSmall; sysLabel.ForeColor = sysInfo.State == "正常" ? ConsoleTheme.Success : ConsoleTheme.Warning; sysLabel.BackColor = Color.Transparent; sysLabel.AutoSize = true; sysLabel.MaximumSize = new Size(920, 0); sysLabel.Location = new Point(24, 104); page.Controls.Add(sysLabel);
            page.Resize += delegate { sysLabel.MaximumSize = new Size(Math.Max(400, page.ClientSize.Width - 80), 0); };
            int y = 166; AddTitle(page, "性能配置（写入单一源 config/galaxy-kernel.properties）", ref y);
            maxWorkersBox = AddNumber(page, "最大工作线程数 maxWorkers", 24, 4, 64, ref y);
            parallelThreadsBox = AddText(page, "并行线程 parallelThreads（auto 或数字）", "auto", ref y);
            minParallelBox = AddNumber(page, "最小并行商品数 minParallelItems", 256, 2, 100000, ref y);
            marketDivisorBox = AddNumber(page, "市场调度分片 marketDivisor", 4, 1, 16, ref y);
            batchBox = AddCheck(page, "batchCommodityParallel（跨市场批次并行）", ref y);
            marketBox = AddCheck(page, "marketCommodityParallel（Market 商品循环并行）", ref y);
            starBox = AddCheck(page, "starSystemSchedule（星系 60 槽调度）", ref y);
            eventBox = AddCheck(page, "marketEventCache（eMod 缓存）", ref y);
            AddAction(page, "应用性能配置并修复", 24, y, ApplyPerformance).Width = 220; y += 44;
            AddAction(page, "自动识别 CPU 核心并应用", 24, y, ApplyCpuAutoTune).Width = 220; y += 48;
            AddTitle(page, "Java 运行时（任意 Java 17+，JRE/JDK 均可；星核不下载、不安装）", ref y);
            javaPathBox = AddText(page, "Java 路径（留空自动探测；可填 java.exe 或 JDK/JRE 目录）", "", ref y);
            javaPathBox.Width = 470;
            javaStatusLabel = new Label(); javaStatusLabel.Font = ConsoleTheme.MonoSmall; javaStatusLabel.ForeColor = ConsoleTheme.Text; javaStatusLabel.BackColor = Color.Transparent; javaStatusLabel.AutoSize = true; javaStatusLabel.Location = new Point(24, y); page.Controls.Add(javaStatusLabel); y += 28;
            AddAction(page, "应用 Java 路径", 24, y, ApplyJavaPath).Width = 180;
            AddAction(page, "检测 Java", 214, y, RefreshJavaStatus).Width = 140; y += 44;
            AddAction(page, "检测并更换 Java…", 364, y - 44, ShowJavaManagerDialog).Width = 170;
            AddHint(page, 24, y, "Java 运行时", "自动枚举本机 Java：当前配置 → 游戏根 jre → JAVA_HOME → PATH → 注册表 → 常见安装目录；点「检测并更换 Java…」可看版本/厂商/路径并一键切换，自动模式顺序：命令行 --java → 星核配置 javaPath → 游戏根 jre\\bin\\java.exe → JAVA_HOME\\bin\\java.exe → PATH 中的 java.exe。每次启动前校验 Java 17 及以上；低于 17 会阻止启动并提示。星核不下载、不安装 Java。启动参数由星核启动器自行构建并直传，不读取 Miko_Simple.txt / Miko_Lite.txt / vmparams / fr.vmparams。"); y += 64;
            AddTitle(page, "屏幕与内存（需要重启游戏）", ref y);
            fpsBox = AddNumber(page, "游戏帧率上限 FPS", 360, 30, 1000, ref y);
            vsyncBox = AddCheck(page, "垂直同步 vsync", ref y);
            AddAction(page, "应用屏幕配置", 24, y, ApplyScreen).Width = 180; y += 46;
            memoryAdviceLabel = new Label(); memoryAdviceLabel.Font = ConsoleTheme.BodyBold; memoryAdviceLabel.ForeColor = ConsoleTheme.Warning; memoryAdviceLabel.BackColor = Color.Transparent; memoryAdviceLabel.Location = new Point(24, y); memoryAdviceLabel.AutoSize = true; page.Controls.Add(memoryAdviceLabel); y += 32;
            minMemoryBox = AddNumberWithLabel(page, "最小堆", out minMemoryLabel, 0, ref y);
            maxMemoryBox = AddNumberWithLabel(page, "最大堆", out maxMemoryLabel, 0, ref y);
            memoryUnitButton = new ConsoleButton(); memoryUnitButton.Text = "G"; memoryUnitButton.CornerRadius = 17; memoryUnitButton.Size = new Size(36, 36); memoryUnitButton.Location = new Point(maxMemoryBox.Right + 22, maxMemoryBox.Top - 6); memoryUnitButton.Font = ConsoleTheme.BodyBold; memoryUnitButton.Primary = true; memoryUnitButton.Click += delegate { CycleMemoryUnit(); }; page.Controls.Add(memoryUnitButton);
            AddAction(page, "应用内存分配", 24, y, ApplyMemory).Width = 180;
            AddAction(page, "采用推荐内存并应用", 214, y, AdoptRecommendedMemory).Width = 220; y += 44;
            AddHint(page, 24, y, "内存提示", "内存默认以 G 显示；点右侧圆形单位键在 G → MB → KB 间切换。推荐值按系统内存与可用内存动态计算：一般 8G 够用，尽量不要超过 12G（过高可能引发性能问题或其他错误）。若游戏因内存不足退出，启动器会弹窗提示调整内存。"); y += 64;
            AddTitle(page, "程序界面（只影响本控制台，不改游戏帧率）", ref y);
            refreshRateBox = AddNumber(page, "程序刷新率上限 Hz（默认显示器最高刷新率）", UiSettings.LoadRefreshRate(), 30, 500, ref y);
            AddAction(page, "应用程序刷新率", 24, y, ApplyUiRefreshRate).Width = 200; y += 44;
            AddHint(page, 24, y, "程序刷新率", "默认取显示器最高刷新率（最高 500 Hz）。同屏有其它应用全屏/最大化时自动暂停自动播放动效，程序刷新率上限保持不变；界面滑动/切出保持流畅。");
            LoadSettingsUi();
        }

        private NumericUpDown AddNumberWithLabel(Panel page, string text, out Label label, int value, ref int y)
        {
            label = new Label(); label.Text = text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.AutoSize = true; label.Location = new Point(24, y + 4); page.Controls.Add(label);
            NumericUpDown box = new NumericUpDown(); box.Location = new Point(420, y); box.Width = 170; box.Font = ConsoleTheme.MonoSmall; box.BackColor = ConsoleTheme.PanelAlt; box.ForeColor = ConsoleTheme.Text; box.BorderStyle = BorderStyle.FixedSingle; page.Controls.Add(box); y += 46; return box;
        }

        private FlowLayoutPanel bakeProgressButtons;

        private void BuildBakeControls(Panel page)
        {
            GlassPanel statusCard = new GlassPanel(); statusCard.TitleText = "COMPONENTS // 组件状态"; statusCard.Location = new Point(24, 104); statusCard.Size = new Size(980, 148); statusCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; statusCard.CornerRadius = 14; page.Controls.Add(statusCard);
            bakeLabel = new Label(); bakeLabel.Font = ConsoleTheme.MonoSmall; bakeLabel.ForeColor = ConsoleTheme.Text; bakeLabel.BackColor = Color.Transparent; bakeLabel.AutoSize = false; bakeLabel.Location = new Point(18, 42); bakeLabel.Size = new Size(940, 100); bakeLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; statusCard.Controls.Add(bakeLabel);
            int y = 270; frBox = AddCheck(page, "FR / Fast Rendering（含资源缓存；可选，默认不勾选）", ref y);
            hypernovaBox = AddCheck(page, "Hypernova Infinite Engine（mod + agent；可选，默认不勾选）", ref y);
            vramBox = AddCheck(page, "VramOptimizer（DDS 贴图优化组件；可选，默认不勾选）", ref y);
            Label ql = new Label(); ql.Text = "组件安装档位 profile"; ql.ForeColor = ConsoleTheme.Text; ql.Font = ConsoleTheme.MonoSmall; ql.BackColor = Color.Transparent; ql.Location = new Point(24, y + 4); ql.AutoSize = true; page.Controls.Add(ql);
            qualityBox = new ConsoleSelect(); qualityBox.Location = new Point(260, y); qualityBox.Width = 300; qualityBox.Font = ConsoleTheme.MonoSmall;
            qualityBox.Items.AddRange(new object[] { "安全（基础索引/快路径）", "均衡（经济调度）", "极限（全部优化，推荐）" }); qualityBox.SelectedIndex = 2; page.Controls.Add(qualityBox); y += 40;
            FlowLayoutPanel primaryRow = new FlowLayoutPanel(); primaryRow.Location = new Point(24, y); primaryRow.Size = new Size(980, 40); primaryRow.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; primaryRow.WrapContents = false; primaryRow.BackColor = Color.Transparent; page.Controls.Add(primaryRow);
            ConsoleButton check = AddAction(page, "检查官方最新版/兼容版（仅提示）", 0, 0, CheckUpdates); check.Size = new Size(250, 34); MoveToFlow(page, primaryRow, check);
            ConsoleButton install = AddAction(page, "下载并安装选中组件（官方最新版/兼容版）", 0, 0, InstallComponents); install.Primary = true; install.Size = new Size(330, 34); MoveToFlow(page, primaryRow, install);
            ConsoleButton refresh = AddAction(page, "刷新组件状态", 0, 0, RefreshComponents); refresh.Size = new Size(150, 34); MoveToFlow(page, primaryRow, refresh); y += 44;
            FlowLayoutPanel secondaryRow = new FlowLayoutPanel(); secondaryRow.Location = new Point(24, y); secondaryRow.Size = new Size(980, 40); secondaryRow.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; secondaryRow.WrapContents = false; secondaryRow.BackColor = Color.Transparent; page.Controls.Add(secondaryRow);
            ConsoleButton open = AddAction(page, "打开 VramOptimizer 工具", 0, 0, OpenBakeTool); open.Size = new Size(260, 34); MoveToFlow(page, secondaryRow, open); y += 44;
            BuildBakeProgressControls(page, ref y);
            AddHint(page, 24, y, "说明", "FR / Hypernova / VramOptimizer 均为可选组件，默认不勾选、不强制安装；星核不内置组件包，只在你手动勾选后通过 GitHub 官方渠道下载：FR / Hypernova 取最新版，VramOptimizer 按当前游戏版本选择兼容版并显示目标游戏版本；也可在组件工坊对话框里从本地 zip 导入。VramOptimizer 的 DDS 转换由其交互式 DDSCreator.exe 执行；不会自动启动游戏。");
            page.Resize += delegate { if (UiDpi.Scaling) return; int width = Math.Max(620, page.ClientSize.Width - 56); statusCard.Width = width; bakeLabel.Width = Math.Max(300, width - 36); primaryRow.Width = width; secondaryRow.Width = width; if (bakeProgressButtons != null) bakeProgressButtons.Width = width; if (bakeProgressBar != null) bakeProgressBar.Width = Math.Max(300, width - 24); };
        }

        private void LoadSettingsUi()
        {
            if (uiLoaded) return; uiLoaded = true;
            try
            {
                PerformanceValues perf = GameConfig.ReadPerformance(paths);
                maxWorkersBox.Value = Clamp(perf.MaxWorkers, 4, 64); parallelThreadsBox.Text = perf.ParallelThreads;
                minParallelBox.Value = Clamp(perf.MinParallelItems, 2, 100000); marketDivisorBox.Value = Clamp(perf.MarketDivisor, 1, 16);
                batchBox.Checked = perf.BatchCommodityParallel; marketBox.Checked = perf.MarketCommodityParallel; starBox.Checked = perf.StarSystemSchedule; eventBox.Checked = perf.MarketEventCache;
                ScreenValues screen = GameConfig.ReadScreen(paths); fpsBox.Value = Clamp(screen.Fps, 30, 1000); vsyncBox.Checked = screen.Vsync;
                MemoryValues memory = GameConfig.ReadMemory(paths); memoryMinMb = memory.MinMb; memoryMaxMb = memory.MaxMb; memoryUnitIndex = 0; ApplyMemoryUnitDisplay();
                memoryAdviceLabel.Text = MemoryAdvice.Detect().Summary;
                if (refreshRateBox != null) refreshRateBox.Value = UiSettings.Clamp(uiRefreshRate);
                if (javaPathBox != null) javaPathBox.Text = GameConfig.ReadJavaPath(paths);
                RefreshJavaStatus();
            }
            catch (Exception error) { log.Warn("读取配置失败: " + error.Message); }
        }

        private decimal MemoryUnitFactor() { return MemoryUnitMbPer[memoryUnitIndex]; }

        private void ApplyMemoryUnitDisplay()
        {
            if (minMemoryBox == null || maxMemoryBox == null) return;
            string unit = MemoryUnitNames[memoryUnitIndex];
            minMemoryLabel.Text = "最小堆 (" + unit + ")"; maxMemoryLabel.Text = "最大堆 (" + unit + ")";
            if (memoryUnitButton != null) memoryUnitButton.Text = unit;
            decimal factor = MemoryUnitFactor();
            if (memoryUnitIndex == 0) { minMemoryBox.DecimalPlaces = 1; maxMemoryBox.DecimalPlaces = 1; minMemoryBox.Increment = 0.5M; maxMemoryBox.Increment = 0.5M; minMemoryBox.Maximum = 2000000M; maxMemoryBox.Maximum = 2000000M; minMemoryBox.Minimum = 0.5M; maxMemoryBox.Minimum = 0.5M; }
            else if (memoryUnitIndex == 1) { minMemoryBox.DecimalPlaces = 0; maxMemoryBox.DecimalPlaces = 0; minMemoryBox.Increment = 512M; maxMemoryBox.Increment = 512M; minMemoryBox.Maximum = 2048000000M; maxMemoryBox.Maximum = 2048000000M; minMemoryBox.Minimum = 512M; maxMemoryBox.Minimum = 512M; }
            else { minMemoryBox.DecimalPlaces = 0; maxMemoryBox.DecimalPlaces = 0; minMemoryBox.Increment = 524288M; maxMemoryBox.Increment = 524288M; minMemoryBox.Maximum = 2097152000000M; maxMemoryBox.Maximum = 2097152000000M; minMemoryBox.Minimum = 524288M; maxMemoryBox.Minimum = 524288M; }
            minMemoryBox.Value = Math.Max(minMemoryBox.Minimum, Math.Min(minMemoryBox.Maximum, Math.Round(memoryMinMb / factor)));
            maxMemoryBox.Value = Math.Max(maxMemoryBox.Minimum, Math.Min(maxMemoryBox.Maximum, Math.Round(memoryMaxMb / factor)));
        }

        private void CycleMemoryUnit()
        {
            memoryMinMb = minMemoryBox.Value * MemoryUnitFactor(); memoryMaxMb = maxMemoryBox.Value * MemoryUnitFactor();
            memoryUnitIndex = (memoryUnitIndex + 1) % MemoryUnitNames.Length;
            ApplyMemoryUnitDisplay();
            log.Info("内存单位已切换为: " + MemoryUnitNames[memoryUnitIndex]);
        }

        private void AdoptRecommendedMemory()
        {
            MemoryAdvice advice = MemoryAdvice.Detect();
            memoryMinMb = advice.RecommendMinMb; memoryMaxMb = advice.RecommendMaxMb;
            ApplyMemoryUnitDisplay();
            log.Info("已采用推荐运行内存: " + advice.RecommendText + "（" + advice.Summary + "）");
            ApplyMemory();
        }

        private void ApplyPerformance()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再应用性能配置"); return; }
            try
            {
                PerformanceValues values = GameConfig.ReadPerformance(paths);
                values.MaxWorkers = (int)maxWorkersBox.Value; values.ParallelThreads = parallelThreadsBox.Text.Trim();
                values.MinParallelItems = (int)minParallelBox.Value; values.MarketDivisor = (int)marketDivisorBox.Value;
                values.BatchCommodityParallel = batchBox.Checked; values.MarketCommodityParallel = marketBox.Checked; values.StarSystemSchedule = starBox.Checked; values.MarketEventCache = eventBox.Checked;
                GameConfig.WritePerformance(paths, values); log.Info("性能配置已写入，开始运行安装器");
                RunBackground("应用性能配置", delegate { RunInstaller(); });
            }
            catch (Exception error) { log.Error("应用性能配置失败: " + error.Message); }
        }

        private void ApplyScreen()
        {
            try { ScreenValues values = new ScreenValues(); values.Fps = (int)fpsBox.Value; values.Vsync = vsyncBox.Checked; GameConfig.WriteScreen(paths, values); log.Info("屏幕配置已写入，请重启游戏"); }
            catch (Exception error) { log.Error("应用屏幕配置失败: " + error.Message); }
        }

        private void RefreshJavaStatus()
        {
            try
            {
                string text = javaPathBox == null ? string.Empty : javaPathBox.Text.Trim();
                string saved = GameConfig.ReadJavaPath(paths);
                JavaRuntimeResolution java = ResolveJavaCached(false);
                if (javaPathBox != null && javaPathBox.Text != saved) javaStatusLabel.Text = "当前已保存: " + (string.IsNullOrEmpty(saved) ? "(自动探测)" : saved) + "；点击「应用 Java 路径」保存";
                else if (java.Ok) javaStatusLabel.Text = "已找到 Java " + java.Major + "（" + java.Source + "）: " + java.Exe;
                else javaStatusLabel.Text = "未找到可用 Java 17+: " + java.Error;
                javaStatusLabel.ForeColor = java.Ok ? ConsoleTheme.Success : ConsoleTheme.Warning;
                foreach (string warning in java.Warnings) log.Warn(warning);
                if (java.Ok) log.Info("Java 检测: " + java.Display);
                else log.Warn("Java 检测失败: " + java.Error);
                RefreshHomeCards();
            }
            catch (Exception error) { if (javaStatusLabel != null) javaStatusLabel.Text = "Java 检测失败: " + error.Message; }
        }

        private void ApplyJavaPath()
        {
            try
            {
                string input = javaPathBox == null ? string.Empty : javaPathBox.Text.Trim();
                if (input.Length == 0)
                {
                    GameConfig.WriteJavaPath(paths, "");
                    InvalidateJavaCache();
                    log.Info("已清空 javaPath，启动时按自动顺序探测 Java 17+");
                    RefreshJavaStatus();
                    return;
                }
                JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, input, false);
                if (!java.Ok)
                {
                    log.Error("Java 路径无效: " + java.Error);
                    bool tooLow = java.Error != null && java.Error.IndexOf("版本过低", StringComparison.Ordinal) >= 0;
                    ConsoleDialog.Show(this, tooLow ? "Java 版本不兼容" : "Java 路径无效", java.Error + "\n\n请填写 java.exe 路径或 JDK/JRE 目录（需要 Java 17 及以上）。", DialogTone.Warning);
                    InvalidateJavaCache();
                    RefreshJavaStatus();
                    return;
                }
                GameConfig.WriteJavaPath(paths, java.Exe);
                InvalidateJavaCache();
                javaPathBox.Text = java.Exe;
                javaStatusLabel.Text = "已保存: " + java.Exe + "（Java " + java.Major + "）";
                javaStatusLabel.ForeColor = ConsoleTheme.Success;
                log.Info("已保存 javaPath=" + java.Exe + "（Java " + java.Major + "，" + java.VersionText + "）");
                RefreshHomeCards();
            }
            catch (Exception error) { log.Error("应用 Java 路径失败: " + error.Message); }
        }

        private void ApplyMemory()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再应用内存配置"); ConsoleDialog.Show(this, "应用内存分配", "请先退出游戏和官方启动器，再修改运行内存。", DialogTone.Warning); return; }
            try
            {
                memoryMinMb = minMemoryBox.Value * MemoryUnitFactor(); memoryMaxMb = maxMemoryBox.Value * MemoryUnitFactor();
                int minMb = (int)Math.Round(memoryMinMb); int maxMb = (int)Math.Round(memoryMaxMb);
                if (maxMb < minMb) { log.Error("最大堆不能小于最小堆"); ConsoleDialog.Show(this, "内存分配", "最大堆不能小于最小堆。", DialogTone.Warning); return; }
                if (minMb < 512) minMb = 512; if (maxMb < 512) maxMb = 512;
                if (maxMb > 2000000000 || minMb > 2000000000) { log.Error("内存数值超出程序可安全表示的整数范围"); ConsoleDialog.Show(this, "内存分配", "数值过大，超出程序可安全表示的整数范围。", DialogTone.Error); return; }
                if (maxMb > 12288)
                {
                    if (!ConsoleDialog.Confirm(this, "内存超过 12G 提示", "最大堆 " + MemoryAdvice.FormatGb(maxMb) + " GB 已超过 12G 左右。\n超过 12G 可能引发性能问题或其他错误，也会挤压系统与其他程序内存。\n\n本次不设硬上限，仅作提示；是否仍然写入？", "仍然写入", "取消", DialogTone.Warning)) return;
                }
                MemoryValues values = new MemoryValues(); values.MinMb = minMb; values.MaxMb = maxMb;
                GameConfig.WriteMemory(paths, values);
                if (maxMb > 12288) log.Warn("运行内存 " + MemoryAdvice.FormatGb(maxMb) + " GB 超过 12G（仅提示，不设硬上限），可能出现性能问题或其他错误");
                MemoryAdvice advice = MemoryAdvice.Detect();
                log.Info("内存分配已写入星核配置 galaxy-kernel.properties: memoryMinMb=" + minMb + " memoryMaxMb=" + maxMb + "（" + MemoryAdvice.FormatGb(minMb) + "–" + MemoryAdvice.FormatGb(maxMb) + " GB）；启动器通过 -Xms/-Xmx 直传（不读取 Miko_Simple.txt / vmparams），推荐 " + advice.RecommendText);
                if (memoryAdviceLabel != null) memoryAdviceLabel.Text = advice.Summary;
                RefreshUplinkReport();
            }
            catch (Exception error) { log.Error("应用内存配置失败: " + error.Message); }
        }

        private bool GameRunning()
        {
            string root = Path.GetFullPath(paths.GameRoot).TrimEnd('\\') + "\\";
            foreach (string name in new string[] { "java", "javaw", "starsector" })
            {
                foreach (Process process in Process.GetProcessesByName(name))
                {
                    try
                    {
                        string file = process.MainModule.FileName;
                        if (!string.IsNullOrEmpty(file) && file.StartsWith(root, StringComparison.OrdinalIgnoreCase)) return true;
                    } catch { }
                    try { if (process.MainWindowTitle != null && process.MainWindowTitle.IndexOf("Starsector", StringComparison.OrdinalIgnoreCase) >= 0) return true; } catch { }
                }
            }
            return false;
        }

        private void CheckUpdates()
        {
            RunBackground("检查组件更新", delegate
            {
                int failures = 0;
                failures += CheckLatestComponent("FR", "Halke1986/starsector-render", ".zip");
                failures += CheckLatestComponent("Hypernova", "f25h-233/Hypernova-Infinite-Engine", ".zip");
                string gameVersion = GameVersionReader.Read(paths.GameRoot);
                if (string.IsNullOrEmpty(gameVersion)) { failures++; log.Warn("VramOptimizer 兼容版检查失败: 无法读取当前游戏版本"); }
                else
                {
                    try
                    {
                        VramReleaseChoice choice = VramReleaseResolver.Resolve(gameVersion);
                        log.Info("VramOptimizer 兼容版: " + choice.Tag + "（当前游戏 " + gameVersion + "，目标 " + choice.GameVersion + "）");
                    }
                    catch (Exception error) { failures++; log.Warn("VramOptimizer 兼容版检查失败: " + error.Message); }
                }
                if (failures == 0) log.Info("组件版本检查完成");
            });
        }

        private int CheckLatestComponent(string name, string repo, string assetMatch)
        {
            try { log.Info(name + " 最新版: " + ComponentManager.Latest(repo, assetMatch).Tag); return 0; }
            catch (Exception error) { log.Warn(name + " 最新版检查失败: " + error.Message); return 1; }
        }

        private void InstallComponents() { StartBake(); }

        private void AddTitle(Panel page, string text, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.Mono; label.ForeColor = ConsoleTheme.Accent; label.AutoSize = true; label.Location = new Point(24, y); page.Controls.Add(label); y += 30;
        }

        private NumericUpDown AddNumber(Panel page, string text, int value, int min, int max, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.AutoSize = true; label.Location = new Point(24, y + 4); page.Controls.Add(label);
            NumericUpDown box = new NumericUpDown(); box.Location = new Point(420, y); box.Width = 150; box.Minimum = min; box.Maximum = max; box.Value = value; box.Font = ConsoleTheme.MonoSmall; box.BackColor = ConsoleTheme.Panel; box.ForeColor = ConsoleTheme.Text; box.BorderStyle = BorderStyle.FixedSingle; page.Controls.Add(box); y += 42; return box;
        }

        private TextBox AddText(Panel page, string text, string value, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.AutoSize = true; label.Location = new Point(24, y + 4); page.Controls.Add(label);
            TextBox box = new TextBox(); box.Location = new Point(420, y); box.Width = 150; box.Text = value; box.Font = ConsoleTheme.MonoSmall; box.BackColor = ConsoleTheme.Panel; box.ForeColor = ConsoleTheme.Text; box.BorderStyle = BorderStyle.FixedSingle; page.Controls.Add(box); y += 42; return box;
        }

        private CheckBox AddCheck(Panel page, string text, ref int y)
        {
            CheckBox box = new ConsoleCheckBox(); box.Text = text; box.AutoSize = true; box.Font = ConsoleTheme.MonoSmall; box.ForeColor = ConsoleTheme.Text; box.BackColor = ConsoleTheme.Background; box.FlatStyle = FlatStyle.Flat; box.Location = new Point(24, y); page.Controls.Add(box); y += 32; return box;
        }

        private static int Clamp(int value, int min, int max) { return Math.Max(min, Math.Min(max, value)); }
    }
}
