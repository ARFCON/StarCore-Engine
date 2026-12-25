using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;

namespace GalaxyKernelShared
{
    public sealed class JavaRuntimeResolution
    {
        public bool Ok;
        public string Exe;
        public string Source;
        public int Major;
        public string VersionText;
        public string Error;
        public List<string> Warnings = new List<string>();
        public string Display { get { return Ok ? ("Java " + Major + " (" + VersionText + ") @ " + Exe + " [" + Source + "]") : (Error ?? "Java not resolved"); } }
    }

    /// <summary>Any Java 17+ (JRE or JDK, any vendor). Order: --java -> StarCore javaPath -> game jre -> JAVA_HOME -> PATH. Never downloads or installs Java.</summary>
    public static class JavaRuntime
    {
        public const int MinMajor = 17;
        public const string ConfigKey = "javaPath";
        public const string GameJreDir = "jre";

        private sealed class Candidate
        {
            public string Path;
            public string Source;
            public bool Explicit;
        }

        public static string ResolutionOrderText()
        {
            return "命令行 --java → 星核配置 javaPath → 游戏根 jre\\bin\\java.exe → JAVA_HOME\\bin\\java.exe → PATH 中的 java.exe";
        }

        public static JavaRuntimeResolution Resolve(string gameRoot, string packageRoot, string explicitPath, bool silent)
        {
            return ResolveInternal(gameRoot, packageRoot, explicitPath, silent, true);
        }

        /// <summary>Finds the Java that automatic order would pick, ignoring the saved javaPath override.</summary>
        public static JavaRuntimeResolution ResolveAuto(string gameRoot, string packageRoot, bool silent)
        {
            return ResolveInternal(gameRoot, packageRoot, null, silent, false);
        }

        private static JavaRuntimeResolution ResolveInternal(string gameRoot, string packageRoot, string explicitPath, bool silent, bool includeSaved)
        {
            List<Candidate> candidates = new List<Candidate>();
            if (!string.IsNullOrEmpty(explicitPath)) candidates.Add(new Candidate { Path = explicitPath, Source = "命令行 --java", Explicit = true });
            string saved = includeSaved ? StarCoreConfig.ReadValue(gameRoot, packageRoot, ConfigKey) : null;
            if (!string.IsNullOrEmpty(saved)) candidates.Add(new Candidate { Path = saved, Source = "星核配置 javaPath", Explicit = true });
            if (!string.IsNullOrEmpty(gameRoot))
            {
                string home = Path.Combine(gameRoot, GameJreDir);
                string exe = PickFromHome(home, silent);
                if (exe != null) candidates.Add(new Candidate { Path = exe, Source = "游戏自带 JRE", Explicit = false });
                else candidates.Add(new Candidate { Path = Path.Combine(home, "bin", silent ? "javaw.exe" : "java.exe"), Source = "游戏自带 JRE", Explicit = false });
            }
            string javaHome = Environment.GetEnvironmentVariable("JAVA_HOME");
            if (!string.IsNullOrEmpty(javaHome))
            {
                string exe = PickFromHome(javaHome, silent);
                if (exe != null) candidates.Add(new Candidate { Path = exe, Source = "JAVA_HOME", Explicit = false });
            }
            string pathEnv = Environment.GetEnvironmentVariable("PATH");
            if (!string.IsNullOrEmpty(pathEnv))
            {
                foreach (string raw in pathEnv.Split(';'))
                {
                    string dir = raw.Trim().Trim('"');
                    if (dir.Length == 0) continue;
                    string exe = PickJreOrJdkExe(dir, silent);
                    if (exe != null) candidates.Add(new Candidate { Path = exe, Source = "PATH", Explicit = false });
                }
            }
            JavaRuntimeResolution result = new JavaRuntimeResolution();
            List<string> attempts = new List<string>();
            HashSet<string> seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            foreach (Candidate c in candidates)
            {
                string exe = NormalizeExe(c.Path, silent);
                if (exe == null || !File.Exists(exe))
                {
                    attempts.Add((c.Path ?? "(empty)") + " [" + c.Source + "]: not found");
                    if (c.Explicit && c.Source == "命令行 --java") { result.Error = "指定的 Java 不存在: " + (c.Path ?? "(empty)"); return result; }
                    if (c.Source == "星核配置 javaPath") result.Warnings.Add("已保存的 Java 不存在，已跳过: " + (c.Path ?? "(empty)"));
                    continue;
                }
                string full = Path.GetFullPath(exe);
                if (!seen.Add(full)) continue;
                int major; string version; string error;
                if (!Probe(full, out major, out version, out error))
                {
                    attempts.Add(full + " [" + c.Source + "]: " + error);
                    if (c.Explicit && c.Source == "命令行 --java") { result.Error = "指定的 Java 无法使用: " + full + "（" + error + "）"; return result; }
                    if (c.Source == "星核配置 javaPath") result.Warnings.Add("已保存的 Java 不可用，已跳过: " + full + "（" + error + "）");
                    continue;
                }
                if (major < MinMajor)
                {
                    attempts.Add(full + " [" + c.Source + "]: Java " + major + " < " + MinMajor);
                    string msg = "Java 版本过低: " + full + "（检测到 Java " + major + " " + version + "；需要 Java " + MinMajor + " 及以上）";
                    if (c.Explicit && c.Source == "命令行 --java") { result.Error = msg; return result; }
                    if (c.Source == "星核配置 javaPath") result.Warnings.Add("已保存的 Java 版本过低，已跳过: " + full + "（Java " + major + "）");
                    continue;
                }
                result.Ok = true; result.Exe = full; result.Source = c.Source; result.Major = major; result.VersionText = version; return result;
            }
            StringBuilder message = new StringBuilder();
            message.Append("未找到可用的 Java " + MinMajor + "+（任意厂商，JRE/JDK 均可）。请安装 Java " + MinMajor + "+，或在星核控制台设置 Java 路径。") ;
            if (attempts.Count > 0) message.Append(" 已尝试: " + string.Join("; ", attempts.ToArray()));
            result.Error = message.ToString();
            return result;
        }

