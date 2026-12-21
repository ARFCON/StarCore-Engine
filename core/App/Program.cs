using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Threading;
using System.Windows.Forms;
using GalaxyKernelCore.UI;

namespace GalaxyKernelCore
{
    internal static class Program
    {
        private const string SingleInstanceName = "Local\\StarCoreEngineConsole.SingleInstance";
        [DllImport("user32.dll")] private static extern bool ShowWindowAsync(IntPtr hWnd, int nCmdShow);
        [DllImport("user32.dll")] private static extern bool SetForegroundWindow(IntPtr hWnd);
        [DllImport("user32.dll")] private static extern bool IsIconic(IntPtr hWnd);

        [STAThread]
        private static void Main(string[] args)
        {
            bool createdNew;
            using (Mutex single = new Mutex(true, SingleInstanceName, out createdNew))
            {
                if (!createdNew)
                {
                    ActivateExistingWindow();
                    return;
                }
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                bool autoInstall = Array.IndexOf(args, "--auto-install") >= 0;
                TlsBootstrap.EnsureInitialized();
                Application.Run(new ConsoleShell(args, autoInstall));
            }
        }

        private static void ActivateExistingWindow()
        {
            try
            {
                Process current = Process.GetCurrentProcess();
                for (int attempt = 0; attempt < 20; attempt++)
                {
                    foreach (Process process in Process.GetProcessesByName(current.ProcessName))
                    {
                        try
                        {
                            if (process.Id == current.Id || process.MainWindowHandle == IntPtr.Zero) continue;
                            IntPtr handle = process.MainWindowHandle;
                            if (IsIconic(handle)) ShowWindowAsync(handle, 9);
                            else ShowWindowAsync(handle, 5);
                            SetForegroundWindow(handle);
                            return;
                        }
                        catch { }
                    }
                    Thread.Sleep(150);
                }
            }
            catch { }
        }
    }
}
