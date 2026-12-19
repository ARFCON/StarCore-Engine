using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;

namespace GalaxyKernelCore
{
    internal sealed class PerformanceValues
    {
        public string Profile = "all";
        public int MaxWorkers = 24;
        public string ParallelThreads = "auto";
        public int MinParallelItems = 256;
        public int MarketDivisor = 4;
        public bool MarketCommodityParallel = true;
        public bool BatchCommodityParallel = true;
        public bool StarSystemSchedule = true;
        public bool MarketEventCache = true;
    }

    internal sealed class ScreenValues
    {
        public int Fps = 360;
        public bool Vsync = true;
    }

    internal sealed class MemoryValues
    {
        public int MinMb = 10240;
        public int MaxMb = 10240;
    }

    internal static class GameConfig
    {
        public static string PerformancePath(PathOptions paths)
        {
            string package = Path.Combine(paths.PackageRoot, "config", "galaxy-kernel.properties");
            if (File.Exists(package)) return package;
            return Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties");
        }

        public static PerformanceValues ReadPerformance(PathOptions paths)
        {
            PerformanceValues values = new PerformanceValues();
            string path = PerformancePath(paths);
            if (!File.Exists(path)) return values;
            foreach (string line in File.ReadAllLines(path))
            {
                string text = line.Trim();
                if (text.Length == 0 || text.StartsWith("#")) continue;
                int equals = text.IndexOf('=');
                if (equals <= 0) continue;
                string key = text.Substring(0, equals).Trim();
                string value = text.Substring(equals + 1).Trim();
                int number;
                if (key == "profile") values.Profile = value;
                else if (key == "maxWorkers" && int.TryParse(value, out number)) values.MaxWorkers = number;
                else if (key == "parallelThreads") values.ParallelThreads = value;
                else if (key == "minParallelItems" && int.TryParse(value, out number)) values.MinParallelItems = number;
                else if (key == "marketDivisor" && int.TryParse(value, out number)) values.MarketDivisor = number;
                else if (key == "marketCommodityParallel") values.MarketCommodityParallel = value == "true";
                else if (key == "batchCommodityParallel") values.BatchCommodityParallel = value == "true";
                else if (key == "starSystemSchedule") values.StarSystemSchedule = value == "true";
                else if (key == "marketEventCache") values.MarketEventCache = value == "true";
            }
            return values;
        }

        public static void WritePerformance(PathOptions paths, PerformanceValues values)
        {
            Dictionary<string, string> updates = new Dictionary<string, string>();
            updates["profile"] = values.Profile;
            updates["maxWorkers"] = values.MaxWorkers.ToString();
            updates["parallelThreads"] = values.ParallelThreads;
            updates["minParallelItems"] = values.MinParallelItems.ToString();
            updates["marketDivisor"] = values.MarketDivisor.ToString();
            updates["marketCommodityParallel"] = values.MarketCommodityParallel ? "true" : "false";
            updates["batchCommodityParallel"] = values.BatchCommodityParallel ? "true" : "false";
            updates["starSystemSchedule"] = values.StarSystemSchedule ? "true" : "false";
            updates["marketEventCache"] = values.MarketEventCache ? "true" : "false";
            UpdatePropertyFile(PerformancePath(paths), updates);
            string mod = Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "config", "galaxy-kernel.properties");
            if (File.Exists(mod)) UpdatePropertyFile(mod, updates);
            string installed = Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties");
            if (File.Exists(installed)) UpdatePropertyFile(installed, updates);
        }

        private static void UpdatePropertyFile(string path, Dictionary<string, string> updates)
        {
            List<string> lines = new List<string>();
            HashSet<string> seen = new HashSet<string>();
            if (File.Exists(path))
            {
                Backup(path);
                foreach (string line in File.ReadAllLines(path))
                {
                    string text = line.Trim();
                    int equals = text.IndexOf('=');
                    if (!text.StartsWith("#") && equals > 0)
                    {
                        string key = text.Substring(0, equals).Trim();
                        if (updates.ContainsKey(key)) { lines.Add(key + "=" + updates[key]); seen.Add(key); continue; }
                    }
                    lines.Add(line);
                }
            }
            foreach (KeyValuePair<string, string> pair in updates)
            {
                if (!seen.Contains(pair.Key)) lines.Add(pair.Key + "=" + pair.Value);
            }
            Directory.CreateDirectory(Path.GetDirectoryName(path));
            File.WriteAllLines(path, lines, new UTF8Encoding(false));
        }

