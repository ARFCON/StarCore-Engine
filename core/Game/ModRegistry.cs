using System;
using System.Collections.Generic;
using System.IO;

namespace GalaxyKernelCore.Game
{
    internal sealed class ModRegistry
    {
        private readonly Dictionary<string, ModInfo> byId = new Dictionary<string, ModInfo>(StringComparer.OrdinalIgnoreCase);
        public List<ModInfo> Mods { get; private set; }
        public List<string> Errors { get; private set; }

        public ModRegistry()
        {
            Mods = new List<ModInfo>();
            Errors = new List<string>();
        }

        public static ModRegistry Scan(string modsDirectory)
        {
            ModRegistry registry = new ModRegistry();
            if (!Directory.Exists(modsDirectory)) return registry;
            foreach (string directory in Directory.GetDirectories(modsDirectory))
            {
                string infoPath = Path.Combine(directory, "mod_info.json");
                if (!File.Exists(infoPath)) continue;
                try { registry.Add(ModInfo.Load(infoPath)); }
                catch (Exception error) { registry.Errors.Add(Path.GetFileName(directory) + ": " + error.Message); }
            }
            registry.Mods.Sort(delegate(ModInfo a, ModInfo b) { return string.Compare(a.Id, b.Id, StringComparison.OrdinalIgnoreCase); });
            return registry;
        }

        public void Add(ModInfo info)
        {
            if (byId.ContainsKey(info.Id)) { Errors.Add("重复 Mod ID: " + info.Id); Mods.Add(info); return; }
            byId[info.Id] = info;
            Mods.Add(info);
        }

        public ModInfo Find(string id)
        {
            if (string.IsNullOrEmpty(id)) return null;
            ModInfo value;
            return byId.TryGetValue(id, out value) ? value : null;
        }
    }
}
