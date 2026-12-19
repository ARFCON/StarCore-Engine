using System.Drawing;

namespace GalaxyKernelCore.UI
{
    internal static class ConsoleTheme
    {
        public static readonly Color Background = Color.FromArgb(8, 12, 17);
        public static readonly Color Panel = Color.FromArgb(15, 22, 31);
        public static readonly Color PanelAlt = Color.FromArgb(20, 29, 40);
        public static readonly Color Border = Color.FromArgb(42, 58, 76);
        public static readonly Color Text = Color.FromArgb(215, 226, 238);
        public static readonly Color Muted = Color.FromArgb(116, 137, 158);
        public static readonly Color Accent = Color.FromArgb(54, 211, 183);
        public static readonly Color AccentDim = Color.FromArgb(28, 112, 104);
        public static readonly Color Warning = Color.FromArgb(242, 184, 75);
        public static readonly Color Danger = Color.FromArgb(239, 91, 105);
        public static readonly Color Success = Color.FromArgb(80, 214, 140);
        public static readonly Font Mono = new Font("Cascadia Mono", 9.5F);
        public static readonly Font MonoSmall = new Font("Cascadia Mono", 8.5F);
        public static readonly Font Title = new Font("Cascadia Mono", 14F, FontStyle.Bold);
        public static readonly Font Body = new Font("Microsoft YaHei UI", 9F);
        public static readonly Font BodyBold = new Font("Microsoft YaHei UI", 9F, FontStyle.Bold);
    }
}