        public static ScreenValues ReadScreen(PathOptions paths)
        {
            ScreenValues values = new ScreenValues();
            string path = SettingsPath(paths);
            if (!File.Exists(path)) return values;
            string text = File.ReadAllText(path);
            Match fps = Regex.Match(text, "\"fps\"\\s*:\\s*(\\d+)");
            if (fps.Success) values.Fps = int.Parse(fps.Groups[1].Value);
            Match vsync = Regex.Match(text, "\"vsync\"\\s*:\\s*(true|false)");
            if (vsync.Success) values.Vsync = vsync.Groups[1].Value == "true";
            return values;
        }

        public static void WriteScreen(PathOptions paths, ScreenValues values)
        {
            string path = SettingsPath(paths);
            Backup(path);
            string text = File.ReadAllText(path);
            text = Regex.Replace(text, "(\"fps\"\\s*:\\s*)\\d+", "${1}" + values.Fps);
            text = Regex.Replace(text, "(\"vsync\"\\s*:\\s*)(true|false)", "${1}" + (values.Vsync ? "true" : "false"));
            File.WriteAllText(path, text, new UTF8Encoding(false));
        }

        public static MemoryValues ReadMemory(PathOptions paths)
        {
            MemoryValues values = new MemoryValues();
            string path = MikoPath(paths);
            if (!File.Exists(path)) return values;
            string text = File.ReadAllText(path);
            Match min = Regex.Match(text, "(?m)^-Xms(\\d+)m\\s*$");
            Match max = Regex.Match(text, "(?m)^-Xmx(\\d+)m\\s*$");
            if (min.Success) values.MinMb = int.Parse(min.Groups[1].Value);
            if (max.Success) values.MaxMb = int.Parse(max.Groups[1].Value);
            return values;
        }

        public static void WriteMemory(PathOptions paths, MemoryValues values)
        {
            string miko = MikoPath(paths);
            if (File.Exists(miko))
            {
                Backup(miko);
                string text = File.ReadAllText(miko);
                text = Regex.Replace(text, "(?m)^-Xms\\d+m\\s*$", "-Xms" + values.MinMb + "m");
                text = Regex.Replace(text, "(?m)^-Xmx\\d+m\\s*$", "-Xmx" + values.MaxMb + "m");
                File.WriteAllText(miko, text, new UTF8Encoding(false));
            }
            string info = Path.Combine(paths.GameRoot, "Miko_Info.txt");
            if (File.Exists(info))
            {
                Backup(info);
                string text = File.ReadAllText(info);
                text = Regex.Replace(text, "(?m)^Memory allocation\\s*:\\s*\\d+ MB", "Memory allocation    : " + values.MaxMb + " MB");
                File.WriteAllText(info, text, new UTF8Encoding(false));
            }
            string vm = Path.Combine(paths.GameRoot, "vmparams");
            if (File.Exists(vm))
            {
                Backup(vm);
                string text = File.ReadAllText(vm);
                text = Regex.Replace(text, "-Xmx\\d+[mg] -Xms\\d+[mg]", "-Xmx" + values.MaxMb + "m -Xms" + values.MinMb + "m");
                File.WriteAllText(vm, text, new UTF8Encoding(false));
            }
        }

        public static string InstalledOptimizations(PathOptions paths)
        {
            List<string> found = new List<string>();
            string miko = MikoPath(paths);
            if (File.Exists(miko))
            {
                foreach (string line in File.ReadAllLines(miko))
                {
                    if (!line.TrimStart().StartsWith("-javaagent:")) continue;
                    string agent = line.Trim().Substring("-javaagent:".Length);
                    int equals = agent.IndexOf('=');
                    if (equals >= 0) agent = agent.Substring(0, equals);
                    string name = Path.GetFileName(agent.Trim());
                    if (!string.IsNullOrEmpty(name)) found.Add(name);
                }
            }
            string[] mods = { "galaxy-kernel", "hypernova_infinite_engine", "SpeedUp", "AITweaks", "BoxUtil", "GraphicsLib", "Particle Engine" };
            foreach (string mod in mods)
            {
                if (Directory.Exists(Path.Combine(paths.GameRoot, "mods", mod))) found.Add(mod);
            }
            if (File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "fr.jar"))) found.Add("FR core");
            if (File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "fr-resource-cache-agent.jar"))) found.Add("FR resource cache");
            return string.Join(", ", found.ToArray());
        }

        private static string SettingsPath(PathOptions paths)
        {
            return Path.Combine(paths.GameRoot, "starsector-core", "data", "config", "settings.json");
        }

        private static string MikoPath(PathOptions paths)
        {
            return Path.Combine(paths.GameRoot, "Miko_Simple.txt");
        }

        public static void Backup(string path)
        {
            string stamp = DateTime.Now.ToString("yyyyMMdd-HHmmss");
            File.Copy(path, path + ".bak-galaxykernel-" + stamp, true);
        }
    }
}
