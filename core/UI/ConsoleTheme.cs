using System;
using System.Drawing;
using System.Drawing.Drawing2D;

namespace GalaxyKernelCore.UI
{
    internal static class ConsoleTheme
    {
        public static readonly Color Background = Color.FromArgb(10, 13, 19);
        public static readonly Color BackgroundTop = Color.FromArgb(14, 18, 26);
        public static readonly Color BackgroundBottom = Color.FromArgb(9, 12, 18);
        public static readonly Color GlassTop = Color.FromArgb(255, 26, 33, 48);
        public static readonly Color GlassBottom = Color.FromArgb(255, 17, 22, 32);
        public static readonly Color GlassBorder = Color.FromArgb(255, 72, 90, 118);
        public static readonly Color Accent2 = Color.FromArgb(174, 202, 255);
        public static readonly Color Panel = Color.FromArgb(20, 26, 38);
        public static readonly Color PanelAlt = Color.FromArgb(33, 43, 62);
        public static readonly Color Border = Color.FromArgb(64, 81, 108);
        public static readonly Color Text = Color.FromArgb(244, 247, 253);
        public static readonly Color Muted = Color.FromArgb(192, 203, 222);
        public static readonly Color Accent = Color.FromArgb(112, 158, 255);
        public static readonly Color AccentDim = Color.FromArgb(52, 82, 142);
        public static readonly Color Warning = Color.FromArgb(255, 198, 102);
        public static readonly Color Danger = Color.FromArgb(255, 132, 150);
        public static readonly Color Success = Color.FromArgb(146, 230, 176);
        public static readonly Font Mono = new Font("Consolas", 11F);
        public static readonly Font MonoSmall = new Font("Consolas", 10F);
        public static readonly Font Title = new Font("Microsoft YaHei UI", 16F, FontStyle.Bold);
        public static readonly Font Display = new Font("Microsoft YaHei UI", 21F, FontStyle.Bold);
        public static readonly Font Body = new Font("Microsoft YaHei UI", 11F);
        public static readonly Font BodyBold = new Font("Microsoft YaHei UI", 11F, FontStyle.Bold);

        public static Color WithAlpha(Color color, int alpha)
        {
            return Color.FromArgb(Math.Max(0, Math.Min(255, alpha)), color.R, color.G, color.B);
        }

        public static Color Blend(Color a, Color b, float amount)
        {
            float t = Math.Max(0F, Math.Min(1F, amount));
            return Color.FromArgb(
                (int)(a.A + (b.A - a.A) * t), (int)(a.R + (b.R - a.R) * t),
                (int)(a.G + (b.G - a.G) * t), (int)(a.B + (b.B - a.B) * t));
        }

        public static GraphicsPath Rounded(Rectangle rect, int radius)
        {
            GraphicsPath path = new GraphicsPath();
            int d = Math.Max(1, Math.Min(radius * 2, Math.Min(rect.Width, rect.Height)));
            if (d <= 1) { path.AddRectangle(rect); return path; }
            path.AddArc(rect.X, rect.Y, d, d, 180, 90);
            path.AddArc(rect.Right - d, rect.Y, d, d, 270, 90);
            path.AddArc(rect.Right - d, rect.Bottom - d, d, d, 0, 90);
            path.AddArc(rect.X, rect.Bottom - d, d, d, 90, 90);
            path.CloseFigure();
            return path;
        }
    }
}