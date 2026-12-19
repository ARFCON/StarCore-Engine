using System.Drawing;

namespace GalaxyKernelCore.UI
{
    internal static class ConsoleTheme
    {
        public static readonly Color Background = Color.FromArgb(14, 16, 23);
        public static readonly Color BackgroundTop = Color.FromArgb(18, 22, 35);
        public static readonly Color BackgroundBottom = Color.FromArgb(9, 11, 17);
        public static readonly Color GlassTop = Color.FromArgb(236, 26, 31, 46);
        public static readonly Color GlassBottom = Color.FromArgb(236, 17, 20, 30);
        public static readonly Color GlassBorder = Color.FromArgb(90, 124, 156, 220);
        public static readonly Color Accent2 = Color.FromArgb(125, 207, 255);
        public static readonly Color Panel = Color.FromArgb(24, 28, 40);
        public static readonly Color PanelAlt = Color.FromArgb(34, 40, 56);
        public static readonly Color Border = Color.FromArgb(66, 76, 102);
        public static readonly Color Text = Color.FromArgb(220, 224, 232);
        public static readonly Color Muted = Color.FromArgb(139, 148, 166);
        public static readonly Color Accent = Color.FromArgb(122, 162, 247);
        public static readonly Color AccentDim = Color.FromArgb(58, 82, 132);
        public static readonly Color Warning = Color.FromArgb(224, 175, 104);
        public static readonly Color Danger = Color.FromArgb(247, 118, 142);
        public static readonly Color Success = Color.FromArgb(158, 206, 106);
        public static readonly Font Mono = new Font("Consolas", 9.5F);
        public static readonly Font MonoSmall = new Font("Consolas", 8.5F);
        public static readonly Font Title = new Font("Microsoft YaHei UI", 13F, FontStyle.Bold);
        public static readonly Font Body = new Font("Microsoft YaHei UI", 9F);
        public static readonly Font BodyBold = new Font("Microsoft YaHei UI", 9F, FontStyle.Bold);
    }
}
