using System.Drawing;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsolePanel : Panel
    {
        public string TitleText = string.Empty;
        public Color Accent = ConsoleTheme.Border;
        public int TitleHeight = 26;

        public ConsolePanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = ConsoleTheme.Panel;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            using (SolidBrush brush = new SolidBrush(ConsoleTheme.Panel)) g.FillRectangle(brush, ClientRectangle);
            using (Pen pen = new Pen(ConsoleTheme.Border)) g.DrawRectangle(pen, 0, 0, Width - 1, Height - 1);
            if (!string.IsNullOrEmpty(TitleText))
            {
                using (SolidBrush brush = new SolidBrush(ConsoleTheme.PanelAlt)) g.FillRectangle(brush, 1, 1, Width - 2, TitleHeight);
                using (Pen pen = new Pen(ConsoleTheme.Border)) g.DrawLine(pen, 1, TitleHeight, Width - 2, TitleHeight);
                using (SolidBrush brush = new SolidBrush(Accent)) g.FillRectangle(brush, 1, 1, 3, TitleHeight);
                TextRenderer.DrawText(g, TitleText, ConsoleTheme.MonoSmall, new Rectangle(12, 1, Width - 24, TitleHeight), ConsoleTheme.Text, TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
            }
        }
    }
}
