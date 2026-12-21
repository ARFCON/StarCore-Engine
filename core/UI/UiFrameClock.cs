using System;
using System.Threading;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>High-resolution UI frame clock; capped by the configured refresh rate and independent of the game.</summary>
    internal sealed class UiFrameClock : IDisposable
    {
        private readonly Form form;
        private readonly Action tick;
        private System.Threading.Timer timer;
        private int pending; private bool disposed;
        public int RefreshRate { get; private set; }

        public UiFrameClock(Form form, Action tick) { this.form = form; this.tick = tick; RefreshRate = 60; }

        public void Start(int hz)
        {
            Stop();
            RefreshRate = UiSettings.Clamp(hz);
            double period = Math.Max(1.0, 1000.0 / RefreshRate);
            timer = new System.Threading.Timer(OnTick, null, 0, (long)Math.Round(period));
        }

        public void Stop()
        {
            if (timer != null) { try { timer.Dispose(); } catch { } timer = null; }
        }

        private void OnTick(object state)
        {
            if (disposed) return;
            if (Interlocked.Exchange(ref pending, 1) != 0) return;
            try
            {
                if (form == null || form.IsDisposed || !form.IsHandleCreated) { Interlocked.Exchange(ref pending, 0); return; }
                form.BeginInvoke((Action)delegate
                {
                    Interlocked.Exchange(ref pending, 0);
                    if (!disposed) tick();
                });
            }
            catch { Interlocked.Exchange(ref pending, 0); }
        }

        public void Dispose()
        {
            disposed = true; Stop();
        }
    }
}
