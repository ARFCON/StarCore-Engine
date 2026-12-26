using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

namespace GalaxyKernelShared
{
    public sealed class SpriteMappingCompatResult
    {
        public bool Changed;
        public List<string> AddedKeys = new List<string>();
        public List<string> ExistingKeys = new List<string>();
        public List<string> MissingAssets = new List<string>();
        public string ModDir;
        public string SettingsPath;
        public string BackupPath;
        public string Message;
        public string Error;
    }

    internal sealed class SpriteMappingCompatSpec
    {
        public string ModId;
        public string LegacyFolder;
        public string Label;
        public string Section;
        public string AssetDir;
        public string[] Keys;
        public bool CreateSectionIfMissing;
    }

    /// <summary>
    /// 为缺失 graphics.&lt;Section&gt; 映射的 Mod 做文本级修复：备份、回读校验、
    /// 保留注释/换行/BOM、幂等；同一实现服务 SGB(terrain) 与 Polaris Prime(illustrations)。
    /// </summary>
    internal static class SpriteMappingCompatFixer
    {
        private sealed class UpdatePlan
        {
            public bool NoChange;
            public List<string> ToAdd = new List<string>();
            public string Updated;
            public string Message;
        }

        public static SpriteMappingCompatResult Apply(SpriteMappingCompatSpec spec, string gameRoot, Action<string> log)
        {
            SpriteMappingCompatResult result = new SpriteMappingCompatResult();
            try
            {
                string rootSkip = ValidateRoot(spec, gameRoot);
                if (rootSkip != null) { result.Message = rootSkip; return result; }
                string modDir = FindModDirectory(Path.Combine(gameRoot, "mods"), spec.ModId, spec.LegacyFolder);
                if (modDir == null) { result.Message = spec.Label + " 修复跳过：未安装 " + spec.Label + " (" + spec.LegacyFolder + ")"; return result; }
                result.ModDir = modDir;
                string settings = Path.Combine(modDir, "data", "config", "settings.json");
                result.SettingsPath = settings;
                if (!File.Exists(settings)) { result.Message = spec.Label + " 修复跳过：未找到 data/config/settings.json"; return result; }
                byte[] raw = File.ReadAllBytes(settings);
                bool bom = raw.Length >= 3 && raw[0] == 0xEF && raw[1] == 0xBB && raw[2] == 0xBF;
                string text = Encoding.UTF8.GetString(raw, bom ? 3 : 0, raw.Length - (bom ? 3 : 0));
                string newline = text.Contains("\r\n") ? "\r\n" : "\n";
                UpdatePlan plan;
                string error;
                if (!BuildPlan(spec, text, modDir, result, newline, out plan, out error)) return Fail(spec, result, error, log);
                if (plan.NoChange) { result.Message = plan.Message; return result; }
                List<string> expected = new List<string>(result.ExistingKeys);
                expected.AddRange(plan.ToAdd);
                if (!HasMappedKeys(plan.Updated, spec, expected)) return Fail(spec, result, "插入后回读校验失败", log);
                if (!WriteSettings(settings, plan.Updated, bom, spec, expected, result)) return result;
                result.Changed = true;
                result.AddedKeys.AddRange(plan.ToAdd);
                result.Message = spec.Label + " 兼容修复完成：settings.json 新增 " + plan.ToAdd.Count + " 个 " + spec.Section + " 映射（" + string.Join(", ", plan.ToAdd.ToArray()) + "）；备份: " + result.BackupPath;
                if (result.MissingAssets.Count > 0) result.Message += "；另有缺少源贴图 " + string.Join("、", result.MissingAssets.ToArray());
                if (log != null) log(result.Message);
                return result;
            }
            catch (Exception error)
            {
                return Fail(spec, result, error.Message, log);
            }
        }

        private static string ValidateRoot(SpriteMappingCompatSpec spec, string gameRoot)
        {
            if (string.IsNullOrEmpty(gameRoot) || !Directory.Exists(gameRoot)) return spec.Label + " 修复跳过：游戏目录不存在";
            return null;
        }

        private static SpriteMappingCompatResult Fail(SpriteMappingCompatSpec spec, SpriteMappingCompatResult result, string error, Action<string> log)
        {
            result.Error = error;
            result.Message = spec.Label + " 兼容修复失败：" + error;
            if (log != null) log(result.Message);
            return result;
        }

