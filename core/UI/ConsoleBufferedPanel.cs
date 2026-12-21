using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Double-buffered surface used for animated/large shell regions.</summary>
    internal sealed class ConsoleBufferedPanel : Panel
    {
        public ConsoleBufferedPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.SupportsTransparentBackColor, true);
            DoubleBuffered = true;
        }
    }
}
