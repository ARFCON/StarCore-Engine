using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    /// <summary>Owner-drawn log surface with the themed scrollbar (no native RichTextBox scrollbar).</summary>
    internal sealed class ConsoleLogView : Control
    {
        private sealed class Line { public string Time; public string Level; public string Message; }
        private readonly List<Line> entries = new List<Line>();
        private readonly ConsoleScrollBar scrollBar = new ConsoleScrollBar();
        private JobLog source;
        private int lineHeight = 21;
        private float dpiScale = 1F;
        public bool Paused { get; set; }

        public ConsoleLogView(JobLog log)
        {
            source = log;
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable, true);
            BackColor = ConsoleTheme.Background;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.MonoSmall;
            scrollBar.Dock = DockStyle.Right;
            scrollBar.Width = 12;
            scrollBar.ValueChanged += delegate { Invalidate(); };
            Controls.Add(scrollBar);
            if (source != null) source.EntryAdded += OnEntry;
        }

        public void Bind(JobLog log)
        {
            if (source != null) source.EntryAdded -= OnEntry;
            source = log;
            if (source != null) source.EntryAdded += OnEntry;
        }

        private void OnEntry(LogEntry entry)
        {
            if (InvokeRequired) { try { BeginInvoke((Action)(() => OnEntry(entry))); } catch (Exception) { } return; }
            if (IsDisposed) return;
            bool atBottom = scrollBar.Value >= MaxScroll() - 2;
            entries.Add(new Line { Time = entry.Time, Level = entry.Level, Message = entry.Message });
            while (entries.Count > 2000) entries.RemoveAt(0);
            SyncScroll();
            if (!Paused && atBottom) scrollBar.Value = MaxScroll();
            Invalidate();
        }

        private int MaxScroll() { return Math.Max(0, entries.Count * lineHeight - ClientSize.Height + 8); }

        private void SyncScroll()
        {
            scrollBar.Configure(entries.Count * lineHeight + 8, Math.Max(1, ClientSize.Height), scrollBar.Value);
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            dpiScale = UiDpi.Factor(this); lineHeight = (int)Math.Round(21F * dpiScale);
            scrollBar.Width = Math.Max(12, (int)(14F * dpiScale));
        }

        protected override void OnResize(EventArgs e) { base.OnResize(e); SyncScroll(); }

        public void ScrollByWheel(int delta) { scrollBar.ScrollBy(-Math.Sign(delta) * lineHeight * 3); Invalidate(); }

        protected override void OnMouseWheel(MouseEventArgs e) { ScrollByWheel(e.Delta); }

        public void ClearLog()
        {
            entries.Clear();
            scrollBar.Value = 0;
            SyncScroll();
            Invalidate();
        }

        private static Color LevelColor(string level)
        {
            if (string.Equals(level, "ERROR", StringComparison.OrdinalIgnoreCase)) return ConsoleTheme.Danger;
            if (string.Equals(level, "WARN", StringComparison.OrdinalIgnoreCase)) return ConsoleTheme.Warning;
            if (string.Equals(level, "INFO", StringComparison.OrdinalIgnoreCase)) return Color.FromArgb(190, 208, 238);
            return ConsoleTheme.Text;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.Clear(ConsoleTheme.Background);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            int width = Math.Max(10, ClientSize.Width - scrollBar.Width);
            int offset = scrollBar.Value;
            int first = Math.Max(0, (offset - 4) / lineHeight);
            int last = Math.Min(entries.Count - 1, (offset + ClientSize.Height) / lineHeight + 1);
            for (int i = first; i <= last; i++)
            {
                Line line = entries[i];
                int y = i * lineHeight - offset + 4;
                Color color = LevelColor(line.Level);
                int x = 2;
                string time = (line.Time ?? string.Empty) + " ";
                TextRenderer.DrawText(g, time, Font, new Point(x, y), ConsoleTheme.Muted, TextFormatFlags.NoPadding);
                x += TextRenderer.MeasureText(g, time, Font, Size.Empty, TextFormatFlags.NoPadding).Width;
                string level = "[" + (line.Level ?? "INFO") + "] ";
                TextRenderer.DrawText(g, level, Font, new Point(x, y), color, TextFormatFlags.NoPadding);
                x += TextRenderer.MeasureText(g, level, Font, Size.Empty, TextFormatFlags.NoPadding).Width;
                Rectangle messageRect = new Rectangle(x, y, Math.Max(10, width - x - 4), lineHeight);
                TextRenderer.DrawText(g, line.Message ?? string.Empty, Font, messageRect, color, TextFormatFlags.Left | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPadding);
            }
        }
    }
}