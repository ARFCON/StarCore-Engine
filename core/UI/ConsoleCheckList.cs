using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Owner-drawn checkable list with the themed scrollbar (replaces CheckedListBox on Mods).</summary>
    internal sealed class ConsoleCheckList : Control
    {
        private readonly List<Entry> entries = new List<Entry>();
        private readonly ConsoleScrollBar scrollBar = new ConsoleScrollBar();
        private int selectedIndex = -1;
        private int hoverIndex = -1;
        public int ItemHeight = 24;
        private float dpiScale = 1F;
        public event EventHandler SelectedIndexChanged;
        public readonly ItemList Items;

        private sealed class Entry { public string Text; public bool Checked; }

        internal sealed class ItemList
        {
            private readonly ConsoleCheckList owner;
            internal ItemList(ConsoleCheckList owner) { this.owner = owner; }
            public int Count { get { return owner.entries.Count; } }
            public void Clear() { owner.entries.Clear(); owner.selectedIndex = -1; owner.SyncScroll(); owner.Invalidate(); }
            public void Add(string text, bool isChecked) { owner.entries.Add(new Entry { Text = text ?? string.Empty, Checked = isChecked }); owner.SyncScroll(); owner.Invalidate(); }
            public string this[int index] { get { return owner.entries[index].Text; } }
        }

        public ConsoleCheckList()
        {
            Items = new ItemList(this);
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable, true);
            BackColor = ConsoleTheme.Panel;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.MonoSmall;
            scrollBar.Dock = DockStyle.Right;
            scrollBar.ValueChanged += delegate { Invalidate(); };
            Controls.Add(scrollBar);
        }

        public bool GetItemChecked(int index) { return index >= 0 && index < entries.Count && entries[index].Checked; }

        public int SelectedIndex
        {
            get { return selectedIndex; }
            set
            {
                int next = value < 0 || value >= entries.Count ? -1 : value;
                if (next == selectedIndex) return;
                selectedIndex = next;
                Invalidate();
                EventHandler handler = SelectedIndexChanged;
                if (handler != null) handler(this, EventArgs.Empty);
            }
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            dpiScale = UiDpi.Factor(this); ItemHeight = (int)Math.Round(26F * dpiScale);
            scrollBar.Width = Math.Max(12, (int)(14F * dpiScale));
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            SyncScroll();
        }

        private void SyncScroll()
        {
            scrollBar.Configure(entries.Count * ItemHeight, Math.Max(1, ClientSize.Height), scrollBar.Value);
        }

        private int IndexAt(int y)
        {
            int offset = scrollBar.Value;
            int index = (y + offset) / Math.Max(1, ItemHeight);
            return index >= 0 && index < entries.Count ? index : -1;
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            Focus();
            int index = IndexAt(e.Y);
            if (index < 0) return;
            if (e.X >= 34) selectedIndex = index;
            else { entries[index].Checked = !entries[index].Checked; selectedIndex = index; }
            Invalidate();
            EventHandler handler = SelectedIndexChanged;
            if (handler != null) handler(this, EventArgs.Empty);
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            int index = IndexAt(e.Y);
            if (index != hoverIndex) { hoverIndex = index; Invalidate(); }
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            if (hoverIndex != -1) { hoverIndex = -1; Invalidate(); }
            base.OnMouseLeave(e);
        }

        public void ScrollByWheel(int delta) { scrollBar.ScrollBy(-Math.Sign(delta) * ItemHeight * 3); Invalidate(); }

        protected override void OnMouseWheel(MouseEventArgs e) { ScrollByWheel(e.Delta); }

        protected override bool IsInputKey(Keys keyData)
        {
            return keyData == Keys.Up || keyData == Keys.Down || keyData == Keys.Space || base.IsInputKey(keyData);
        }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Down && selectedIndex + 1 < entries.Count) { EnsureVisible(selectedIndex + 1); SelectedIndex = selectedIndex + 1; e.Handled = true; }
            else if (e.KeyCode == Keys.Up && selectedIndex > 0) { EnsureVisible(selectedIndex - 1); SelectedIndex = selectedIndex - 1; e.Handled = true; }
            else if (e.KeyCode == Keys.Space && selectedIndex >= 0) { entries[selectedIndex].Checked = !entries[selectedIndex].Checked; Invalidate(); e.Handled = true; }
            else base.OnKeyDown(e);
        }

        private void EnsureVisible(int index)
        {
            int top = index * ItemHeight;
            int bottom = top + ItemHeight;
            if (top < scrollBar.Value) scrollBar.Value = top;
            else if (bottom > scrollBar.Value + ClientSize.Height) scrollBar.Value = bottom - ClientSize.Height;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.Clear(ConsoleTheme.Panel);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            int width = Math.Max(10, ClientSize.Width - scrollBar.Width);
            int offset = scrollBar.Value;
            int first = Math.Max(0, offset / Math.Max(1, ItemHeight));
            int last = Math.Min(entries.Count - 1, (offset + ClientSize.Height) / Math.Max(1, ItemHeight) + 1);
            for (int i = first; i <= last; i++)
            {
                int y = i * ItemHeight - offset;
                Rectangle row = new Rectangle(0, y, width, ItemHeight);
                if (i == selectedIndex) using (SolidBrush selected = new SolidBrush(Color.FromArgb(255, 45, 72, 124))) g.FillRectangle(selected, row);
                else if (i == hoverIndex) using (SolidBrush hover = new SolidBrush(Color.FromArgb(120, ConsoleTheme.PanelAlt))) g.FillRectangle(hover, row);
                else if ((i & 1) == 1) using (SolidBrush stripe = new SolidBrush(Color.FromArgb(255, 24, 32, 47))) g.FillRectangle(stripe, row);
                float s = dpiScale; int boxSize = (int)(16 * s); Rectangle box = new Rectangle((int)(8 * s), y + (ItemHeight - boxSize) / 2, boxSize, boxSize);
                using (GraphicsPath path = ConsoleTheme.Rounded(box, 3))
                {
                    using (SolidBrush fill = new SolidBrush(entries[i].Checked ? ConsoleTheme.Accent : ConsoleTheme.Panel)) g.FillPath(fill, path);
                    using (Pen border = new Pen(entries[i].Checked ? ConsoleTheme.Accent2 : ConsoleTheme.Border, 1F)) g.DrawPath(border, path);
                }
                if (entries[i].Checked) TextRenderer.DrawText(g, "✓", ConsoleTheme.MonoSmall, box, Color.White, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding);
                Color fg = entries[i].Checked ? Color.White : ConsoleTheme.Text;
                Rectangle textRect = new Rectangle((int)(32 * s), y, Math.Max(10, width - (int)(38 * s)), ItemHeight);
                TextRenderer.DrawText(g, entries[i].Text, Font, textRect, fg, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
            }
        }
    }
}