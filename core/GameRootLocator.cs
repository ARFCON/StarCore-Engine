using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using Microsoft.Win32;

namespace GalaxyKernelCore
{
    internal sealed class GameRootCandidate
    {
        public string Root;
        public string Source;
    }

    /// <summary>Finds a Starsector root without asking the user: package neighbors, Steam libraries and common drive folders.</summary>
    internal static class GameRootLocator
    {
        public const string CoreMarker = "starsector-core\\starfarer_obf.jar";

        public static bool IsGameRoot(string dir)
        {
            try { return !string.IsNullOrEmpty(dir) && File.Exists(Path.Combine(dir, CoreMarker)); } catch { return false; }
        }

        public static GameRootCandidate Detect(string exeDir)
        {
            GameRootCandidate hit = DetectNear(exeDir);
            if (hit != null) return hit;
            hit = DetectSteam();
            if (hit != null) return hit;
            hit = DetectCommonPaths();
            if (hit != null) return hit;
            return ShallowDriveScan();
        }

        private static GameRootCandidate DetectNear(string exeDir)
        {
            if (string.IsNullOrEmpty(exeDir)) return null;
            try
            {
                string dir = Path.GetFullPath(exeDir);
                for (int i = 0; i < 6 && !string.IsNullOrEmpty(dir); i++)
                {
                    if (IsGameRoot(dir)) return Make(dir, "程序所在目录");
                    foreach (string name in new string[] { "Starsector", "STAR", "Starsector 0.98a-RC8", "Starsector v0.98" })
                    {
                        string candidate = Path.Combine(dir, name);
                        if (IsGameRoot(candidate)) return Make(candidate, "程序相邻目录");
                    }
                    foreach (string sub in SafeDirectories(dir))
                    {
                        if (IsGameRoot(sub)) return Make(sub, "程序相邻目录");
                        string low = Path.GetFileName(sub).ToLowerInvariant();
                        if (!low.Contains("starsector") && low != "star" && !low.Contains("远星")) continue;
                        foreach (string child in SafeDirectories(sub)) if (IsGameRoot(child)) return Make(child, "程序相邻目录");
                    }
                    DirectoryInfo parent = Directory.GetParent(dir);
                    if (parent == null) break;
                    dir = parent.FullName;
                }
            }
            catch { }
            return null;
        }

        private static GameRootCandidate DetectSteam()
        {
            List<string> steamRoots = new List<string>();
            AddSteamRoot(steamRoots, ReadRegistry(Registry.CurrentUser, @"Software\Valve\Steam", "SteamPath"));
            AddSteamRoot(steamRoots, ReadRegistry(Registry.LocalMachine, @"SOFTWARE\WOW6432Node\Valve\Steam", "InstallPath"));
            AddSteamRoot(steamRoots, ReadRegistry(Registry.LocalMachine, @"SOFTWARE\Valve\Steam", "InstallPath"));
            foreach (string steam in steamRoots)
            {
                List<string> libraries = new List<string>();
                AddLibrary(libraries, steam);
                string vdf = Path.Combine(steam, "steamapps", "libraryfolders.vdf");
                if (File.Exists(vdf))
                {
                    try
                    {
                        string text = File.ReadAllText(vdf);
                        int index = 0;
                        while ((index = text.IndexOf("\"path\"", index, StringComparison.OrdinalIgnoreCase)) >= 0)
                        {
                            index += 6;
                            int start = text.IndexOf('"', index); if (start < 0) break;
                            int end = text.IndexOf('"', start + 1); if (end < 0) break;
                            string value = text.Substring(start + 1, end - start - 1).Replace("\\\\", "\\");
                            AddLibrary(libraries, value); index = end + 1;
                        }
                    }
                    catch { }
                }
                foreach (string lib in libraries)
                {
                    string common = Path.Combine(lib, "steamapps", "common");
                    if (!Directory.Exists(common)) continue;
                    foreach (string dir in SafeDirectories(common))
                    {
                        if (IsGameRoot(dir)) return Make(dir, "Steam 库自动识别");
                        if (Path.GetFileName(dir).IndexOf("Starsector", StringComparison.OrdinalIgnoreCase) >= 0)
                        {
                            foreach (string child in SafeDirectories(dir)) if (IsGameRoot(child)) return Make(child, "Steam 库自动识别");
                        }
                    }
                }
            }
            return null;
        }

