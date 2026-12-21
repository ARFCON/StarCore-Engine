using System;
using System.Collections.Generic;
using System.Drawing;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Double-buffered wrapped text surface with the themed scrollbar; wheel and drag both scroll smoothly.</summary>
    internal sealed class ConsoleTextScrollView : Control
    {
        private readonly ConsoleScrollBar scrollBar = new ConsoleScrollBar();
        private readonly List<string> wrapped = new List<string>();
        private string rawText = string.Empty;
        private int lineHeight = 20;
        private float dpiScale = 1F;

        public ConsoleTextScrollView()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable, true);
            BackColor = ConsoleTheme.Panel;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.MonoSmall;
            scrollBar.Dock = DockStyle.Right;
            scrollBar.Width = 12;
            scrollBar.ValueChanged += delegate { Invalidate(); };
            Controls.Add(scrollBar);
        }

        public void SetText(string text)
        {
            rawText = text ?? string.Empty;
            RebuildWrapped();
            scrollBar.Value = 0;
            SyncScroll();
            Invalidate();
        }

        public void ScrollByWheel(int delta)
        {
            scrollBar.ScrollBy(-Math.Sign(delta) * lineHeight * 3);
            Invalidate();
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            dpiScale = UiDpi.Factor(this); lineHeight = (int)Math.Round(20F * dpiScale);
            scrollBar.Width = Math.Max(12, (int)(14F * dpiScale));
        }

        protected override void OnMouseWheel(MouseEventArgs e) { ScrollByWheel(e.Delta); }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            RebuildWrapped();
            SyncScroll();
        }

        private void SyncScroll()
        {
            scrollBar.Configure(wrapped.Count * lineHeight + 8, Math.Max(1, ClientSize.Height), scrollBar.Value);
        }

        private void RebuildWrapped()
        {
            wrapped.Clear();
            int width = Math.Max(40, ClientSize.Width - scrollBar.Width - 6);
            string[] lines = rawText.Replace("\r\n", "\n").Replace('\r', '\n').Split('\n');
            foreach (string line in lines)
            {
                if (line.Length == 0) { wrapped.Add(string.Empty); continue; }
                string current = string.Empty;
                foreach (char ch in line)
                {
                    string candidate = current + ch;
                    if (current.Length > 0 && TextRenderer.MeasureText(candidate, Font).Width > width)
                    {
                        wrapped.Add(current);
                        current = ch.ToString();
                    }
                    else current = candidate;
                }
                if (current.Length > 0) wrapped.Add(current);
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.Clear(ConsoleTheme.Panel);
            int width = Math.Max(10, ClientSize.Width - scrollBar.Width);
            int offset = scrollBar.Value;
            int first = Math.Max(0, (offset - 4) / lineHeight);
            int last = Math.Min(wrapped.Count - 1, (offset + ClientSize.Height) / lineHeight + 1);
            for (int i = first; i <= last; i++)
            {
                int y = i * lineHeight - offset + 4;
                Rectangle row = new Rectangle(2, y, Math.Max(10, width - 4), lineHeight);
                TextRenderer.DrawText(g, wrapped[i], Font, row, ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.Top | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            }
        }
    }
}