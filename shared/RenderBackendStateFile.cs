using System;
using System.Collections.Generic;
using System.IO;
using System.Text;

namespace GalaxyKernelShared
{
    /// <summary>Single C# reader/writer for starsector-core/render-backend (shared format with the Java agent).</summary>
    public sealed class RenderBackendStateFile
    {
        public string Mode = "";
        public string Backend = "";
        public string Status = "";
        public string Reason = "";
        public string Updated = "";
        public string GlVendor = "";
        public string GlRenderer = "";
        public string GlVersion = "";

        public bool ShouldLaunchVulkan
        {
            get
            {
                return string.Equals(Backend, "vulkan", StringComparison.OrdinalIgnoreCase)
                    && !string.Equals(Status, "fallback", StringComparison.OrdinalIgnoreCase);
            }
        }

        public static string PathFor(string gameRoot)
        {
            return Path.Combine(gameRoot, "starsector-core", "render-backend");
        }

        public static RenderBackendStateFile Read(string gameRoot)
        {
            try
            {
                string path = PathFor(gameRoot);
                if (!File.Exists(path)) return null;
                return Parse(File.ReadAllLines(path, Encoding.UTF8));
            }
            catch (Exception)
            {
                return null;
            }
        }

        public static RenderBackendStateFile Parse(IEnumerable<string> lines)
        {
            RenderBackendStateFile state = new RenderBackendStateFile();
            if (lines == null) return state;
            foreach (string raw in lines)
            {
                if (raw == null) continue;
                int eq = raw.IndexOf('=');
                if (eq <= 0) continue;
                string key = raw.Substring(0, eq).Trim();
                string value = raw.Substring(eq + 1).Trim();
                if (key == "mode") state.Mode = value;
                else if (key == "backend") state.Backend = value;
                else if (key == "status") state.Status = value;
                else if (key == "reason") state.Reason = value;
                else if (key == "updated") state.Updated = value;
                else if (key == "glVendor") state.GlVendor = value;
                else if (key == "glRenderer") state.GlRenderer = value;
                else if (key == "glVersion") state.GlVersion = value;
            }
            return state;
        }

        public static List<string> UpdateLines(IList<string> existing, string backend, string status, string reason, string updated)
        {
            List<string> lines = existing == null ? new List<string>() : new List<string>(existing);
            bool hasBackend = false, hasStatus = false, hasReason = false, hasUpdated = false;
            for (int i = 0; i < lines.Count; i++)
            {
                string raw = lines[i];
                if (raw == null) continue;
                int eq = raw.IndexOf('=');
                if (eq <= 0) continue;
                string key = raw.Substring(0, eq).Trim();
                if (key == "backend") { lines[i] = "backend=" + (backend ?? string.Empty); hasBackend = true; }
                else if (key == "status") { lines[i] = "status=" + (status ?? string.Empty); hasStatus = true; }
                else if (key == "reason") { lines[i] = "reason=" + (reason ?? string.Empty); hasReason = true; }
                else if (key == "updated") { lines[i] = "updated=" + (updated ?? string.Empty); hasUpdated = true; }
            }
            if (!hasBackend) lines.Add("backend=" + (backend ?? string.Empty));
            if (!hasStatus) lines.Add("status=" + (status ?? string.Empty));
            if (!hasReason) lines.Add("reason=" + (reason ?? string.Empty));
            if (!hasUpdated) lines.Add("updated=" + (updated ?? string.Empty));
            return lines;
        }

        public static void Update(string gameRoot, string backend, string status, string reason)
        {
            try
            {
                string path = PathFor(gameRoot);
                List<string> existing = File.Exists(path) ? new List<string>(File.ReadAllLines(path, Encoding.UTF8)) : new List<string>();
                List<string> lines = UpdateLines(existing, backend, status, reason, DateTime.UtcNow.ToString("o"));
                File.WriteAllLines(path, lines.ToArray(), new UTF8Encoding(false));
            }
            catch (Exception)
            {
                // Launcher diagnostics never fail the launch path.
            }
        }
    }
}
