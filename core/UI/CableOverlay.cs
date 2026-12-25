using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Click-through layered window that paints the animated data cable between the main menu and the connector window.</summary>
    internal sealed class CableOverlay : Form
    {
        private readonly Form ownerForm;
        private readonly Func<Point> sourcePoint;
        private readonly Func<Point> targetPoint;
        private readonly Func<Rectangle> occluder;
        private Bitmap buffer;
        private float phase;
        private bool active = true;
        private bool motionEnabled = true;

        public CableOverlay(Form owner, Func<Point> source, Func<Point> target, Func<Rectangle> occluder = null)
        {
            ownerForm = owner; sourcePoint = source; targetPoint = target; this.occluder = occluder;
            FormBorderStyle = FormBorderStyle.None; StartPosition = FormStartPosition.Manual; ShowInTaskbar = false;
            MinimizeBox = false; MaximizeBox = false; ControlBox = false; ShowIcon = false; Text = string.Empty;
            BackColor = Color.Black; Owner = owner; Enabled = false; TabStop = false;
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
        }

        protected override bool ShowWithoutActivation { get { return true; } }
        public bool ClipsOccluder { get { return occluder != null; } }

        protected override CreateParams CreateParams
        {
            get
            {
                CreateParams cp = base.CreateParams;
                cp.ExStyle |= 0x00000020 | 0x00080000 | 0x08000000 | 0x00000080;
                return cp;
            }
        }

        public void SetActive(bool value)
        {
            active = value;
            if (!active && Visible) Hide();
        }

        public void StartOverlay()
        {
            if (!ownerForm.IsHandleCreated || ownerForm.WindowState == FormWindowState.Minimized || !ownerForm.Visible) return;
            if (!IsHandleCreated) CreateControl();
            if (!Visible) Show();
            SyncAndRender();
        }

        public void StopOverlay() { if (Visible) Hide(); }

        public void SetMotionEnabled(bool value)
        {
            if (motionEnabled == value) return;
            motionEnabled = value;
            SyncAndRender();
        }

        public void AdvanceAndRender()
        {
            if (!motionEnabled) return;
            phase += 0.055F; if (phase > 1000F) phase = 0F;
            SyncAndRender();
        }

        public void SyncAndRender()
        {
            if (IsDisposed || ownerForm == null || ownerForm.IsDisposed) return;
            if (!active || !ownerForm.Visible || ownerForm.WindowState == FormWindowState.Minimized)
            {
                if (Visible) Hide();
                return;
            }
            if (!IsHandleCreated || !ownerForm.IsHandleCreated) return;
            try
            {
                Point s = sourcePoint(); Point t = targetPoint();
                int dx = Math.Max(48, Math.Abs(t.X - s.X) / 2 + 24);
                int dir = t.X >= s.X ? 1 : -1;
                Point c1 = new Point(s.X + dir * dx, s.Y); Point c2 = new Point(t.X - dir * dx, t.Y);
                int left = Math.Min(Math.Min(s.X, t.X), Math.Min(c1.X, c2.X)) - 18;
                int top = Math.Min(Math.Min(s.Y, t.Y), Math.Min(c1.Y, c2.Y)) - 18;
                int right = Math.Max(Math.Max(s.X, t.X), Math.Max(c1.X, c2.X)) + 18;
                int bottom = Math.Max(Math.Max(s.Y, t.Y), Math.Max(c1.Y, c2.Y)) + 18;
                Rectangle viewport = new Rectangle(left, top, Math.Max(1, right - left), Math.Max(1, bottom - top));
                Rectangle screen = SystemInformation.VirtualScreen; viewport.Intersect(screen);
                if (viewport.Width <= 2 || viewport.Height <= 2) return;
                if (!Visible) Show();
                if (buffer == null || buffer.Width != viewport.Width || buffer.Height != viewport.Height)
                {
                    if (buffer != null) buffer.Dispose();
                    buffer = new Bitmap(viewport.Width, viewport.Height, PixelFormat.Format32bppPArgb);
                }
                Rectangle cover = Rectangle.Empty;
                try { if (occluder != null) cover = occluder(); } catch { cover = Rectangle.Empty; }
                using (Graphics g = Graphics.FromImage(buffer))
                {
                    g.Clear(Color.Transparent); g.SmoothingMode = SmoothingMode.AntiAlias;
                    if (cover.Width > 0 && cover.Height > 0)
                    {
                        cover.Offset(-viewport.X, -viewport.Y);
                        using (Region clip = new Region(new Rectangle(0, 0, viewport.Width, viewport.Height)))
                        {
                            clip.Exclude(cover);
                            g.SetClip(clip, CombineMode.Replace);
                        }
                    }
                    Point ls = new Point(s.X - viewport.X, s.Y - viewport.Y);
                    Point lt = new Point(t.X - viewport.X, t.Y - viewport.Y);
                    PaintCable(g, ls, lt, dx, dir);
                }
                UpdateLayered(buffer, viewport.Location, viewport.Size);
            }
            catch { }
        }

        private void PaintCable(Graphics g, Point s, Point t, int dx, int dir)
        {
            Point c1 = new Point(s.X + dir * dx, s.Y); Point c2 = new Point(t.X - dir * dx, t.Y);
            float k = 1.4F;
            using (GraphicsPath path = new GraphicsPath())
            {
                path.AddBezier(s, c1, c2, t);
                using (Pen glow = new Pen(Color.FromArgb(26, ConsoleTheme.Accent), 12F * k)) { glow.LineJoin = LineJoin.Round; glow.StartCap = LineCap.Round; glow.EndCap = LineCap.Round; g.DrawPath(glow, path); }
                using (Pen halo = new Pen(Color.FromArgb(68, ConsoleTheme.Accent), 5F * k)) { halo.LineJoin = LineJoin.Round; halo.StartCap = LineCap.Round; halo.EndCap = LineCap.Round; g.DrawPath(halo, path); }
                using (Pen core = new Pen(Color.FromArgb(220, ConsoleTheme.Accent), 2.2F * k)) { core.LineJoin = LineJoin.Round; core.StartCap = LineCap.Round; core.EndCap = LineCap.Round; g.DrawPath(core, path); }
            }
            if (motionEnabled)
            {
                for (int i = 0; i < 4; i++)
                {
                    float t01 = (phase + i * 0.25F) % 1F;
                    PointF p = Bezier(s, c1, c2, t, t01);
                    using (SolidBrush glowDot = new SolidBrush(Color.FromArgb(70, ConsoleTheme.Accent2))) g.FillEllipse(glowDot, p.X - 6F * k, p.Y - 6F * k, 12F * k, 12F * k);
                    using (SolidBrush dot = new SolidBrush(Color.FromArgb(245, ConsoleTheme.Accent2))) g.FillEllipse(dot, p.X - 2.4F * k, p.Y - 2.4F * k, 4.8F * k, 4.8F * k);
                }
            }
            DrawPort(g, s, k); DrawPort(g, t, k);
        }

        private static void DrawPort(Graphics g, Point p, float k)
        {
            using (SolidBrush halo = new SolidBrush(Color.FromArgb(45, ConsoleTheme.Accent))) g.FillEllipse(halo, p.X - 11F * k, p.Y - 11F * k, 22F * k, 22F * k);
            using (SolidBrush fill = new SolidBrush(ConsoleTheme.Background)) g.FillEllipse(fill, p.X - 6F * k, p.Y - 6F * k, 12F * k, 12F * k);
            using (Pen ring = new Pen(ConsoleTheme.Accent2, 1.8F * k)) g.DrawEllipse(ring, p.X - 6F * k, p.Y - 6F * k, 12F * k, 12F * k);
            using (SolidBrush core = new SolidBrush(ConsoleTheme.Accent2)) g.FillEllipse(core, p.X - 2F * k, p.Y - 2F * k, 4F * k, 4F * k);
        }

        private static PointF Bezier(Point s, Point c1, Point c2, Point t, float u)
        {
            float v = 1F - u;
            float x = v * v * v * s.X + 3F * v * v * u * c1.X + 3F * v * u * u * c2.X + u * u * u * t.X;
            float y = v * v * v * s.Y + 3F * v * v * u * c1.Y + 3F * v * u * u * c2.Y + u * u * u * t.Y;
            return new PointF(x, y);
        }

        private void UpdateLayered(Bitmap bitmap, Point location, Size size)
        {
            IntPtr screenDc = GetDC(IntPtr.Zero);
            IntPtr memDc = CreateCompatibleDC(screenDc);
            IntPtr hBitmap = IntPtr.Zero; IntPtr oldBitmap = IntPtr.Zero;
            try
            {
                hBitmap = bitmap.GetHbitmap(Color.FromArgb(0));
                oldBitmap = SelectObject(memDc, hBitmap);
                Size bitmapSize = new Size(bitmap.Width, bitmap.Height);
                Point source = Point.Empty;
                BlendFunction blend = new BlendFunction { BlendOp = 0, BlendFlags = 0, SourceConstantAlpha = 255, AlphaFormat = 1 };
                UpdateLayeredWindow(Handle, screenDc, ref location, ref bitmapSize, memDc, ref source, 0, ref blend, 2);
            }
            finally
            {
                if (hBitmap != IntPtr.Zero) { SelectObject(memDc, oldBitmap); DeleteObject(hBitmap); }
                DeleteDC(memDc); ReleaseDC(IntPtr.Zero, screenDc);
            }
        }

        [StructLayout(LayoutKind.Sequential, Pack = 1)] private struct BlendFunction { public byte BlendOp; public byte BlendFlags; public byte SourceConstantAlpha; public byte AlphaFormat; }
        [DllImport("user32.dll")] private static extern IntPtr GetDC(IntPtr hWnd);
        [DllImport("user32.dll")] private static extern int ReleaseDC(IntPtr hWnd, IntPtr hDc);
        [DllImport("gdi32.dll")] private static extern IntPtr CreateCompatibleDC(IntPtr hDc);
        [DllImport("gdi32.dll")] private static extern bool DeleteDC(IntPtr hDc);
        [DllImport("gdi32.dll")] private static extern IntPtr SelectObject(IntPtr hDc, IntPtr hObject);
        [DllImport("gdi32.dll")] private static extern bool DeleteObject(IntPtr hObject);
        [DllImport("user32.dll", SetLastError = true)] private static extern bool UpdateLayeredWindow(IntPtr hwnd, IntPtr hdcDst, ref Point pptDst, ref Size psize, IntPtr hdcSrc, ref Point pptSrc, int crKey, ref BlendFunction pblend, int dwFlags);
    }
}