        private static bool BuildPlan(SpriteMappingCompatSpec spec, string text, string modDir, SpriteMappingCompatResult result, string newline, out UpdatePlan plan, out string error)
        {
            plan = null; error = null;
            int topOpen, topClose, gOpen, gClose;
            if (!SettingsJsonText.FindTopObject(text, out topOpen, out topClose)) { plan = NoChangePlan(spec.Label + " 修复跳过：settings.json 顶层不是对象"); return true; }
            if (!SettingsJsonText.FindMember(text, topOpen, topClose, "graphics", out gOpen, out gClose) || gOpen < 0 || text[gOpen] != '{' || text[gClose] != '}')
            { plan = NoChangePlan(spec.Label + " 修复跳过：settings.json 缺少 graphics 对象"); return true; }
            int sOpen, sClose;
            if (SettingsJsonText.FindMember(text, gOpen, gClose, spec.Section, out sOpen, out sClose))
            {
                if (sOpen < 0 || text[sOpen] != '{' || text[sClose] != '}') { error = "settings.json 的 graphics." + spec.Section + " 不是对象"; return false; }
                List<string> existing = SettingsJsonText.ReadObjectKeys(text, sOpen, sClose, spec.Keys);
                foreach (string key in spec.Keys) if (existing.Contains(key)) result.ExistingKeys.Add(key);
                List<string> toAdd = new List<string>();
                CollectAssets(spec, modDir, result, existing, toAdd);
                if (toAdd.Count == 0) { plan = NoChangePlan(NoChangeMessage(spec, result)); return true; }
                string updated, insertError;
                if (!SettingsJsonText.InsertKeys(text, sOpen, sClose, toAdd, spec.AssetDir, newline, out updated, out insertError)) { error = insertError; return false; }
                plan = new UpdatePlan { ToAdd = toAdd, Updated = updated };
                return true;
            }
            if (!spec.CreateSectionIfMissing) { plan = NoChangePlan(spec.Label + " 修复跳过：settings.json 缺少 graphics." + spec.Section + " 对象"); return true; }
            List<string> newKeys = new List<string>();
            CollectAssets(spec, modDir, result, new List<string>(), newKeys);
            if (newKeys.Count == 0) { plan = NoChangePlan(NoChangeMessage(spec, result)); return true; }
            string inserted, sectionError;
            if (!SettingsJsonText.InsertSection(text, gOpen, gClose, spec.Section, newKeys, spec.AssetDir, newline, out inserted, out sectionError)) { error = sectionError; return false; }
            plan = new UpdatePlan { ToAdd = newKeys, Updated = inserted };
            return true;
        }

        private static void CollectAssets(SpriteMappingCompatSpec spec, string modDir, SpriteMappingCompatResult result, List<string> existing, List<string> toAdd)
        {
            foreach (string key in spec.Keys)
            {
                if (existing.Contains(key)) continue;
                string relative = "graphics/" + spec.AssetDir + "/" + key + ".png";
                if (!File.Exists(Path.Combine(modDir, "graphics", spec.AssetDir, key + ".png"))) { result.MissingAssets.Add(relative); continue; }
                toAdd.Add(key);
            }
        }

        private static UpdatePlan NoChangePlan(string message)
        {
            return new UpdatePlan { NoChange = true, Message = message };
        }

        private static string NoChangeMessage(SpriteMappingCompatSpec spec, SpriteMappingCompatResult result)
        {
            if (result.MissingAssets.Count > 0) return spec.Label + " 修复跳过：缺少源贴图 " + string.Join("、", result.MissingAssets.ToArray());
            return spec.Label + " 兼容修复无需处理：" + spec.Section + " 映射已存在（" + result.ExistingKeys.Count + "/" + spec.Keys.Length + "）";
        }

        private static bool WriteSettings(string settings, string updated, bool bom, SpriteMappingCompatSpec spec, List<string> expected, SpriteMappingCompatResult result)
        {
            string backup = UniqueBackupPath(settings);
            File.Copy(settings, backup, false);
            byte[] payload = EncodeWithBom(updated, bom);
            try
            {
                string tmp = settings + ".galaxykernel-tmp";
                File.WriteAllBytes(tmp, payload);
                try { File.Replace(tmp, settings, null, true); }
                catch
                {
                    try { File.Copy(tmp, settings, true); }
                    finally { try { if (File.Exists(tmp)) File.Delete(tmp); } catch { } }
                }
                byte[] checkRaw = File.ReadAllBytes(settings);
                string checkText = Encoding.UTF8.GetString(checkRaw, bom ? 3 : 0, checkRaw.Length - (bom ? 3 : 0));
                if (!HasMappedKeys(checkText, spec, expected)) throw new InvalidOperationException("写回后 " + spec.Section + " 映射校验失败");
                result.BackupPath = backup;
                return true;
            }
            catch (Exception error)
            {
                try { File.Copy(backup, settings, true); } catch { }
                result.Error = error.Message;
                result.Message = spec.Label + " 兼容修复失败：" + error.Message;
                return false;
            }
        }

