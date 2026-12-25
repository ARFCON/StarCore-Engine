using System;
using System.Collections.Generic;
using System.IO;
using Microsoft.Win32;

namespace GalaxyKernelShared
{
    /// <summary>One locally installed Java runtime discovered without downloading or installing anything.</summary>
    public sealed class JavaInstallation
    {
        public string Exe;
        public string Home;
        public string Source;
        public string Vendor;
        public int Major;
        public string VersionText;
        public bool Compatible { get { return Major >= JavaRuntime.MinMajor; } }
        public string ShortText
        {
            get
            {
                string vendor = string.IsNullOrEmpty(Vendor) ? "未知厂商" : Vendor;
                return "Java " + Major + " (" + VersionText + ") · " + vendor;
            }
        }
    }

    /// <summary>Enumerates Java installations from explicit config, game JRE, JAVA_HOME, PATH, registry and common folders.</summary>
    public static class JavaDiscovery
    {
        private sealed class Candidate
        {
            public string Exe;
            public string Home;
            public string Source;
        }

        private static readonly string[] RegistryRoots = new string[]
        {
            "SOFTWARE\\JavaSoft\\Java Development Kit",
            "SOFTWARE\\JavaSoft\\Java Runtime Environment",
            "SOFTWARE\\JavaSoft\\JRE",
            "SOFTWARE\\Adoptium\\JDK",
            "SOFTWARE\\Adoptium\\JRE",
            "SOFTWARE\\Eclipse Adoptium\\JDK",
            "SOFTWARE\\Eclipse Adoptium\\JRE",
            "SOFTWARE\\Azul Systems\\Zulu",
            "SOFTWARE\\BellSoft\\Liberica",
            "SOFTWARE\\Amazon\\Corretto",
            "SOFTWARE\\Microsoft\\JDK",
            "SOFTWARE\\IBM\\Semeru",
            "SOFTWARE\\Semeru\\Semeru"
        };

        private static readonly string[] VendorFolders = new string[]
        {
            "Java", "Eclipse Adoptium", "AdoptOpenJDK", "Microsoft", "Zulu", "BellSoft",
            "Amazon Corretto", "IBM", "Semeru", "JetBrains"
        };

        /// <summary>Returns all discoverable Java 17+ and older installations, with the current order as source priority.</summary>
        public static List<JavaInstallation> Discover(string gameRoot, string packageRoot, string extraPath)
        {
            List<Candidate> candidates = new List<Candidate>();
            List<JavaInstallation> result = new List<JavaInstallation>();
            try
            {
                if (!string.IsNullOrEmpty(extraPath)) AddPathCandidate(candidates, extraPath, "当前设置");
                if (!string.IsNullOrEmpty(gameRoot)) AddPathCandidate(candidates, Path.Combine(gameRoot, "jre"), "游戏自带 JRE");
                string javaHome = Environment.GetEnvironmentVariable("JAVA_HOME");
                if (!string.IsNullOrEmpty(javaHome)) AddPathCandidate(candidates, javaHome, "JAVA_HOME");
                AddPathCandidates(candidates);
                AddRegistryCandidates(candidates);
                AddCommonFolderCandidates(candidates);
                HashSet<string> seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
                foreach (Candidate c in candidates)
                {
                    if (result.Count >= 32) break;
                    if (c == null || string.IsNullOrEmpty(c.Exe) || !seen.Add(c.Exe)) continue;
                    int major; string version; string error;
                    if (!JavaRuntime.Probe(c.Exe, out major, out version, out error)) continue;
                    JavaInstallation item = new JavaInstallation();
                    item.Exe = c.Exe; item.Home = c.Home; item.Source = c.Source; item.Major = major; item.VersionText = version;
                    item.Vendor = DetectVendor(c.Home, c.Exe, version);
                    result.Add(item);
                }
            }
            catch (Exception) { }
            return result;
        }

