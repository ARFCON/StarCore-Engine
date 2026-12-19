using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class GlassPanel : Panel
    {
        public int CornerRadius = 14;
        public bool ShowGrid = false;
        public string TitleText = string.Empty;
        public int TitleHeight = 30;
        public Color TopColor = ConsoleTheme.GlassTop;
        public Color BottomColor = ConsoleTheme.GlassBottom;

        public GlassPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = new Rectangle(0, 0, Width - 1, Height - 1);
            using (GraphicsPath path = Rounded(rect, CornerRadius))
            {
                using (LinearGradientBrush brush = new LinearGradientBrush(rect, TopColor, BottomColor, 55F)) g.FillPath(brush, path);
                using (Pen pen = new Pen(ConsoleTheme.GlassBorder, 1F)) g.DrawPath(pen, path);
                using (Pen highlight = new Pen(Color.FromArgb(55, 255, 255, 255), 1F)) g.DrawLine(highlight, CornerRadius, 1, Width - CornerRadius, 1);
            }
            if (ShowGrid) DrawGrid(g);
            if (!string.IsNullOrEmpty(TitleText))
            {
                using (SolidBrush titleBg = new SolidBrush(Color.FromArgb(70, 12, 15, 24))) g.FillRectangle(titleBg, 1, 1, Width - 2, TitleHeight);
                using (SolidBrush accent = new SolidBrush(ConsoleTheme.Accent)) g.FillRectangle(accent, 10, 11, 3, 10);
                TextRenderer.DrawText(g, TitleText, ConsoleTheme.MonoSmall, new Rectangle(20, 2, Width - 32, TitleHeight - 2), ConsoleTheme.Accent, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
                using (Pen line = new Pen(ConsoleTheme.GlassBorder)) g.DrawLine(line, 1, TitleHeight + 1, Width - 2, TitleHeight + 1);
            }
        }

        private void DrawGrid(Graphics g)
        {
            using (Pen grid = new Pen(Color.FromArgb(16, 160, 190, 255), 1F))
            {
                for (int x = 20; x < Width; x += 40) g.DrawLine(grid, x, 0, x, Height);
                for (int y = 20; y < Height; y += 40) g.DrawLine(grid, 0, y, Width, y);
            }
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
