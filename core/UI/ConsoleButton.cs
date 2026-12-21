using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleButton : Button
    {
        private bool hovered;
        private bool pressed;
        public Color AccentColor = ConsoleTheme.Accent;
        public bool Primary { get; set; }
        public int CornerRadius = 8;

        public ConsoleButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor | ControlStyles.ResizeRedraw, true);
            FlatStyle = FlatStyle.Flat; FlatAppearance.BorderSize = 0; Font = ConsoleTheme.Body; Cursor = Cursors.Hand; Height = 36; BackColor = Color.Transparent; ForeColor = ConsoleTheme.Text;
        }

        protected override void OnMouseEnter(EventArgs e) { hovered = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hovered = false; pressed = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { pressed = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { pressed = false; Invalidate(); base.OnMouseUp(e); }
        protected override void OnEnabledChanged(EventArgs e) { if (!Enabled) { hovered = false; pressed = false; } Invalidate(); base.OnEnabledChanged(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = new Rectangle(0, 0, Math.Max(1, Width - 1), Math.Max(1, Height - 1));
            using (GraphicsPath path = Rounded(rect, CornerRadius))
            {
                Color fill = Primary ? ConsoleTheme.Accent : ConsoleTheme.PanelAlt;
                if (!Enabled) fill = ConsoleTheme.Panel;
                else if (pressed) fill = Primary ? Color.FromArgb(72, 113, 196) : ConsoleTheme.Panel;
                else if (hovered) fill = Primary ? Color.FromArgb(112, 158, 247) : Color.FromArgb(39, 48, 66);
                using (SolidBrush back = new SolidBrush(fill)) g.FillPath(back, path);
                Color borderColor = !Enabled ? Color.FromArgb(35, 43, 58) : (Primary ? ConsoleTheme.Accent : ConsoleTheme.Border);
                using (Pen border = new Pen(borderColor, 1F)) g.DrawPath(border, path);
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
