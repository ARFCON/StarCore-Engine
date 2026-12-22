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
        public bool AggressiveCampaignParallel = true;
        public bool SafeMode = false;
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
            // The installed game config is the live source of truth; package config is only a fallback.
            string game = Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties");
            if (File.Exists(game)) return game;
            string package = Path.Combine(paths.PackageRoot, "config", "galaxy-kernel.properties");
            return File.Exists(package) ? package : game;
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
                else if (key == "aggressiveCampaignParallel") values.AggressiveCampaignParallel = value == "true";
                else if (key == "safeMode") values.SafeMode = value == "true";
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
            updates["aggressiveCampaignParallel"] = values.AggressiveCampaignParallel ? "true" : "false";
            updates["safeMode"] = values.SafeMode ? "true" : "false";
            List<string> targets = new List<string>();
            targets.Add(PerformancePath(paths));
            targets.Add(Path.Combine(paths.PackageRoot, "config", "galaxy-kernel.properties"));
            targets.Add(Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "config", "galaxy-kernel.properties"));
            targets.Add(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties"));
            Dictionary<string, string> snapshots = new Dictionary<string, string>();
            foreach (string target in targets)
            {
                if (!File.Exists(target)) continue;
                string key = Path.GetFullPath(target);
                if (!snapshots.ContainsKey(key)) snapshots[key] = File.ReadAllText(target);
            }
            try
            {
                foreach (string target in targets)
                {
                    if (File.Exists(target)) UpdatePropertyFile(target, updates);
                }
            }
            catch
            {
                foreach (KeyValuePair<string, string> snapshot in snapshots)
                {
                    try { File.WriteAllText(snapshot.Key, snapshot.Value, new UTF8Encoding(false)); } catch { }
                }
                throw;
            }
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
            if (!File.Exists(path)) throw new FileNotFoundException("settings.json 缺失，无法写入屏幕配置", path);
            string text = File.ReadAllText(path);
            if (!Regex.IsMatch(text, "\"fps\"\\s*:\\s*\\d+") || !Regex.IsMatch(text, "\"vsync\"\\s*:\\s*(true|false)"))
                throw new InvalidOperationException("settings.json 缺少 fps/vsync 字段，未写入");
            Backup(path);
            text = Regex.Replace(text, "(\"fps\"\\s*:\\s*)\\d+", "${1}" + values.Fps);
            text = Regex.Replace(text, "(\"vsync\"\\s*:\\s*)(true|false)", "${1}" + (values.Vsync ? "true" : "false"));
            File.WriteAllText(path, text, new UTF8Encoding(false));
        }

        private static int ReadMegabytes(string text, string option, int fallback)
        {
            Match match = Regex.Match(text, option + "(\\d+)([mMgG])");
            if (!match.Success) return fallback;
            int value;
            if (!int.TryParse(match.Groups[1].Value, out value)) return fallback;
            return match.Groups[2].Value.Equals("g", StringComparison.OrdinalIgnoreCase) ? value * 1024 : value;
        }

        public static MemoryValues ReadMemory(PathOptions paths)
        {
            MemoryValues values = new MemoryValues();
            string path = MikoPath(paths);
            if (!File.Exists(path)) return values;
            string text = File.ReadAllText(path);
            values.MinMb = ReadMegabytes(text, "-Xms", values.MinMb);
            values.MaxMb = ReadMegabytes(text, "-Xmx", values.MaxMb);
            return values;
        }

        public static void WriteMemory(PathOptions paths, MemoryValues values)
        {
            string miko = MikoPath(paths);
            string info = Path.Combine(paths.GameRoot, "Miko_Info.txt");
            string vm = Path.Combine(paths.GameRoot, "vmparams");
            string mikoText = File.Exists(miko) ? File.ReadAllText(miko) : null;
            string infoText = File.Exists(info) ? File.ReadAllText(info) : null;
            string vmText = File.Exists(vm) ? File.ReadAllText(vm) : null;
            if (mikoText != null && (!Regex.IsMatch(mikoText, "-Xms\\d+[mMgG]") || !Regex.IsMatch(mikoText, "-Xmx\\d+[mMgG]")))
                throw new InvalidOperationException("Miko_Simple.txt 缺少 -Xms/-Xmx，未写入");
            if (vmText != null && (!Regex.IsMatch(vmText, "-Xms\\d+[mMgG]") || !Regex.IsMatch(vmText, "-Xmx\\d+[mMgG]")))
                throw new InvalidOperationException("vmparams 缺少 -Xms/-Xmx，未写入");
            if (infoText != null && !Regex.IsMatch(infoText, "(?m)^Memory allocation\\s*:\\s*\\d+ MB"))
                throw new InvalidOperationException("Miko_Info.txt 缺少 Memory allocation 字段，未写入");
            bool launchChanged = false;
            if (mikoText != null)
            {
                Backup(miko);
                string updated = Regex.Replace(mikoText, "-Xms\\d+[mMgG]", "-Xms" + values.MinMb + "m");
                updated = Regex.Replace(updated, "-Xmx\\d+[mMgG]", "-Xmx" + values.MaxMb + "m");
                File.WriteAllText(miko, updated, new UTF8Encoding(false)); launchChanged = true;
            }
            if (infoText != null)
            {
                Backup(info);
                string updated = Regex.Replace(infoText, "(?m)^Memory allocation\\s*:\\s*\\d+ MB", "Memory allocation    : " + values.MaxMb + " MB");
                File.WriteAllText(info, updated, new UTF8Encoding(false));
            }
            if (vmText != null)
            {
                Backup(vm);
                string updated = Regex.Replace(vmText, "-Xms\\d+[mMgG]", "-Xms" + values.MinMb + "m");
                updated = Regex.Replace(updated, "-Xmx\\d+[mMgG]", "-Xmx" + values.MaxMb + "m");
                File.WriteAllText(vm, updated, new UTF8Encoding(false)); launchChanged = true;
            }
            if (!launchChanged) throw new InvalidOperationException("未找到 Miko_Simple.txt 或 vmparams，无法写入内存分配");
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