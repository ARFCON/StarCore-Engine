using System;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;

namespace GalaxyKernelShared
{
    /// <summary>Environment contract shared by launcher and console (C1). Reads config/env-manifest.json when present; falls back to compiled defaults.</summary>
    public sealed class EnvManifestData
    {
        public int Schema = 1;
        public string EngineVersion = EnvContract.DefaultEngineVersion;
        public string RuntimeName = EnvContract.DefaultRuntimeName;
        public string RuntimeVersion = "25.0.5.1";
        public int RuntimeMajor = EnvContract.DefaultRuntimeMajor;
        public int AcceptMinMajor = EnvContract.DefaultAcceptMinMajor;
        public string RuntimeDir = EnvContract.JavaDirName;
        public string BundledArchive = EnvContract.DefaultBundledArchive;
        public string UpstreamSha256 = EnvContract.DefaultUpstreamSha256;
        public string ModId = EnvContract.DefaultModId;
        public string ModDir = EnvContract.DefaultModDir;
        public string LastApplyRel = EnvContract.DefaultLastApplyRel;
        public string LockRel = EnvContract.DefaultLockRel;
        public string DisabledModsRel = EnvContract.DefaultDisabledModsRel;
        public string OwnedAgentLine = EnvContract.DefaultOwnedAgentLine;
        public string OwnedAgentPattern = EnvContract.DefaultOwnedAgentPattern;
        public string LegacyOwnedAgentPattern = EnvContract.DefaultLegacyOwnedAgentPattern;
        public string ManifestPath;
        public string ManifestSha256;
    }

    public static class EnvContract
    {
        public const int Schema = 1;
        public const string DefaultEngineVersion = "0.70.0";
        public const string DefaultRuntimeName = "jdk25";
        public const int DefaultRuntimeMajor = 25;
        public const int DefaultAcceptMinMajor = 25;
        public const string JavaDirName = "jdk-25";
        public const string LegacyJdkDirName = "jdk-28+13";
        public const string DefaultBundledArchive = "bundled/jdk25.zip";
        public const string DefaultUpstreamSha256 = "01C1C4CFE8C0E04A22A46D3CD1DDD18B9DB9FB2A1B0A88FFD90E0AA57420845E";
        public const string DefaultModId = "galaxy_kernel";
        public const string DefaultModDir = "mods/galaxy-kernel";
        public const string DefaultLastApplyRel = "starcore-data/env/last-apply.json";
        public const string DefaultLockRel = ".galaxy-kernel-tmp/env.lock";
        public const string DefaultDisabledModsRel = "starcore-data/disabled-mods.json";
        public const string DefaultOwnedAgentLine = "-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties";
        public const string DefaultOwnedAgentPattern = "galaxy-kernel-agent\\.jar";
        public const string DefaultLegacyOwnedAgentPattern = "combat-turbo-agent\\.jar";
        public const string EnvScriptRel = "scripts/Configure-GalaxyEnv.ps1";

        public static string ManifestCandidate(string gameRoot, string packageRoot)
        {
            string[] candidates = new string[] {
                packageRoot != null ? Path.Combine(packageRoot, "config", "env-manifest.json") : null,
                packageRoot != null ? Path.Combine(packageRoot, "mods", "galaxy-kernel", "config", "env-manifest.json") : null,
                gameRoot != null ? Path.Combine(gameRoot, "mods", "galaxy-kernel", "config", "env-manifest.json") : null,
                gameRoot != null ? Path.Combine(gameRoot, "config", "env-manifest.json") : null,
                Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "config", "env-manifest.json")
            };
            foreach (string candidate in candidates)
            {
                if (!string.IsNullOrEmpty(candidate) && File.Exists(candidate)) return candidate;
            }
            return null;
        }

        public static EnvManifestData Load(string gameRoot, string packageRoot)
        {
            EnvManifestData data = new EnvManifestData();
            string manifestPath = ManifestCandidate(gameRoot, packageRoot);
            if (manifestPath == null) return data;
            try
            {
                string json = File.ReadAllText(manifestPath);
                data.ManifestPath = manifestPath;
                data.ManifestSha256 = Sha256Text(json);
                data.EngineVersion = Str(json, "engineVersion", data.EngineVersion);
                int schema = Int(json, "schema", data.Schema);
                data.Schema = schema;
                data.RuntimeName = Str(json, "name", data.RuntimeName);
                data.RuntimeVersion = Str(json, "version", data.RuntimeVersion);
                data.RuntimeMajor = Int(json, "major", data.RuntimeMajor);
                data.AcceptMinMajor = Int(json, "acceptMinMajor", data.AcceptMinMajor);
                data.RuntimeDir = Str(json, "dir", data.RuntimeDir);
                data.BundledArchive = Str(json, "archive", data.BundledArchive);
                data.UpstreamSha256 = Str(json, "upstreamSha256", data.UpstreamSha256);
                data.ModId = Str(json, "id", data.ModId);
                data.ModDir = Str(json, "dir", data.ModDir);
                data.LastApplyRel = Str(json, "lastApply", data.LastApplyRel);
                data.LockRel = Str(json, "lock", data.LockRel);
                data.DisabledModsRel = Str(json, "disabledMods", data.DisabledModsRel);
                string owned = OwnedAgentLine(json);
                if (!string.IsNullOrEmpty(owned)) data.OwnedAgentLine = owned;
            }
            catch { }
            return data;
        }

