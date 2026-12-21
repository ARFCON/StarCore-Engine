using System;
using System.Collections.Generic;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class KeybindDocument
    {
        private readonly Dictionary<string, object> actions = new Dictionary<string, object>();
        public string ControlsVersion { get; set; }

        public static KeybindDocument Parse(string controls1, string controls2)
        {
            string json = (string.IsNullOrEmpty(controls1) ? "{" : controls1) + (string.IsNullOrEmpty(controls2) ? "}" : controls2);
            return ParseJson(json);
        }

        public static KeybindDocument ParseJson(string json)
        {
            Dictionary<string, object> data = Json.Deserialize<Dictionary<string, object>>(json);
            KeybindDocument document = new KeybindDocument();
            if (data != null) foreach (KeyValuePair<string, object> pair in data) document.actions[pair.Key] = pair.Value;
            return document;
        }

        public string ToJson() { return Json.Serialize(actions); }

        public void Split(out string controls1, out string controls2)
        {
            string json = ToJson();
            int half = json.Length / 2;
            controls1 = json.Substring(0, half);
            controls2 = json.Substring(half);
        }

        public bool HasAction(string actionId) { return actions.ContainsKey(actionId); }

        public List<string> ActionIds() { return new List<string>(actions.Keys); }

        public string GetActionFlag(string actionId)
        {
            object value; if (!actions.TryGetValue(actionId, out value)) return string.Empty;
            Dictionary<string, object> map = value as Dictionary<string, object>; object flag;
            return map != null && map.TryGetValue("f", out flag) && flag != null ? Convert.ToString(flag) : string.Empty;
        }

        public void SetActionCode(string actionId, string code)
        {
            SetAction(actionId, code, GetActionFlag(actionId));
        }

        public void SetAction(string actionId, string c, string f)
        {
            Dictionary<string, object> value = new Dictionary<string, object>();
            object existing;
            if (actions.TryGetValue(actionId, out existing))
            {
                Dictionary<string, object> map = existing as Dictionary<string, object>;
                if (map != null) foreach (KeyValuePair<string, object> pair in map) value[pair.Key] = pair.Value;
            }
            value["c"] = c;
            value["f"] = f;
            actions[actionId] = value;
        }

        public string GetActionCode(string actionId)
        {
            object value;
            if (!actions.TryGetValue(actionId, out value)) return null;
            Dictionary<string, object> map = value as Dictionary<string, object>;
            object code;
            return map != null && map.TryGetValue("c", out code) ? Convert.ToString(code) : null;
        }
    }
}