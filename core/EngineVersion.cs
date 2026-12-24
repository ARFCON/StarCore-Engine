using System;
using System.Collections.Generic;
using System.IO;
using System.Security.Cryptography;
using System.Text.RegularExpressions;
using System.Threading;
using System.Windows.Forms;

namespace GalaxyKernelCore
{
    internal sealed class EngineVersionInspection
    {
        public string Packaged { get; set; }
        public string Installed { get; set; }
        public bool ModPresent { get; set; }
        public bool NeedsInstallOrUpdate { get; set; }
        public bool ComponentsMatch { get; set; }
        public string Reason { get; set; }
        public string InstallState { get; set; }
        public string GitHubLatest { get; set; }
        public string GitHubError { get; set; }
        public bool GitHubNewer { get; set; }
        public string StatusLine { get; set; }
    }

    internal static class EngineVersion
    {
        public const string Unknown = "未知";
        private static readonly Regex VersionShape = new Regex(@"\d", RegexOptions.Compiled);

        public static string Packaged(PathOptions paths)
        {
            if (paths != null && !string.IsNullOrEmpty(paths.PackageRoot))
            {
                string[] candidates =
                {
                    Path.Combine(paths.PackageRoot, "config", "engine-version.txt"),
                    Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "engine-version.txt"),
                    Path.Combine(paths.PackageRoot, "engine-version.txt")
                };
                foreach (string candidate in candidates)
                {
                    string value = ReadVersion(candidate);
                    if (value != null) return value;
                }
            }
            string embedded = CleanVersion(EngineVersionGenerated.Version);
            if (embedded != null) return embedded;
            try
            {
                string product = CleanVersion(Application.ProductVersion);
                if (product != null) return product;
            }
            catch { }
            return Unknown;
        }

