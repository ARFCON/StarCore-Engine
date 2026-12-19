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
            Dictionary<string, int> counts = new Dictionary<string, int>(StringComparer.OrdinalIgnoreCase);
            foreach (ModInfo info in registry.Mods)
            {
                int count;
                counts.TryGetValue(info.Id, out count);
                counts[info.Id] = count + 1;
                if (!string.IsNullOrEmpty(gameVersion) && !VersionCompatible(info.GameVersion, gameVersion))
                {
                    Add(issues, "warning", "game-version", info.Id, null, "游戏版本不匹配: Mod " + info.GameVersion + " / 当前 " + gameVersion);
                }
                foreach (ModDependency dependency in info.Dependencies)
                {
                    ModInfo required = registry.Find(dependency.Id);
                    if (required == null) Add(issues, "error", "missing-dependency", info.Id, dependency.Id, "缺少依赖: " + dependency.Name + " (" + dependency.Id + ")");
                    else if (!enabledSet.Contains(dependency.Id)) Add(issues, "warning", "disabled-dependency", info.Id, dependency.Id, "依赖未启用: " + dependency.Name + " (" + dependency.Id + ")");
                }
                foreach (string conflict in info.Conflicts)
                {
                    if (enabledSet.Contains(conflict)) Add(issues, "error", "conflict", info.Id, conflict, "与已启用 Mod 冲突: " + conflict);
                }
            }
            foreach (KeyValuePair<string, int> pair in counts)
            {
                if (pair.Value > 1) Add(issues, "error", "duplicate-id", pair.Key, null, "存在重复 Mod ID: " + pair.Key);
            }
            return issues;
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
