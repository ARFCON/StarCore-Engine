using System;
using System.Diagnostics;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal static class UiMotion
    {
        public static bool ReducedMotion { get; set; }
    }

    internal static class UiDpi
    {
        public static bool Scaling;
        public static float Factor(Control control)
        {
            try { using (Graphics g = control.CreateGraphics()) return Math.Max(0.75F, Math.Min(3F, g.DpiX / 96F)); } catch { return 1F; }
        }
    }

    /// <summary>Stops decorative animations when another app is fullscreen/maximized on this UI's monitor.</summary>
    internal sealed class UiMotionPolicy : IDisposable
    {
        private readonly Form form;
        private readonly Timer poll = new Timer();
        private bool reduced;
        public event Action Changed;

        public UiMotionPolicy(Form form)
        {
            this.form = form; poll.Interval = 400; poll.Tick += delegate { Check(); };
        }

        public bool ReducedMotion { get { return reduced; } }

        public void Start()
        {
            poll.Start(); Check();
        }

        private void Check()
        {
            bool next = Detect();
            if (next == reduced) return;
            reduced = next; UiMotion.ReducedMotion = next;
            Action handler = Changed; if (handler != null) handler();
        }

        private bool Detect()
        {
            try
            {
                if (!form.IsHandleCreated || form.WindowState == FormWindowState.Minimized) return false;
                Screen ownScreen = Screen.FromHandle(form.Handle);
                uint ownPid = (uint)Process.GetCurrentProcess().Id;
                bool found = false;
                EnumWindows(delegate(IntPtr hwnd, IntPtr lparam)
                {
                    try
                    {
                        if (found || hwnd == IntPtr.Zero || hwnd == form.Handle || !IsWindowVisible(hwnd) || IsIconic(hwnd)) return true;
                        uint pid; GetWindowThreadProcessId(hwnd, out pid);
                        if (pid == ownPid || pid == 0) return true;
                        string cls = GetWindowClass(hwnd);
                        if (cls == "Progman" || cls == "WorkerW" || cls == "Shell_TrayWnd" || cls == "Shell_SecondaryTrayWnd") return true;
                        NativeRect rect; if (!GetWindowRect(hwnd, out rect)) return true;
                        Rectangle bounds = Rectangle.FromLTRB(rect.Left, rect.Top, rect.Right, rect.Bottom);
                        if (bounds.Width <= 0 || bounds.Height <= 0) return true;
                        Screen otherScreen = Screen.FromRectangle(bounds);
                        if (!string.Equals(ownScreen.DeviceName, otherScreen.DeviceName, StringComparison.OrdinalIgnoreCase)) return true;
                        bool coversMonitor = bounds.Left <= ownScreen.Bounds.Left && bounds.Top <= ownScreen.Bounds.Top && bounds.Right >= ownScreen.Bounds.Right && bounds.Bottom >= ownScreen.Bounds.Bottom;
                        bool coversWork = bounds.Left <= ownScreen.WorkingArea.Left && bounds.Top <= ownScreen.WorkingArea.Top && bounds.Right >= ownScreen.WorkingArea.Right && bounds.Bottom >= ownScreen.WorkingArea.Bottom;
                        if (coversMonitor || (IsZoomed(hwnd) && coversWork)) found = true;
                    }
                    catch { }
                    return !found;
                }, IntPtr.Zero);
                return found;
            }
            catch { return false; }
        }

        private static string GetWindowClass(IntPtr hwnd)
        {
            try { System.Text.StringBuilder builder = new System.Text.StringBuilder(256); GetClassName(hwnd, builder, builder.Capacity); return builder.ToString(); } catch { return string.Empty; }
        }

        public void Dispose()
        {
            try { poll.Stop(); poll.Dispose(); } catch { }
        }

        [StructLayout(LayoutKind.Sequential)] private struct NativeRect { public int Left, Top, Right, Bottom; }
        [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);
        [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr hWnd, out NativeRect rect);
        [DllImport("user32.dll")] private static extern bool IsZoomed(IntPtr hWnd);
        [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr hWnd);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetClassName(IntPtr hWnd, System.Text.StringBuilder className, int maxCount);
        private delegate bool EnumWindowsProc(IntPtr hWnd, IntPtr lParam);
        [DllImport("user32.dll")] private static extern bool EnumWindows(EnumWindowsProc callback, IntPtr lParam);
        [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
    }
}