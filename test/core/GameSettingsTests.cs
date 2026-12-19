using System;
using System.Collections.Generic;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore.Tests
{
    internal static class GameSettingsTests
    {
        private static int passed;
        private static int failed;
        private static void Check(bool condition, string name) { if (condition) { passed++; Console.WriteLine("PASS " + name); } else { failed++; Console.WriteLine("FAIL " + name); } }

        private static void Main()
        {
            GameplaySettingsDocument doc = new GameplaySettingsDocument();
            Check(doc.GetBool("autosaveOn") && doc.GetInt("battleSize") == 2000, "gameplay defaults");
            doc.SetBool("autosaveOn", false); doc.SetDouble("musicVolume", 0.25); doc.SetString("campaignDiff", "easy"); doc.SetInt("battleSize", 3000);
            string json = doc.Serialize();
            GameplaySettingsDocument back = GameplaySettingsDocument.Parse(json);
            Check(!back.GetBool("autosaveOn") && Math.Abs(back.GetDouble("musicVolume") - 0.25) < 0.0001 && back.GetString("campaignDiff") == "easy" && back.GetInt("battleSize") == 3000, "gameplay roundtrip");
            Check(back.GetBool("uiNoise"), "gameplay default preserved");

            string initialKeys = "{\"A\":{\"c\":\"1\",\"f\":\"\"},\"B\":{\"c\":\"-1\",\"f\":\"c\"}}";
            KeybindDocument keys = KeybindDocument.Parse(initialKeys.Substring(0, initialKeys.Length / 2), initialKeys.Substring(initialKeys.Length / 2));
            Check(keys.HasAction("A") && keys.GetActionCode("A") == "1", "keybind parse A");
            Check(keys.GetActionCode("B") == "-1", "keybind parse B");
            keys.SetAction("B", "42", "x");
            string c1; string c2; keys.Split(out c1, out c2);
            KeybindDocument joined = KeybindDocument.Parse(c1, c2);
            Check(joined.HasAction("B") && joined.GetActionCode("B") == "42", "keybind split/join roundtrip");

            JavaPreferencesStore store = new JavaPreferencesStore();
            Dictionary<string, string> values = store.ReadDecoded();
            string gameplay;
            if (values.TryGetValue("gameplaySettings", out gameplay))
            {
                GameplaySettingsDocument actual = GameplaySettingsDocument.Parse(gameplay);
                Check(actual.GetInt("battleSize") > 0, "read actual gameplaySettings");
            }
            string ctl1; string ctl2;
            if (values.TryGetValue("controls1", out ctl1) && values.TryGetValue("controls2", out ctl2))
            {
                KeybindDocument actualKeys = KeybindDocument.Parse(ctl1, ctl2);
                Check(actualKeys.ToJson().Length > 100, "read actual controls");
            }

            Console.WriteLine("GAME_SETTINGS_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
