using System;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using System.Runtime.InteropServices;

namespace GalaxyKernelCore.UI
{
    /// <summary>Independent always-linked connector window: drag anywhere on the desktop, resize, remembers geometry.</summary>
    internal sealed class ConsoleUplinkWindow : Form
    {
        public readonly ConsoleUplinkPanel Panel;
        public event Action GeometryChanged;
        private readonly float scale;
        private int expandedWidth; private int expandedHeight;
        [DllImport("user32.dll")] private static extern bool ReleaseCapture();
        [DllImport("user32.dll")] private static extern IntPtr SendMessage(IntPtr hWnd, int msg, IntPtr wParam, IntPtr lParam);
        private bool loaded;

        public ConsoleUplinkWindow(Form owner, float dpiScale)
        {
            scale = Math.Max(0.75F, Math.Min(3F, dpiScale));
            AutoScaleMode = AutoScaleMode.None; FormBorderStyle = FormBorderStyle.None; ShowInTaskbar = false;
            Owner = owner; TopMost = false;
            StartPosition = FormStartPosition.Manual; BackColor = ConsoleTheme.Background; Padding = Padding.Empty;
            Text = "StarCore Uplink"; DoubleBuffered = true;
            Panel = new ConsoleUplinkPanel(); Panel.Dock = DockStyle.Fill; Controls.Add(Panel);
            Panel.MouseDown += PanelMouseDown; Panel.MouseMove += PanelMouseMove;
            Panel.CollapseButton.Click += delegate { ToggleCollapsed(); };
            LoadState(owner);
            FormClosing += delegate { SaveState(); };
        }

        protected override bool ShowWithoutActivation { get { return true; } }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            if (Panel.Collapsed) ApplyCollapsedGeometry();
        }

        protected override void OnShown(EventArgs e)
        {
            base.OnShown(e);
            if (Panel.Collapsed) ApplyCollapsedGeometry();
            else Panel.LayoutControls();
        }

        private Point GripCenter()
        {
            float k = Panel.ScaleFactor; return new Point(Panel.Width - (int)(16F * k), Panel.Height - (int)(16F * k));
        }

        private bool InGrip(Point panelPoint)
        {
            if (Panel.Collapsed) return false;
            float k = Panel.ScaleFactor; int size = (int)(30F * k);
            return panelPoint.X >= Panel.Width - size && panelPoint.Y >= Panel.Height - size;
        }

        private void PanelMouseDown(object sender, MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            if (!Panel.Collapsed && InGrip(e.Location)) { BeginNativeResize(); return; }
            BeginNativeMove();
        }

        private void PanelMouseMove(object sender, MouseEventArgs e)
        {
            Panel.Cursor = Panel.Collapsed ? Cursors.Hand : (InGrip(e.Location) ? Cursors.SizeNWSE : Cursors.SizeAll);
        }

        private void BeginNativeMove()
        {
            Point start = Cursor.Position;
            Timer sync = new Timer(); sync.Interval = 25; sync.Tick += delegate { RaiseGeometry(); }; sync.Start();
            try { ReleaseCapture(); SendMessage(Handle, 0x00A1, (IntPtr)0x0002, IntPtr.Zero); }
            catch { }
            finally { sync.Stop(); sync.Dispose(); }
            bool moved = Math.Abs(Cursor.Position.X - start.X) > 4 * scale || Math.Abs(Cursor.Position.Y - start.Y) > 4 * scale;
            if (!moved && Panel.Collapsed) { ToggleCollapsed(); return; }
            if (!Panel.Collapsed) { expandedWidth = Width; expandedHeight = Height; }
            SaveState(); RaiseGeometry();
        }

        private void BeginNativeResize()
        {
            try { ReleaseCapture(); SendMessage(Handle, 0x00A1, (IntPtr)17, IntPtr.Zero); }
            catch { }
            finally
            {
                if (!Panel.Collapsed) { expandedWidth = Width; expandedHeight = Height; }
                SaveState(); RaiseGeometry();
            }
        }

        private void RaiseGeometry() { Action handler = GeometryChanged; if (handler != null) handler(); }

        public void ToggleCollapsed()
        {
            bool collapse = !Panel.Collapsed;
            if (collapse)
            {
                expandedWidth = Width; expandedHeight = Height;
                ApplyCollapsedGeometry();
            }
            else
            {
                ApplyBallRegion(false);
                Panel.SetCollapsed(false);
                MinimumSize = new Size((int)(360 * scale), (int)(ConsoleUplinkPanel.MinBaseHeight * scale));
                MaximumSize = new Size((int)(800 * scale), (int)(1000 * scale));
                Size = new Size(Math.Max((int)(360 * scale), expandedWidth), Math.Max((int)(ConsoleUplinkPanel.MinBaseHeight * scale), expandedHeight));
            }
            SaveState(); RaiseGeometry();
        }

