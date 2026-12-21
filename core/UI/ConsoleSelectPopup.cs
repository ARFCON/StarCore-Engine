using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Borderless dark popup used by ConsoleSelect; closes on outside click or Escape.</summary>
    internal sealed class ConsoleSelectPopup : Form
    {
        private readonly ConsoleSelectList list;
        public event Action<int> ItemChosen;

        public ConsoleSelectPopup(List<string> items, int selectedIndex, int width)
        {
            FormBorderStyle = FormBorderStyle.None;
            ShowInTaskbar = false;
            StartPosition = FormStartPosition.Manual;
            BackColor = ConsoleTheme.Border;
            Padding = new Padding(1);
            DoubleBuffered = true;
            KeyPreview = true;
            list = new ConsoleSelectList(items, selectedIndex);
            list.Dock = DockStyle.Fill;
            list.Chosen += delegate(int index) { Action<int> handler = ItemChosen; if (handler != null) handler(index); Close(); };
            Controls.Add(list);
            Deactivate += delegate { Close(); };
            KeyDown += delegate(object s, KeyEventArgs e)
            {
                if (e.KeyCode == Keys.Escape) { Close(); e.Handled = true; }
                else if (e.KeyCode == Keys.Up) { list.MoveSelection(-1); e.Handled = true; }
                else if (e.KeyCode == Keys.Down) { list.MoveSelection(1); e.Handled = true; }
                else if (e.KeyCode == Keys.Enter) { list.ChooseSelected(); e.Handled = true; }
            };
            Shown += delegate { list.Focus(); };
        }
    }

    internal sealed class ConsoleSelectList : Control
    {
        private readonly List<string> items;
        private readonly ConsoleScrollBar scrollBar = new ConsoleScrollBar();
        private int selectedIndex;
        private int hoverIndex = -1;
        private const int ItemHeight = 30;
        public event Action<int> Chosen;

        public ConsoleSelectList(List<string> items, int selectedIndex)
        {
            this.items = items;
            this.selectedIndex = selectedIndex;
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable, true);
            BackColor = ConsoleTheme.Panel;
            Font = ConsoleTheme.Body;
            scrollBar.Dock = DockStyle.Right;
            scrollBar.Width = 12;
            scrollBar.ValueChanged += delegate { Invalidate(); };
            Controls.Add(scrollBar);
        }

        protected override void OnResize(EventArgs e) { base.OnResize(e); SyncScroll(); }

        private void SyncScroll() { scrollBar.Configure(items.Count * ItemHeight, Math.Max(1, ClientSize.Height), scrollBar.Value); }

        private int IndexAt(int y) { int i = (y + scrollBar.Value) / ItemHeight; return i >= 0 && i < items.Count ? i : -1; }

        public void MoveSelection(int delta)
        {
            int next = Math.Max(0, Math.Min(items.Count - 1, selectedIndex + delta));
            selectedIndex = next;
            ensureVisible(next);
            Invalidate();
        }

        public void ChooseSelected() { if (selectedIndex >= 0 && selectedIndex < items.Count) { Action<int> handler = Chosen; if (handler != null) handler(selectedIndex); } }

        private void ensureVisible(int index)
        {
            int top = index * ItemHeight;
            if (top < scrollBar.Value) scrollBar.Value = top;
            else if (top + ItemHeight > scrollBar.Value + ClientSize.Height) scrollBar.Value = top + ItemHeight - ClientSize.Height;
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            int index = IndexAt(e.Y);
            if (index != hoverIndex) { hoverIndex = index; Invalidate(); }
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            Focus();
            int index = IndexAt(e.Y);
            if (index >= 0) { selectedIndex = index; Action<int> handler = Chosen; if (handler != null) handler(index); }
        }

        public void ScrollByWheel(int delta) { scrollBar.ScrollBy(-Math.Sign(delta) * ItemHeight * 2); Invalidate(); }

        protected override void OnMouseWheel(MouseEventArgs e) { ScrollByWheel(e.Delta); }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Up) { MoveSelection(-1); e.Handled = true; }
            else if (e.KeyCode == Keys.Down) { MoveSelection(1); e.Handled = true; }
            else if (e.KeyCode == Keys.Enter) { ChooseSelected(); e.Handled = true; }
            else if (e.KeyCode == Keys.Escape) { FindForm().Close(); e.Handled = true; }
            else base.OnKeyDown(e);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.Clear(ConsoleTheme.Panel);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            int width = Math.Max(10, ClientSize.Width - scrollBar.Width);
            int offset = scrollBar.Value;
            int first = Math.Max(0, offset / ItemHeight);
            int last = Math.Min(items.Count - 1, (offset + ClientSize.Height) / ItemHeight + 1);
            for (int i = first; i <= last; i++)
            {
                int y = i * ItemHeight - offset;
                Rectangle row = new Rectangle(0, y, width, ItemHeight);
                if (i == selectedIndex) using (SolidBrush b = new SolidBrush(ConsoleTheme.AccentDim)) g.FillRectangle(b, row);
                else if (i == hoverIndex) using (SolidBrush b = new SolidBrush(ConsoleTheme.PanelAlt)) g.FillRectangle(b, row);
                TextRenderer.DrawText(g, items[i], Font, new Rectangle(12, y, Math.Max(10, width - 20), ItemHeight), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
            }
        }
    }
}