        private static string OwnedAgentLine(string json)
        {
            Match id = Regex.Match(json, "\"id\"\\s*:\\s*\"galaxy-kernel\"");
            if (!id.Success) return null;
            int start = id.Index;
            int end = Math.Min(json.Length, start + 800);
            string slice = json.Substring(start, end - start);
            Match line = Regex.Match(slice, "\"line\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
            if (!line.Success) return null;
            return Unescape(line.Groups[1].Value);
        }

        public static string ResolvePackageRoot(string gameRoot, string explicitRoot)
        {
            if (!string.IsNullOrEmpty(explicitRoot) && HasEnvScript(explicitRoot)) return Path.GetFullPath(explicitRoot);
            System.Collections.Generic.List<string> candidates = new System.Collections.Generic.List<string>();
            string exeDir = AppDomain.CurrentDomain.BaseDirectory;
            if (!string.IsNullOrEmpty(exeDir))
            {
                candidates.Add(exeDir);
                DirectoryInfo dir = new DirectoryInfo(exeDir);
                for (int level = 0; level < 4 && dir != null; level++) { dir = dir.Parent; if (dir != null) candidates.Add(dir.FullName); }
            }
            if (!string.IsNullOrEmpty(gameRoot))
            {
                candidates.Add(gameRoot);
                DirectoryInfo gdir = new DirectoryInfo(gameRoot);
                for (int level = 0; level < 3 && gdir != null; level++)
                {
                    gdir = gdir.Parent;
                    if (gdir == null) break;
                    candidates.Add(gdir.FullName);
                    candidates.Add(Path.Combine(gdir.FullName, "galaxy-kernel"));
                    candidates.Add(Path.Combine(gdir.FullName, "GalaxyKernel", "package"));
                }
            }
            foreach (string candidate in candidates) { if (!string.IsNullOrEmpty(candidate) && HasEnvScript(candidate)) return Path.GetFullPath(candidate); }
            return null;
        }

        public static bool HasEnvScript(string root)
        {
            if (string.IsNullOrEmpty(root)) return false;
            try { return File.Exists(Path.Combine(root, "scripts", "Configure-GalaxyEnv.ps1")); } catch { return false; }
        }

        public static bool QuickStatus(string gameRoot, string packageRoot)
        {
            try
            {
                if (string.IsNullOrEmpty(gameRoot)) return false;
                EnvManifestData m = Load(gameRoot, packageRoot);
                string lastApply = Path.Combine(gameRoot, m.LastApplyRel.Replace('/', Path.DirectorySeparatorChar));
                if (!File.Exists(lastApply)) return false;
                string lastText = File.ReadAllText(lastApply);
                if (!Regex.IsMatch(lastText, "\"ok\"\\s*:\\s*true")) return false;
                if (!string.IsNullOrEmpty(m.ManifestSha256))
                {
                    Match sm = Regex.Match(lastText, "\"manifestSha256\"\\s*:\\s*\"([0-9a-fA-F]+)\"");
                    if (!sm.Success || !string.Equals(sm.Groups[1].Value, m.ManifestSha256, StringComparison.OrdinalIgnoreCase)) return false;
                }
                if (!File.Exists(Path.Combine(gameRoot, m.RuntimeDir, "bin", "java.exe"))) return false;
                if (!Directory.Exists(Path.Combine(gameRoot, m.ModDir))) return false;
                string enabled = Path.Combine(gameRoot, "mods", "enabled_mods.json");
                if (!File.Exists(enabled)) return false;
                if (File.ReadAllText(enabled).IndexOf("\"" + m.ModId + "\"", StringComparison.Ordinal) < 0) return false;
                return true;
            }
            catch { return false; }
        }

        public static string Sha256Text(string text)
        {
            using (SHA256 sha = SHA256.Create())
            {
                byte[] hash = sha.ComputeHash(Encoding.UTF8.GetBytes(text));
                StringBuilder sb = new StringBuilder(hash.Length * 2);
                foreach (byte b in hash) sb.Append(b.ToString("x2"));
                return sb.ToString();
            }
        }

        private static string Str(string json, string key, string fallback)
        {
            Match m = Regex.Match(json, "\"" + Regex.Escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
            if (!m.Success) return fallback;
            return Unescape(m.Groups[1].Value);
        }

        private static int Int(string json, string key, int fallback)
        {
            Match m = Regex.Match(json, "\"" + Regex.Escape(key) + "\"\\s*:\\s*(\\d+)");
            int value;
            if (!m.Success || !int.TryParse(m.Groups[1].Value, out value)) return fallback;
            return value;
        }

        private static string Unescape(string value)
        {
            if (string.IsNullOrEmpty(value) || value.IndexOf('\\') < 0) return value;
            return value.Replace("\\\\", "\\").Replace("\\\"", "\"").Replace("\\/", "/");
        }
    }
}