        private void ApplyCollapsedGeometry()
        {
            int ball = Math.Max(24, (int)Math.Round(ConsoleUplinkPanel.CollapsedSize * scale));
            MinimumSize = Size.Empty; MaximumSize = Size.Empty;
            Panel.SetCollapsed(true);
            Size = new Size(ball, ball);
            ApplyBallRegion(true);
            Panel.LayoutControls();
        }

        private void ApplyBallRegion(bool ball)
        {
            try
            {
                Region old = Region; Region = null; if (old != null) old.Dispose();
                if (!ball) return;
                using (System.Drawing.Drawing2D.GraphicsPath path = new System.Drawing.Drawing2D.GraphicsPath())
                {
                    path.AddEllipse(0, 0, Math.Max(1, Width - 1), Math.Max(1, Height - 1));
                    Region = new Region(path);
                }
            }
            catch { }
        }

        public Point PortScreenPoint()
        {
            if (Panel.Collapsed) return Panel.PointToScreen(new Point(Panel.Width / 2, Panel.Height / 2));
            Point origin = Panel.PointToScreen(Point.Empty);
            return new Point(origin.X - 16, origin.Y + Panel.Height / 2);
        }

        public void SaveState()
        {
            try
            {
                if (!loaded) return;
                int ew = Panel.Collapsed ? Math.Max(expandedWidth, (int)(360 * scale)) : Width;
                int eh = Panel.Collapsed ? Math.Max(expandedHeight, (int)(ConsoleUplinkPanel.MinBaseHeight * scale)) : Height;
                int wLogical = (int)Math.Round(ew / scale);
                int hLogical = (int)Math.Round(eh / scale);
                File.WriteAllLines(StatePath(), new string[] { "v=2", "x=" + Left, "y=" + Top, "w=" + wLogical, "h=" + hLogical, "collapsed=" + (Panel.Collapsed ? "1" : "0") });
            }
            catch { }
        }

        private void LoadState(Form owner)
        {
            int x = owner.Left + (int)(232 * scale); int y = owner.Top + (int)(96 * scale);
            int wLogical = 440; int hLogical = 680; bool collapsed = false; bool hasVersion = false;
            try
            {
                string file = StatePath();
                if (File.Exists(file))
                {
                    foreach (string line in File.ReadAllLines(file))
                    {
                        int eq = line.IndexOf('='); if (eq <= 0) continue;
                        string key = line.Substring(0, eq).Trim(); string value = line.Substring(eq + 1).Trim(); int n;
                        if (key == "x" && int.TryParse(value, out n)) x = n;
                        else if (key == "y" && int.TryParse(value, out n)) y = n;
                        else if (key == "w" && int.TryParse(value, out n)) wLogical = n;
                        else if (key == "h" && int.TryParse(value, out n)) hLogical = n;
                        else if (key == "collapsed") collapsed = value == "1" || value.Equals("true", StringComparison.OrdinalIgnoreCase);
                        else if (key == "v" && value == "2") hasVersion = true;
                    }
                }
            }
            catch { }
            if (!hasVersion) { wLogical = 440; hLogical = 680; }
            Rectangle screen = SystemInformation.VirtualScreen;
            int maxW = Math.Max(360, Math.Min(800, (int)(screen.Width / scale) - 8));
            int maxH = Math.Max(640, Math.Min(1000, (int)(screen.Height / scale) - 8));
            if (wLogical < 360) wLogical = 360; if (wLogical > maxW) wLogical = maxW;
            if (hLogical < 640) hLogical = 640; if (hLogical > maxH) hLogical = maxH;
            int physicalW = (int)Math.Round(wLogical * scale); int physicalH = (int)Math.Round(hLogical * scale);
            expandedWidth = physicalW; expandedHeight = physicalH;
            int ball = Math.Max(24, (int)Math.Round(ConsoleUplinkPanel.CollapsedSize * scale));
            if (collapsed)
            {
                MinimumSize = Size.Empty; MaximumSize = Size.Empty;
                Size = new Size(ball, ball);
                Panel.SetCollapsed(true); ApplyBallRegion(true);
            }
            else
            {
                MinimumSize = new Size((int)(360 * scale), (int)(ConsoleUplinkPanel.MinBaseHeight * scale));
                MaximumSize = new Size((int)(800 * scale), (int)(1000 * scale));
                Size = new Size(physicalW, physicalH);
            }
            int currentW = Size.Width; int currentH = Size.Height;
            int clampedX = currentW <= screen.Width ? Math.Max(screen.Left, Math.Min(screen.Right - currentW, x)) : screen.Left;
            int clampedY = currentH <= screen.Height ? Math.Max(screen.Top, Math.Min(screen.Bottom - currentH, y)) : screen.Top;
            Location = new Point(clampedX, clampedY);
            loaded = true;
        }

        private static string StatePath()
        {
            string overridePath = Environment.GetEnvironmentVariable("GALAXYKERNEL_UPLINK_STATE");
            if (!string.IsNullOrEmpty(overridePath)) return overridePath;
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            Directory.CreateDirectory(dir); return Path.Combine(dir, "uplink-state.txt");
        }
    }
}
