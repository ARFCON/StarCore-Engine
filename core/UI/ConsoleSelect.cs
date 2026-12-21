using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Modern dark drop-down selector (replaces the native white ComboBox chrome entirely).</summary>
    internal sealed class ConsoleSelect : Control
    {
        private readonly List<string> entries = new List<string>();
        private int selectedIndex = -1;
        private ConsoleSelectPopup popup;
        public readonly SelectItems Items;
        public event EventHandler SelectedIndexChanged;

        internal sealed class SelectItems
        {
            private readonly ConsoleSelect owner;
            internal SelectItems(ConsoleSelect owner) { this.owner = owner; }
            public int Count { get { return owner.entries.Count; } }
            public void Clear() { owner.ClearEntries(); }
            public void Add(object item) { owner.AddEntry(item == null ? string.Empty : Convert.ToString(item)); }
            public void AddRange(params object[] items)
            {
                if (items == null) return;
                foreach (object item in items) owner.AddEntry(item == null ? string.Empty : Convert.ToString(item));
            }
            public string this[int index] { get { return owner.entries[index]; } }
        }

        public ConsoleSelect()
        {
            Items = new SelectItems(this);
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable, true);
            BackColor = ConsoleTheme.Panel;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
            Height = 34;
            Cursor = Cursors.Hand;
            TabStop = true;
        }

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

        public string SelectedText { get { return selectedIndex >= 0 && selectedIndex < entries.Count ? entries[selectedIndex] : string.Empty; } }

        internal void AddEntry(string text) { entries.Add(text ?? string.Empty); Invalidate(); }
        internal void ClearEntries() { ClosePopup(); entries.Clear(); selectedIndex = -1; Invalidate(); }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            Rectangle rect = new Rectangle(0, 0, Math.Max(1, Width - 1), Math.Max(1, Height - 1));
            using (GraphicsPath path = ConsoleTheme.Rounded(rect, 8))
            {
                using (SolidBrush fill = new SolidBrush(Enabled ? ConsoleTheme.Panel : ConsoleTheme.Background)) g.FillPath(fill, path);
                using (Pen border = new Pen(Focused ? ConsoleTheme.Accent : ConsoleTheme.Border, 1F)) g.DrawPath(border, path);
            }
            string text = string.IsNullOrEmpty(SelectedText) ? "未选择" : SelectedText;
            Color color = string.IsNullOrEmpty(SelectedText) ? ConsoleTheme.Muted : ConsoleTheme.Text;
            TextRenderer.DrawText(g, text, Font, new Rectangle(12, 0, Math.Max(10, Width - 40), Height), color, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
            using (Pen chevron = new Pen(ConsoleTheme.Muted, 1.6F))
            {
                int cx = Width - 20, cy = Height / 2;
                g.DrawLines(chevron, new Point[] { new Point(cx - 4, cy - 2), new Point(cx, cy + 2), new Point(cx + 4, cy - 2) });
            }
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left || !Enabled) return;
            Focus();
            OpenPopup();
        }

        protected override bool IsInputKey(Keys keyData)
        {
            return keyData == Keys.Up || keyData == Keys.Down || keyData == Keys.Enter || keyData == Keys.Space || base.IsInputKey(keyData);
        }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            if (e.KeyCode == Keys.Up && entries.Count > 0) { SelectedIndex = Math.Max(0, selectedIndex - 1); e.Handled = true; }
            else if (e.KeyCode == Keys.Down && entries.Count > 0) { SelectedIndex = Math.Min(entries.Count - 1, selectedIndex + 1); e.Handled = true; }
            else if ((e.KeyCode == Keys.Enter || e.KeyCode == Keys.Space) && entries.Count > 0) { OpenPopup(); e.Handled = true; }
            else base.OnKeyDown(e);
        }

        private void OpenPopup()
        {
            if (entries.Count == 0 || popup != null) return;
            popup = new ConsoleSelectPopup(entries, selectedIndex, Width);
            popup.ItemChosen += delegate(int index) { SelectedIndex = index; };
            popup.FormClosed += delegate { popup = null; Focus(); };
            Point screen = PointToScreen(new Point(0, Height + 2));
            Screen area = Screen.FromControl(this);
            int maxHeight = 340;
            int popupHeight = Math.Min(maxHeight, Math.Max(36, entries.Count * 30 + 2));
            if (screen.Y + popupHeight > area.WorkingArea.Bottom) screen.Y = Math.Max(area.WorkingArea.Top, screen.Y - Height - popupHeight - 4);
            if (screen.X + Width > area.WorkingArea.Right) screen.X = Math.Max(area.WorkingArea.Left, area.WorkingArea.Right - Width);
            popup.Bounds = new Rectangle(screen.X, screen.Y, Width, popupHeight);
            popup.Show(this);
        }

        private void ClosePopup() { if (popup != null) { popup.Close(); popup = null; } }
        protected override void OnEnabledChanged(EventArgs e) { if (!Enabled) ClosePopup(); base.OnEnabledChanged(e); }
        protected override void Dispose(bool disposing) { if (disposing) ClosePopup(); base.Dispose(disposing); }
    }
}
