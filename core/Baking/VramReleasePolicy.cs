using System;
using System.Collections.Generic;
using System.Globalization;
using System.Text.RegularExpressions;

namespace GalaxyKernelCore.Baking
{
    /// <summary>
    /// Pure VramOptimizer release-selection rules. No filesystem, no network: the caller
    /// supplies each tag's mod_info.gameVersion so the rules can be tested without I/O.
    /// </summary>
    internal static class VramReleasePolicy
    {
        public static bool IsCompatible(string targetGameVersion, string currentGameVersion)
        {
            if (IsBlank(targetGameVersion) || IsBlank(currentGameVersion)) return false;
            if (string.Equals(targetGameVersion.Trim(), currentGameVersion.Trim(), StringComparison.OrdinalIgnoreCase)) return true;
            string targetLine = GameLine(targetGameVersion);
            string currentLine = GameLine(currentGameVersion);
            if (targetLine.Length == 0 || !string.Equals(targetLine, currentLine, StringComparison.OrdinalIgnoreCase)) return false;
            int targetRc = RcNumber(targetGameVersion);
            int currentRc = RcNumber(currentGameVersion);
            if (targetRc < 0) return true;
            if (currentRc < 0) return false;
            return targetRc <= currentRc;
        }

        public static string GameLine(string version)
        {
            if (IsBlank(version)) return string.Empty;
            string text = version.Trim();
            int dash = text.IndexOf('-');
            if (dash >= 0) text = text.Substring(0, dash);
            return text.Trim();
        }

        public static string SelectTag(IList<string> tagsNewestFirst, Func<string, string> gameVersionByTag, string currentGameVersion)
        {
            if (tagsNewestFirst == null || gameVersionByTag == null) return null;
            for (int i = 0; i < tagsNewestFirst.Count; i++)
            {
                string tag = tagsNewestFirst[i];
                if (IsBlank(tag)) continue;
                if (IsCompatible(gameVersionByTag(tag), currentGameVersion)) return tag;
            }
            return null;
        }

        public static bool ShouldInstall(string installedVersion, string installedGameVersion, string selectedVersion, string currentGameVersion)
        {
            if (IsBlank(selectedVersion)) return false;
            if (IsBlank(installedVersion)) return true;
            if (!IsBlank(installedGameVersion) && !IsCompatible(installedGameVersion, currentGameVersion)) return true;
            return ComponentCatalog.IsNewerVersion(installedVersion, selectedVersion);
        }

        private static int RcNumber(string version)
        {
            Match match = Regex.Match(version ?? string.Empty, "-RC(\\d+)", RegexOptions.IgnoreCase);
            int rc;
            return match.Success && int.TryParse(match.Groups[1].Value, NumberStyles.None, CultureInfo.InvariantCulture, out rc) ? rc : -1;
        }

        private static bool IsBlank(string value) { return string.IsNullOrEmpty(value) || value.Trim().Length == 0; }
    }
}
