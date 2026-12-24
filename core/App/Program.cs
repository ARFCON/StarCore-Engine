using System;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Threading;
using System.Web.Script.Serialization;
using System.IO;
using System.Collections.Generic;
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
            if (Array.IndexOf(args, "--vic-fix") >= 0) { Environment.ExitCode = RunVicFix(args); return; }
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

        private static int RunVicFix(string[] args)
        {
            string report = Option(args, "--report");
            try
            {
                PathOptions paths = PathOptions.Detect(args);
                VicCompatResult result = VicCompatFixer.Apply(paths, null);
                if (!string.IsNullOrEmpty(report))
                {
                    string full = Path.GetFullPath(report);
                    string dir = Path.GetDirectoryName(full);
                    if (!string.IsNullOrEmpty(dir)) Directory.CreateDirectory(dir);
                    Dictionary<string, object> payload = new Dictionary<string, object>();
                    payload["changed"] = result.Changed;
                    payload["removed"] = result.Removed;
                    payload["backupPath"] = result.BackupPath ?? "";
                    payload["vicDir"] = result.VicDir ?? "";
                    payload["csvPath"] = result.CsvPath ?? "";
                    payload["message"] = result.Message ?? "";
                    payload["gameRoot"] = paths.GameRoot ?? "";
                    File.WriteAllText(full, new JavaScriptSerializer().Serialize(payload), new System.Text.UTF8Encoding(false));
                }
                return 0;
            }
            catch (Exception error)
            {
                try
                {
                    if (!string.IsNullOrEmpty(report))
                    {
                        Dictionary<string, object> payload = new Dictionary<string, object>();
                        payload["error"] = error.Message;
                        File.WriteAllText(Path.GetFullPath(report), new JavaScriptSerializer().Serialize(payload), new System.Text.UTF8Encoding(false));
                    }
                }
                catch { }
                return 1;
            }
        }

        private static string Option(string[] args, string key)
        {
            for (int i = 0; indexSafe(args, i); i++)
            {
                if (key == args[i] && i + 1 < args.Length) return args[i + 1];
            }
            return null;
        }

        private static bool indexSafe(string[] args, int i) { return args != null && i < args.Length; }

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
