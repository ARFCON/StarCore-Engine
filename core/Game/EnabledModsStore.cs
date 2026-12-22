using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal static class EnabledModsStore
    {
        public static List<string> Load(string path)
        {
            List<string> result = new List<string>();
            if (!File.Exists(path)) return result;
            Dictionary<string, object> data = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(path));
            if (data == null) return result;
            object value;
            if (!data.TryGetValue("enabledMods", out value) || value == null) return result;
            IEnumerable array = value as IEnumerable;
            if (array == null || value is string) return result;
            foreach (object item in array)
            {
                string id = Convert.ToString(item);
                if (!string.IsNullOrEmpty(id)) result.Add(id);
            }
            return result;
        }

        public static void Save(string path, IList<string> ids)
        {
            Dictionary<string, object> data = null;
            if (File.Exists(path))
            {
                try { data = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(path)); } catch { data = null; }
            }
            if (data == null) data = new Dictionary<string, object>();
            data["enabledMods"] = ids;
            FileTransaction.WriteAllTextAtomic(path, Json.Serialize(data));
        }
    }
}
