using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class ModManagerService
    {
        private readonly string gameRoot;
        private readonly string modsDirectory;
        private readonly string enabledPath;

        public ModManagerService(string gameRoot)
        {
            this.gameRoot = gameRoot;
            modsDirectory = Path.Combine(gameRoot, "mods");
            enabledPath = Path.Combine(modsDirectory, "enabled_mods.json");
        }

        public ModRegistry Scan() { return ModRegistry.Scan(modsDirectory); }
        public List<string> LoadEnabled() { return EnabledModsStore.Load(enabledPath); }
        public PresetStore Presets() { return new PresetStore(PathLayout.PresetsRoot(gameRoot)); }

        public List<string> SortOfficial(ModRegistry registry, IEnumerable<string> ids)
        {
            List<string> present = new List<string>();
            foreach (string id in ids) { if (registry.Find(id) != null && !present.Contains(id)) present.Add(id); }
            present.Sort(delegate(string a, string b)
            {
                ModInfo left = registry.Find(a); ModInfo right = registry.Find(b);
                string ln = left == null ? a : left.Name; string rn = right == null ? b : right.Name;
                int nameOrder = string.Compare(ln, rn, StringComparison.Ordinal);
                return nameOrder != 0 ? nameOrder : string.Compare(a, b, StringComparison.Ordinal);
            });
            return present;
        }

        public BackupStore SaveEnabled(ModRegistry registry, IEnumerable<string> ids)
        {
            List<string> sorted = SortOfficial(registry, ids);
            List<string> existing = LoadEnabled();
            foreach (string id in existing)
            {
                if (registry.Find(id) == null && !sorted.Contains(id)) sorted.Add(id);
            }
            BackupStore backup = new BackupStore(gameRoot, "mods");
            backup.SaveFile(enabledPath, "mods/enabled_mods.json");
            backup.Commit();
            EnabledModsStore.Save(enabledPath, sorted);
            return backup;
        }

        public BackupStore ApplyPreset(ModPreset preset, ModRegistry registry)
        {
            if (preset == null) throw new ArgumentNullException("preset");
            return SaveEnabled(registry, preset.EnabledMods);
        }
    }
}
