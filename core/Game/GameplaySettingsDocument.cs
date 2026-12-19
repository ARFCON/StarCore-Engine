using System;
using System.Collections.Generic;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Game
{
    internal sealed class GameplaySettingsDocument
    {
        private readonly Dictionary<string, object> values = new Dictionary<string, object>();

        public GameplaySettingsDocument()
        {
            values["enableShipExplosionWhiteout"] = true;
            values["uiNoise"] = true;
            values["damageFloaties"] = true;
            values["disabledFloaties"] = true;
            values["autoturnMode"] = false;
            values["strafeLock"] = false;
            values["musicVolume"] = 0.5;
            values["soundVolume"] = 1.0;
            values["battleSize"] = 2000;
            values["tooltipDelay"] = 0.3;
            values["pauseAfterBattles"] = false;
            values["pauseAfterOther"] = false;
            values["pauseAfterMap"] = true;
            values["speedupToggle"] = false;
            values["campaignDiff"] = "normal";
            values["autosaveOn"] = true;
            values["autosaveDur"] = 30.0;
        }

        public static GameplaySettingsDocument Parse(string json)
        {
            GameplaySettingsDocument document = new GameplaySettingsDocument();
            if (string.IsNullOrEmpty(json)) return document;
            Dictionary<string, object> data = Json.Deserialize<Dictionary<string, object>>(json);
            if (data == null) return document;
            foreach (KeyValuePair<string, object> pair in data)
            {
                if (document.values.ContainsKey(pair.Key)) document.values[pair.Key] = pair.Value;
            }
            return document;
        }

        public string Serialize() { return Json.Serialize(values); }
        public bool GetBool(string key) { return Convert.ToBoolean(values[key]); }
        public double GetDouble(string key) { return Convert.ToDouble(values[key]); }
        public int GetInt(string key) { return Convert.ToInt32(values[key]); }
        public string GetString(string key) { return Convert.ToString(values[key]); }
        public void SetBool(string key, bool value) { Require(key); values[key] = value; }
        public void SetDouble(string key, double value) { Require(key); values[key] = value; }
        public void SetInt(string key, int value) { Require(key); values[key] = value; }
        public void SetString(string key, string value) { Require(key); values[key] = value; }

        private void Require(string key)
        {
            if (!values.ContainsKey(key)) throw new ArgumentException("unknown gameplay setting: " + key);
        }
    }
}
