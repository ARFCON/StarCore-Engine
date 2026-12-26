using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using GalaxyKernelShared;

namespace GalaxyKernelCore.Tests
{
    internal static class SgbCompatTests
    {
        private static int passed;
        private static int failed;
        private const string TerrainBlock = "{\r\n\t\"plugins\":{},\r\n\t\"graphics\":{\r\n\t\t# keep this comment\r\n\t\t\"terrain\":{\r\n\t\t\t\"nebula_dark\":\"graphics/terrain/nebula_dark.png\",\r\n\t\t\t\"SGB_nebula_storm\":\"graphics/terrain/SGB_nebula_storm.png\"\r\n\t\t},\r\n\t\t\"fx\":{}\r\n\t}\r\n}\r\n";

        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static void WriteBytes(string path, byte[] bytes)
        {
            string dir = Path.GetDirectoryName(path);
            if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
            File.WriteAllBytes(path, bytes);
        }

        private static string MakeMod(string root, string folder, string modInfo, string settings, bool withSettings, bool skipOugest)
        {
            string game = Path.Combine(root, "game-" + Guid.NewGuid().ToString("N"));
            string mod = Path.Combine(game, "mods", folder);
            Directory.CreateDirectory(Path.Combine(game, "mods"));
            Directory.CreateDirectory(mod);
            File.WriteAllText(Path.Combine(mod, "mod_info.json"), modInfo, new UTF8Encoding(false));
            if (withSettings)
            {
                Directory.CreateDirectory(Path.Combine(mod, "data", "config"));
                File.WriteAllText(Path.Combine(mod, "data", "config", "settings.json"), settings, new UTF8Encoding(true));
            }
            foreach (string key in new string[] { "SGB_Ostuon", "SGB_Ostuon_Cloud", "SGB_Ougest", "SGB_Ougest_v2" })
            {
                if (skipOugest && key == "SGB_Ougest") continue;
                WriteBytes(Path.Combine(mod, "graphics", "planets", key + ".png"), Encoding.UTF8.GetBytes("PNG-" + key));
            }
            return game;
        }

        private static int CountBackups(string modDir)
        {
            return Directory.GetFiles(Path.Combine(modDir, "data", "config"), "settings.json.bak-galaxykernel-*").Length;
        }

        private static void Main()
        {
            string root = Path.Combine(Path.GetTempPath(), "gk-sgb-test-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(root);
            try
            {
                // Real SGB mod_info.json contains a trailing "#SOS" comment, so the id regex fallback must find it.
                string modInfo = "{\n\t\"id\":\"SGB\",\n\t\"name\":\"Shackles Garrison\",\n\t#SOS\n}\n";
                string game = MakeMod(root, "SomeCustomFolder", modInfo, TerrainBlock, true, false);
                string modDir = Path.Combine(game, "mods", "SomeCustomFolder");
                string settingsPath = Path.Combine(modDir, "data", "config", "settings.json");
                byte[] original = File.ReadAllBytes(settingsPath);
                SpriteMappingCompatResult first = SgbCompatFixer.Apply(game, null);
                Check(first.Changed && first.AddedKeys.Count == 4 && first.ExistingKeys.Count == 0, "sgb-adds-four-terrain-maps");
                Check(first.ModDir == modDir && first.BackupPath != null && File.Exists(first.BackupPath), "sgb-mod-found-backup-created");
                byte[] backup = File.ReadAllBytes(first.BackupPath);
                Check(backup.Length == original.Length && backup[0] == original[0] && backup[backup.Length - 1] == original[original.Length - 1], "sgb-backup-is-original");
                byte[] updatedRaw = File.ReadAllBytes(settingsPath);
                Check(updatedRaw.Length > 3 && updatedRaw[0] == 0xEF && updatedRaw[1] == 0xBB && updatedRaw[2] == 0xBF, "sgb-bom-preserved");
                string updated = Encoding.UTF8.GetString(updatedRaw, 3, updatedRaw.Length - 3);
                Check(updated.IndexOf("# keep this comment", StringComparison.Ordinal) >= 0, "sgb-comment-preserved");
                int lf = 0, crlf = 0; for (int i = 0; i < updated.Length; i++) { if (updated[i] == '\n') { lf++; if (i > 0 && updated[i - 1] == '\r') crlf++; } }
                Check(lf > 0 && lf == crlf, "sgb-crlf-preserved");
                foreach (string key in new string[] { "SGB_Ostuon", "SGB_Ostuon_Cloud", "SGB_Ougest", "SGB_Ougest_v2" })
                {
                    Check(updated.IndexOf("\"" + key + "\": \"graphics/planets/" + key + ".png\"", StringComparison.Ordinal) >= 0, "sgb-map-" + key);
                }
                SpriteMappingCompatResult second = SgbCompatFixer.Apply(game, null);
                Check(!second.Changed && second.AddedKeys.Count == 0 && second.ExistingKeys.Count == 4, "sgb-idempotent");
                Check(CountBackups(modDir) == 1, "sgb-idempotent-no-new-backup");

                string existingSettings = TerrainBlock.Replace("\"SGB_nebula_storm\":\"graphics/terrain/SGB_nebula_storm.png\"", "\"SGB_nebula_storm\":\"graphics/terrain/SGB_nebula_storm.png\",\r\n\t\t\t\"SGB_Ostuon\":\"graphics/planets/SGB_Ostuon.png\"");
                string gameKeep = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"id\":\"SGB\"\n}", existingSettings, true, false);
                SpriteMappingCompatResult keep = SgbCompatFixer.Apply(gameKeep, null);
                Check(keep.Changed && keep.AddedKeys.Count == 3 && keep.ExistingKeys.Count == 1, "sgb-existing-key-skipped");
                string keepText = File.ReadAllText(Path.Combine(gameKeep, "mods", "XXVIIBattleGroup", "data", "config", "settings.json"));
                Check(keepText.IndexOf("\"SGB_Ostuon\":\"graphics/planets/SGB_Ostuon.png\"", StringComparison.Ordinal) >= 0, "sgb-existing-map-unchanged");

                string gameMissing = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"id\":\"SGB\"\n}", TerrainBlock, true, true);
                SpriteMappingCompatResult missing = SgbCompatFixer.Apply(gameMissing, null);
                Check(missing.Changed && missing.AddedKeys.Count == 3 && missing.MissingAssets.Count == 1, "sgb-missing-asset-partial");
                Check(missing.MissingAssets[0] == "graphics/planets/SGB_Ougest.png" && missing.Message.IndexOf("缺少源贴图", StringComparison.Ordinal) >= 0, "sgb-missing-asset-message");
                string missDir = Path.Combine(gameMissing, "mods", "XXVIIBattleGroup");
                SpriteMappingCompatResult missing2 = SgbCompatFixer.Apply(gameMissing, null);
                Check(!missing2.Changed && missing2.AddedKeys.Count == 0 && missing2.MissingAssets.Count == 1 && CountBackups(missDir) == 1, "sgb-missing-asset-idempotent");

                string gameNoSettings = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"id\":\"SGB\"\n}", "", false, false);
                SpriteMappingCompatResult noSettings = SgbCompatFixer.Apply(gameNoSettings, null);
                Check(!noSettings.Changed && noSettings.Message.IndexOf("settings.json", StringComparison.Ordinal) >= 0, "sgb-no-settings-skip");
                string gameOther = Path.Combine(root, "game-other");
                Directory.CreateDirectory(Path.Combine(gameOther, "mods", "othermod"));
                File.WriteAllText(Path.Combine(gameOther, "mods", "othermod", "mod_info.json"), "{\"id\":\"othermod\"}", new UTF8Encoding(false));
                SpriteMappingCompatResult other = SgbCompatFixer.Apply(gameOther, null);
                Check(!other.Changed && other.ModDir == null && !string.IsNullOrEmpty(other.Message), "sgb-no-mod-noop");
                SpriteMappingCompatResult noRoot = SgbCompatFixer.Apply(Path.Combine(root, "no-such-root"), null);
                Check(!noRoot.Changed && noRoot.ModDir == null && noRoot.Error == null, "sgb-missing-root-noop");