        public static bool Probe(string exe, out int major, out string versionText, out string error)
        {
            major = 0; versionText = ""; error = "";
            try
            {
                ProcessStartInfo info = new ProcessStartInfo();
                info.FileName = exe; info.Arguments = "-version"; info.UseShellExecute = false; info.CreateNoWindow = true;
                info.RedirectStandardOutput = true; info.RedirectStandardError = true;
                StringBuilder text = new StringBuilder();
                object textGate = new object();
                using (Process process = new Process())
                {
                    process.StartInfo = info;
                    process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (e.Data != null) { lock (textGate) text.AppendLine(e.Data); } };
                    process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (e.Data != null) { lock (textGate) text.AppendLine(e.Data); } };
                    process.Start();
                    process.BeginOutputReadLine(); process.BeginErrorReadLine();
                    if (!process.WaitForExit(6000))
                    {
                        try { process.Kill(); } catch { }
                        try { process.WaitForExit(1000); } catch { }
                        error = "probe timeout";
                        return false;
                    }
                    process.WaitForExit();
                    if (process.ExitCode != 0) { error = "exit=" + process.ExitCode; return false; }
                }
                string output; lock (textGate) output = text.ToString();
                Match match = Regex.Match(output, "version\\s+\"([^\"]+)\"");
                if (!match.Success) { error = "cannot parse java -version"; return false; }
                versionText = match.Groups[1].Value.Trim();
                major = ParseMajor(versionText);
                if (major <= 0) { error = "cannot parse major version: " + versionText; return false; }
                return true;
            }
            catch (Exception failure) { error = failure.Message; return false; }
        }

        public static int ParseMajor(string version)
        {
            if (string.IsNullOrEmpty(version)) return 0;
            string text = version.Trim();
            if (text.StartsWith("1.")) text = text.Substring(2);
            int index = 0; while (index < text.Length && char.IsDigit(text[index])) index++;
            if (index == 0) return 0;
            int value; return int.TryParse(text.Substring(0, index), out value) ? value : 0;
        }

        private static string PickJreOrJdkExe(string binDir, bool silent)
        {
            string java = Path.Combine(binDir, "java.exe");
            if (silent) { string javaw = Path.Combine(binDir, "javaw.exe"); if (File.Exists(javaw)) return javaw; }
            return File.Exists(java) ? java : null;
        }

        private static string PickFromHome(string home, bool silent)
        {
            if (string.IsNullOrEmpty(home)) return null;
            return PickJreOrJdkExe(Path.Combine(home, "bin"), silent);
        }

        private static string NormalizeExe(string raw, bool silent)
        {
            if (string.IsNullOrEmpty(raw)) return null;
            string path = Environment.ExpandEnvironmentVariables(raw.Trim().Trim('"'));
            if (path.Length == 0) return null;
            try
            {
                if (Directory.Exists(path)) return PickFromHome(path, silent) ?? PickJreOrJdkExe(Path.Combine(path, "bin"), silent);
                return path;
            }
            catch { return path; }
        }
    }
}
