using System;
using System.IO;
using System.Text;

namespace GalaxyKernelCore
{
    /// <summary>
    /// Old StarCore versions generated Miko_Rouge.bat with a fallback to jdk-25 + Miko_Simple.txt.
    /// 0.70.1 no longer uses those files. If a legacy bat is found, back it up and rewrite it to call
    /// the new GalaxyKernelLauncher.exe. Fresh installs never create this file.
    /// </summary>
    internal static class LegacyMikoBatFixer
    {
        public static bool Apply(PathOptions paths, Action<string> log)
        {
            try
            {
                if (paths == null || string.IsNullOrEmpty(paths.GameRoot)) return false;
                string bat = Path.Combine(paths.GameRoot, "Miko_Rouge.bat");
                if (!File.Exists(bat)) return false;
                string text = File.ReadAllText(bat);
                if (text.IndexOf("jdk-25", StringComparison.OrdinalIgnoreCase) < 0 && text.IndexOf("Miko_Simple", StringComparison.OrdinalIgnoreCase) < 0 && text.IndexOf("Miko_Lite", StringComparison.OrdinalIgnoreCase) < 0 && text.IndexOf("vmparams", StringComparison.OrdinalIgnoreCase) < 0) return false;
                string stamp = DateTime.Now.ToString("yyyyMMdd-HHmmss");
                string backup = bat + ".bak-galaxykernel-" + stamp; int suffix = 1;
                while (File.Exists(backup)) { backup = bat + ".bak-galaxykernel-" + stamp + "-" + suffix; suffix++; }
                File.Copy(bat, backup, false);
                File.WriteAllText(bat, BuildBat(paths.GameRoot, paths.PackageRoot), Encoding.Default);
                if (log != null) log("检测到旧 Miko_Rouge.bat（引用 jdk-25/Miko_Simple/vmparams），已备份并改写为调用 GalaxyKernelLauncher.exe：" + backup);
                return true;
            }
            catch (Exception error)
            {
                if (log != null) log("改写旧 Miko_Rouge.bat 失败（已忽略，不影响启动）: " + error.Message);
                return false;
            }
        }

        private static string BuildBat(string gameRoot, string packageRoot)
        {
            StringBuilder sb = new StringBuilder();
            sb.AppendLine("@ECHO OFF");
            sb.AppendLine("@TITLE StarCore Engine Launcher");
            sb.AppendLine("CD /D \"%~dp0\"");
            sb.AppendLine("SET \"GK=%~dp0GalaxyKernelLauncher.exe\"");
            AppendFallback(sb, Path.Combine(packageRoot ?? string.Empty, "dist", "GalaxyKernelLauncher.exe"));
            AppendFallback(sb, Path.Combine(packageRoot ?? string.Empty, "GalaxyKernelLauncher.exe"));
            sb.AppendLine("IF NOT EXIST \"%GK%\" IF EXIST \"%~dp0GalaxyKernelLauncherSilent.exe\" SET \"GK=%~dp0GalaxyKernelLauncherSilent.exe\"");
            sb.AppendLine("IF EXIST \"%GK%\" (");
            sb.AppendLine("    \"%GK%\" --game-root \"%~dp0.\" --package-root \"" + (packageRoot ?? string.Empty) + "\"");
            sb.AppendLine("    IF ERRORLEVEL 1 pause");
            sb.AppendLine("    EXIT /B");
            sb.AppendLine(")");
            sb.AppendLine("ECHO StarCore Engine launcher not found. Run GalaxyKernelCore.exe from the StarCore package.");
            sb.AppendLine("PAUSE");
            sb.AppendLine("EXIT /B 1");
            return sb.ToString();
        }

        private static void AppendFallback(StringBuilder sb, string candidate)
        {
            if (string.IsNullOrEmpty(candidate)) return;
            sb.AppendLine("IF NOT EXIST \"%GK%\" IF EXIST \"" + candidate + "\" SET \"GK=" + candidate + "\"");
        }
    }
}