                // A comment in the trailing tail cannot be inserted safely without risking corruption; must fail closed.
                string tailComment = TerrainBlock.Replace("\r\n\t\t},\r\n\t\t\"fx\"", "\r\n\t\t\t# trailing\r\n\t\t},\r\n\t\t\"fx\"");
                string gameTail = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"id\":\"SGB\"\n}", tailComment, true, false);
                string tailPath = Path.Combine(gameTail, "mods", "XXVIIBattleGroup", "data", "config", "settings.json");
                byte[] tailBefore = File.ReadAllBytes(tailPath);
                SpriteMappingCompatResult tailResult = SgbCompatFixer.Apply(gameTail, null);
                byte[] tailAfter = File.ReadAllBytes(tailPath);
                Check(!tailResult.Changed && !string.IsNullOrEmpty(tailResult.Error) && tailBefore.Length == tailAfter.Length, "sgb-tail-comment-fails-closed");

                // F1: a commented-out id in another mod's malformed mod_info must not select it.
                string gameF1 = MakeMod(root, "AAOtherMod", "{\n\t\"id\":\"othermod\",\n\t# \"id\":\"SGB\",\n}\n", TerrainBlock, true, false);
                string f1Settings = Path.Combine(gameF1, "mods", "AAOtherMod", "data", "config", "settings.json");
                byte[] f1Before = File.ReadAllBytes(f1Settings);
                SpriteMappingCompatResult f1 = SgbCompatFixer.Apply(gameF1, null);
                byte[] f1After = File.ReadAllBytes(f1Settings);
                Check(!f1.Changed && f1.ModDir == null && f1Before.Length == f1After.Length && CountBackups(Path.Combine(gameF1, "mods", "AAOtherMod")) == 0, "sgb-f1-commented-id-not-matched");

                // F2: folder name alone must not override a different real id.
                string gameF2 = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"id\":\"othermod\"\n}\n", TerrainBlock, true, false);
                string f2Settings = Path.Combine(gameF2, "mods", "XXVIIBattleGroup", "data", "config", "settings.json");
                byte[] f2Before = File.ReadAllBytes(f2Settings);
                SpriteMappingCompatResult f2 = SgbCompatFixer.Apply(gameF2, null);
                byte[] f2After = File.ReadAllBytes(f2Settings);
                Check(!f2.Changed && f2.ModDir == null && f2Before.Length == f2After.Length && CountBackups(Path.Combine(gameF2, "mods", "XXVIIBattleGroup")) == 0, "sgb-f2-folder-name-not-enough");

                // Folder-name fallback still works when mod_info has no id at all.
                string gameF3 = MakeMod(root, "XXVIIBattleGroup", "{\n\t\"name\":\"no-id-mod\"\n}\n", TerrainBlock, true, false);
                SpriteMappingCompatResult f3 = SgbCompatFixer.Apply(gameF3, null);
                Check(f3.Changed && f3.AddedKeys.Count == 4 && f3.ModDir != null, "sgb-f3-folder-fallback-without-id");
            }
            catch (Exception error)
            {
                failed++;
                Console.WriteLine("FAIL sgb-exception " + error.Message);
            }
            finally
            {
                try { Directory.Delete(root, true); } catch (Exception) { }
            }
            Console.WriteLine("SGB_COMPAT_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