        /// <summary>Pure filesystem helper: accepts a java.exe/javaw.exe file, a JDK/JRE home, or a bin directory.</summary>
        public static string FindJavaExe(string raw)
        {
            if (string.IsNullOrEmpty(raw)) return null;
            string path;
            try { path = Environment.ExpandEnvironmentVariables(raw.Trim().Trim('"')); } catch { return null; }
            if (path.Length == 0) return null;
            try
            {
                if (File.Exists(path))
                {
                    string full = Path.GetFullPath(path);
                    string name = Path.GetFileName(full);
                    if (string.Equals(name, "javaw.exe", StringComparison.OrdinalIgnoreCase))
                    {
                        string sibling = Path.Combine(Path.GetDirectoryName(full), "java.exe");
                        if (File.Exists(sibling)) return sibling;
                    }
                    return full;
                }
                if (!Directory.Exists(path)) return null;
                string[] rels = new string[] { "bin\\java.exe", "java.exe", "bin\\javaw.exe", "javaw.exe" };
                foreach (string rel in rels)
                {
                    string candidate = Path.Combine(path, rel);
                    if (File.Exists(candidate)) return Path.GetFullPath(candidate);
                }
            }
            catch { }
            return null;
        }

        public static string HomeFromExe(string exe)
        {
            try
            {
                string dir = Path.GetDirectoryName(Path.GetFullPath(exe));
                if (!string.IsNullOrEmpty(dir) && string.Equals(Path.GetFileName(dir), "bin", StringComparison.OrdinalIgnoreCase)) return Path.GetDirectoryName(dir);
                return dir;
            }
            catch { return null; }
        }

        /// <summary>Pure helper for tests/UI: builds a friendly vendor name from release metadata, path or version text.</summary>
        public static string DetectVendor(string home, string exe, string versionText)
        {
            try
            {
                if (!string.IsNullOrEmpty(home))
                {
                    string release = Path.Combine(home, "release");
                    if (File.Exists(release))
                    {
                        string implementor = ReadReleaseValue(release, "IMPLEMENTOR");
                        string friendly = FriendlyVendor(implementor);
                        if (!string.IsNullOrEmpty(friendly)) return friendly;
                    }
                }
            }
            catch { }
            string haystack = ((home ?? "") + " " + (exe ?? "") + " " + (versionText ?? "")).ToLowerInvariant();
            if (haystack.Contains("microsoft")) return "Microsoft";
            if (haystack.Contains("adoptium") || haystack.Contains("temurin")) return "Eclipse Temurin";
            if (haystack.Contains("zulu") || haystack.Contains("azul")) return "Azul Zulu";
            if (haystack.Contains("bellsoft") || haystack.Contains("liberica")) return "BellSoft Liberica";
            if (haystack.Contains("corretto") || haystack.Contains("amazon")) return "Amazon Corretto";
            if (haystack.Contains("semeru") || haystack.Contains("ibm")) return "IBM Semeru";
            if (haystack.Contains("oracle")) return "Oracle";
            if (haystack.Contains("jetbrains") || haystack.Contains("\\jbr")) return "JetBrains Runtime";
            if (haystack.Contains("openjdk")) return "OpenJDK";
            return "未知厂商";
        }

        public static string ReadReleaseValue(string releasePath, string key)
        {
            try
            {
                if (!File.Exists(releasePath)) return null;
                foreach (string line in File.ReadAllLines(releasePath))
                {
                    string text = line.Trim();
                    if (text.Length == 0 || text.StartsWith("#")) continue;
                    int eq = text.IndexOf('=');
                    if (eq <= 0) continue;
                    if (!string.Equals(text.Substring(0, eq).Trim(), key, StringComparison.OrdinalIgnoreCase)) continue;
                    string value = text.Substring(eq + 1).Trim();
                    if (value.Length >= 2 && value[0] == '"' && value[value.Length - 1] == '"') value = value.Substring(1, value.Length - 2);
                    return value;
                }
            }
            catch { }
            return null;
        }

        private static string FriendlyVendor(string raw)
        {
            if (string.IsNullOrEmpty(raw)) return null;
            string t = raw.ToLowerInvariant();
            if (t.Contains("microsoft")) return "Microsoft";
            if (t.Contains("adoptium") || t.Contains("temurin") || t.Contains("eclipse")) return "Eclipse Temurin";
            if (t.Contains("azul") || t.Contains("zulu")) return "Azul Zulu";
            if (t.Contains("bellsoft") || t.Contains("liberica")) return "BellSoft Liberica";
            if (t.Contains("amazon") || t.Contains("corretto")) return "Amazon Corretto";
            if (t.Contains("ibm") || t.Contains("semeru")) return "IBM Semeru";
            if (t.Contains("oracle")) return "Oracle";
            if (t.Contains("jetbrains")) return "JetBrains Runtime";
            if (t.Contains("openjdk")) return "OpenJDK";
            return raw.Trim();
        }

