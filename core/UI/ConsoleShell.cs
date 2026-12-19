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
    internal sealed partial class ConsoleShell : Form
    {
        private PathOptions paths;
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
        private bool busy;

        public ConsoleShell(string[] args, bool autoInstall)
        {
            this.autoInstall = autoInstall;
            paths = PathOptions.Detect(args);
            Text = "StarCore Engine 0.50 // Terminal UI";
            ClientSize = new Size(1220, 840);
            MinimumSize = new Size(1060, 720);
            StartPosition = FormStartPosition.CenterScreen;
            FormBorderStyle = FormBorderStyle.None;
            MaximizeBox = false; MinimizeBox = false;
            Padding = new Padding(6);
            AutoScaleMode = AutoScaleMode.Dpi;
            BackColor = ConsoleTheme.Background;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
            DoubleBuffered = true;
            TlsBootstrap.EnsureInitialized();
            ComponentManager.Progress = delegate(string text, int percent) { log.Info("组件: " + text + (percent > 0 ? " (" + percent + "%)" : string.Empty)); };
            BuildShell();
            RefreshStatus();
            log.Info("StarCore Engine 控制台已启动");
            Shown += delegate
            {
                if (this.autoInstall) RunInstall();
                if (Array.IndexOf(args, "--smoke-pages") >= 0) { ShowPage("mods"); ShowPage("settings"); ShowPage("bake"); ShowPage("backup"); ShowPage("advanced"); ShowPage("dashboard"); }
                if (Array.IndexOf(args, "--smoke-ui") >= 0)
                {
                    log.Info("UI_SMOKE_OK");
                    System.Windows.Forms.Timer smokeTimer = new System.Windows.Forms.Timer(); smokeTimer.Interval = 150;
                    smokeTimer.Tick += delegate { smokeTimer.Stop(); Close(); };
                    smokeTimer.Start();
                }
            };
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            using (LinearGradientBrush brush = new LinearGradientBrush(ClientRectangle, ConsoleTheme.BackgroundTop, ConsoleTheme.BackgroundBottom, 55F)) e.Graphics.FillRectangle(brush, ClientRectangle);
            using (Pen border = new Pen(ConsoleTheme.Border, 1F)) e.Graphics.DrawRectangle(border, 0, 0, Width - 1, Height - 1);
        }

        private void AddWindowButton(FlowLayoutPanel host, string text, string tip, Action action)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Width = 36; button.Height = 26; button.Font = ConsoleTheme.MonoSmall; button.Margin = new Padding(2, 0, 2, 0); button.TabStop = false;
            ToolTip tooltip = new ToolTip(); tooltip.SetToolTip(button, tip);
            button.Click += delegate { action(); }; host.Controls.Add(button);
        }

        private void MinimizeWindow() { WindowState = FormWindowState.Minimized; }
        private void FullscreenWindow() { WindowState = FormWindowState.Maximized; }
        private void DefaultWindow() { WindowState = FormWindowState.Normal; ClientSize = new Size(1220, 840); CenterToScreen(); }
        private void ExitWindow() { Close(); }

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

        [DllImport("user32.dll")] private static extern bool ReleaseCapture();
        [DllImport("user32.dll")] private static extern IntPtr SendMessage(IntPtr hWnd, int msg, int wParam, int lParam);

        private void BuildShell()
        {
            Panel header = new Panel();
            header.Dock = DockStyle.Top; header.Height = 62; header.BackColor = ConsoleTheme.Panel; header.Paint += delegate(object s, PaintEventArgs e) { using (LinearGradientBrush b = new LinearGradientBrush(header.ClientRectangle, Color.FromArgb(240, 30, 36, 54), Color.FromArgb(235, 17, 21, 31), 90F)) e.Graphics.FillRectangle(b, header.ClientRectangle); using (Pen p = new Pen(ConsoleTheme.Border)) e.Graphics.DrawLine(p, 0, header.Height - 1, header.Width, header.Height - 1); using (Pen glow = new Pen(Color.FromArgb(90, ConsoleTheme.Accent))) e.Graphics.DrawLine(glow, 0, header.Height - 2, header.Width, header.Height - 2); };
            Label title = new Label(); title.Text = "STARCORE ENGINE // 0.50.1"; title.Font = ConsoleTheme.Title; title.ForeColor = ConsoleTheme.Accent; title.AutoSize = true; title.Location = new Point(18, 12); header.Controls.Add(title);
            Label subtitle = new Label(); subtitle.Text = "Starsector 0.98a-RC8  //  terminal-style control panel (GUI)"; subtitle.Font = ConsoleTheme.MonoSmall; subtitle.ForeColor = ConsoleTheme.Muted; subtitle.AutoSize = true; subtitle.Location = new Point(20, 38); header.Controls.Add(subtitle);
            headerStatus.Font = ConsoleTheme.MonoSmall; headerStatus.ForeColor = ConsoleTheme.Muted; headerStatus.AutoSize = false; headerStatus.TextAlign = ContentAlignment.MiddleRight; headerStatus.Dock = DockStyle.Right; headerStatus.Width = 380; headerStatus.Padding = new Padding(0, 0, 12, 0); header.Controls.Add(headerStatus);
            FlowLayoutPanel windowButtons = new FlowLayoutPanel(); windowButtons.Dock = DockStyle.Right; windowButtons.Width = 168; windowButtons.FlowDirection = FlowDirection.LeftToRight; windowButtons.WrapContents = false; windowButtons.Padding = new Padding(4, 14, 4, 0); windowButtons.BackColor = ConsoleTheme.Panel;
            AddWindowButton(windowButtons, "_", "最小化", MinimizeWindow);
            AddWindowButton(windowButtons, "[]", "全屏（最大化）", FullscreenWindow);
            AddWindowButton(windowButtons, "D", "默认窗口大小", DefaultWindow);
            AddWindowButton(windowButtons, "X", "退出软件", ExitWindow);
            header.Controls.Add(windowButtons);
            header.MouseDown += HeaderMouseDown;

            Panel side = new Panel(); side.Dock = DockStyle.Left; side.Width = 188; side.BackColor = ConsoleTheme.Panel; side.Paint += delegate(object s, PaintEventArgs e) { using (LinearGradientBrush b = new LinearGradientBrush(side.ClientRectangle, Color.FromArgb(235, 22, 27, 40), Color.FromArgb(235, 13, 16, 24), 90F)) e.Graphics.FillRectangle(b, side.ClientRectangle); using (Pen p = new Pen(ConsoleTheme.Border)) e.Graphics.DrawLine(p, side.Width - 1, 0, side.Width - 1, side.Height); };
            FlowLayoutPanel navHost = new FlowLayoutPanel(); navHost.Dock = DockStyle.Fill; navHost.FlowDirection = FlowDirection.TopDown; navHost.WrapContents = false; navHost.Padding = new Padding(12, 14, 12, 12); side.Controls.Add(navHost);
            AddNav(navHost, "dashboard", "> 总览");
            AddNav(navHost, "install", "+ 安装与修复");
            AddNav(navHost, "bake", "* 烘焙工作台");
            AddNav(navHost, "mods", "# Mod 管理器");
            AddNav(navHost, "settings", "@ 游戏配置");
            AddNav(navHost, "backup", "& 备份与回滚");
            AddNav(navHost, "advanced", "! 高级");

            Panel logPanel = new Panel(); logPanel.Dock = DockStyle.Bottom; logPanel.Height = 168; logPanel.BackColor = ConsoleTheme.Background; logPanel.Padding = new Padding(12, 24, 12, 8); logPanel.Paint += delegate(object s, PaintEventArgs e) { using (LinearGradientBrush bg = new LinearGradientBrush(logPanel.ClientRectangle, Color.FromArgb(235, 17, 20, 30), Color.FromArgb(238, 11, 13, 20), 90F)) e.Graphics.FillRectangle(bg, logPanel.ClientRectangle); using (Pen p = new Pen(ConsoleTheme.Border)) { e.Graphics.DrawLine(p, 0, 0, logPanel.Width, 0); } using (SolidBrush b = new SolidBrush(ConsoleTheme.Muted)) e.Graphics.DrawString("LOG // live output", ConsoleTheme.MonoSmall, b, 12, 5); };
            logView = new ConsoleLogView(log); logView.Dock = DockStyle.Fill; logPanel.Controls.Add(logView);

            content = new Panel(); content.Dock = DockStyle.Fill; content.BackColor = ConsoleTheme.Background; content.Padding = new Padding(16);
            pages["dashboard"] = BuildDashboard(); pages["install"] = BuildInstall(); pages["bake"] = BuildBake(); pages["mods"] = BuildMods(); pages["settings"] = BuildSettings(); pages["backup"] = BuildBackup(); pages["advanced"] = BuildAdvanced();
            foreach (Panel page in pages.Values) { page.Visible = false; content.Controls.Add(page); }
            Controls.Add(content); Controls.Add(logPanel); Controls.Add(side); Controls.Add(header);
            content.BringToFront();
            navHost.BringToFront();
            ShowPage("dashboard");
        }

        private void AddNav(FlowLayoutPanel host, string key, string text)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Width = 160; button.Height = 34; button.TextAlign = ContentAlignment.MiddleLeft; button.Margin = new Padding(0, 0, 0, 8);
            button.Click += delegate { ShowPage(key); };
            nav[key] = button; host.Controls.Add(button);
        }

        private void ShowPage(string key)
        {
            Panel page;
            if (!pages.TryGetValue(key, out page)) return;
            foreach (KeyValuePair<string, Panel> pair in pages) pair.Value.Visible = pair.Key == key;
            foreach (KeyValuePair<string, ConsoleButton> pair in nav) { pair.Value.Primary = pair.Key == key; pair.Value.Invalidate(); }
            if (key == "mods") LoadMods();
            if (key == "settings") RefreshSettings();
            if (key == "bake") RefreshComponents();
            if (key == "backup") RefreshBackups();
        }

        private void RefreshStatus()
        {
            headerStatus.Text = "GAME: " + (Directory.Exists(paths.GameRoot) ? "READY" : "MISSING") + "  //  CPU: " + SafeCpu();
            statusLine.Text = "游戏目录: " + paths.GameRoot + "\r\n发布包目录: " + paths.PackageRoot + "\r\nJava 28: " + (File.Exists(paths.JavaExe) ? paths.JavaExe : "缺失") + "\r\nLive JAR: " + ShortHash(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")) + "\r\nAgent: " + ShortHash(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"));
            cpuLine.Text = "CPU: " + CpuStats.Topology() + "  //  " + (CpuTopology.Read().IsHybrid ? "Intel hybrid P/E, prefer performance core" : "unified topology, lowest-load core");
        }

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
