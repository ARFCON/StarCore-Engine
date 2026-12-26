using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Themed vertical scrollbar; replaces the native OS scrollbar on custom lists.</summary>
    internal sealed class ConsoleScrollBar : Control
    {
        private int maximum;
        private int largeChange;
        private int value;
        private bool dragging;
        private int dragOffset;
        private readonly Timer scrollTimer = new Timer();
        private int targetValue;
        private bool animating;

        public event EventHandler ValueChanged;

        public ConsoleScrollBar()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            BackColor = ConsoleTheme.Background;
            Width = 14;
            TabStop = false;
            scrollTimer.Interval = 15; scrollTimer.Tick += delegate { AdvanceScrollAnimation(); };
        }

        private void AdvanceScrollAnimation()
        {
            // D62-23: when reduced motion is enabled mid-scroll, jump once to the pending target and stop.
            if (UiMotion.ReducedMotion) { FinishScrollAnimation(); return; }
            int diff = targetValue - value;
            if (Math.Abs(diff) <= 1) { FinishScrollAnimation(); return; }
            int step = diff / 3; if (step == 0) step = diff > 0 ? 1 : -1;
            SetValue(value + step);
        }

        private void FinishScrollAnimation()
        {
            animating = false;
            scrollTimer.Stop();
            SetValue(targetValue);
        }

        public int Maximum { get { return maximum; } }
        public int LargeChange { get { return largeChange; } }
        public int Value { get { return value; } set { SetValue(value); } }

        public void Configure(int contentSize, int viewportSize, int currentValue)
        {
            animating = false; scrollTimer.Stop();
            maximum = Math.Max(0, contentSize);
            largeChange = Math.Max(1, viewportSize);
            value = Clamp(currentValue); targetValue = value;
            Invalidate();
        }

        public void ScrollBy(int delta)
        {
            if (delta == 0) return;
            if (UiMotion.ReducedMotion || dragging) { animating = false; scrollTimer.Stop(); SetValue(value + delta); return; }
            int baseValue = animating ? targetValue : value;
            targetValue = Clamp(baseValue + delta);
            if (targetValue == value) { animating = false; scrollTimer.Stop(); return; }
            animating = true; scrollTimer.Start();
        }

        private void SetValue(int next)
        {
            int clamped = Clamp(next);
            if (!animating) targetValue = clamped;
            if (clamped == value) return;
            value = clamped;
            Invalidate();
            EventHandler handler = ValueChanged;
            if (handler != null) handler(this, EventArgs.Empty);
        }

        private int Clamp(int next)
        {
            int max = Math.Max(0, maximum - largeChange);
            return Math.Max(0, Math.Min(max, next));
        }

        private Rectangle TrackRect() { return new Rectangle(3, 2, Math.Max(1, Width - 6), Math.Max(1, Height - 4)); }

        private Rectangle ThumbRect()
        {
            Rectangle track = TrackRect();
            int max = Math.Max(1, maximum);
            int thumb = Math.Max(28, (int)(track.Height * (double)Math.Min(largeChange, maximum) / max));
            thumb = Math.Min(track.Height, thumb);
            int range = Math.Max(1, maximum - largeChange);
            int travel = Math.Max(0, track.Height - thumb);
            int top = track.Y + (int)(travel * (double)value / range);
            return new Rectangle(track.X, top, track.Width, thumb);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            Color clear = Parent != null && Parent.BackColor.A > 0 ? Parent.BackColor : ConsoleTheme.Background;
            g.Clear(clear);
            Rectangle track = TrackRect();
            using (GraphicsPath path = ConsoleTheme.Rounded(track, 3)) using (SolidBrush fill = new SolidBrush(Color.FromArgb(120, ConsoleTheme.Panel))) g.FillPath(fill, path);
            bool active = maximum > largeChange;
            Rectangle thumb = ThumbRect();
            using (GraphicsPath path = ConsoleTheme.Rounded(thumb, 4))
            using (LinearGradientBrush fill = new LinearGradientBrush(thumb, active ? ConsoleTheme.Accent : ConsoleTheme.AccentDim, active ? ConsoleTheme.Accent2 : ConsoleTheme.Border, 90F))
                g.FillPath(fill, path);
            if (!active) return;
            using (Pen glow = new Pen(Color.FromArgb(55, ConsoleTheme.Accent2), 2F))
            using (GraphicsPath path = ConsoleTheme.Rounded(Rectangle.Inflate(thumb, -1, -1), 3)) g.DrawPath(glow, path);
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left || maximum <= largeChange) return;
            Focus();
            Rectangle thumb = ThumbRect();
            if (thumb.Contains(e.Location)) { dragging = true; dragOffset = e.Y - thumb.Y; Capture = true; return; }
            int page = Math.Max(1, largeChange);
            int direction = e.Y < thumb.Y ? -1 : 1;
            ScrollBy(direction * page);
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            if (!dragging) return;
            Rectangle track = TrackRect();
            Rectangle thumb = ThumbRect();
            int travel = Math.Max(1, track.Height - thumb.Height);
            int range = Math.Max(1, maximum - largeChange);
            int top = e.Y - dragOffset - track.Y;
            SetValue((int)Math.Round(Math.Max(0, Math.Min(travel, top)) * (double)range / travel));
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            if (!dragging) return;
            dragging = false;
            Capture = false;
        }

        protected override void OnMouseWheel(MouseEventArgs e)
        {
            ScrollBy(-Math.Sign(e.Delta) * Math.Max(24, largeChange / 6));
        }
    }
}
