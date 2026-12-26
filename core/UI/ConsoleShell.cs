using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell : Form, IMessageFilter
    {
        private PathOptions paths;
        private string currentGameVersion;
        private readonly bool autoInstall;
        private readonly JobLog log = new JobLog();
        private readonly Dictionary<string, Panel> pages = new Dictionary<string, Panel>();
        private readonly Dictionary<string, ConsoleButton> nav = new Dictionary<string, ConsoleButton>();
        private readonly Label headerStatus = new Label();
        private readonly Label statusLine = new Label();
        private readonly Label cpuLine = new Label();
        private readonly Label logHint = new Label();
        private ConsoleLogView logView;
        private Panel content;
        private Panel sidePanel;
        private Panel logPanel;
        private ConsoleButton logToggle;
        private Splitter logSplitter;
        private CheckBox aggressiveBox;
        private Label aggressiveHint;
        private bool updatingAggressiveOption;
        private bool logCollapsed;
        private int logExpandedHeight = 150;
        private bool initialMaximized;
        private bool busy;
        private float uiScale = 1F;
        private int uiRefreshRate = 60;
        private bool dpiScaled;
        private readonly bool noUplink;
        private readonly bool dumpJavaList;

        public ConsoleShell(string[] args, bool autoInstall)
        {
            this.autoInstall = autoInstall;
            this.noUplink = Array.IndexOf(args, "--no-uplink") >= 0;
            this.dumpJavaList = Array.IndexOf(args, "--dump-java") >= 0;
            paths = PathOptions.Detect(args);
            currentGameVersion = paths == null ? null : GameVersionReader.Read(paths.GameRoot);
            uiScale = GetUiScale();
            uiRefreshRate = UiSettings.LoadRefreshRate();
            AutoScaleMode = AutoScaleMode.Dpi;
            AutoScaleDimensions = new SizeF(96F, 96F);
            Text = "StarCore Engine " + EngineVersion.Packaged(paths) + " // Terminal UI";
            int savedWidth, savedHeight; bool savedMaximized;
            LoadWindowState(out savedWidth, out savedHeight, out savedMaximized);
            Rectangle workArea = Screen.PrimaryScreen != null ? Screen.PrimaryScreen.WorkingArea : new Rectangle(0, 0, 1280, 920);
            int logicalWorkW = Math.Max(900, (int)(workArea.Width / uiScale));
            int logicalWorkH = Math.Max(620, (int)(workArea.Height / uiScale));
            if (savedWidth > logicalWorkW && savedHeight > 0 && (int)(savedWidth / uiScale) <= logicalWorkW + 120) { savedWidth = (int)(savedWidth / uiScale); savedHeight = (int)(savedHeight / uiScale); }
            int initialWidth = savedWidth > 0 ? savedWidth : 1280;
            int initialHeight = savedHeight > 0 ? savedHeight : 920;
            initialWidth = Math.Min(initialWidth, Math.Max(860, logicalWorkW - 24));
            initialHeight = Math.Min(initialHeight, Math.Max(600, logicalWorkH - 24));
            ClientSize = new Size(initialWidth, initialHeight);
            MinimumSize = new Size(Math.Min(1000, logicalWorkW - 8), Math.Min(680, logicalWorkH - 8));
            initialMaximized = savedMaximized;
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.None;
            ShowInTaskbar = true; MaximizeBox = true; MinimizeBox = true;
            Padding = new Padding(6);
            BackColor = ConsoleTheme.Background;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
            DoubleBuffered = true;
            SetStyle(ControlStyles.OptimizedDoubleBuffer | ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.ResizeRedraw, true);
            TlsBootstrap.EnsureInitialized();
            ComponentManager.Progress = delegate(string text, int percent) { log.Info("组件: " + text + (percent > 0 ? (" (" + percent + "%)") : string.Empty)); };
            Application.AddMessageFilter(this);
            FormClosed += delegate { Application.RemoveMessageFilter(this); };
            BuildShell();
            InitializeUplink();
            RefreshStatus();
            log.Info("StarCore Engine 控制台已启动");
            Shown += delegate
            {
                if (initialMaximized) WindowState = FormWindowState.Maximized;
                ApplyStatusLine();
                StartGitHubVersionCheck();
                log.Info("游戏目录: " + paths.GameRoot + "（" + (paths.DetectionSource ?? "未知来源") + "）");
                string initialPage = ArgValue(args, "--page");
                if (!string.IsNullOrEmpty(initialPage) && pages.ContainsKey(initialPage)) ShowPage(initialPage);
                if (Array.IndexOf(args, "--scroll-bottom") >= 0 && pages.ContainsKey(activePage)) { GlassPanel gp = pages[activePage] as GlassPanel; if (gp != null) gp.ScrollToBottom(); }
                if (this.autoInstall) RunInstall();
                if (Array.IndexOf(args, "--smoke-pages") >= 0) { ShowPage("mods"); ShowPage("settings"); ShowPage("bake"); ShowPage("features"); ShowPage("backup"); ShowPage("advanced"); ShowPage("dashboard"); }
                string dumpUi = ArgValue(args, "--dump-ui");
                if (!string.IsNullOrEmpty(dumpUi)) { DumpUiTree(dumpUi); Close(); return; }
                string dumpUplink = ArgValue(args, "--dump-uplink");
                if (!string.IsNullOrEmpty(dumpUplink)) { ScheduleUplinkDump(dumpUplink); return; }
                if (Array.IndexOf(args, "--open-bake") >= 0) ShowBakeDialog();
                if (Array.IndexOf(args, "--smoke-uninstall") >= 0) ShowUninstallDialog(true);
                else if (Array.IndexOf(args, "--open-uninstall") >= 0) ShowUninstallDialog();
                if (Array.IndexOf(args, "--smoke-java") >= 0) ShowJavaManagerDialog(true);
                if (Array.IndexOf(args, "--smoke-bake") >= 0) ShowBakeDialog(true);
                if (Array.IndexOf(args, "--smoke-ui") >= 0)
                {
                    log.Info("UI_SMOKE_OK");
                    System.Windows.Forms.Timer smokeTimer = new System.Windows.Forms.Timer(); smokeTimer.Interval = 150;
                    smokeTimer.Tick += delegate { smokeTimer.Stop(); Close(); };
                    smokeTimer.Start();
                }
            };
        }

        private static string ArgValue(string[] args, string key)
        {
            for (int i = 0; i + 1 < args.Length; i++) if (args[i] == key) return args[i + 1];
            return null;
        }

        protected override void OnFormClosing(FormClosingEventArgs e)
        {
            SaveWindowState();
            ShutdownUplink();
            base.OnFormClosing(e);
        }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                cp.Style |= 0x00020000 | 0x00010000;
                return cp;
            }
        }

        private static string WindowStatePath()
        {
            string overridePath = Environment.GetEnvironmentVariable("GALAXYKERNEL_UI_STATE");
            if (!string.IsNullOrEmpty(overridePath)) return overridePath;
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            Directory.CreateDirectory(dir);
            return Path.Combine(dir, "window-state.txt");
        }

        private static void LoadWindowState(out int width, out int height, out bool maximized)
        {
            width = 0; height = 0; maximized = false;
            try
            {
                string path = WindowStatePath();
                if (!File.Exists(path)) return;
                foreach (string line in File.ReadAllLines(path))
                {
                    int eq = line.IndexOf('=');
                    if (eq <= 0) continue;
                    string key = line.Substring(0, eq).Trim();
                    string value = line.Substring(eq + 1).Trim();
                    int number;
                    if (key == "width" && int.TryParse(value, out number)) width = number;
                    else if (key == "height" && int.TryParse(value, out number)) height = number;
                    else if (key == "maximized") maximized = value == "1" || string.Equals(value, "true", StringComparison.OrdinalIgnoreCase);
                }
            }
            catch { width = 0; height = 0; maximized = false; }
        }

        protected override void OnLoad(EventArgs e)
        {
            base.OnLoad(e);
            if (!dpiScaled)
            {
                dpiScaled = true;
                AutoScaleDimensions = new SizeF(96F, 96F);
                AutoScaleMode = AutoScaleMode.Dpi;
                UiDpi.Scaling = true;
                try { PerformAutoScale(); } finally { UiDpi.Scaling = false; }
                foreach (Panel pg in pages.Values) { GlassPanel gp = pg as GlassPanel; if (gp != null) { gp.RefreshBaseTops(); gp.RefreshResponsiveLayout(); } }
                uiScale = GetUiScale();
                }
        }

        protected override void OnShown(EventArgs e)
        {
            try
            {
                Rectangle work = Screen.FromControl(this).WorkingArea;
                float scale = GetUiScale(); if (scale > 0.1F) uiScale = scale;
                int minW = Math.Min((int)(1000 * uiScale), Math.Max(600, work.Width - 8));
                int minH = Math.Min((int)(680 * uiScale), Math.Max(480, work.Height - 8));
                MinimumSize = new Size(minW, minH);
                if (Width > work.Width - 8) Width = work.Width - 8;
                if (Height > work.Height - 8) Height = work.Height - 8;
                Left = work.Left + Math.Max(0, (work.Width - Width) / 2);
                Top = work.Top + Math.Max(0, (work.Height - Height) / 2);
                }
            catch { }
            base.OnShown(e);
        }

        private void SaveWindowState()
        {
            try
            {
                float scale = GetUiScale();
                Size size = new Size((int)Math.Round(ClientSize.Width / scale), (int)Math.Round(ClientSize.Height / scale));
                bool maximized = WindowState == FormWindowState.Maximized;
                if ((maximized || WindowState == FormWindowState.Minimized) && RestoreBounds.Width > 0 && RestoreBounds.Height > 0) size = RestoreBounds.Size;
                if (size.Width < 800 || size.Height < 600) return;
                string path = WindowStatePath();
                string dir = Path.GetDirectoryName(path);
                if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                File.WriteAllLines(path, new string[] { "width=" + size.Width, "height=" + size.Height, "maximized=" + (maximized ? "1" : "0") });
            }
            catch { }
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            using (SolidBrush fill = new SolidBrush(ConsoleTheme.Background)) g.FillRectangle(fill, ClientRectangle);
            using (Pen border = new Pen(ConsoleTheme.Border, 1F)) g.DrawRectangle(border, 0, 0, Width - 1, Height - 1);
        }

        private void AddWindowButton(FlowLayoutPanel host, string text, string tip, Action action)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Width = 36; button.Height = 26; button.Font = ConsoleTheme.MonoSmall; button.Margin = new Padding(2, 0, 2, 0); button.TabStop = false;
            ToolTip tooltip = new ToolTip(); tooltip.SetToolTip(button, tip);
            button.Click += delegate { action(); }; host.Controls.Add(button);
        }

        private void MinimizeWindow() { WindowState = FormWindowState.Minimized; }
        private void FullscreenWindow() { WindowState = FormWindowState.Maximized; }
        private void DefaultWindow() { WindowState = FormWindowState.Normal; ClientSize = ScaledClientSize(1280, 920); CenterToScreen(); }
        private void ExitWindow() { Close(); }

        public bool PreFilterMessage(ref Message m)
        {
            if (m.Msg != 0x020A) return false;
            try
            {
                Point cursor = Cursor.Position;
                IntPtr handle = WindowFromPoint(new NativePoint { X = cursor.X, Y = cursor.Y });
                Control target = Control.FromHandle(handle);
                int delta = (short)((m.WParam.ToInt64() >> 16) & 0xFFFF);
                while (target != null)
                {
                    ConsoleTextScrollView text = target as ConsoleTextScrollView;
                    if (text != null) { text.ScrollByWheel(delta); return true; }
                    ConsoleCheckList list = target as ConsoleCheckList;
                    if (list != null) { list.ScrollByWheel(delta); return true; }
                    ConsoleLogView log = target as ConsoleLogView;
                    if (log != null) { log.ScrollByWheel(delta); return true; }
                    ConsoleSelectList select = target as ConsoleSelectList;
                    if (select != null) { select.ScrollByWheel(delta); return true; }
                    GlassPanel panel = target as GlassPanel;
                    if (panel != null && panel.HasCustomScrollBar) { panel.ScrollByWheel(delta); return true; }
                    target = target.Parent;
                }
            }
            catch (Exception) { }
            return false;
        }

        private void HeaderMouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            ReleaseCapture();
            SendMessage(Handle, 0xA1, 0x2, 0);
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == 0x84 && WindowState == FormWindowState.Normal)
            {
                long value = m.LParam.ToInt64(); int x = (short)(value & 0xFFFF); int y = (short)((value >> 16) & 0xFFFF);
                Point point = PointToClient(new Point(x, y)); const int edge = 7;
                bool left = point.X <= edge; bool right = point.X >= ClientSize.Width - edge; bool top = point.Y <= edge; bool bottom = point.Y >= ClientSize.Height - edge;
                if (top && left) { m.Result = (IntPtr)13; return; }
                if (top && right) { m.Result = (IntPtr)14; return; }
                if (bottom && left) { m.Result = (IntPtr)16; return; }
                if (bottom && right) { m.Result = (IntPtr)17; return; }
                if (left) { m.Result = (IntPtr)10; return; }
                if (right) { m.Result = (IntPtr)11; return; }
                if (top) { m.Result = (IntPtr)12; return; }
                if (bottom) { m.Result = (IntPtr)15; return; }
            }
            base.WndProc(ref m);
        }

        [StructLayout(LayoutKind.Sequential)] private struct NativePoint { public int X; public int Y; }
        [DllImport("user32.dll")] private static extern IntPtr WindowFromPoint(NativePoint point);
        [DllImport("user32.dll")] private static extern bool ReleaseCapture();
        [DllImport("user32.dll")] private static extern IntPtr SendMessage(IntPtr hWnd, int msg, int wParam, int lParam);

        private void BuildShell()
        {
            Panel header = new ConsoleBufferedPanel();
            header.Dock = DockStyle.Top; header.Height = 82; header.BackColor = ConsoleTheme.Panel;
            header.Paint += delegate(object s, PaintEventArgs e)
            {
                Graphics g = e.Graphics;
                g.SmoothingMode = SmoothingMode.AntiAlias;
                using (Pen line = new Pen(ConsoleTheme.Border, 1F)) g.DrawLine(line, 0, header.Height - 1, header.Width, header.Height - 1);
                TextRenderer.DrawText(g, "STARCORE ENGINE  " + EngineVersion.Packaged(paths), ConsoleTheme.Title, new Point((int)(26 * uiScale), (int)(10 * uiScale)), ConsoleTheme.Text, TextFormatFlags.NoPadding | TextFormatFlags.NoPrefix);
                string gameLabel = string.IsNullOrEmpty(currentGameVersion) ? "版本未检测到" : currentGameVersion;
                TextRenderer.DrawText(g, "Starsector " + gameLabel + "  ·  precision parallel control deck", ConsoleTheme.MonoSmall, new Point((int)(28 * uiScale), (int)(46 * uiScale)), ConsoleTheme.Muted, TextFormatFlags.NoPadding | TextFormatFlags.NoPrefix);
            };
            headerStatus.Font = ConsoleTheme.MonoSmall; headerStatus.ForeColor = ConsoleTheme.Muted; headerStatus.AutoSize = false; headerStatus.TextAlign = ContentAlignment.MiddleRight; headerStatus.Dock = DockStyle.Right; headerStatus.Width = 450; headerStatus.Padding = new Padding(0, 0, 12, 0); headerStatus.BackColor = Color.Transparent; header.Controls.Add(headerStatus);
            FlowLayoutPanel windowButtons = new FlowLayoutPanel(); windowButtons.Dock = DockStyle.Right; windowButtons.Width = 168; windowButtons.FlowDirection = FlowDirection.LeftToRight; windowButtons.WrapContents = false; windowButtons.Padding = new Padding(4, 23, 4, 0); windowButtons.BackColor = Color.Transparent;
            AddWindowButton(windowButtons, "–", "最小化", MinimizeWindow);
            AddWindowButton(windowButtons, "□", "全屏（最大化）", FullscreenWindow);
            AddWindowButton(windowButtons, "D", "默认窗口大小", DefaultWindow);
            AddWindowButton(windowButtons, "×", "退出软件", ExitWindow);
            header.Controls.Add(windowButtons);
            header.MouseDown += HeaderMouseDown;

            Panel side = new ConsoleBufferedPanel();
            sidePanel = side;
            side.Dock = DockStyle.Left; side.Width = 216; side.BackColor = ConsoleTheme.Panel;
            side.Paint += delegate(object s, PaintEventArgs e)
            {
                using (Pen p = new Pen(ConsoleTheme.Border, 1F)) e.Graphics.DrawLine(p, side.Width - 1, 0, side.Width - 1, side.Height);
                using (SolidBrush label = new SolidBrush(ConsoleTheme.Muted)) e.Graphics.DrawString("CONTROL DECK", ConsoleTheme.MonoSmall, label, 18 * uiScale, 14 * uiScale);
            };
            FlowLayoutPanel navHost = new FlowLayoutPanel(); navHost.Dock = DockStyle.Fill; navHost.FlowDirection = FlowDirection.TopDown; navHost.WrapContents = false; navHost.Padding = new Padding(12, 42, 12, 12); navHost.BackColor = Color.Transparent; side.Controls.Add(navHost);
            AddNavSection(navHost, "开始");
            AddNav(navHost, "dashboard", "总览");
            AddNavSection(navHost, "游戏");
            AddNav(navHost, "install", "安装与修复");
            AddNav(navHost, "bake", "组件工坊");
            AddNav(navHost, "mods", "Mod 管理器");
            AddNav(navHost, "settings", "游戏配置");
            AddNav(navHost, "keys", "按键映射");
            AddNavSection(navHost, "维护与高级");
            AddNav(navHost, "features", "星核自研优化");
            AddNav(navHost, "backup", "备份与回滚");
            AddNav(navHost, "advanced", "高级");

            Panel logPanelLocal = new ConsoleBufferedPanel();
            logPanel = logPanelLocal;
            logPanelLocal.Dock = DockStyle.Bottom; logPanelLocal.Height = logExpandedHeight; logPanelLocal.BackColor = ConsoleTheme.Background; logPanelLocal.Padding = new Padding(16, 32, 16, 8);
            logPanelLocal.Paint += delegate(object s, PaintEventArgs e)
            {
                Graphics g = e.Graphics;
                using (SolidBrush bg = new SolidBrush(ConsoleTheme.Background)) g.FillRectangle(bg, logPanelLocal.ClientRectangle);
                using (Pen p = new Pen(ConsoleTheme.Border)) g.DrawLine(p, 0, 0, logPanelLocal.Width, 0);
                using (SolidBrush b = new SolidBrush(ConsoleTheme.Accent)) g.FillRectangle(b, 16 * uiScale, 10 * uiScale, 3 * uiScale, 11 * uiScale);
                using (SolidBrush b = new SolidBrush(ConsoleTheme.Muted)) g.DrawString("LIVE OUTPUT  ·  日志", ConsoleTheme.MonoSmall, b, 26 * uiScale, 8 * uiScale);
            };
            logToggle = new ConsoleButton(); logToggle.Text = "收起"; logToggle.Width = 62; logToggle.Height = 24; logToggle.Font = ConsoleTheme.MonoSmall; logToggle.Click += delegate { ToggleLogPanel(); }; logPanelLocal.Controls.Add(logToggle);
            logView = new ConsoleLogView(log); logView.Dock = DockStyle.Fill; logPanelLocal.Controls.Add(logView);
            logPanelLocal.Resize += delegate
            {
                logToggle.Location = new Point(Math.Max(0, logPanelLocal.ClientSize.Width - (int)(16 * uiScale) - logToggle.Width), (int)(3 * uiScale));
                if (!logCollapsed) logExpandedHeight = logPanelLocal.Height;
            };

            content = new ConsoleBufferedPanel(); content.Dock = DockStyle.Fill; content.BackColor = ConsoleTheme.Background; content.Padding = new Padding(20);
            content.Paint += delegate(object s, PaintEventArgs e) { using (SolidBrush bg = new SolidBrush(ConsoleTheme.Background)) e.Graphics.FillRectangle(bg, content.ClientRectangle); };
            pages["dashboard"] = BuildDashboard(); pages["features"] = BuildFeatures(); pages["install"] = BuildInstall(); pages["bake"] = BuildBake(); pages["mods"] = BuildMods(); pages["settings"] = BuildSettings(); pages["keys"] = BuildKeybindPage(); pages["backup"] = BuildBackup(); pages["advanced"] = BuildAdvanced();
            foreach (Panel page in pages.Values) { page.Visible = false; content.Controls.Add(page); }

            logSplitter = new Splitter(); logSplitter.Dock = DockStyle.Bottom; logSplitter.Height = 5; logSplitter.BackColor = ConsoleTheme.Border; logSplitter.MinSize = 1; logSplitter.Cursor = Cursors.HSplit; logSplitter.SplitterMoved += delegate { if (!logCollapsed) logExpandedHeight = logPanelLocal.Height; };
            Controls.Add(content); Controls.Add(logSplitter); Controls.Add(logPanelLocal); Controls.Add(side); Controls.Add(header);
            content.BringToFront();
            navHost.BringToFront();
            ShowPage("dashboard");
        }

        private void ToggleLogPanel()
        {
            if (logPanel == null) return;
            if (logCollapsed)
            {
                logCollapsed = false; logPanel.Height = logExpandedHeight; logView.Visible = true; logSplitter.Visible = true; logToggle.Text = "收起";
            }
            else
            {
                logExpandedHeight = logPanel.Height; logCollapsed = true; logPanel.Height = 36; logView.Visible = false; logSplitter.Visible = false; logToggle.Text = "展开";
            }
            logToggle.Location = new Point(Math.Max(0, logPanel.ClientSize.Width - (int)(16 * uiScale) - logToggle.Width), (int)(3 * uiScale));
        }

        private Size ScaledClientSize(int width, int height)
        {
            try
            {
                using (Graphics g = CreateGraphics())
                {
                    float sx = Math.Max(1F, g.DpiX / 96F);
                    float sy = Math.Max(1F, g.DpiY / 96F);
                    return new Size((int)Math.Round(width * sx), (int)Math.Round(height * sy));
                }
            }
            catch { return new Size(width, height); }
        }

        private void AddNav(FlowLayoutPanel host, string key, string text)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = "    " + text; button.Width = 192; button.Height = 38; button.TextAlign = ContentAlignment.MiddleLeft; button.Margin = new Padding(0, 0, 0, 4); button.Font = ConsoleTheme.Body;
            button.Click += delegate { ShowPage(key); };
            nav[key] = button; host.Controls.Add(button);
        }

        private void AddNavSection(FlowLayoutPanel host, string text)
        {
            Label label = new Label(); label.Text = text; label.AutoSize = false; label.Width = 192; label.Height = 20; label.Margin = new Padding(2, 4, 0, 2); label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Muted; label.BackColor = Color.Transparent; label.TextAlign = ContentAlignment.MiddleLeft;
            host.Controls.Add(label);
        }

        private void ShowPage(string key)
        {
            Panel page;
            if (!pages.TryGetValue(key, out page)) return;
            activePage = key;
            foreach (KeyValuePair<string, Panel> pair in pages) pair.Value.Visible = pair.Key == key;
            foreach (KeyValuePair<string, ConsoleButton> pair in nav) { pair.Value.Primary = pair.Key == key; pair.Value.Invalidate(); }
            page.BringToFront();
            AnimatePageIn(page);
            Action refresh = delegate
            {
                if (IsDisposed) return;
                try
                {
                    if (key == "mods") LoadMods();
                    if (key == "features") RefreshFeaturesPage();
                    if (key == "settings") RefreshSettings();
                    if (key == "keys") RefreshKeybindPage();
                    if (key == "bake") RefreshComponents();
                    if (key == "backup") RefreshBackups();
                    if (key == "dashboard") RefreshHomeCards();
                }
                catch (Exception error) { log.Warn("页面刷新失败: " + error.Message); }
            };
            if (IsHandleCreated) BeginInvoke(refresh); else refresh();
        }

        private void RefreshStatus()
        {
            headerStatus.Text = "GAME: " + (IsGameRootValid() ? "READY" : (Directory.Exists(paths.GameRoot) ? "NOT_GAME" : "MISSING")) + "  //  CPU: " + SafeCpu();
            ApplyStatusLine();
            cpuLine.Text = "CPU: " + CpuStats.Topology() + "  //  " + (CpuTopology.Read().IsHybrid ? "Intel hybrid P/E, prefer performance core" : "unified topology, physical core preferred");
            RefreshHomeCards();
            if (installUpdateButton != null)
            {
                bool present = EngineVersion.ModPresent(paths);
                bool needs = EngineVersion.NeedsInstallOrUpdate(paths);
                installUpdateButton.Text = !present ? "一键安装" : (needs ? "一键更新 / 修复" : "已安装 · 最新");
            }
            if (uplinkPanel != null) RefreshUplinkReport();
            StartGitHubVersionCheck();
        }

        private bool IsGameRootValid() { return Directory.Exists(paths.GameRoot) && File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")); }
        private static string SafeCpu() { try { return CpuStats.Topology(); } catch { return "unknown"; } }
        private static string ShortHash(string path) { try { string h = FileTransaction.Sha256(path); return string.IsNullOrEmpty(h) ? "missing" : h.Substring(0, 12); } catch { return "error"; } }

        private void SetBusy(bool value)
        {
            busy = value;
            Cursor = value ? Cursors.WaitCursor : Cursors.Default;
            foreach (ConsoleButton button in nav.Values) button.Enabled = !value;
            SetActionButtons(!value);
        }

        private void RunBackground(string name, Action work)
        {
            if (busy) { log.Warn("已有任务正在执行: " + name); return; }
            SetBusy(true);
            log.Info("任务开始: " + name);
            Thread thread = new Thread(delegate() {
                try { work(); log.Info("任务完成: " + name); }
                catch (Exception error) { log.Error(name + " 失败: " + error.Message); }
                finally { try { BeginInvoke((Action)(delegate { SetBusy(false); RefreshStatus(); })); } catch { } }
            });
            thread.IsBackground = true; thread.Start();
        }
    }
}
