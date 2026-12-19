using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore
{
    internal static class UiTheme
    {
        public static readonly Color Background = Color.FromArgb(239, 243, 249);
        public static readonly Color Surface = Color.White;
        public static readonly Color Navy = Color.FromArgb(13, 27, 52);
        public static readonly Color Navy2 = Color.FromArgb(25, 51, 92);
        public static readonly Color Primary = Color.FromArgb(46, 104, 196);
        public static readonly Color PrimaryHover = Color.FromArgb(64, 124, 218);
        public static readonly Color PrimaryDown = Color.FromArgb(35, 83, 163);
        public static readonly Color Accent = Color.FromArgb(38, 196, 170);
        public static readonly Color Text = Color.FromArgb(25, 38, 62);
        public static readonly Color Muted = Color.FromArgb(104, 119, 146);
        public static readonly Color Border = Color.FromArgb(215, 224, 238);
        public static readonly Color Success = Color.FromArgb(18, 155, 110);
        public static readonly Color Disabled = Color.FromArgb(176, 186, 202);
        public static readonly Font Body = new Font("Microsoft YaHei UI", 9F);
        public static readonly Font BodyBold = new Font("Microsoft YaHei UI", 9F, FontStyle.Bold);
        public static readonly Font Small = new Font("Microsoft YaHei UI", 8.5F);
        public static readonly Font Title = new Font("Microsoft YaHei UI", 15F, FontStyle.Bold);
        public static readonly Font Hero = new Font("Microsoft YaHei UI", 18F, FontStyle.Bold);
        public static readonly Font Metric = new Font("Microsoft YaHei UI", 22F, FontStyle.Bold);
        public static readonly Font Button = new Font("Microsoft YaHei UI", 9F, FontStyle.Bold);

        public static GraphicsPath Rounded(Rectangle rect, int radius)
        {
            GraphicsPath path = new GraphicsPath();
            int diameter = Math.Max(1, radius * 2);
            if (rect.Width <= 0 || rect.Height <= 0) return path;
            path.AddArc(rect.X, rect.Y, diameter, diameter, 180, 90);
            path.AddArc(rect.Right - diameter, rect.Y, diameter, diameter, 270, 90);
            path.AddArc(rect.Right - diameter, rect.Bottom - diameter, diameter, diameter, 0, 90);
            path.AddArc(rect.X, rect.Bottom - diameter, diameter, diameter, 90, 90);
            path.CloseFigure();
            return path;
        }
    }

    internal sealed class ModernButton : Button
    {
        public Color AccentColor = UiTheme.Primary;
        public int CornerRadius = 10;
        private bool hover;
        private bool down;

        public ModernButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            FlatStyle = FlatStyle.Flat; FlatAppearance.BorderSize = 0; BackColor = Color.Transparent; ForeColor = Color.White;
            Font = UiTheme.Button; Cursor = Cursors.Hand; TabStop = true;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; down = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { down = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { down = false; Invalidate(); base.OnMouseUp(e); }
        protected override void OnEnabledChanged(EventArgs e) { Invalidate(); base.OnEnabledChanged(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics graphics = e.Graphics;
            graphics.SmoothingMode = SmoothingMode.AntiAlias;
            graphics.Clear(Parent != null ? Parent.BackColor : UiTheme.Background);
            Color fill = !Enabled ? UiTheme.Disabled : down ? UiTheme.PrimaryDown : hover ? UiTheme.PrimaryHover : AccentColor;
            using (GraphicsPath path = UiTheme.Rounded(new Rectangle(0, 0, Width - 1, Height - 1), CornerRadius))
            using (SolidBrush brush = new SolidBrush(fill))
            {
                graphics.FillPath(brush, path);
            }
            TextRenderer.DrawText(graphics, Text, Font, ClientRectangle, Color.White,
                TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
            if (Focused && ShowFocusCues)
            {
                using (Pen pen = new Pen(Color.FromArgb(140, 255, 255, 255))) { pen.DashStyle = DashStyle.Dot; graphics.DrawRectangle(pen, 4, 4, Width - 9, Height - 9); }
            }
        }
    }

    internal sealed class HeaderPanel : Panel
    {
        public string TitleText = "Galaxy Kernel 核心管理器";
        public string SubtitleText = "全核性能 · 组件烘焙 · 安装与硬件监控";
        public string VersionText = "v0.49.2";

        public HeaderPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            Height = 96;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            using (LinearGradientBrush brush = new LinearGradientBrush(ClientRectangle, UiTheme.Navy, UiTheme.Navy2, 0F))
                g.FillRectangle(brush, ClientRectangle);
            using (SolidBrush soft = new SolidBrush(Color.FromArgb(22, 80, 150, 240)))
            {
                g.FillEllipse(soft, Width - 260, -100, 360, 300);
                g.FillEllipse(soft, Width - 130, 30, 220, 220);
            }
            using (SolidBrush teal = new SolidBrush(Color.FromArgb(40, UiTheme.Accent)))
            {
                g.FillEllipse(teal, Width - 210, 54, 110, 110);
            }
            g.FillEllipse(new SolidBrush(Color.FromArgb(255, 255, 255, 18)), 24, 21, 54, 54);
            using (SolidBrush badge = new SolidBrush(Color.FromArgb(30, UiTheme.Primary))) g.FillEllipse(badge, 24, 21, 54, 54);
            using (Pen ring = new Pen(Color.FromArgb(130, UiTheme.Accent), 2F)) g.DrawEllipse(ring, 24, 21, 54, 54);
            TextRenderer.DrawText(g, "GK", new Font("Segoe UI", 16F, FontStyle.Bold), new Rectangle(24, 21, 54, 54), Color.White,
                TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
            TextRenderer.DrawText(g, TitleText, UiTheme.Hero, new Point(96, 18), Color.White);
            TextRenderer.DrawText(g, SubtitleText, UiTheme.Small, new Point(98, 54), Color.FromArgb(186, 205, 232));
            TextRenderer.DrawText(g, VersionText, UiTheme.Small, new Rectangle(Width - 150, 22, 126, 22), Color.FromArgb(186, 205, 232),
                TextFormatFlags.Right | TextFormatFlags.VerticalCenter);
            using (SolidBrush line = new SolidBrush(UiTheme.Accent)) g.FillRectangle(line, 0, Height - 3, Width, 3);
        }
    }

    internal sealed class ModernTabControl : TabControl
    {
        public ModernTabControl()
        {
            DrawMode = TabDrawMode.OwnerDrawFixed;
            SizeMode = TabSizeMode.Fixed;
            ItemSize = new Size(154, 42);
            Font = UiTheme.Body;
            SetStyle(ControlStyles.OptimizedDoubleBuffer, true);
        }

        protected override void OnDrawItem(DrawItemEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = e.Bounds;
            TabPage page = TabPages[e.Index];
            bool selected = e.Index == SelectedIndex;
            Color fill = selected ? UiTheme.Surface : UiTheme.Background;
            using (SolidBrush brush = new SolidBrush(fill)) g.FillRectangle(brush, rect);
            if (selected)
            {
                using (SolidBrush accent = new SolidBrush(UiTheme.Primary)) g.FillRectangle(accent, rect.X + 12, rect.Bottom - 4, rect.Width - 24, 4);
            }
            Color textColor = selected ? UiTheme.Primary : UiTheme.Muted;
            Font font = selected ? UiTheme.BodyBold : UiTheme.Body;
            TextRenderer.DrawText(g, page.Text, font, rect, textColor, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
        }
    }

    internal sealed class ModernProgressBar : Control
    {
        private int value;
        private int maximum = 100;
        public int Minimum = 0;
        public int Maximum { get { return maximum; } set { maximum = Math.Max(1, value); Invalidate(); } }
        public int Value { get { return value; } set { this.value = Math.Max(0, Math.Min(maximum, value)); Invalidate(); } }

        public ModernProgressBar()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            Height = 12;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.Clear(Parent != null ? Parent.BackColor : UiTheme.Surface);
            using (GraphicsPath track = UiTheme.Rounded(new Rectangle(0, 0, Width - 1, Height - 1), Height / 2))
            using (SolidBrush trackBrush = new SolidBrush(Color.FromArgb(226, 233, 244))) g.FillPath(trackBrush, track);
            if (value <= 0) return;
            int fillWidth = Math.Max(Height, (int)((Width - 1) * (value / (double)maximum)));
            using (GraphicsPath fillPath = UiTheme.Rounded(new Rectangle(0, 0, fillWidth, Height - 1), Height / 2))
            using (LinearGradientBrush brush = new LinearGradientBrush(new Rectangle(0, 0, Math.Max(2, fillWidth), Height), UiTheme.Primary, UiTheme.Accent, 0F))
                g.FillPath(brush, fillPath);
        }
    }

    internal sealed class CardPanel : Panel
    {
        public CardPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = UiTheme.Surface;
            Padding = new Padding(14);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.Clear(Parent != null ? Parent.BackColor : UiTheme.Background);
            using (GraphicsPath path = UiTheme.Rounded(new Rectangle(0, 0, Width - 1, Height - 1), 14))
            using (SolidBrush fill = new SolidBrush(UiTheme.Surface)) g.FillPath(fill, path);
            using (GraphicsPath path = UiTheme.Rounded(new Rectangle(0, 0, Width - 1, Height - 1), 14))
            using (Pen pen = new Pen(UiTheme.Border, 1F)) g.DrawPath(pen, path);
        }
    }
}