        private static void AddCandidate(List<Candidate> list, string exe, string source)
        {
            if (list.Count >= 80 || string.IsNullOrEmpty(exe)) return;
            string home = HomeFromExe(exe);
            Candidate c = new Candidate(); c.Exe = exe; c.Home = home; c.Source = source;
            list.Add(c);
        }

        private static void AddPathCandidate(List<Candidate> list, string raw, string source)
        {
            string exe = FindJavaExe(raw);
            if (!string.IsNullOrEmpty(exe)) AddCandidate(list, exe, source);
        }

        private static void AddPathCandidates(List<Candidate> list)
        {
            try
            {
                string pathEnv = Environment.GetEnvironmentVariable("PATH");
                if (string.IsNullOrEmpty(pathEnv)) return;
                foreach (string raw in pathEnv.Split(';'))
                {
                    string dir = raw.Trim().Trim('"');
                    if (dir.Length == 0) continue;
                    AddPathCandidate(list, dir, "PATH");
                }
            }
            catch { }
        }

        private static void AddRegistryCandidates(List<Candidate> list)
        {
            foreach (RegistryHive hive in new RegistryHive[] { RegistryHive.LocalMachine, RegistryHive.CurrentUser })
            {
                foreach (RegistryView view in new RegistryView[] { RegistryView.Registry64, RegistryView.Registry32 })
                {
                    try
                    {
                        using (RegistryKey baseKey = RegistryKey.OpenBaseKey(hive, view))
                        {
                            if (baseKey == null) continue;
                            foreach (string root in RegistryRoots)
                            {
                                try
                                {
                                    using (RegistryKey key = baseKey.OpenSubKey(root))
                                    {
                                        if (key == null) continue;
                                        string home = key.GetValue("JavaHome") as string;
                                        if (!string.IsNullOrEmpty(home)) AddPathCandidate(list, home, "注册表");
                                        foreach (string subName in key.GetSubKeyNames())
                                        {
                                            try
                                            {
                                                using (RegistryKey sub = key.OpenSubKey(subName))
                                                {
                                                    if (sub == null) continue;
                                                    home = sub.GetValue("JavaHome") as string;
                                                    if (!string.IsNullOrEmpty(home)) AddPathCandidate(list, home, "注册表");
                                                }
                                            }
                                            catch { }
                                        }
                                    }
                                }
                                catch { }
                            }
                        }
                    }
                    catch { }
                }
            }
        }

        private static void AddCommonFolderCandidates(List<Candidate> list)
        {
            List<string> roots = new List<string>();
            AddEnvRoot(roots, "ProgramFiles");
            AddEnvRoot(roots, "ProgramW6432");
            AddEnvRoot(roots, "ProgramFiles(x86)");
            string local = Environment.GetEnvironmentVariable("LOCALAPPDATA");
            if (!string.IsNullOrEmpty(local))
            {
                roots.Add(Path.Combine(local, "Programs"));
                roots.Add(Path.Combine(local, "JetBrains", "Toolbox"));
            }
            foreach (string root in roots)
            {
                if (string.IsNullOrEmpty(root)) continue;
                foreach (string vendor in VendorFolders)
                {
                    try
                    {
                        string dir = Path.Combine(root, vendor);
                        if (!Directory.Exists(dir)) continue;
                        foreach (string sub in SafeDirectories(dir)) AddPathCandidate(list, sub, "常见安装目录");
                    }
                    catch { }
                }
                try
                {
                    string jbr = Path.Combine(root, "Android", "Android Studio", "jbr");
                    if (Directory.Exists(jbr)) AddPathCandidate(list, jbr, "常见安装目录");
                }
                catch { }
            }
            string user = Environment.GetEnvironmentVariable("USERPROFILE");
            if (!string.IsNullOrEmpty(user))
            {
                foreach (string folder in new string[] { ".jdks", ".sdkman\\candidates\\java" })
                {
                    try
                    {
                        string dir = Path.Combine(user, folder);
                        if (Directory.Exists(dir)) foreach (string sub in SafeDirectories(dir)) AddPathCandidate(list, sub, "用户工具链");
                    }
                    catch { }
                }
            }
        }

        private static void AddEnvRoot(List<string> roots, string name)
        {
            string value = Environment.GetEnvironmentVariable(name);
            if (!string.IsNullOrEmpty(value)) roots.Add(value);
        }

        private static string[] SafeDirectories(string dir)
        {
            try { return Directory.GetDirectories(dir); } catch { return new string[0]; }
        }
    }
}