        public static string Installed(PathOptions paths)
        {
            if (paths == null || string.IsNullOrEmpty(paths.GameRoot)) return null;
            return ReadVersion(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "engine-version.txt"));
        }

        public static bool ModPresent(PathOptions paths)
        {
            return paths != null && !string.IsNullOrEmpty(paths.GameRoot)
                && Directory.Exists(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel"));
        }

        public static bool LiveBaked(PathOptions paths)
        {
            if (paths == null || string.IsNullOrEmpty(paths.GameRoot)) return false;
            string state = Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar.galaxy-kernel.state");
            return File.Exists(state) && HasProfileAll(state);
        }

        public static bool IsOutdated(PathOptions paths)
        {
            string latest = Packaged(paths);
            string installed = Installed(paths);
            return !IsKnownVersion(latest) || !IsKnownVersion(installed)
                || !string.Equals(latest, installed, StringComparison.OrdinalIgnoreCase);
        }

        public static bool NeedsInstallOrUpdate(PathOptions paths)
        {
            return CreateBaseInspection(paths).NeedsInstallOrUpdate;
        }

        public static EngineVersionInspection Inspect(PathOptions paths, string githubLatest, string githubError)
        {
            EngineVersionInspection result = CreateBaseInspection(paths);
            result.GitHubLatest = githubLatest;
            result.GitHubError = githubError;
            result.GitHubNewer = IsGitHubNewer(githubLatest, result.Packaged, result.Installed);
            result.StatusLine = BuildStatusLine(result);
            return result;
        }

        public static string StatusLine(PathOptions paths)
        {
            return BuildBaseStatus(CreateBaseInspection(paths));
        }

        public static string StatusLine(PathOptions paths, string githubLatest, string githubError)
        {
            return Inspect(paths, githubLatest, githubError).StatusLine;
        }

        private static EngineVersionInspection CreateBaseInspection(PathOptions paths)
        {
            EngineVersionInspection info = new EngineVersionInspection();
            info.Packaged = Packaged(paths);
            info.Installed = Installed(paths);
            info.ModPresent = ModPresent(paths);
            List<string> reasons = new List<string>();
            info.ComponentsMatch = CheckComponents(paths, reasons);
            info.Reason = reasons.Count == 0 ? null : string.Join("、", reasons.ToArray());
            info.NeedsInstallOrUpdate = ComputeNeeds(info);
            info.InstallState = ComputeInstallState(info);
            return info;
        }

        private static bool ComputeNeeds(EngineVersionInspection info)
        {
            if (!info.ModPresent) return true;
            if (!IsKnownVersion(info.Installed)) return true;
            if (!IsKnownVersion(info.Packaged)) return true;
            if (!string.Equals(info.Packaged, info.Installed, StringComparison.OrdinalIgnoreCase)) return true;
            return !info.ComponentsMatch;
        }

        private static string ComputeInstallState(EngineVersionInspection info)
        {
            if (!info.ModPresent) return "未安装";
            if (!IsKnownVersion(info.Installed)) return "已安装旧版（无版本标记）";
            if (!string.Equals(info.Packaged, info.Installed, StringComparison.OrdinalIgnoreCase))
                return "已安装 " + info.Installed + "（旧版）";
            if (!info.ComponentsMatch) return "已安装 " + info.Installed + "（旧组件/未完全覆盖）";
            return "已安装 " + info.Installed;
        }

        private static string BuildBaseStatus(EngineVersionInspection info)
        {
            if (!info.ModPresent) return "引擎: 最新 " + info.Packaged + " / 未安装 → 请点击「一键安装 / 修复」";
            if (!IsKnownVersion(info.Installed))
                return "引擎: 最新 " + info.Packaged + " / 已安装旧版（无版本标记）→ 请点击「一键安装 / 修复」更新";
            if (!string.Equals(info.Packaged, info.Installed, StringComparison.OrdinalIgnoreCase))
                return "引擎: 最新 " + info.Packaged + " / 已安装 " + info.Installed + " → 旧版，请点击「一键安装 / 修复」更新";
            if (!info.ComponentsMatch)
                return "引擎: 最新 " + info.Packaged + " / 已安装 " + info.Installed + "（旧组件/未完全覆盖：" + info.Reason + "）→ 请点击「一键安装 / 修复」更新";
            return "引擎: " + info.Installed + " / 已安装 " + info.Installed + "（已是最新）";
        }

        private static string BuildStatusLine(EngineVersionInspection info)
        {
            string line = BuildBaseStatus(info);
            if (!string.IsNullOrEmpty(info.GitHubLatest))
            {
                line += info.GitHubNewer
                    ? " ｜ GitHub 最新 " + info.GitHubLatest + " → 发现新版本"
                    : " ｜ GitHub 最新 " + info.GitHubLatest;
            }
            else if (!string.IsNullOrEmpty(info.GitHubError)) line += " ｜ GitHub 检查失败（离线/限流）";
            else line += " ｜ GitHub 检查中…";
            return line;
        }

        private static bool IsGitHubNewer(string githubLatest, string packaged, string installed)
        {
            if (!IsKnownVersion(githubLatest)) return false;
            bool newer = false;
            if (IsKnownVersion(packaged) && CompareVersions(githubLatest, packaged) > 0) newer = true;
            if (IsKnownVersion(installed) && CompareVersions(githubLatest, installed) > 0) newer = true;
            return newer;
        }

        private static bool CheckComponents(PathOptions paths, List<string> reasons)
        {
            bool ok = true;
            if (!ModPresent(paths)) { reasons.Add("mod 未安装"); ok = false; }
            string agentSource = Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
            string modSource = Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "jars", "galaxy-kernel-mod.jar");
            if (!CompareExpected(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"), agentSource, "agent", reasons)) ok = false;
            if (!CompareExpected(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "jars", "galaxy-kernel-mod.jar"), modSource, "mod", reasons)) ok = false;
            string launcherInstalled = paths.InstalledLauncherPath();
            if (!CompareExpected(launcherInstalled, paths.LauncherSourcePath(), "Launcher", reasons)) ok = false;
            if (!CheckLiveState(paths, reasons)) ok = false;
            return ok;
        }

        private static bool CompareExpected(string installedPath, string expectedPath, string label, List<string> reasons)
        {
            if (string.IsNullOrEmpty(expectedPath) || !File.Exists(expectedPath))
            {
                reasons.Add(label + " 基准缺失");
                return false;
            }
            if (!File.Exists(installedPath))
            {
                reasons.Add(label + " 缺失");
                return false;
            }
            try
            {
                if (string.Equals(Sha256(installedPath), Sha256(expectedPath), StringComparison.OrdinalIgnoreCase)) return true;
                reasons.Add(label + " 不一致");
                return false;
            }
            catch
            {
                reasons.Add(label + " 校验失败");
                return false;
            }
        }

        private static string Sha256(string path)
        {
            using (FileStream stream = File.OpenRead(path))
            using (SHA256 sha = SHA256.Create())
            {
                return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", string.Empty);
            }
        }

        private static bool CheckLiveState(PathOptions paths, List<string> reasons)
        {
            string state = Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar.galaxy-kernel.state");
            if (!File.Exists(state)) { reasons.Add("Live JAR 未转换"); return false; }
            if (!HasProfileAll(state)) { reasons.Add("Live JAR profile≠all"); return false; }
            return true;
        }

        private static bool HasProfileAll(string statePath)
        {
            try
            {
                string text = File.ReadAllText(statePath);
                foreach (string raw in text.Split(new char[] { (char)13, (char)10 }, StringSplitOptions.RemoveEmptyEntries))
                {
                    string line = raw.Trim();
                    if (line.Length == 0 || line[0] == '#') continue;
                    int equals = line.IndexOf('=');
                    if (equals <= 0) continue;
                    string key = line.Substring(0, equals).Trim();
                    if (!string.Equals(key, "profile", StringComparison.OrdinalIgnoreCase)) continue;
                    return string.Equals(line.Substring(equals + 1).Trim(), "all", StringComparison.OrdinalIgnoreCase);
                }
                // 0.70.1 env apply writes a JSON state stamp (engineVersion + jarSha256) after a verified jar patch;
                // accept it here so the console does not report a false "profile!=all" on a fresh install.
                bool hasJarHash = text.IndexOf("\"jarSha256\"", StringComparison.OrdinalIgnoreCase) >= 0;
                bool hasVersion = text.IndexOf("\"engineVersion\"", StringComparison.OrdinalIgnoreCase) >= 0;
                return hasJarHash && hasVersion;
            }
            catch { }
            return false;
        }

        public static bool IsKnownVersion(string value)
        {
            string clean = CleanVersion(value);
            return clean != null && VersionShape.IsMatch(clean);
        }

        private static string CleanVersion(string value)
        {
            if (value == null) return null;
            string text = value.Trim();
            if (text.Length == 0 || string.Equals(text, Unknown, StringComparison.OrdinalIgnoreCase)) return null;
            if (string.Equals(text, "unknown", StringComparison.OrdinalIgnoreCase)) return null;
            return text;
        }

        private const string LatestReleaseUrl = "https://api.github.com/repos/ARFCON/StarCore-Engine/releases/latest";
        private static readonly object GitHubGate = new object();
        private static string cachedLatest;
        private static string cachedError;
        private static DateTime cachedAt = DateTime.MinValue;

        public static string GetGitHubLatest(out string error)
        {
            lock (GitHubGate)
            {
                if (DateTime.UtcNow - cachedAt < TimeSpan.FromSeconds(300))
                {
                    error = cachedError;
                    return cachedLatest;
                }
            }
            string latest = null;
            string failureText = null;
            try
            {
                string json = TlsBootstrap.GetText(LatestReleaseUrl, 5000, 1);
                Match tag = Regex.Match(json, "\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
                if (!tag.Success) failureText = "latest tag 缺失";
                else
                {
                    latest = NormalizeVersion(tag.Groups[1].Value);
                    if (latest.Length == 0) { latest = null; failureText = "latest tag 为空"; }
                }
            }
            catch (Exception failure) { failureText = failure.Message; }
            lock (GitHubGate)
            {
                cachedLatest = latest;
                cachedError = failureText;
                cachedAt = DateTime.UtcNow;
            }
            error = failureText;
            return latest;
        }

        private static string NormalizeVersion(string value)
        {
            if (value == null) return string.Empty;
            string text = value.Trim();
            if (text.StartsWith("v", StringComparison.OrdinalIgnoreCase)) text = text.Substring(1);
            return text.Trim();
        }

        public static int CompareVersionStrings(string left, string right) { return CompareVersions(left, right); }

        private static int CompareVersions(string left, string right)
        {
            string[] a = NormalizeVersion(left).Split('.');
            string[] b = NormalizeVersion(right).Split('.');
            int count = Math.Max(a.Length, b.Length);
            for (int i = 0; i < count; i++)
            {
                int x = ParsePart(a, i);
                int y = ParsePart(b, i);
                if (x != y) return x < y ? -1 : 1;
            }
            return 0;
        }

        private static int ParsePart(string[] parts, int index)
        {
            if (parts == null || index >= parts.Length) return 0;
            string text = parts[index];
            int end = 0;
            while (end < text.Length && char.IsDigit(text[end])) end++;
            int value;
            return end > 0 && int.TryParse(text.Substring(0, end), out value) ? value : 0;
        }

        private static string ReadVersion(string path)
        {
            try
            {
                if (!File.Exists(path)) return null;
                string value = CleanVersion(File.ReadAllText(path));
                return value;
            }
            catch { return null; }
        }
    }
}
