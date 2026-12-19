using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Tests
{
    internal sealed class MemoryPrefs : IPreferencesStore
    {
        public Dictionary<string, string> Values = new Dictionary<string, string>();
        public Dictionary<string, string> ReadRaw() { return new Dictionary<string, string>(Values); }
        public Dictionary<string, string> ReadDecoded() { return new Dictionary<string, string>(Values); }
        public string GetDecoded(string name) { string v; return Values.TryGetValue(name, out v) ? v : null; }
        public void WriteDecoded(string name, string value) { Values[name] = value; }
        public void RestoreRaw(Dictionary<string, string> snapshot) { Values = new Dictionary<string, string>(snapshot); }
    }

    internal static class GameSettingsServiceTests
    {
        private static int passed; private static int failed;
        private static void Check(bool c, string n) { if (c) { passed++; Console.WriteLine("PASS " + n); } else { failed++; Console.WriteLine("FAIL " + n); } }
        private static void Main()
        {
            string root = Path.Combine(Path.GetTempPath(), "gk-gss-" + Guid.NewGuid().ToString("N")); Directory.CreateDirectory(root);
            MemoryPrefs prefs = new MemoryPrefs(); prefs.Values["gameplaySettings"] = "{\"battleSize\":2000}"; prefs.Values["resolution"] = "1920x1080";
            GameplaySettingsDocument gameplay = new GameplaySettingsDocument(); gameplay.SetInt("battleSize", 3000);
            PreferencesBackupInfo backup = GameSettingsService.ApplyGameplay(prefs, root, gameplay);
            Check(File.Exists(backup.Path), "gameplay backup file");
            Check(prefs.GetDecoded("gameplaySettings").Contains("3000"), "gameplay written");
            PreferencesBackupInfo display = GameSettingsService.ApplyDisplay(prefs, root, "2560x1440", false, "1.5", "0");
            Check(prefs.GetDecoded("resolution") == "2560x1440" && prefs.GetDecoded("fullscreen") == "false", "display written");
            string fullKeys = "{\"A\":{\"c\":\"1\",\"f\":\"\"}}"; int halfKeys = fullKeys.Length / 2;
            KeybindDocument keys = KeybindDocument.Parse(fullKeys.Substring(0, halfKeys), fullKeys.Substring(halfKeys));
            keys.SetAction("A", "42", ""); PreferencesBackupInfo kb = GameSettingsService.ApplyKeybinds(prefs, root, keys);
            string c1 = prefs.GetDecoded("controls1"); string c2 = prefs.GetDecoded("controls2");
            Check(c1 != null && c2 != null && c1.Length + c2.Length > 0, "keybind split written");
            Dictionary<string, object> snapshot = new Dictionary<string, object>(); snapshot["resolution"] = "1280x720"; snapshot["fullscreen"] = "true"; snapshot["gameplaySettings"] = "{\"battleSize\":2500}";
            GameSettingsService.ApplySnapshot(prefs, root, snapshot);
            Check(prefs.GetDecoded("resolution") == "1280x720" && prefs.GetDecoded("fullscreen") == "true" && prefs.GetDecoded("gameplaySettings").Contains("2500"), "preset snapshot apply");
            Check(GameSettingsService.ListBackups(root).Count >= 3, "backup listing");
            GameSettingsService.Restore(prefs, backup.Path);
            Check(prefs.GetDecoded("resolution") == "1920x1080", "restore backup");
            try { Directory.Delete(root, true); } catch { }
            Console.WriteLine("GAME_SETTINGS_SERVICE_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
