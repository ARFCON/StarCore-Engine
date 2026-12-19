using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Tests
{
    internal static class ModBackendTests
    {
        private static int passed;
        private static int failed;

        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static string WriteMod(string root, string id, string name, string version, string gameVersion, string deps, string conflicts)
        {
            string dir = Path.Combine(root, id);
            Directory.CreateDirectory(dir);
            string json = "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"version\":\"" + version + "\",\"gameVersion\":\"" + gameVersion + "\"";
            if (deps != null) json += ",\"dependencies\":" + deps;
            if (conflicts != null) json += ",\"conflicts\":" + conflicts;
            json += "}";
            File.WriteAllText(Path.Combine(dir, "mod_info.json"), json);
            return dir;
        }

        private static void Main()
        {
            string temp = Path.Combine(Path.GetTempPath(), "gk-mod-test-" + Guid.NewGuid().ToString("N"));
            string mods = Path.Combine(temp, "mods");
            Directory.CreateDirectory(mods);
            WriteMod(mods, "base", "Base", "1.0", "0.98a-RC8", null, null);
            WriteMod(mods, "needs-base", "Needs Base", "1.0", "0.98a-RC8", "[{\"id\":\"base\",\"name\":\"Base\"}]", null);
            WriteMod(mods, "missing", "Missing Dep", "1.0", "0.98a-RC8", "[{\"id\":\"lw_lazylib\",\"name\":\"LazyLib\"}]", null);
            WriteMod(mods, "old", "Old", "1.0", "0.98a-RC5", null, null);
            WriteMod(mods, "conflict", "Conflict", "1.0", "0.98a-RC8", null, "[\"base\"]");
            string looseDir = Path.Combine(mods, "loose"); Directory.CreateDirectory(looseDir);
            File.WriteAllText(Path.Combine(looseDir, "mod_info.json"), "# comment\n{\n  'id': 'loose',\n  name: 'Loose',\n  version: '1.0',\n  gameVersion: '0.98a-RC8',\n}\n");
            ModInfo loose = ModInfo.Load(Path.Combine(looseDir, "mod_info.json"));
            Check(loose.Id == "loose" && loose.Name == "Loose", "loose json dialect (comments/trailing/single/unquoted keys)");
            Directory.Delete(looseDir, true);
            ModRegistry registry = ModRegistry.Scan(mods);
            Check(registry.Mods.Count == 5, "scan 5 mods");
            Check(registry.Find("needs-base").Dependencies.Count == 1 && registry.Find("needs-base").Dependencies[0].Id == "base", "dependency parse");
            Check(registry.Find("conflict").Conflicts.Count == 1, "conflict parse");

            List<string> enabled = new List<string>(); enabled.Add("needs-base"); enabled.Add("base"); enabled.Add("missing"); enabled.Add("old"); enabled.Add("conflict");
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(registry, enabled, "0.98a-RC8");
            Check(Has(issues, "missing-dependency", "missing"), "missing dependency error");
            Check(Has(issues, "game-version", "old"), "game version warning");
            Check(Has(issues, "conflict", "conflict"), "conflict error");

            enabled.Clear(); enabled.Add("needs-base");
            List<CompatibilityIssue> disabled = CompatibilityChecker.Check(registry, enabled, "0.98a-RC8");
            Check(Has(disabled, "disabled-dependency", "needs-base"), "disabled dependency warning");

            string enabledFile = Path.Combine(temp, "enabled_mods.json");
            EnabledModsStore.Save(enabledFile, enabled);
            List<string> loaded = EnabledModsStore.Load(enabledFile);
            Check(loaded.Count == 1 && loaded[0] == "needs-base", "enabled mods roundtrip");

            PresetStore store = new PresetStore(Path.Combine(temp, "presets"));
            ModPreset preset = store.Create("默认", enabled);
            Check(store.List().Count == 1 && store.List()[0].Name == "默认", "preset create");
            store.Rename(preset.Id, "性能档");
            Check(store.Load(preset.Id).Name == "性能档", "preset rename");
            preset = store.Load(preset.Id); preset.GameSettings["fullscreen"] = true; preset.ModSettings["x"] = 1; preset.EngineConfig["marketDivisor"] = 4; store.Save(preset);
            ModPreset again = store.Load(preset.Id);
            Check(again.GameSettings.ContainsKey("fullscreen") && again.EngineConfig.ContainsKey("marketDivisor"), "preset snapshot fields");
            store.Delete(preset.Id);
            Check(store.List().Count == 0, "preset delete");

            try { Directory.Delete(temp, true); } catch { }
            Console.WriteLine("MOD_BACKEND_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }

        private static bool Has(List<CompatibilityIssue> issues, string code, string modId)
        {
            foreach (CompatibilityIssue issue in issues) if (issue.Code == code && issue.ModId == modId) return true;
            return false;
        }
    }
}
