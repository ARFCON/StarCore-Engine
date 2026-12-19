using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleButton : Button
    {
        private bool hover; private bool down;
        public Color AccentColor = ConsoleTheme.Accent;
        public bool Primary { get; set; }
        public int CornerRadius = 9;

        public ConsoleButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true);
            FlatStyle = FlatStyle.Flat; FlatAppearance.BorderSize = 0; Font = ConsoleTheme.MonoSmall; Cursor = Cursors.Hand; Height = 32; BackColor = Color.Transparent; ForeColor = ConsoleTheme.Text;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; down = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { down = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { down = false; Invalidate(); base.OnMouseUp(e); }
        protected override void OnEnabledChanged(EventArgs e) { Invalidate(); base.OnEnabledChanged(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = new Rectangle(0, 0, Width - 1, Height - 1);
            using (GraphicsPath path = Rounded(rect, CornerRadius))
            {
                if (!Enabled)
                {
                    using (SolidBrush back = new SolidBrush(Color.FromArgb(210, ConsoleTheme.Panel))) g.FillPath(back, path);
                }
                else
                {
                    Color top = Primary ? Color.FromArgb(126, 170, 255) : ConsoleTheme.PanelAlt;
                    Color bottom = Primary ? Color.FromArgb(69, 102, 207) : ConsoleTheme.Panel;
                    if (hover) { top = Color.FromArgb(150, 188, 255); bottom = Color.FromArgb(88, 122, 224); }
                    if (down) { top = Color.FromArgb(58, 86, 170); bottom = Color.FromArgb(48, 70, 140); }
                    using (LinearGradientBrush back = new LinearGradientBrush(rect, top, bottom, 45F)) g.FillPath(back, path);
                }
                Color borderColor = !Enabled ? Color.FromArgb(70, ConsoleTheme.Border) : (Primary || hover ? Color.FromArgb(190, ConsoleTheme.Accent) : ConsoleTheme.Border);
                using (Pen border = new Pen(borderColor, 1F)) g.DrawPath(border, path);
                using (Pen shine = new Pen(Color.FromArgb(Enabled ? 55 : 18, 255, 255, 255), 1F)) g.DrawLine(shine, CornerRadius, 1, Width - CornerRadius, 1);
            }
            Color text = !Enabled ? ConsoleTheme.Muted : (Primary ? Color.White : ConsoleTheme.Text);
            TextRenderer.DrawText(g, Text, Font, ClientRectangle, text, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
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
