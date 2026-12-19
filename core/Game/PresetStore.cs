using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class ModPreset
    {
        public string Id { get; set; }
        public string Name { get; set; }
        public string CreatedAt { get; set; }
        public string UpdatedAt { get; set; }
        public List<string> EnabledMods { get; set; }
        public Dictionary<string, object> ModSettings { get; set; }
        public Dictionary<string, object> GameSettings { get; set; }
        public Dictionary<string, object> EngineConfig { get; set; }

        public ModPreset()
        {
            EnabledMods = new List<string>();
            ModSettings = new Dictionary<string, object>();
            GameSettings = new Dictionary<string, object>();
            EngineConfig = new Dictionary<string, object>();
        }
    }

    internal sealed class PresetStore
    {
        private readonly string directory;

        public PresetStore(string directory)
        {
            this.directory = directory;
            Directory.CreateDirectory(directory);
        }

        public List<ModPreset> List()
        {
            List<ModPreset> result = new List<ModPreset>();
            foreach (string file in Directory.GetFiles(directory, "*.json"))
            {
                try { ModPreset preset = Json.Deserialize<ModPreset>(File.ReadAllText(file)); if (preset != null) result.Add(preset); } catch { }
            }
            result.Sort(delegate(ModPreset a, ModPreset b) { return string.Compare(a.Name, b.Name, StringComparison.OrdinalIgnoreCase); });
            return result;
        }

        public ModPreset Load(string id)
        {
            string file = PathFor(id);
            return File.Exists(file) ? Json.Deserialize<ModPreset>(File.ReadAllText(file)) : null;
        }

        public ModPreset Create(string name, IList<string> enabledMods)
        {
            ModPreset preset = new ModPreset();
            preset.Id = Guid.NewGuid().ToString("N");
            preset.Name = name;
            preset.CreatedAt = DateTime.Now.ToString("o");
            preset.UpdatedAt = preset.CreatedAt;
            if (enabledMods != null) preset.EnabledMods.AddRange(enabledMods);
            Save(preset);
            return preset;
        }

        public void Save(ModPreset preset)
        {
            if (preset == null || string.IsNullOrEmpty(preset.Id)) throw new ArgumentException("preset id required");
            preset.UpdatedAt = DateTime.Now.ToString("o");
            FileTransaction.WriteAllTextAtomic(PathFor(preset.Id), Json.Serialize(preset));
        }

        public void Rename(string id, string name)
        {
            ModPreset preset = Load(id);
            if (preset == null) throw new InvalidOperationException("preset not found: " + id);
            preset.Name = name;
            Save(preset);
        }

        public void Delete(string id)
        {
            string file = PathFor(id);
            if (File.Exists(file)) File.Delete(file);
        }

        private string PathFor(string id)
        {
            if (string.IsNullOrEmpty(id) || id.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0) throw new ArgumentException("invalid preset id");
            return Path.Combine(directory, id + ".json");
        }
    }
}
