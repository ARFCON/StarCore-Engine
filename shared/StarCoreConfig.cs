using System;
using System.Collections.Generic;
using System.IO;

namespace GalaxyKernelShared
{
    /// <summary>StarCore-owned settings (galaxy-kernel.properties). Never reads Miko/vmparams/fr.vmparams.</summary>
    public static class StarCoreConfig
    {
        public static string FindConfigPath(string gameRoot, string packageRoot)
        {
            List<string> candidates = new List<string>();
            if (!string.IsNullOrEmpty(gameRoot))
            {
                candidates.Add(Path.Combine(gameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties"));
                candidates.Add(Path.Combine(gameRoot, "mods", "galaxy-kernel", "galaxy-kernel.properties"));
            }
            if (!string.IsNullOrEmpty(packageRoot))
            {
                candidates.Add(Path.Combine(packageRoot, "config", "galaxy-kernel.properties"));
                candidates.Add(Path.Combine(packageRoot, "mod", "galaxy-kernel", "config", "galaxy-kernel.properties"));
            }
            foreach (string candidate in candidates) { if (File.Exists(candidate)) return candidate; }
            return candidates.Count > 0 ? candidates[0] : null;
        }

        public static bool TryReadValue(string path, string key, out string value)
        {
            value = null;
            if (string.IsNullOrEmpty(path) || !File.Exists(path)) return false;
            try
            {
                foreach (string line in File.ReadAllLines(path))
                {
                    string text = line.Trim();
                    if (text.Length == 0 || text.StartsWith("#") || text.StartsWith("!")) continue;
                    int equals = text.IndexOf('=');
                    if (equals <= 0) continue;
                    if (string.Equals(text.Substring(0, equals).Trim(), key, StringComparison.OrdinalIgnoreCase))
                    {
                        value = text.Substring(equals + 1).Trim();
                        return true;
                    }
                }
            }
            catch { }
            return false;
        }

        public static string ReadValue(string gameRoot, string packageRoot, string key)
        {
            string value;
            string path = FindConfigPath(gameRoot, packageRoot);
            return TryReadValue(path, key, out value) ? value : null;
        }

        public static int ReadInt(string gameRoot, string packageRoot, string key, int fallback)
        {
            string text = ReadValue(gameRoot, packageRoot, key);
            int value;
            return int.TryParse(text, out value) ? value : fallback;
        }

        public static bool ReadBool(string gameRoot, string packageRoot, string key, bool fallback)
        {
            string text = ReadValue(gameRoot, packageRoot, key);
            if (string.IsNullOrEmpty(text)) return fallback;
            if (string.Equals(text, "true", StringComparison.OrdinalIgnoreCase)) return true;
            if (string.Equals(text, "false", StringComparison.OrdinalIgnoreCase)) return false;
            return fallback;
        }
    }
}
