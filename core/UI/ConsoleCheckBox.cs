using System.Drawing;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Theme checkbox: native flat rendering keeps glyphs crisp; text uses high-contrast theme colors.</summary>
    internal sealed class ConsoleCheckBox : CheckBox
    {
        public ConsoleCheckBox()
        {
            FlatStyle = FlatStyle.Flat; BackColor = Color.Transparent; ForeColor = ConsoleTheme.Text; Font = ConsoleTheme.MonoSmall;
            UseVisualStyleBackColor = false; CheckAlign = ContentAlignment.MiddleLeft;
        }
    }
}
