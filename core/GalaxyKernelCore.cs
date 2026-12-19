using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Windows.Forms;

namespace GalaxyKernelCore
{
    internal static class Program
    {
        [STAThread]
        private static void Main(string[] args)
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            bool autoInstall = Array.IndexOf(args, "--auto-install") >= 0;
            TlsBootstrap.EnsureInitialized();
            Application.Run(new MainForm(PathOptions.Detect(args), autoInstall));
        }
    }

    internal sealed class PathOptions
    {
        public string GameRoot;
        public string PackageRoot;
        public string JavaHome;
        public string JavaExe;
        public string Installer;

        public static PathOptions Detect(string[] args)
        {
            PathOptions options = new PathOptions();
            string argGame = Option(args, "--game-root");
            string argPackage = Option(args, "--package-root");
            string exeDir = Path.GetDirectoryName(Application.ExecutablePath);
            string detected = FindGameRoot(exeDir);
            string savedFile = Path.Combine(exeDir, "galaxy-kernel-game-root.txt");
            string saved = File.Exists(savedFile) ? File.ReadAllText(savedFile).Trim() : null;
            if (argGame != null) options.GameRoot = argGame;
            else if (saved != null && File.Exists(Path.Combine(saved, "starsector-core", "starfarer_obf.jar"))) options.GameRoot = saved;
            else options.GameRoot = detected;
            options.PackageRoot = argPackage != null ? argPackage : FindPackageRoot(exeDir, options.GameRoot);
            options.JavaHome = Path.Combine(options.GameRoot, "jdk-28+13");
            options.JavaExe = Path.Combine(options.JavaHome, "bin", "java.exe");
            options.Installer = Path.Combine(options.PackageRoot, "scripts", "Install-GalaxyKernel.ps1");
            return options;
        }

        public static void SaveGameRoot(string root)
        {
            string savedFile = Path.Combine(Path.GetDirectoryName(Application.ExecutablePath), "galaxy-kernel-game-root.txt");
            File.WriteAllText(savedFile, root);
        }

        private static string Option(string[] args, string key)
        {
            for (int index = 0; index + 1 < args.Length; index++)
            {
                if (key == args[index]) return args[index + 1];
            }
            return null;
        }

        private static string FindGameRoot(string exeDir)
        {
            if (File.Exists(Path.Combine(exeDir, "starsector-core", "starfarer_obf.jar"))) return exeDir;
            string baseDir = Path.GetFullPath(exeDir);
            for (int level = 0; level < 5; level++)
            {
                string candidate = Path.Combine(baseDir, "Starsector");
                if (File.Exists(Path.Combine(candidate, "starsector-core", "starfarer_obf.jar"))) return candidate;
                DirectoryInfo parent = Directory.GetParent(baseDir);
                if (parent == null) break;
                baseDir = parent.FullName;
            }
            string fallback = Path.GetFullPath(Path.Combine(exeDir, "..", "Starsector"));
            return fallback;
        }

        private static string FindPackageRoot(string exeDir, string gameRoot)
        {
            if (File.Exists(Path.Combine(exeDir, "scripts", "Install-GalaxyKernel.ps1"))) return exeDir;
            string sibling = Path.GetFullPath(Path.Combine(exeDir, "..", "galaxy-kernel"));
            if (File.Exists(Path.Combine(sibling, "scripts", "Install-GalaxyKernel.ps1"))) return sibling;
            string gameSibling = Path.GetFullPath(Path.Combine(gameRoot, "..", "galaxy-kernel"));
            if (File.Exists(Path.Combine(gameSibling, "scripts", "Install-GalaxyKernel.ps1"))) return gameSibling;
            string[] organized = { Path.GetFullPath(Path.Combine(exeDir, "..", "GalaxyKernel", "package")), Path.GetFullPath(Path.Combine(gameRoot, "..", "GalaxyKernel", "package")) };
            foreach (string candidate in organized)
            {
                if (File.Exists(Path.Combine(candidate, "scripts", "Install-GalaxyKernel.ps1"))) return candidate;
            }
            return exeDir;
        }
    }

    internal sealed partial class MainForm : Form
    {
        private readonly PathOptions paths;
        private readonly bool autoInstall;
        private readonly Label cpuLabel = new Label();
        private readonly Label allCoreLabel = new Label();
        private readonly Label statusLabel = new Label();
        private readonly Button installButton = new ModernButton();
        private readonly Button launchButton = new ModernButton();
        private readonly Button priorityButton = new ModernButton();
        private readonly Button refreshButton = new ModernButton();
        private readonly TextBox gameRootBox = new TextBox();
        private readonly Button selectRootButton = new ModernButton();
        private readonly Button applyPerfButton = new ModernButton();
        private readonly Button applyScreenButton = new ModernButton();
        private readonly Button applyMemoryButton = new ModernButton();
        private readonly NumericUpDown maxWorkers = new NumericUpDown();
        private readonly NumericUpDown minParallel = new NumericUpDown();
        private readonly NumericUpDown marketDivisor = new NumericUpDown();
        private readonly TextBox parallelThreads = new TextBox();
        private readonly CheckBox batchParallel = new CheckBox();
        private readonly CheckBox marketParallel = new CheckBox();
        private readonly CheckBox starSchedule = new CheckBox();
        private readonly CheckBox eventCache = new CheckBox();
        private readonly NumericUpDown fps = new NumericUpDown();
        private readonly CheckBox vsync = new CheckBox();
        private readonly NumericUpDown minMemory = new NumericUpDown();
        private readonly NumericUpDown maxMemory = new NumericUpDown();
        private readonly Timer timer = new Timer();
        private int ticks;

        public MainForm(PathOptions paths, bool autoInstall)
        {
            this.paths = paths;
            this.autoInstall = autoInstall;
            Text = "Galaxy Kernel 核心管理器";
            ClientSize = new Size(1040, 780);
            MinimumSize = new Size(980, 740);
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.Sizable;
            MaximizeBox = true;
            BackColor = UiTheme.Background;
            Font = UiTheme.Body;
            DoubleBuffered = true;
            BuildUi();
            ComponentManager.Progress = ProgressSet;
            LoadUi();
            LoadComponentsUi();
            timer.Interval = 1000;
            timer.Tick += (sender, args) => Tick();
            timer.Start();
            Shown += (sender, args) => { RefreshStatus(); UpdateComponentsStatus(); if (this.autoInstall) BeginInvoke((Action)InstallClicked); };
        }

        private void BuildUi()
        {
            BackColor = UiTheme.Background;
            Font = UiTheme.Body;
            ModernTabControl tabs = new ModernTabControl();
            tabs.Dock = DockStyle.Fill;
            tabs.Font = UiTheme.Body;
            TabPage statusTab = ConfigurePage(new TabPage("状态 / 安装"), 700);
            TabPage perfTab = ConfigurePage(new TabPage("性能配置"), 640);
            TabPage screenTab = ConfigurePage(new TabPage("屏幕配置"), 460);
            TabPage memoryTab = ConfigurePage(new TabPage("内存分配"), 460);
            tabs.TabPages.Add(statusTab); tabs.TabPages.Add(perfTab); tabs.TabPages.Add(screenTab); tabs.TabPages.Add(memoryTab);
            BuildStatusTab(statusTab); BuildPerformanceTab(perfTab); BuildScreenTab(screenTab); BuildMemoryTab(memoryTab);
            AddComponentsTab(tabs);
            tabs.SelectedIndex = 0;
            HeaderPanel header = new HeaderPanel { Dock = DockStyle.Top };
            Controls.Add(tabs);
            Controls.Add(header);
            BuildProgressUi();
        }

        private static TabPage ConfigurePage(TabPage page, int contentHeight)
        {
            page.BackColor = UiTheme.Background;
            page.AutoScroll = true;
            page.AutoScrollMinSize = new Size(980, contentHeight);
            return page;
        }

        private void BuildStatusTab(TabPage page)
        {
            Label title = new Label { Text = "运行状态", Font = UiTheme.Title, ForeColor = UiTheme.Text, AutoSize = true, Location = new Point(24, 16) };
            Label subtitle = new Label { Text = "硬件占用 / 安装状态 / 游戏启动", Font = UiTheme.Small, ForeColor = UiTheme.Muted, AutoSize = true, Location = new Point(24, 50) };
            cpuLabel.AutoSize = true; cpuLabel.Location = new Point(24, 82); cpuLabel.Font = UiTheme.Body; cpuLabel.ForeColor = UiTheme.Muted;
            allCoreLabel.AutoSize = true; allCoreLabel.Location = new Point(24, 108);
            allCoreLabel.Font = UiTheme.Metric; allCoreLabel.ForeColor = UiTheme.Success;
            gameRootBox.Location = new Point(24, 162); gameRootBox.Size = new Size(760, 30); gameRootBox.ReadOnly = true; gameRootBox.BackColor = UiTheme.Surface;
            gameRootBox.BorderStyle = BorderStyle.FixedSingle; gameRootBox.Font = UiTheme.Body;
            CardPanel statusCard = new CardPanel { Location = new Point(24, 208), Size = new Size(940, 342) };
            statusLabel.Location = new Point(14, 14); statusLabel.Size = new Size(910, 314);
            statusLabel.BorderStyle = BorderStyle.None; statusLabel.Padding = new Padding(4); statusLabel.BackColor = UiTheme.Surface;
            statusLabel.Font = UiTheme.Body;
            statusCard.Controls.Add(statusLabel);
            PlaceButton(installButton, "一键安装 / 修复", 24, 570, page, (sender, args) => InstallClicked());
            PlaceButton(launchButton, "启动游戏", 214, 570, page, (sender, args) => LaunchClicked(false));
            PlaceButton(priorityButton, "优先启动（高优先级）", 404, 570, page, (sender, args) => LaunchClicked(true));
            PlaceButton(refreshButton, "刷新", 594, 570, page, (sender, args) => { LoadUi(); RefreshStatus(); });
            PlaceButton(selectRootButton, "选择游戏目录", 804, 156, page, (sender, args) => SelectGameRoot());
            page.Controls.Add(title); page.Controls.Add(subtitle); page.Controls.Add(cpuLabel); page.Controls.Add(allCoreLabel); page.Controls.Add(gameRootBox); page.Controls.Add(statusCard);
        }

        private void BuildPerformanceTab(TabPage page)
        {
            int y = 30;
            AddNumber(page, "最大工作线程数（maxWorkers）", maxWorkers, 4, 64, ref y);
            AddText(page, "并行线程（parallelThreads，auto 或数字）", parallelThreads, ref y);
            AddNumber(page, "最小并行商品数（minParallelItems）", minParallel, 2, 100000, ref y);
            AddNumber(page, "市场调度分片（marketDivisor）", marketDivisor, 1, 16, ref y);
            AddCheck(page, "batchCommodityParallel（跨市场批次并行）", batchParallel, ref y);
            AddCheck(page, "marketCommodityParallel（Market 商品循环并行）", marketParallel, ref y);
            AddCheck(page, "starSystemSchedule（星系 60 槽调度）", starSchedule, ref y);
            AddCheck(page, "marketEventCache（eMod 缓存）", eventCache, ref y);
            PlaceButton(applyPerfButton, "应用性能配置并修复", 24, 500, page, (sender, args) => ApplyPerformance());
            AddNote(page, "写入单一源 config/galaxy-kernel.properties，并自动运行安装器重新生成 marker；需要重启游戏才生效。", 24, 558);
        }

        private void BuildScreenTab(TabPage page)
        {
            int y = 30;
            AddNumber(page, "帧率上限（FPS）", fps, 30, 1000, ref y);
            AddCheck(page, "垂直同步（vsync）", vsync, ref y);
            PlaceButton(applyScreenButton, "应用屏幕配置", 24, 190, page, (sender, args) => ApplyScreen());
            AddNote(page, "写入 starsector-core/data/config/settings.json，自动保留 backup；fps=360、vsync=true 为当前值。需要重启游戏生效。", 24, 246);
        }

        private void BuildMemoryTab(TabPage page)
        {
            int y = 30;
            AddNumber(page, "最小堆 (MB)", minMemory, 1024, 65536, ref y);
            AddNumber(page, "最大堆 (MB)", maxMemory, 1024, 65536, ref y);
            PlaceButton(applyMemoryButton, "应用内存分配", 24, 190, page, (sender, args) => ApplyMemory());
            AddNote(page, "同时写入 Miko_Simple.txt（-Xms/-Xmx）和 vmparams（-Xmx/-Xms），自动备份；需要重启游戏生效。", 24, 246);
        }

        private void PlaceButton(Button button, string text, int x, int y, TabPage page, EventHandler handler)
        {
            button.Text = text; button.Location = new Point(x, y); button.Size = new Size(176, 42);
            button.Click += handler; page.Controls.Add(button);
        }

        private void AddNumber(TabPage page, string text, NumericUpDown field, int min, int max, ref int y)
        {
            page.Controls.Add(new Label { Text = text, Location = new Point(24, y), AutoSize = true, Font = UiTheme.Body, ForeColor = UiTheme.Text });
            field.Location = new Point(330, y - 4); field.Minimum = min; field.Maximum = max; field.Width = 180; field.Font = UiTheme.Body;
            page.Controls.Add(field); y += 44;
        }

        private void AddText(TabPage page, string text, TextBox field, ref int y)
        {
            page.Controls.Add(new Label { Text = text, Location = new Point(24, y), AutoSize = true, Font = UiTheme.Body, ForeColor = UiTheme.Text });
            field.Location = new Point(330, y - 4); field.Width = 180; field.Font = UiTheme.Body; page.Controls.Add(field); y += 44;
        }

        private void AddCheck(TabPage page, string text, CheckBox box, ref int y)
        {
            box.Text = text; box.AutoSize = true; box.Location = new Point(24, y); box.Font = UiTheme.Body; box.ForeColor = UiTheme.Text; page.Controls.Add(box); y += 38;
        }

        private void AddNote(TabPage page, string text, int x, int y)
        {
            page.Controls.Add(new Label { Text = text, Location = new Point(x, y), AutoSize = true, MaximumSize = new Size(900, 0), ForeColor = UiTheme.Muted, Font = UiTheme.Small });
        }

        private void LoadUi()
        {
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            maxWorkers.Value = Clamp(perf.MaxWorkers, 4, 64);
            parallelThreads.Text = perf.ParallelThreads;
            minParallel.Value = Clamp(perf.MinParallelItems, 2, 100000);
            marketDivisor.Value = Clamp(perf.MarketDivisor, 1, 16);
            batchParallel.Checked = perf.BatchCommodityParallel;
            marketParallel.Checked = perf.MarketCommodityParallel;
            starSchedule.Checked = perf.StarSystemSchedule;
            eventCache.Checked = perf.MarketEventCache;
            ScreenValues screen = GameConfig.ReadScreen(paths);
            fps.Value = Clamp(screen.Fps, 30, 1000);
            vsync.Checked = screen.Vsync;
            MemoryValues memory = GameConfig.ReadMemory(paths);
            minMemory.Value = Clamp(memory.MinMb, 1024, 65536);
            maxMemory.Value = Clamp(memory.MaxMb, 1024, 65536);
        }

        private int Clamp(int value, int min, int max) { return Math.Max(min, Math.Min(max, value)); }

        private void Tick()
        {
            allCoreLabel.Text = string.Format("全部核心剩余性能：{0:F0}%", CpuStats.RemainingPercent());
            ticks++; if (ticks % 5 == 0) RefreshStatus();
        }

        private void RefreshStatus()
        {
            allCoreLabel.Text = string.Format("全部核心剩余性能：{0:F0}%", CpuStats.RemainingPercent());
            bool hybrid = CpuTopology.Read().IsHybrid;
            string cpuPolicy = hybrid ? "全部核心启用，优先性能核" : "统一架构，全部核心启用，自动选择低负载核";
            cpuLabel.Text = "处理器：" + CpuStats.Topology() + "  |  " + cpuPolicy;
            gameRootBox.Text = paths.GameRoot;
            StringBuilder status = new StringBuilder();
            status.AppendLine("游戏目录：" + paths.GameRoot);
            status.AppendLine("发布包目录：" + paths.PackageRoot);
            status.AppendLine("Java 28：" + (File.Exists(paths.JavaExe) ? paths.JavaExe : "缺少（点击一键安装自动下载）"));
            status.AppendLine("优化安装器：" + (File.Exists(paths.Installer) ? "OK" : "缺少"));
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            status.AppendLine("工作线程策略：maxWorkers=" + perf.MaxWorkers + " parallelThreads=" + perf.ParallelThreads);
            status.AppendLine("游戏内核 JAR：" + LiveState());
            status.AppendLine("Mod / Agent：" + ModState());
            status.AppendLine("启动器：" + (File.Exists(Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe")) ? "GalaxyKernelLauncher.exe OK" : "缺少"));
            status.AppendLine("已安装的其他优化：" + GameConfig.InstalledOptimizations(paths));
            UpdateComponentsStatus();
            status.AppendLine("启动器日志：" + Path.Combine(paths.GameRoot, "galaxy-launcher.log"));
            statusLabel.Text = status.ToString();
        }

        private string LiveState()
        {
            string jar = Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar");
            if (!File.Exists(jar)) return "缺失";
            string profile = "未知";
            string state = jar + ".galaxy-kernel.state";
            if (File.Exists(state)) foreach (string line in File.ReadAllLines(state)) if (line.StartsWith("profile=")) profile = line.Substring(8);
            using (SHA256 sha = SHA256.Create())
            using (FileStream input = File.OpenRead(jar))
            {
                string hash = BitConverter.ToString(sha.ComputeHash(input)).Replace("-", "");
                return profile + " " + hash.Substring(0, Math.Min(16, hash.Length)) + "...";
            }
        }

        private string ModState()
        {
            string mod = Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "jars", "galaxy-kernel-mod.jar");
            string agent = Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
            return (File.Exists(mod) ? "Mod 正常" : "Mod 缺失") + ", " + (File.Exists(agent) ? "Agent 正常" : "Agent 缺失");
        }

        private void SelectGameRoot()
        {
            using (FolderBrowserDialog dialog = new FolderBrowserDialog())
            {
                dialog.Description = "选择 Starsector 游戏根目录（包含 starsector-core 的目录）";
                dialog.SelectedPath = paths.GameRoot;
                if (dialog.ShowDialog() != DialogResult.OK) return;
                string root = dialog.SelectedPath;
                if (!File.Exists(Path.Combine(root, "starsector-core", "starfarer_obf.jar"))) { MessageBox.Show("这不是有效的 Starsector 游戏根目录：缺少 starsector-core\\starfarer_obf.jar"); return; }
                paths.GameRoot = root;
                paths.JavaHome = Path.Combine(root, "jdk-28+13");
                paths.JavaExe = Path.Combine(paths.JavaHome, "bin", "java.exe");
                PathOptions.SaveGameRoot(root);
                LoadUi();
                LoadComponentsUi();
                RefreshStatus();
                UpdateComponentsStatus();
                MessageBox.Show("已选择游戏目录：" + root);
            }
        }

        private bool GameRunning()
        {
            foreach (string name in new[] { "java", "javaw" })
            {
                foreach (Process process in Process.GetProcessesByName(name))
                {
                    if (process.MainWindowTitle != null && process.MainWindowTitle.IndexOf("Starsector", StringComparison.OrdinalIgnoreCase) >= 0) return true;
                }
            }
            return false;
        }

        private void ApplyPerformance()
        {
            if (GameRunning()) { MessageBox.Show("请先退出游戏，再应用性能配置。"); return; }
            PerformanceValues values = new PerformanceValues();
            values.MaxWorkers = (int)maxWorkers.Value; values.ParallelThreads = parallelThreads.Text.Trim();
            values.MinParallelItems = (int)minParallel.Value; values.MarketDivisor = (int)marketDivisor.Value;
            values.BatchCommodityParallel = batchParallel.Checked; values.MarketCommodityParallel = marketParallel.Checked;
            values.StarSystemSchedule = starSchedule.Checked; values.MarketEventCache = eventCache.Checked;
            try
            {
                GameConfig.WritePerformance(paths, values);
                string output; int code = RunInstaller(out output);
                RefreshStatus();
                statusLabel.Text += "\r\n性能配置已应用，安装器 exit=" + code;
                MessageBox.Show("性能配置已写入并重新生成优化 JAR；请重启游戏。");
            }
            catch (Exception failure) { MessageBox.Show("应用性能配置失败: " + failure.Message); }
        }

        private void ApplyScreen()
        {
            ScreenValues values = new ScreenValues();
            values.Fps = (int)fps.Value; values.Vsync = vsync.Checked;
            try { GameConfig.WriteScreen(paths, values); MessageBox.Show("屏幕配置已写入；请重启游戏。"); }
            catch (Exception failure) { MessageBox.Show("应用屏幕配置失败: " + failure.Message); }
        }

        private void ApplyMemory()
        {
            if (maxMemory.Value < minMemory.Value) { MessageBox.Show("最大堆不能小于最小堆。"); return; }
            MemoryValues values = new MemoryValues();
            values.MinMb = (int)minMemory.Value; values.MaxMb = (int)maxMemory.Value;
            try { GameConfig.WriteMemory(paths, values); MessageBox.Show("内存分配已写入 Miko_Simple.txt / vmparams；请重启游戏。"); }
            catch (Exception failure) { MessageBox.Show("应用内存配置失败: " + failure.Message); }
        }

        private void InstallClicked()
        {
            if (!File.Exists(paths.Installer)) { MessageBox.Show("找不到安装脚本: " + paths.Installer); return; }
            SetBusy(true);
            try
            {
                if (!File.Exists(paths.JavaExe)) { statusLabel.Text = "正在自动安装 Java 28..."; InstallJava28(); }
                statusLabel.Text = "正在自动安装/修复全部优化...";
                string output; int code = RunInstaller(out output);
                RefreshStatus();
                statusLabel.Text += "\r\n安装结果: exit=" + code + "\r\n" + LastLines(output, 5);
            }
            catch (Exception failure) { RefreshStatus(); statusLabel.Text += "\r\n安装失败: " + failure.Message; }
            finally { SetBusy(false); }
        }

        private void SetBusy(bool busy)
        {
            installButton.Enabled = !busy; launchButton.Enabled = !busy; priorityButton.Enabled = !busy; refreshButton.Enabled = !busy;
            applyPerfButton.Enabled = !busy; applyScreenButton.Enabled = !busy; applyMemoryButton.Enabled = !busy;
            Cursor = busy ? Cursors.WaitCursor : Cursors.Default;
            SetComponentBusy(busy);
        }

        private void InstallJava28()
        {
            string zip = Path.Combine(paths.GameRoot, "jdk28-download.zip");
            string temp = Path.Combine(paths.GameRoot, "jdk28-extract");
            string[] urls = {
                "https://api.adoptium.net/v3/binary/latest/28/ga/windows/x64/jdk/hotspot/normal/eclipse",
                "https://api.adoptium.net/v3/binary/latest/28/ea/windows/x64/jdk/hotspot/normal/eclipse"
            };
            TlsBootstrap.EnsureInitialized();
            Exception last = null;
            foreach (string url in urls)
            {
                try { TlsBootstrap.DownloadFile(url, zip, 30000, 60000, 2, null); last = null; break; }
                catch (Exception failure) { last = failure; }
            }
            if (last != null) throw new InvalidOperationException("Java 28 下载失败: " + last.Message);
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string java = FindJavaExe(temp);
            if (java == null) throw new InvalidOperationException("下载包内未找到 bin\\java.exe");
            string extractedHome = Directory.GetParent(Directory.GetParent(java).FullName).FullName;
            if (Directory.Exists(paths.JavaHome)) Directory.Delete(paths.JavaHome, true);
            Directory.Move(extractedHome, paths.JavaHome);
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            File.Delete(zip);
        }

        private string FindJavaExe(string root)
        {
            foreach (string candidate in Directory.GetFiles(root, "java.exe", SearchOption.AllDirectories))
            {
                if (string.Equals(Path.GetFileName(Path.GetDirectoryName(candidate)), "bin", StringComparison.OrdinalIgnoreCase)) return candidate;
            }
            return null;
        }

        private int RunInstaller(out string output)
        {
            ProcessStartInfo info = new ProcessStartInfo("pwsh.exe", "-NoProfile -ExecutionPolicy Bypass -File \"" + paths.Installer + "\" -GameRoot \"" + paths.GameRoot + "\"");
            info.WorkingDirectory = paths.PackageRoot; info.UseShellExecute = false; info.RedirectStandardOutput = true; info.RedirectStandardError = true; info.CreateNoWindow = true;
            using (Process process = Process.Start(info))
            {
                string stdout = process.StandardOutput.ReadToEnd();
                string stderr = process.StandardError.ReadToEnd();
                process.WaitForExit(180000);
                if (!process.HasExited) process.Kill();
                output = stdout + "\r\n" + stderr;
                return process.HasExited ? process.ExitCode : -1;
            }
        }

        private string LastLines(string text, int count)
        {
            string[] lines = text.Replace("\r", "").Split('\n');
            return string.Join("\r\n", lines, Math.Max(0, lines.Length - count), Math.Min(count, lines.Length));
        }

        private void LaunchClicked(bool priority)
        {
            if (!File.Exists(paths.JavaExe)) { MessageBox.Show("Java 28 尚未安装，请先点击“一键安装 / 修复”。"); return; }
            if (priority)
            {
                string launcher = Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe");
                if (!File.Exists(launcher)) { MessageBox.Show("找不到启动器: " + launcher); return; }
                ProcessStartInfo info = new ProcessStartInfo { FileName = launcher, Arguments = "--game-root \"" + paths.GameRoot + "\" --priority high", WorkingDirectory = paths.GameRoot, UseShellExecute = true };
                Process.Start(info);
                return;
            }
            string bat = Path.Combine(paths.GameRoot, "Miko_Rouge.bat");
            if (!File.Exists(bat)) { MessageBox.Show("找不到启动脚本: " + bat); return; }
            Process.Start(new ProcessStartInfo { FileName = bat, WorkingDirectory = paths.GameRoot, UseShellExecute = true });
        }
    }
}
