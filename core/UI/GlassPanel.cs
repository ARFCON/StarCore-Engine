using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class GlassPanel : Panel
    {
        public int CornerRadius = 12;
        public string TitleText = string.Empty;
        public int TitleHeight = 34;
        public Color TopColor = ConsoleTheme.GlassTop;
        public Color BottomColor = ConsoleTheme.GlassBottom;
        public bool GlowBorder = false;
        private ConsoleScrollBar pageScrollBar;
        private readonly Dictionary<Control, int> baseTops = new Dictionary<Control, int>();
        private bool shifting;
        private float dpiScale = 1F;

        public GlassPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.Body;
        }

        /// <summary>Enables the themed page scrollbar instead of the native WinForms AutoScroll bar.</summary>
        public void EnableCustomScroll()
        {
            AutoScroll = false;
            if (pageScrollBar != null) return;
            pageScrollBar = new ConsoleScrollBar();
            pageScrollBar.Anchor = AnchorStyles.Top | AnchorStyles.Right | AnchorStyles.Bottom;
            int sw = Math.Max(14, (int)(15F * dpiScale));
            pageScrollBar.Location = new Point(Math.Max(0, ClientSize.Width - sw), 0);
            pageScrollBar.Size = new Size(sw, Math.Max(1, ClientSize.Height));
            pageScrollBar.ValueChanged += delegate { ApplyScroll(); };
            Controls.Add(pageScrollBar);
        }

        protected override CreateParams CreateParams
        {
            get { CreateParams cp = base.CreateParams; cp.ExStyle |= 0x02000000; return cp; }
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            dpiScale = UiDpi.Factor(this);
        }

        public bool HasCustomScrollBar { get { return pageScrollBar != null && pageScrollBar.Visible; } }

        public void ScrollByWheel(int delta)
        {
            if (pageScrollBar != null && pageScrollBar.Visible) pageScrollBar.ScrollBy(-Math.Sign(delta) * 90);
        }

        public void RefreshBaseTops()
        {
            if (pageScrollBar == null) return;
            shifting = true;
            try
            {
                foreach (Control child in Controls)
                {
                    if (child == pageScrollBar) continue;
                    baseTops[child] = child.Top;
                }
            }
            finally { shifting = false; }
            UpdateScrollExtent(); ApplyScroll();
        }

        /** Re-runs responsive Resize handlers after DPI autoscaling has finished. */
        public void RefreshResponsiveLayout()
        {
            OnResize(EventArgs.Empty);
        }

        public void ScrollToBottom()
        {
            if (pageScrollBar == null) return;
            int max = Math.Max(0, pageScrollBar.Maximum - pageScrollBar.LargeChange);
            pageScrollBar.Value = max;
        }

        protected override void OnControlAdded(ControlEventArgs e)
        {
            base.OnControlAdded(e);
            if (pageScrollBar != null && e.Control != pageScrollBar && !baseTops.ContainsKey(e.Control)) baseTops[e.Control] = e.Control.Top;
            if (!shifting) UpdateScrollExtent();
        }

        protected override void OnControlRemoved(ControlEventArgs e)
        {
            base.OnControlRemoved(e);
            baseTops.Remove(e.Control);
            if (!shifting) UpdateScrollExtent();
        }

        protected override void OnLayout(LayoutEventArgs e)
        {
            base.OnLayout(e);
            if (pageScrollBar == null || shifting) return;
            int sw = Math.Max(14, (int)(15F * dpiScale));
            pageScrollBar.Location = new Point(Math.Max(0, ClientSize.Width - sw), 0);
            pageScrollBar.Size = new Size(sw, Math.Max(1, ClientSize.Height));
            UpdateScrollExtent();
        }

        private void UpdateScrollExtent()
        {
            if (pageScrollBar == null || shifting || UiDpi.Scaling) return;
            int contentHeight = 0;
            foreach (Control child in Controls)
            {
                if (child == pageScrollBar || !child.Visible) continue;
                int baseTop;
                if (!baseTops.TryGetValue(child, out baseTop)) { baseTop = child.Top; baseTops[child] = baseTop; }
                contentHeight = Math.Max(contentHeight, baseTop + child.Height + 10);
            }
            bool needScroll = contentHeight > ClientSize.Height + 2;
            pageScrollBar.Visible = needScroll;
            shifting = true;
            try
            {
                if (!needScroll) pageScrollBar.Value = 0;
                pageScrollBar.Configure(contentHeight, Math.Max(1, ClientSize.Height), pageScrollBar.Value);
            }
            finally { shifting = false; }
            ApplyScroll();
        }

        private void ApplyScroll()
        {
            if (pageScrollBar == null || shifting || UiDpi.Scaling) return;
            shifting = true;
            try
            {
                foreach (Control child in Controls)
                {
                    if (child == pageScrollBar) continue;
                    int baseTop;
                    if (baseTops.TryGetValue(child, out baseTop)) child.Top = baseTop - pageScrollBar.Value;
                }
            }
            finally { shifting = false; }
            Invalidate();
        }

        protected override void OnMouseWheel(MouseEventArgs e)
        {
            if (pageScrollBar != null) { pageScrollBar.ScrollBy(-Math.Sign(e.Delta) * 90); return; }
            base.OnMouseWheel(e);
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            float s = dpiScale > 0 ? dpiScale : 1F;
            Rectangle rect = new Rectangle(0, 0, Math.Max(1, Width - 1), Math.Max(1, Height - 1));
            using (GraphicsPath path = ConsoleTheme.Rounded(rect, CornerRadius))
            {
                using (LinearGradientBrush fill = new LinearGradientBrush(rect, TopColor, BottomColor, 90F)) g.FillPath(fill, path);
                using (Pen pen = new Pen(GlowBorder ? Color.FromArgb(230, ConsoleTheme.Warning) : ConsoleTheme.GlassBorder, GlowBorder ? 1.6F : 1F)) g.DrawPath(pen, path);
            }
            if (!string.IsNullOrEmpty(TitleText))
            {
                int th = Math.Max(TitleHeight, (int)(TitleHeight * s));
                using (SolidBrush accent = new SolidBrush(ConsoleTheme.Accent)) g.FillRectangle(accent, 14 * s, 13 * s, 3 * s, 11 * s);
                TextRenderer.DrawText(g, TitleText, ConsoleTheme.MonoSmall, new Rectangle((int)(24 * s), (int)(2 * s), Math.Max(20, Width - (int)(40 * s)), th - (int)(2 * s)), ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
                using (Pen line = new Pen(Color.FromArgb(120, ConsoleTheme.Border))) g.DrawLine(line, 1, th + 1, Width - 2, th + 1);
            }
        }
    }
}
