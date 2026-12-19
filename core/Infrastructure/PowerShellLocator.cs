using System;
using System.IO;

namespace GalaxyKernelCore.Infrastructure
{
    internal static class PowerShellLocator
    {
        public static string Resolve()
        {
            string windows = Environment.GetEnvironmentVariable("SystemRoot") ?? "C:\\Windows";
            string[] preferred = new string[]
            {
                Path.Combine(windows, "System32", "WindowsPowerShell", "v1.0", "powershell.exe"),
                Path.Combine(windows, "SysWOW64", "WindowsPowerShell", "v1.0", "powershell.exe")
            };
            foreach (string candidate in preferred) if (File.Exists(candidate)) return candidate;
            string pathVar = Environment.GetEnvironmentVariable("PATH") ?? string.Empty;
            foreach (string dir in pathVar.Split(';'))
            {
                if (string.IsNullOrWhiteSpace(dir)) continue;
                try { string candidate = Path.Combine(dir.Trim(), "pwsh.exe"); if (File.Exists(candidate)) return candidate; } catch { }
            }
            return "powershell.exe";
        }
    }
}