        private static void AddSteamRoot(List<string> roots, string value)
        {
            if (string.IsNullOrEmpty(value)) return;
            string clean = value.Trim().Trim('"').Replace("/", "\\");
            try { clean = Path.GetFullPath(clean); } catch { return; }
            if (!Directory.Exists(clean)) return;
            foreach (string existing in roots) if (string.Equals(existing, clean, StringComparison.OrdinalIgnoreCase)) return;
            roots.Add(clean);
        }

        private static void AddLibrary(List<string> libraries, string value)
        {
            if (string.IsNullOrEmpty(value)) return;
            string clean;
            try { clean = Path.GetFullPath(value); } catch { return; }
            if (!Directory.Exists(clean)) return;
            foreach (string existing in libraries) if (string.Equals(existing, clean, StringComparison.OrdinalIgnoreCase)) return;
            libraries.Add(clean);
        }

        private static string ReadRegistry(RegistryKey hive, string subKey, string valueName)
        {
            try { using (RegistryKey key = hive.OpenSubKey(subKey)) { if (key == null) return null; object value = key.GetValue(valueName); return value == null ? null : Convert.ToString(value); } } catch { return null; }
        }

        private static GameRootCandidate DetectCommonPaths()
        {
            foreach (DriveInfo drive in SafeDrives())
            {
                string root = drive.RootDirectory.FullName;
                string[] direct = { "Starsector", "STAR", "Games\\Starsector", "game\\Starsector", "game\\STAR", "Program Files\\Starsector", "Program Files (x86)\\Starsector" };
                foreach (string rel in direct)
                {
                    string candidate = Path.Combine(root, rel);
                    if (IsGameRoot(candidate)) return Make(candidate, "常见路径自动识别");
                }
            }
            return null;
        }

        private static GameRootCandidate ShallowDriveScan()
        {
            Stopwatch watch = Stopwatch.StartNew();
            foreach (DriveInfo drive in SafeDrives())
            {
                if (watch.ElapsedMilliseconds > 3500) break;
                string root = drive.RootDirectory.FullName;
                foreach (string first in SafeDirectories(root))
                {
                    if (watch.ElapsedMilliseconds > 3500) break;
                    string name = Path.GetFileName(first);
                    if (name.StartsWith("$", StringComparison.Ordinal) || name.Equals("Windows", StringComparison.OrdinalIgnoreCase) || name.Equals("ProgramData", StringComparison.OrdinalIgnoreCase) || name.Equals("System Volume Information", StringComparison.OrdinalIgnoreCase)) continue;
                    if (IsGameRoot(first)) return Make(first, "磁盘扫描自动识别");
                    string low = name.ToLowerInvariant();
                    bool interesting = low.Contains("star") || low.Contains("game") || low.Contains("远星");
                    foreach (string second in SafeDirectories(first))
                    {
                        if (watch.ElapsedMilliseconds > 3500) break;
                        if (IsGameRoot(second)) return Make(second, "磁盘扫描自动识别");
                        if (!interesting) continue;
                        foreach (string third in SafeDirectories(second))
                        {
                            if (watch.ElapsedMilliseconds > 3500) break;
                            if (IsGameRoot(third)) return Make(third, "磁盘扫描自动识别");
                        }
                    }
                }
            }
            return null;
        }

        private static List<DriveInfo> SafeDrives()
        {
            List<DriveInfo> result = new List<DriveInfo>();
            try
            {
                foreach (DriveInfo drive in DriveInfo.GetDrives())
                {
                    try { if (drive.IsReady && (drive.DriveType == DriveType.Fixed || drive.DriveType == DriveType.Removable)) result.Add(drive); } catch { }
                }
            }
            catch { }
            return result;
        }

        private static string[] SafeDirectories(string dir)
        {
            try { return Directory.GetDirectories(dir); } catch { return new string[0]; }
        }

        private static GameRootCandidate Make(string root, string source)
        {
            GameRootCandidate hit = new GameRootCandidate();
            try { hit.Root = Path.GetFullPath(root); } catch { hit.Root = root; }
            hit.Source = source;
            return hit;
        }
    }
}
