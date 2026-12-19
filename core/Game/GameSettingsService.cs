using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class PreferencesBackupInfo
    {
        public string Path { get; set; }
        public string Id { get; set; }
        public string Label { get; set; }
        public string CreatedAt { get; set; }
    }

    internal sealed class PreferencesBackupFile
    {
        public string Path { get; set; }
        public string Id { get; set; }
        public string Label { get; set; }
        public string CreatedAt { get; set; }
        public Dictionary<string, string> RawValues { get; set; }
    }

    internal static class GameSettingsService
    {
        public static PreferencesBackupInfo Backup(IPreferencesStore store, string gameRoot, string label)
        {
            PreferencesBackupFile file = new PreferencesBackupFile();
            file.Id = DateTime.Now.ToString("yyyyMMdd-HHmmss-fff");
            file.Label = label;
            file.CreatedAt = DateTime.Now.ToString("o");
            file.RawValues = store.ReadRaw();
            string directory = Path.Combine(PathLayout.BackupsRoot(gameRoot), "preferences");
            Directory.CreateDirectory(directory);
            file.Path = Path.Combine(directory, "prefs-" + file.Id + ".json");
            FileTransaction.WriteAllTextAtomic(file.Path, Json.Serialize(file));
            PreferencesBackupInfo info = new PreferencesBackupInfo(); info.Path = file.Path; info.Id = file.Id; info.Label = label; info.CreatedAt = file.CreatedAt; return info;
        }

        public static List<PreferencesBackupInfo> ListBackups(string gameRoot)
        {
            List<PreferencesBackupInfo> result = new List<PreferencesBackupInfo>();
            string directory = Path.Combine(PathLayout.BackupsRoot(gameRoot), "preferences");
            if (!Directory.Exists(directory)) return result;
            foreach (string path in Directory.GetFiles(directory, "prefs-*.json"))
            {
                try
                {
                    PreferencesBackupFile file = Json.Deserialize<PreferencesBackupFile>(File.ReadAllText(path));
                    PreferencesBackupInfo info = new PreferencesBackupInfo(); info.Path = path; info.Id = file.Id; info.Label = file.Label; info.CreatedAt = file.CreatedAt; result.Add(info);
                }
                catch { }
            }
            result.Sort(delegate(PreferencesBackupInfo a, PreferencesBackupInfo b) { return string.Compare(b.CreatedAt, a.CreatedAt, StringComparison.Ordinal); });
            return result;
        }

        public static PreferencesBackupFile LoadBackup(string path)
        {
            PreferencesBackupFile file = Json.Deserialize<PreferencesBackupFile>(File.ReadAllText(path));
            if (file == null || file.RawValues == null) throw new InvalidOperationException("偏好设置备份无效: " + path);
            return file;
        }

        public static void Restore(IPreferencesStore store, string backupPath)
        {
            PreferencesBackupFile file = LoadBackup(backupPath);
            store.RestoreRaw(file.RawValues);
        }

        public static PreferencesBackupInfo ApplyGameplay(IPreferencesStore store, string gameRoot, GameplaySettingsDocument document)
        {
            PreferencesBackupInfo backup = Backup(store, gameRoot, "gameplaySettings");
            try { store.WriteDecoded("gameplaySettings", document.Serialize()); Verify(store, "gameplaySettings"); return backup; }
            catch { Rollback(store, backup); throw; }
        }

        public static PreferencesBackupInfo ApplyDisplay(IPreferencesStore store, string gameRoot, string resolution, bool fullscreen, string screenScale, string antiAliasing)
        {
            PreferencesBackupInfo backup = Backup(store, gameRoot, "display");
            try
            {
                if (!string.IsNullOrEmpty(resolution)) store.WriteDecoded("resolution", resolution);
                store.WriteDecoded("fullscreen", fullscreen ? "true" : "false");
                if (!string.IsNullOrEmpty(screenScale)) store.WriteDecoded("screenScale", screenScale);
                if (!string.IsNullOrEmpty(antiAliasing)) store.WriteDecoded("numAASamples", antiAliasing);
                Verify(store, "resolution"); return backup;
            }
            catch { Rollback(store, backup); throw; }
        }

        public static PreferencesBackupInfo ApplySnapshot(IPreferencesStore store, string gameRoot, Dictionary<string, object> snapshot)
        {
            PreferencesBackupInfo backup = Backup(store, gameRoot, "preset-settings");
            try
            {
                string[] allowed = { "gameplaySettings", "resolution", "fullscreen", "sound", "screenScale", "numAASamples", "memory", "memoryAuto", "memoryDisabled", "memoryCustom", "controlsVersion", "controls1", "controls2" };
                foreach (string key in allowed)
                {
                    object raw;
                    if (snapshot != null && snapshot.TryGetValue(key, out raw) && raw != null) store.WriteDecoded(key, Convert.ToString(raw));
                }
                return backup;
            }
            catch { Rollback(store, backup); throw; }
        }

        public static PreferencesBackupInfo ApplyKeybinds(IPreferencesStore store, string gameRoot, KeybindDocument document)
        {
            PreferencesBackupInfo backup = Backup(store, gameRoot, "keybinds");
            try
            {
                string controls1; string controls2; document.Split(out controls1, out controls2);
                store.WriteDecoded("controls1", controls1); store.WriteDecoded("controls2", controls2);
                Verify(store, "controls1"); Verify(store, "controls2"); return backup;
            }
            catch { Rollback(store, backup); throw; }
        }

        private static void Verify(IPreferencesStore store, string name)
        {
            if (string.IsNullOrEmpty(store.GetDecoded(name))) throw new InvalidOperationException("写入校验失败: " + name);
        }

        private static void Rollback(IPreferencesStore store, PreferencesBackupInfo backup)
        {
            try { store.RestoreRaw(LoadBackup(backup.Path).RawValues); } catch { }
        }
    }
}
