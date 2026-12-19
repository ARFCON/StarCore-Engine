using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleButton : Button
    {
        private readonly Timer timer = new Timer();
        private bool hoverTarget; private bool downTarget; private float hover; private float press; private float ripple;
        private int rippleX; private int rippleY;
        public Color AccentColor = ConsoleTheme.Accent;
        public bool Primary { get; set; }
        public int CornerRadius = 9;

        public ConsoleButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor | ControlStyles.ResizeRedraw, true);
            FlatStyle = FlatStyle.Flat; FlatAppearance.BorderSize = 0; Font = ConsoleTheme.MonoSmall; Cursor = Cursors.Hand; Height = 32; BackColor = Color.Transparent; ForeColor = ConsoleTheme.Text;
            timer.Interval = 15; timer.Tick += OnFrame;
        }

        protected override void OnMouseEnter(EventArgs e) { hoverTarget = true; StartAnimation(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hoverTarget = false; downTarget = false; StartAnimation(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { downTarget = true; ripple = 0.01F; rippleX = e.X; rippleY = e.Y; StartAnimation(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { downTarget = false; StartAnimation(); base.OnMouseUp(e); }
        protected override void OnEnabledChanged(EventArgs e) { if (!Enabled) { hoverTarget = false; downTarget = false; } StartAnimation(); base.OnEnabledChanged(e); }
        protected override void Dispose(bool disposing) { if (disposing) timer.Dispose(); base.Dispose(disposing); }

        private void StartAnimation()
        {
            if (!timer.Enabled) timer.Start();
            Invalidate();
        }

        private void OnFrame(object sender, EventArgs e)
        {
            float h = hoverTarget ? 1F : 0F; float p = downTarget ? 1F : 0F;
            hover += (h - hover) * 0.28F; press += (p - press) * 0.38F;
            if (ripple > 0F) ripple += 0.09F;
            if (Math.Abs(h - hover) < 0.01F && Math.Abs(p - press) < 0.01F && (ripple <= 0F || ripple >= 1.3F)) { hover = h; press = p; ripple = 0F; timer.Stop(); }
            Invalidate();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            float scale = 1F - 0.055F * press + 0.012F * hover;
            float cx = Width / 2F; float cy = Height / 2F;
            g.TranslateTransform(cx, cy + 1.6F * press); g.ScaleTransform(scale, scale); g.TranslateTransform(-cx, -cy);
            Rectangle rect = new Rectangle(0, 0, Width - 1, Height - 1);
            using (GraphicsPath path = Rounded(rect, CornerRadius))
            {
                if (!Enabled)
                {
                    using (SolidBrush back = new SolidBrush(Color.FromArgb(190, ConsoleTheme.Panel))) g.FillPath(back, path);
                }
                else
                {
                    Color top = Primary ? Color.FromArgb(134, 176, 255) : ConsoleTheme.PanelAlt;
                    Color bottom = Primary ? Color.FromArgb(67, 98, 202) : ConsoleTheme.Panel;
                    if (hover > 0.05F) { top = Blend(top, Color.FromArgb(170, 204, 255), hover * 0.35F); bottom = Blend(bottom, Color.FromArgb(96, 132, 232), hover * 0.35F); }
                    if (press > 0.05F) { top = Blend(top, Color.FromArgb(48, 72, 150), press * 0.5F); bottom = Blend(bottom, Color.FromArgb(40, 58, 120), press * 0.5F); }
                    using (LinearGradientBrush back = new LinearGradientBrush(rect, top, bottom, 45F)) g.FillPath(back, path);
                    if (ripple > 0F && ripple < 1.3F)
                    {
                        Region old = g.Clip; g.SetClip(path, CombineMode.Intersect);
                        float radius = Math.Max(Width, Height) * ripple * 0.7F; int alpha = (int)(70 * (1F - Math.Min(1F, ripple)));
                        using (SolidBrush wave = new SolidBrush(Color.FromArgb(Math.Max(0, alpha), 190, 220, 255))) g.FillEllipse(wave, rippleX - radius, rippleY - radius, radius * 2, radius * 2);
                        g.Clip = old;
                    }
                }
                Color borderColor = !Enabled ? Color.FromArgb(70, ConsoleTheme.Border) : (Primary || hover > 0.3F ? Color.FromArgb(215, ConsoleTheme.Accent) : ConsoleTheme.Border);
                using (Pen glow = new Pen(Color.FromArgb(Enabled ? (int)(22 + 60 * hover) : 0, ConsoleTheme.Accent), 2.2F)) g.DrawPath(glow, path);
                using (Pen border = new Pen(borderColor, 1F)) g.DrawPath(border, path);
                using (Pen shine = new Pen(Color.FromArgb(Enabled ? 70 : 18, 255, 255, 255), 1F)) g.DrawLine(shine, CornerRadius, 1, Width - CornerRadius, 1);
            }
            Color text = !Enabled ? ConsoleTheme.Muted : (Primary ? Color.White : ConsoleTheme.Text);
            TextRenderer.DrawText(g, Text, Font, ClientRectangle, text, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
        }

        private static Color Blend(Color a, Color b, float amount)
        {
            int r = (int)(a.R + (b.R - a.R) * amount); int gg = (int)(a.G + (b.G - a.G) * amount); int bb = (int)(a.B + (b.B - a.B) * amount);
            return Color.FromArgb(Math.Max(0, Math.Min(255, r)), Math.Max(0, Math.Min(255, gg)), Math.Max(0, Math.Min(255, bb)));
        }

        private static GraphicsPath Rounded(Rectangle rect, int radius)
        {
            GraphicsPath path = new GraphicsPath(); int d = Math.Max(1, Math.Min(radius * 2, Math.Min(rect.Width, rect.Height)));
            path.AddArc(rect.X, rect.Y, d, d, 180, 90); path.AddArc(rect.Right - d, rect.Y, d, d, 270, 90);
            path.AddArc(rect.Right - d, rect.Bottom - d, d, d, 0, 90); path.AddArc(rect.X, rect.Bottom - d, d, d, 90, 90);
            path.CloseFigure(); return path;
        }
    }
}
