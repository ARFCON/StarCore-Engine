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

    /// <summary>Rectangle snapshot used by the pure motion decision (same pixel space as WinForms Screen).</summary>
    internal struct UiMotionRect
    {
        public int Left;
        public int Top;
        public int Right;
        public int Bottom;

        public int Width { get { return Right - Left; } }
        public int Height { get { return Bottom - Top; } }

        public static UiMotionRect FromRectangle(Rectangle rectangle)
        {
            UiMotionRect result;
            result.Left = rectangle.Left; result.Top = rectangle.Top;
            result.Right = rectangle.Right; result.Bottom = rectangle.Bottom;
            return result;
        }

        public bool Contains(UiMotionRect inner)
        {
            return Left <= inner.Left && Top <= inner.Top && Right >= inner.Right && Bottom >= inner.Bottom;
        }
    }

    /// <summary>Monitor snapshot used by UiMotionRules.</summary>
    internal struct UiMotionScreen
    {
        public string DeviceName;
        public UiMotionRect Bounds;
        public UiMotionRect WorkingArea;
    }

    /// <summary>Snapshot of the foreground window only; background windows never participate (D62-23).</summary>
    internal struct UiMotionForegroundWindow
    {
        public IntPtr Handle;
        public uint ProcessId;
        public string ClassName;
        public bool Visible;
        public bool Minimized;
        public bool Maximized;
        public UiMotionRect Bounds;
        public string ScreenDeviceName;
    }

    /// <summary>Pure D62-23 rules: pause decorative motion only for a foreground fullscreen/maximized other app on this window's monitor.</summary>
    internal static class UiMotionRules
    {
        private static readonly string[] ShellClasses = { "Progman", "WorkerW", "Shell_TrayWnd", "Shell_SecondaryTrayWnd" };

        public static bool IsShellWindow(string className)
        {
            if (string.IsNullOrEmpty(className)) return false;
            for (int i = 0; i < ShellClasses.Length; i++)
            {
                if (string.Equals(ShellClasses[i], className, StringComparison.Ordinal)) return true;
            }
            return false;
        }

        public static bool ShouldReduceMotion(bool ownFormReady, bool ownFormMinimized, uint ownProcessId, UiMotionScreen ownScreen, UiMotionForegroundWindow foreground)
        {
            if (!ownFormReady || ownFormMinimized) return false;
            if (ownProcessId == 0) return false;
            if (!IsOtherAppForeground(ownProcessId, foreground)) return false;
            if (!IsSameScreen(ownScreen.DeviceName, foreground.ScreenDeviceName)) return false;
            if (foreground.Bounds.Width <= 0 || foreground.Bounds.Height <= 0) return false;
            if (foreground.Bounds.Contains(ownScreen.Bounds)) return true;
            return foreground.Maximized && foreground.Bounds.Contains(ownScreen.WorkingArea);
        }

        private static bool IsOtherAppForeground(uint ownProcessId, UiMotionForegroundWindow foreground)
        {
            if (foreground.Handle == IntPtr.Zero) return false;
            if (foreground.ProcessId == 0 || foreground.ProcessId == ownProcessId) return false;
            if (!foreground.Visible || foreground.Minimized) return false;
            if (IsShellWindow(foreground.ClassName)) return false;
            return true;
        }

        private static bool IsSameScreen(string ownDeviceName, string foregroundDeviceName)
        {
            if (string.IsNullOrEmpty(ownDeviceName) || string.IsNullOrEmpty(foregroundDeviceName)) return false;
            return string.Equals(ownDeviceName, foregroundDeviceName, StringComparison.OrdinalIgnoreCase);
        }
    }

    /// <summary>Polls every 400ms and only evaluates the foreground window on this UI's monitor (D62-23).</summary>
    internal sealed class UiMotionPolicy : IDisposable
    {
        internal const int PollIntervalMs = 400;
        private readonly Form form;
        private readonly Timer poll = new Timer();
        private readonly uint ownProcessId;
        private bool reduced;
        public event Action Changed;

        public UiMotionPolicy(Form form)
        {
            this.form = form;
            try { using (Process current = Process.GetCurrentProcess()) ownProcessId = (uint)current.Id; } catch { ownProcessId = 0; }
            poll.Interval = PollIntervalMs; poll.Tick += delegate { Check(); };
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
                if (!form.IsHandleCreated) return false;
                UiMotionScreen ownScreen = ToScreen(Screen.FromHandle(form.Handle));
                UiMotionForegroundWindow foreground = ReadForegroundWindow();
                bool minimized = form.WindowState == FormWindowState.Minimized;
                return UiMotionRules.ShouldReduceMotion(true, minimized, ownProcessId, ownScreen, foreground);
            }
            catch { return false; }
        }

        private static UiMotionForegroundWindow ReadForegroundWindow()
        {
            UiMotionForegroundWindow snapshot = new UiMotionForegroundWindow();
            IntPtr hwnd = GetForegroundWindow();
            snapshot.Handle = hwnd;
            if (hwnd == IntPtr.Zero) return snapshot;
            uint pid; GetWindowThreadProcessId(hwnd, out pid);
            snapshot.ProcessId = pid;
            snapshot.Visible = IsWindowVisible(hwnd);
            snapshot.Minimized = IsIconic(hwnd);
            snapshot.Maximized = IsZoomed(hwnd);
            snapshot.ClassName = GetWindowClass(hwnd);
            NativeRect rect;
            if (GetWindowRect(hwnd, out rect))
            {
                snapshot.Bounds = new UiMotionRect();
                snapshot.Bounds.Left = rect.Left; snapshot.Bounds.Top = rect.Top;
                snapshot.Bounds.Right = rect.Right; snapshot.Bounds.Bottom = rect.Bottom;
            }
            try { snapshot.ScreenDeviceName = Screen.FromHandle(hwnd).DeviceName; } catch { snapshot.ScreenDeviceName = string.Empty; }
            return snapshot;
        }

        private static UiMotionScreen ToScreen(Screen screen)
        {
            UiMotionScreen result = new UiMotionScreen();
            result.DeviceName = screen.DeviceName;
            result.Bounds = UiMotionRect.FromRectangle(screen.Bounds);
            result.WorkingArea = UiMotionRect.FromRectangle(screen.WorkingArea);
            return result;
        }

        private static string GetWindowClass(IntPtr hwnd)
        {
            try { System.Text.StringBuilder builder = new System.Text.StringBuilder(256); GetClassName(hwnd, builder, builder.Capacity); return builder.ToString(); } catch { return string.Empty; }
        }

        public void Dispose()
        {
            try { poll.Stop(); poll.Dispose(); } catch { }
            if (reduced) { reduced = false; UiMotion.ReducedMotion = false; }
        }

        [StructLayout(LayoutKind.Sequential)] private struct NativeRect { public int Left, Top, Right, Bottom; }
        [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
        [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(IntPtr hWnd, out uint processId);
        [DllImport("user32.dll")] private static extern bool GetWindowRect(IntPtr hWnd, out NativeRect rect);
        [DllImport("user32.dll")] private static extern bool IsZoomed(IntPtr hWnd);
        [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr hWnd);
        [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int GetClassName(IntPtr hWnd, System.Text.StringBuilder className, int maxCount);
        [DllImport("user32.dll")] private static extern bool IsWindowVisible(IntPtr hWnd);
    }
}