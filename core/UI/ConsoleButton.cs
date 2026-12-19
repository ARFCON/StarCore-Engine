using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleButton : Button
    {
        private bool hover;
        private bool down;

        public Color AccentColor = ConsoleTheme.Accent;
        public bool Primary { get; set; }

        public ConsoleButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
            FlatStyle = FlatStyle.Flat;
            FlatAppearance.BorderSize = 0;
            Font = ConsoleTheme.Mono;
            Cursor = Cursors.Hand;
            Height = 32;
            BackColor = ConsoleTheme.Panel;
            ForeColor = ConsoleTheme.Text;
        }

        protected override void OnMouseEnter(EventArgs e) { hover = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { hover = false; down = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { down = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { down = false; Invalidate(); base.OnMouseUp(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.None;
            Color back = !Enabled ? ConsoleTheme.Panel : down ? ConsoleTheme.AccentDim : hover ? ConsoleTheme.PanelAlt : ConsoleTheme.Panel;
            Color border = !Enabled ? ConsoleTheme.Border : (Primary || hover ? ConsoleTheme.Accent : ConsoleTheme.Border);
            using (SolidBrush brush = new SolidBrush(back)) g.FillRectangle(brush, ClientRectangle);
            using (Pen pen = new Pen(border)) g.DrawRectangle(pen, 0, 0, Width - 1, Height - 1);
            Color text = !Enabled ? ConsoleTheme.Muted : (Primary || hover ? ConsoleTheme.Accent : ConsoleTheme.Text);
            TextRenderer.DrawText(g, Text, Font, ClientRectangle, text, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
        }
    }
}
