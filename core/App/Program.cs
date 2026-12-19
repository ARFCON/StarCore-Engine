using System;
using System.Windows.Forms;
using GalaxyKernelCore.UI;

namespace GalaxyKernelCore
{
    internal static class Program
    {
        [STAThread]
        private static void Main(string[] args)
        {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            bool autoInstall = Array.IndexOf(args, "--auto-install") >= 0;
            TlsBootstrap.EnsureInitialized();
            Application.Run(new ConsoleShell(args, autoInstall));
        }
    }
}
