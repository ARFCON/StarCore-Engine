using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Web.Script.Serialization;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore
{
    internal sealed class VicCompatResult
    {
        public bool Changed;
        public int Removed;
        public string BackupPath;
        public string VicDir;
        public string CsvPath;
        public string Message;
    }

    /// <summary>
    /// VIC (Volkov's Conglomerate) special_items.csv references Substance Abuse's AlcoholItemPlugin.
    /// Without the alcoholism mod, VIC crashes while loading. When VIC is enabled and alcoholism is not,
    /// back up the CSV and remove rows that reference AlcoholItemPlugin. Idempotent; never edits other mods.
    /// </summary>
    internal static class VicCompatFixer
    {
        private const string VicId = "vic";
        private const string SubstanceAbuseId = "alcoholism";
        private const string Marker = "AlcoholItemPlugin";

        public static VicCompatResult Apply(PathOptions paths, Action<string> log)
        {
            VicCompatResult result = new VicCompatResult();
            try
            {
                if (paths == null || string.IsNullOrEmpty(paths.GameRoot) || !Directory.Exists(paths.GameRoot))
                {
                    result.Message = "VIC 修复跳过：游戏目录不存在";
                    return result;
                }
                string enabledPath = Path.Combine(paths.GameRoot, "mods", "enabled_mods.json");
                if (!File.Exists(enabledPath))
                {
                    result.Message = "VIC 修复跳过：缺少 mods/enabled_mods.json";
                    return result;
                }
                List<string> enabled = EnabledModsStore.Load(enabledPath);
                if (!ContainsId(enabled, VicId))
                {
                    result.Message = "VIC 修复跳过：未启用 VIC";
                    return result;
                }
                if (ContainsId(enabled, SubstanceAbuseId))
                {
                    result.Message = "VIC 修复跳过：已启用 Substance Abuse (alcoholism)";
                    return result;
                }
                string vicDir = FindModDirectory(paths.GameRoot, VicId);
                if (vicDir == null)
                {
                    result.Message = "VIC 修复跳过：mods 下未找到 id=vic 的 Mod";
                    return result;
                }
                result.VicDir = vicDir;
                string csv = Path.Combine(vicDir, "data", "campaign", "special_items.csv");
                result.CsvPath = csv;
                if (!File.Exists(csv))
                {
                    result.Message = "VIC 修复跳过：未找到 data/campaign/special_items.csv";
                    return result;
                }
                byte[] raw = File.ReadAllBytes(csv);
                bool bom = raw.Length >= 3 && raw[0] == 0xEF && raw[1] == 0xBB && raw[2] == 0xBF;
                string text = Encoding.UTF8.GetString(raw, bom ? 3 : 0, raw.Length - (bom ? 3 : 0));
                string newline = text.Contains("\r\n") ? "\r\n" : "\n";
                bool endsWithNewline = text.EndsWith("\n", StringComparison.Ordinal);
                string normalized = text.Replace("\r\n", "\n").Replace("\r", "\n");
                if (endsWithNewline) normalized = normalized.Substring(0, normalized.Length - 1);
                string[] lines = normalized.Length == 0 ? new string[0] : normalized.Split('\n');
                List<string> kept = new List<string>();
                int removed = 0;
                foreach (string line in lines)
                {
                    if (line.IndexOf(Marker, StringComparison.OrdinalIgnoreCase) >= 0) { removed++; continue; }
                    kept.Add(line);
                }
                if (removed == 0)
                {
                    result.Message = "VIC 修复无需处理：special_items.csv 无 AlcoholItemPlugin 引用";
                    return result;
                }
                string backup = UniqueBackupPath(csv);
                File.Copy(csv, backup, false);
                string joined = string.Join(newline, kept.ToArray());
                if (endsWithNewline || kept.Count > 0) joined += newline;
                byte[] payload = Encoding.UTF8.GetBytes(joined);
                using (FileStream stream = new FileStream(csv, FileMode.Create, FileAccess.Write, FileShare.None))
                {
                    if (bom) stream.Write(new byte[] { 0xEF, 0xBB, 0xBF }, 0, 3);
                    stream.Write(payload, 0, payload.Length);
                }
                result.Changed = true; result.Removed = removed; result.BackupPath = backup;
                result.Message = "VIC 兼容修复：已从 " + csv + " 删除 " + removed + " 行 AlcoholItemPlugin 引用（未启用 alcoholism）；备份: " + backup;
                if (log != null) log(result.Message);
                return result;
            }
            catch (Exception error)
            {
                result.Message = "VIC 兼容修复失败: " + error.Message;
                if (log != null) log(result.Message);
                return result;
            }
        }

        private static bool ContainsId(List<string> ids, string id)
        {
            foreach (string existing in ids) if (string.Equals(existing, id, StringComparison.OrdinalIgnoreCase)) return true;
            return false;
        }

        private static string FindModDirectory(string gameRoot, string modId)
        {
            string mods = Path.Combine(gameRoot, "mods");
            if (!Directory.Exists(mods)) return null;
            foreach (string dir in Directory.GetDirectories(mods))
            {
                string info = Path.Combine(dir, "mod_info.json");
                if (!File.Exists(info)) continue;
                try
                {
                    JavaScriptSerializer serializer = new JavaScriptSerializer();
                    Dictionary<string, object> data = serializer.Deserialize<Dictionary<string, object>>(File.ReadAllText(info));
                    object id;
                    if (data != null && data.TryGetValue("id", out id) && id != null && string.Equals(id.ToString(), modId, StringComparison.OrdinalIgnoreCase)) return dir;
                }
                catch { }
            }
            return null;
        }

        private static string UniqueBackupPath(string csv)
        {
            string basePath = csv + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss");
            string candidate = basePath; int suffix = 1;
            while (File.Exists(candidate)) { candidate = basePath + "-" + suffix; suffix++; }
            return candidate;
        }
    }
}
