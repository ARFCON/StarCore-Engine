using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private NumericUpDown maxWorkersBox; private TextBox parallelThreadsBox; private NumericUpDown minParallelBox; private NumericUpDown marketDivisorBox;
        private CheckBox batchBox; private CheckBox marketBox; private CheckBox starBox; private CheckBox eventBox;
        private NumericUpDown fpsBox; private CheckBox vsyncBox; private NumericUpDown minMemoryBox; private NumericUpDown maxMemoryBox;
        private CheckBox frBox; private CheckBox hypernovaBox; private CheckBox mikoBox; private CheckBox vramBox; private CheckBox autoLatestBox; private ComboBox qualityBox;
        private bool uiLoaded;

        private void BuildAdvancedControls(Panel page)
        {
            int y = 88; AddTitle(page, "性能配置（写入单一源 config/galaxy-kernel.properties）", ref y);
            maxWorkersBox = AddNumber(page, "最大工作线程数 maxWorkers", 24, 4, 64, ref y);
            parallelThreadsBox = AddText(page, "并行线程 parallelThreads（auto 或数字）", "auto", ref y);
            minParallelBox = AddNumber(page, "最小并行商品数 minParallelItems", 256, 2, 100000, ref y);
            marketDivisorBox = AddNumber(page, "市场调度分片 marketDivisor", 4, 1, 16, ref y);
            batchBox = AddCheck(page, "batchCommodityParallel（跨市场批次并行）", ref y);
            marketBox = AddCheck(page, "marketCommodityParallel（Market 商品循环并行）", ref y);
            starBox = AddCheck(page, "starSystemSchedule（星系 60 槽调度）", ref y);
            eventBox = AddCheck(page, "marketEventCache（eMod 缓存）", ref y);
            AddAction(page, "应用性能配置并修复", 24, y, ApplyPerformance).Width = 220; y += 48;
            AddTitle(page, "屏幕与内存（需要重启游戏）", ref y);
            fpsBox = AddNumber(page, "帧率上限 FPS", 360, 30, 1000, ref y);
            vsyncBox = AddCheck(page, "垂直同步 vsync", ref y);
            AddAction(page, "应用屏幕配置", 24, y, ApplyScreen).Width = 180; y += 44;
            minMemoryBox = AddNumber(page, "最小堆 MB", 10240, 1024, 65536, ref y);
            maxMemoryBox = AddNumber(page, "最大堆 MB", 10240, 1024, 65536, ref y);
            AddAction(page, "应用内存分配", 24, y, ApplyMemory).Width = 180; y += 44;
            AddHint(page, 24, y, "默认档", "默认保持原档：profile=all / marketDivisor=4 / maxWorkers=24 / minParallelItems=256 / auto 60% 逻辑核；修改性能参数并运行安装器后需要重启游戏。");
            LoadSettingsUi();
        }

        private void BuildBakeControls(Panel page)
        {
            bakeLabel = new Label(); bakeLabel.Font = ConsoleTheme.MonoSmall; bakeLabel.ForeColor = ConsoleTheme.Text; bakeLabel.AutoSize = false; bakeLabel.Location = new Point(24, 88); bakeLabel.Size = new Size(800, 56); page.Controls.Add(bakeLabel);
            int y = 160; frBox = AddCheck(page, "FR / Fast Rendering（含资源缓存）", ref y); frBox.Checked = true;
            hypernovaBox = AddCheck(page, "Hypernova Infinite Engine（mod + agent）", ref y); hypernovaBox.Checked = true;
            mikoBox = AddCheck(page, "Miko / Mikohime + JDK 28", ref y); mikoBox.Checked = true;
            vramBox = AddCheck(page, "VramOptimizer（烘焙 Mod / DDS 贴图优化）", ref y); vramBox.Checked = true;
            autoLatestBox = AddCheck(page, "自动获取最新版本（官方 GitHub API，自动选择最快镜像）", ref y); autoLatestBox.Checked = true;
            Label ql = new Label(); ql.Text = "烘焙质量 profile"; ql.ForeColor = ConsoleTheme.Text; ql.Font = ConsoleTheme.MonoSmall; ql.Location = new Point(24, y + 4); ql.AutoSize = true; page.Controls.Add(ql);
            qualityBox = new ComboBox(); qualityBox.DropDownStyle = ComboBoxStyle.DropDownList; qualityBox.Location = new Point(260, y); qualityBox.Width = 300; qualityBox.Font = ConsoleTheme.MonoSmall;
            qualityBox.Items.AddRange(new object[] { "安全（基础索引/快路径）", "均衡（经济调度）", "极限（全部优化，推荐）" }); qualityBox.SelectedIndex = 2; page.Controls.Add(qualityBox); y += 44;
            AddAction(page, "检查最新版本", 24, y, CheckUpdates).Width = 160;
            AddAction(page, "下载并安装选中组件", 200, y, InstallComponents).Width = 220;
            AddAction(page, "开始烘焙（只安装，不启动）", 436, y, InstallComponents).Width = 260; y += 44;
            AddAction(page, "刷新组件状态", 24, y, RefreshComponents).Width = 160;
            ConsoleButton open = AddAction(page, "打开 VramOptimizer 烘焙工具", 200, y, OpenBakeTool); open.Primary = true; open.Width = 280; y += 48;
            BuildBakeProgressControls(page, ref y);
            AddHint(page, 24, y, "说明", "烘焙 = 安装/校验选中组件；VramOptimizer 的 DDS 转换由其交互式 DDSCreator.exe 执行。下载经 TLS1.2、镜像回退、重试与原子写入；不会自动启动游戏。");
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
                MemoryValues memory = GameConfig.ReadMemory(paths); minMemoryBox.Value = Clamp(memory.MinMb, 1024, 65536); maxMemoryBox.Value = Clamp(memory.MaxMb, 1024, 65536);
            }
            catch (Exception error) { log.Warn("读取配置失败: " + error.Message); }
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

        private void ApplyMemory()
        {
            if (maxMemoryBox.Value < minMemoryBox.Value) { log.Error("最大堆不能小于最小堆"); return; }
            try { MemoryValues values = new MemoryValues(); values.MinMb = (int)minMemoryBox.Value; values.MaxMb = (int)maxMemoryBox.Value; GameConfig.WriteMemory(paths, values); log.Info("内存分配已写入 Miko_Simple.txt / vmparams，请重启游戏"); }
            catch (Exception error) { log.Error("应用内存配置失败: " + error.Message); }
        }

        private static bool GameRunning()
        {
            foreach (string name in new string[] { "java", "javaw" })
            {
                foreach (Process process in Process.GetProcessesByName(name))
                {
                    try { if (process.MainWindowTitle != null && process.MainWindowTitle.IndexOf("Starsector", StringComparison.OrdinalIgnoreCase) >= 0) return true; } catch { }
                }
            }
            return false;
        }

        private void CheckUpdates()
        {
            RunBackground("检查组件更新", delegate
            {
                log.Info("FR: " + ComponentManager.Latest("Halke1986/starsector-render", ".zip").Tag);
                log.Info("Hypernova: " + ComponentManager.Latest("f25h-233/Hypernova-Infinite-Engine", ".zip").Tag);
                log.Info("Miko: " + ComponentManager.Latest("GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator", "Windows.zip").Tag);
                log.Info("VramOptimizer: " + ComponentManager.Latest("DeCEll-1/VramOptimizer", "win-x64-sc.zip").Tag);
            });
        }

        private void InstallComponents() { StartBake(); }

        private void AddTitle(Panel page, string text, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.Mono; label.ForeColor = ConsoleTheme.Accent; label.AutoSize = true; label.Location = new Point(24, y); page.Controls.Add(label); y += 30;
        }

        private NumericUpDown AddNumber(Panel page, string text, int value, int min, int max, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.AutoSize = true; label.Location = new Point(24, y + 4); page.Controls.Add(label);
            NumericUpDown box = new NumericUpDown(); box.Location = new Point(420, y); box.Width = 150; box.Minimum = min; box.Maximum = max; box.Value = value; box.Font = ConsoleTheme.MonoSmall; page.Controls.Add(box); y += 42; return box;
        }

        private TextBox AddText(Panel page, string text, string value, ref int y)
        {
            Label label = new Label(); label.Text = text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.AutoSize = true; label.Location = new Point(24, y + 4); page.Controls.Add(label);
            TextBox box = new TextBox(); box.Location = new Point(420, y); box.Width = 150; box.Text = value; box.Font = ConsoleTheme.MonoSmall; page.Controls.Add(box); y += 42; return box;
        }

        private CheckBox AddCheck(Panel page, string text, ref int y)
        {
            CheckBox box = new CheckBox(); box.Text = text; box.AutoSize = true; box.Font = ConsoleTheme.MonoSmall; box.ForeColor = ConsoleTheme.Text; box.BackColor = ConsoleTheme.Background; box.Location = new Point(24, y); page.Controls.Add(box); y += 36; return box;
        }

        private static int Clamp(int value, int min, int max) { return Math.Max(min, Math.Min(max, value)); }
    }
}