        private static byte[] EncodeWithBom(string text, bool bom)
        {
            byte[] payload = Encoding.UTF8.GetBytes(text);
            if (!bom) return payload;
            byte[] withBom = new byte[payload.Length + 3];
            withBom[0] = 0xEF; withBom[1] = 0xBB; withBom[2] = 0xBF;
            Buffer.BlockCopy(payload, 0, withBom, 3, payload.Length);
            return withBom;
        }

        private static bool HasMappedKeys(string text, SpriteMappingCompatSpec spec, List<string> expected)
        {
            int topOpen, topClose, gOpen, gClose, sOpen, sClose;
            if (!SettingsJsonText.FindTopObject(text, out topOpen, out topClose)) return false;
            if (!SettingsJsonText.FindMember(text, topOpen, topClose, "graphics", out gOpen, out gClose) || gOpen < 0 || text[gOpen] != '{' || text[gClose] != '}') return false;
            if (!SettingsJsonText.FindMember(text, gOpen, gClose, spec.Section, out sOpen, out sClose) || sOpen < 0 || text[sOpen] != '{' || text[sClose] != '}') return false;
            List<string> found = SettingsJsonText.ReadObjectKeys(text, sOpen, sClose, spec.Keys);
            foreach (string key in expected) if (!found.Contains(key)) return false;
            return true;
        }

        private static string UniqueBackupPath(string settings)
        {
            string basePath = settings + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss");
            string candidate = basePath; int suffix = 1;
            while (File.Exists(candidate)) { candidate = basePath + "-" + suffix; suffix++; }
            return candidate;
        }

        private static string FindModDirectory(string modsDir, string modId, string legacyFolder)
        {
            if (!Directory.Exists(modsDir)) return null;
            string fallback = null;
            string[] dirs;
            try { dirs = Directory.GetDirectories(modsDir); } catch { return null; }
            foreach (string dir in dirs)
            {
                string name = Path.GetFileName(dir);
                bool folderCandidate = string.Equals(name, legacyFolder, StringComparison.OrdinalIgnoreCase);
                string info = Path.Combine(dir, "mod_info.json");
                if (!File.Exists(info))
                {
                    if (folderCandidate && fallback == null) fallback = dir;
                    continue;
                }
                string text;
                try { text = File.ReadAllText(info, Encoding.UTF8); }
                catch
                {
                    if (folderCandidate && fallback == null) fallback = dir;
                    continue;
                }
                // mod_info.json may contain # comments; strip first so commented ids never match and a real id beats folder fallback.
                string clean = StripHashComments(text);
                string id = ReadModId(clean);
                if (!string.IsNullOrEmpty(id))
                {
                    if (string.Equals(id, modId, StringComparison.OrdinalIgnoreCase)) return dir;
                    continue;
                }
                if (folderCandidate && fallback == null) fallback = dir;
            }
            return fallback;
        }

        private static string ReadModId(string cleanJson)
        {
            string id = null;
            try
            {
                JavaScriptSerializer serializer = new JavaScriptSerializer();
                Dictionary<string, object> data = serializer.Deserialize<Dictionary<string, object>>(cleanJson);
                object value;
                if (data != null && data.TryGetValue("id", out value) && value != null) id = value.ToString();
            }
            catch { }
            if (string.IsNullOrEmpty(id))
            {
                Match match = Regex.Match(cleanJson, "\"id\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
                if (match.Success) id = match.Groups[1].Value;
            }
            return id;
        }

        private static string StripHashComments(string text)
        {
            StringBuilder sb = new StringBuilder(text.Length);
            bool inString = false;
            for (int i = 0; i < text.Length; i++)
            {
                char c = text[i];
                if (inString)
                {
                    sb.Append(c);
                    if (c == '\\' && i + 1 < text.Length) { sb.Append(text[++i]); continue; }
                    if (c == '"') inString = false;
                    continue;
                }
                if (c == '"') { inString = true; sb.Append(c); continue; }
                if (c == '#')
                {
                    while (i < text.Length && text[i] != '\n') i++;
                    if (i < text.Length) sb.Append('\n');
                    continue;
                }
                sb.Append(c);
            }
            return sb.ToString();
        }
    }
}
