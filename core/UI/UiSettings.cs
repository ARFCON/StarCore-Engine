using System;
using System.IO;

namespace GalaxyKernelCore.UI
{
    /// <summary>Console UI settings (refresh-rate cap only affects this program, not the game).</summary>
    internal static class UiSettings
    {
        public static string StatePath()
        {
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            Directory.CreateDirectory(dir);
            return Path.Combine(dir, "ui-settings.txt");
        }

        public static int LoadRefreshRate()
        {
            int fallback = DisplayCapabilities.MaxRefreshRate();
            try
            {
                string file = StatePath(); if (!File.Exists(file)) return Clamp(fallback);
                int rate = fallback;
                foreach (string line in File.ReadAllLines(file))
                {
                    int eq = line.IndexOf('='); if (eq <= 0) continue;
                    if (line.Substring(0, eq).Trim() == "refreshRate") { int n; if (int.TryParse(line.Substring(eq + 1).Trim(), out n)) rate = n; }
                }
                return Clamp(rate);
            }
            catch { return Clamp(fallback); }
        }

        public static void SaveRefreshRate(int rate)
        {
            try { File.WriteAllText(StatePath(), "refreshRate=" + Clamp(rate) + Environment.NewLine); } catch { }
        }

        public static int Clamp(int hz) { return Math.Max(30, Math.Min(500, hz)); }
    }
}
