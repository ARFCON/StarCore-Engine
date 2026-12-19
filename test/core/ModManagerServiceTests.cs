using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Tests
{
    internal static class ModManagerServiceTests
    {
        private static int passed; private static int failed;
        private static void Check(bool c, string n) { if (c) { passed++; Console.WriteLine("PASS " + n); } else { failed++; Console.WriteLine("FAIL " + n); } }
        private static void WriteMod(string mods, string id, string name)
        {
            string dir = Path.Combine(mods, id); Directory.CreateDirectory(dir);
            File.WriteAllText(Path.Combine(dir, "mod_info.json"), "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"version\":\"1.0\",\"gameVersion\":\"0.98a-RC8\"}");
        }
        private static void Main()
        {
            string root = Path.Combine(Path.GetTempPath(), "gk-modsvc-" + Guid.NewGuid().ToString("N"));
            string mods = Path.Combine(root, "mods"); Directory.CreateDirectory(mods);
            WriteMod(mods, "b", "Beta"); WriteMod(mods, "a", "Alpha"); WriteMod(mods, "c", "Gamma");
            ModManagerService svc = new ModManagerService(root); ModRegistry reg = svc.Scan();
            List<string> ids = new List<string>(); ids.Add("b"); ids.Add("a"); ids.Add("missing");
            List<string> sorted = svc.SortOfficial(reg, ids);
            Check(sorted.Count == 2 && sorted[0] == "a" && sorted[1] == "b", "official sort by name, drops missing");
            BackupStore backup = svc.SaveEnabled(reg, ids);
            Check(File.Exists(Path.Combine(backup.DirectoryPath, "manifest.json")), "backup manifest");
            List<string> saved = svc.LoadEnabled();
            Check(saved.Count == 2 && saved[0] == "a" && saved[1] == "b", "enabled saved sorted");
            ModPreset preset = svc.Presets().Create("p", new string[] { "c", "a" });
            svc.Presets().Rename(preset.Id, "p2");
            ModPreset renamed = svc.Presets().Load(preset.Id);
            Check(renamed.Name == "p2", "preset rename");
            BackupStore applied = svc.ApplyPreset(renamed, reg);
            Check(svc.LoadEnabled().Count == 2 && svc.LoadEnabled()[0] == "a" && svc.LoadEnabled()[1] == "c", "preset apply sorted");
            svc.Presets().Delete(preset.Id);
            Check(svc.Presets().List().Count == 0, "preset delete");
            try { Directory.Delete(root, true); } catch { }
            Console.WriteLine("MOD_MANAGER_SERVICE_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
