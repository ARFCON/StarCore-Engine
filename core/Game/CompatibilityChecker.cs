using System;
using System.Collections.Generic;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class CompatibilityIssue
    {
        public string Severity { get; set; }
        public string Code { get; set; }
        public string ModId { get; set; }
        public string RelatedId { get; set; }
        public string Message { get; set; }
    }

    internal static class CompatibilityChecker
    {
        public static List<CompatibilityIssue> Check(ModRegistry registry, IList<string> enabled, string gameVersion)
        {
            List<CompatibilityIssue> issues = new List<CompatibilityIssue>();
            HashSet<string> enabledSet = new HashSet<string>(enabled ?? new List<string>(), StringComparer.OrdinalIgnoreCase);
            Dictionary<string, List<ModInfo>> groups = new Dictionary<string, List<ModInfo>>(StringComparer.OrdinalIgnoreCase);
            foreach (ModInfo info in registry.Mods)
            {
                if (info == null) continue;
                string key = info.Id ?? string.Empty;
                List<ModInfo> group;
                if (!groups.TryGetValue(key, out group)) { group = new List<ModInfo>(); groups[key] = group; }
                group.Add(info);
                CheckInfo(registry, enabledSet, gameVersion, info, issues);
            }
            foreach (KeyValuePair<string, List<ModInfo>> pair in groups)
            {
                if (pair.Value.Count > 1) AddDuplicateIssue(issues, pair.Key, pair.Value);
            }
            return issues;
        }

        private static void CheckInfo(ModRegistry registry, HashSet<string> enabledSet, string gameVersion, ModInfo info, List<CompatibilityIssue> issues)
        {
            if (!string.IsNullOrEmpty(gameVersion) && !VersionCompatible(info.GameVersion, gameVersion))
            {
                Add(issues, "warning", "game-version", info.Id, null,
                    ModLabel(info) + ": 游戏版本不匹配: Mod " + info.GameVersion + " / 当前 " + gameVersion);
            }
            foreach (ModDependency dependency in info.Dependencies)
            {
                ModInfo required = registry.Find(dependency.Id);
                if (required == null) Add(issues, "error", "missing-dependency", info.Id, dependency.Id,
                    ModLabel(info) + ": 缺少依赖: " + ModLabel(dependency.Name, dependency.Id));
                else if (!enabledSet.Contains(dependency.Id)) Add(issues, "warning", "disabled-dependency", info.Id, dependency.Id,
                    ModLabel(info) + ": 依赖未启用: " + ModLabel(dependency.Name, dependency.Id));
            }
            foreach (string conflict in info.Conflicts)
            {
                if (!enabledSet.Contains(conflict)) continue;
                ModInfo other = registry.Find(conflict);
                Add(issues, "error", "conflict", info.Id, conflict,
                    ModLabel(info) + ": 与已启用 Mod 冲突: " + (other == null ? conflict : ModLabel(other)));
            }
        }

        private static void AddDuplicateIssue(List<CompatibilityIssue> issues, string id, List<ModInfo> duplicates)
        {
            List<string> labels = new List<string>();
            foreach (ModInfo info in duplicates) labels.Add(ModLabel(info));
            Add(issues, "error", "duplicate-id", id, null,
                "存在重复 Mod ID: " + id + "（重复 Mod: " + string.Join("、", labels.ToArray()) + "）");
        }

        private static string ModLabel(ModInfo info)
        {
            return ModLabel(info.Name, info.Id);
        }

        private static string ModLabel(string name, string id)
        {
            string cleanId = id ?? string.Empty;
            if (string.IsNullOrEmpty(name)) return cleanId;
            return name.Trim() + " (" + cleanId + ")";
        }

        private static bool VersionCompatible(string modVersion, string gameVersion)
        {
            if (string.IsNullOrEmpty(modVersion)) return true;
            if (string.IsNullOrEmpty(gameVersion)) return true;
            if (string.Equals(modVersion, gameVersion, StringComparison.OrdinalIgnoreCase)) return true;
            return gameVersion.StartsWith(modVersion, StringComparison.OrdinalIgnoreCase) || modVersion.StartsWith(gameVersion, StringComparison.OrdinalIgnoreCase);
        }

        private static void Add(List<CompatibilityIssue> issues, string severity, string code, string modId, string relatedId, string message)
        {
            CompatibilityIssue issue = new CompatibilityIssue();
            issue.Severity = severity;
            issue.Code = code;
            issue.ModId = modId;
            issue.RelatedId = relatedId;
            issue.Message = message;
            issues.Add(issue);
        }
    }
}
