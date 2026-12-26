using System;
using System.IO;
using System.Text;

namespace GalaxyKernelShared
{
    /// <summary>Shared last-crash marker between the launcher and the console.</summary>
    public sealed class CrashCacheInfo
    {
        public DateTime Time;
        public int ExitCode;
        public bool Memory;
        public string Message = string.Empty;
        public string MarkerTime { get { return Time.ToString("yyyy-MM-dd HH:mm:ss"); } }
    }

    public static class CrashCache
    {
        public static string Dir()
        {
            string overrideDir = Environment.GetEnvironmentVariable("GALAXYKERNEL_CRASH_CACHE_DIR");
            if (!string.IsNullOrEmpty(overrideDir)) { try { Directory.CreateDirectory(overrideDir); } catch { } return overrideDir; }
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            try { Directory.CreateDirectory(dir); } catch { } return dir;
        }
        public static string CachePath() { return Path.Combine(Dir(), "last-crash.txt"); }
        public static string AckPath() { return Path.Combine(Dir(), "last-crash-ack.txt"); }

        public static void Write(int exitCode, bool memory, string message, string details)
        {
            try
            {
                StringBuilder text = new StringBuilder();
                text.AppendLine("time=" + DateTime.UtcNow.ToString("o"));
                text.AppendLine("exit=" + exitCode);
                text.AppendLine("memory=" + (memory ? "true" : "false"));
                text.AppendLine("message=" + OneLine(message));
                text.AppendLine("details=" + OneLine(details));
                File.WriteAllText(CachePath(), text.ToString(), new UTF8Encoding(false));
            }
            catch { }
        }

        public static CrashCacheInfo Read()
        {
            try
            {
                string file = CachePath(); if (!File.Exists(file)) return null;
                CrashCacheInfo info = new CrashCacheInfo();
                foreach (string line in File.ReadAllLines(file))
                {
                    int eq = line.IndexOf('='); if (eq <= 0) continue;
                    string key = line.Substring(0, eq).Trim(); string value = line.Substring(eq + 1).Trim();
                    if (key == "time") { DateTime t; if (DateTime.TryParse(value, null, System.Globalization.DateTimeStyles.RoundtripKind, out t)) info.Time = t.ToLocalTime(); }
                    else if (key == "exit") { int n; if (int.TryParse(value, out n)) info.ExitCode = n; }
                    else if (key == "memory") info.Memory = string.Equals(value, "true", StringComparison.OrdinalIgnoreCase);
                    else if (key == "message") info.Message = value;
                }
                if (info.Time == default(DateTime)) info.Time = File.GetLastWriteTime(CachePath());
                return info;
            }
            catch { return null; }
        }

        public static bool NeedsNotice()
        {
            try
            {
                string file = CachePath(); if (!File.Exists(file)) return false;
                string marker = File.GetLastWriteTimeUtc(file).Ticks.ToString();
                if (File.Exists(AckPath()) && File.ReadAllText(AckPath()).Trim() == marker) return false;
                return true;
            }
            catch { return false; }
        }

        public static void Acknowledge()
        {
            try { File.WriteAllText(AckPath(), File.GetLastWriteTimeUtc(CachePath()).Ticks.ToString()); } catch { }
        }

        private static string OneLine(string text) { return string.IsNullOrEmpty(text) ? string.Empty : text.Replace("\r", " ").Replace("\n", " | "); }
    }
}
