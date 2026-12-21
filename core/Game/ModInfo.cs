using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class ModDependency
    {
        public string Id { get; set; }
        public string Name { get; set; }
        public string Version { get; set; }
    }

    internal sealed class ModInfo
    {
        public string Id { get; set; }
        public string Name { get; set; }
        public string Version { get; set; }
        public string GameVersion { get; set; }
        public string Author { get; set; }
        public string Description { get; set; }
        public string ModPlugin { get; set; }
        public List<string> Jars { get; set; }
        public string Directory { get; set; }
        public string InfoPath { get; set; }
        public List<ModDependency> Dependencies { get; set; }
        public List<string> Conflicts { get; set; }

        public ModInfo()
        {
            Dependencies = new List<ModDependency>();
            Conflicts = new List<string>();
            Jars = new List<string>();
        }

        public static ModInfo Load(string infoPath)
        {
            string text = File.ReadAllText(infoPath);
            Dictionary<string, object> data = Json.Deserialize<Dictionary<string, object>>(text);
            if (data == null) throw new InvalidOperationException("mod_info.json 无法解析: " + infoPath);
            ModInfo info = new ModInfo();
            info.InfoPath = infoPath;
            info.Directory = Path.GetDirectoryName(infoPath);
            info.Id = Text(data, "id");
            info.Name = Text(data, "name");
            info.Version = Text(data, "version");
            info.GameVersion = Text(data, "gameVersion");
            info.Author = Text(data, "author");
            info.Description = Text(data, "description");
            info.ModPlugin = Text(data, "modPlugin");
            ParseStringList(data, "jars", info.Jars);
            ParseDependencies(data, info.Dependencies);
            ParseStringList(data, "conflicts", info.Conflicts);
            ParseStringList(data, "incompatible", info.Conflicts);
            return info;
        }

        private static string Text(Dictionary<string, object> data, string key)
        {
            object value;
            if (!data.TryGetValue(key, out value) || value == null) return null;
            return Format(value);
        }

        private static string Format(object value)
        {
            IDictionary map = value as IDictionary;
            if (map != null)
            {
                string[] parts = new string[] { "major", "minor", "patch" };
                List<string> outParts = new List<string>();
                foreach (string part in parts) { if (map.Contains(part) && map[part] != null) outParts.Add(Convert.ToString(map[part], CultureInfo.InvariantCulture)); }
                if (outParts.Count > 0) return string.Join(".", outParts.ToArray());
            }
            return Convert.ToString(value, CultureInfo.InvariantCulture);
        }

        private static void ParseDependencies(Dictionary<string, object> data, List<ModDependency> target)
        {
            object value;
            if (!data.TryGetValue("dependencies", out value)) return;
            IEnumerable array = value as IEnumerable;
            if (array == null || value is string) return;
            foreach (object item in array)
            {
                Dictionary<string, object> map = item as Dictionary<string, object>;
                if (map == null) continue;
                ModDependency dep = new ModDependency();
                dep.Id = Text(map, "id");
                dep.Name = Text(map, "name");
                dep.Version = Text(map, "version");
                if (!string.IsNullOrEmpty(dep.Id)) target.Add(dep);
            }
        }

        private static void ParseStringList(Dictionary<string, object> data, string key, List<string> target)
        {
            object value;
            if (!data.TryGetValue(key, out value) || value == null) return;
            IEnumerable array = value as IEnumerable;
            if (array == null || value is string) return;
            foreach (object item in array)
            {
                string text = Convert.ToString(item);
                if (!string.IsNullOrEmpty(text)) target.Add(text);
            }
        }
    }
}
