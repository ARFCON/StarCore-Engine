using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using GalaxyKernelShared;

namespace GalaxyKernelCore.Tests
{
    internal static class PolarisCompatTests
    {
        private static int passed;
        private static int failed;
        private static readonly string[] Keys = new string[] { "PLSP_perun", "PLSP_veles", "PLSP_hors", "PLSP_chernobog", "PLSP_belobog" };

        private const string SettingsBlock = "{\r\n\t\"plugins\":{\r\n\t\t\"PLSP_WeaponPlugin\":\"data.scripts.plugin.PLSP_WeaponPlugin\",\r\n\t},\r\n\t\"graphics\":{\r\n\t\t# keep this comment\r\n\t\t\"misc\":{\r\n\t\t\t\"PLSP_null\":\"graphics/PLSP_null.png\",\r\n\t\t},\r\n\t\t\"fx\":{\r\n\t\t\t\"PLSP_trails_clean\":\"graphics/fx/PLSP_trails_clean.png\",\r\n\t\t},\r\n\t},\r\n}\r\n";
        private const string SgbSettingsBlock = "{\r\n\t\"plugins\":{},\r\n\t\"graphics\":{\r\n\t\t# keep this comment\r\n\t\t\"terrain\":{\r\n\t\t\t\"nebula_dark\":\"graphics/terrain/nebula_dark.png\",\r\n\t\t\t\"SGB_nebula_storm\":\"graphics/terrain/SGB_nebula_storm.png\"\r\n\t\t},\r\n\t\t\"fx\":{}\r\n\t}\r\n}\r\n";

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

        private static string MakeMod(string root, string folder, string modInfo, string settings, bool withSettings, string skipKey)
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
            foreach (string key in Keys)
            {
                if (skipKey == key) continue;
                WriteBytes(Path.Combine(mod, "graphics", "illustrations", key + ".png"), Encoding.UTF8.GetBytes("PNG-" + key));
            }
            return game;
        }

        private static int CountBackups(string modDir)
        {
            return Directory.GetFiles(Path.Combine(modDir, "data", "config"), "settings.json.bak-galaxykernel-*").Length;
        }

        private static int CountOccurrences(string text, string needle)
        {
            int count = 0, index = 0;
            while ((index = text.IndexOf(needle, index, StringComparison.Ordinal)) >= 0) { count++; index += needle.Length; }
            return count;
        }

        private static string ReadSettings(string game, string folder)
        {
            byte[] raw = File.ReadAllBytes(Path.Combine(game, "mods", folder, "data", "config", "settings.json"));
            int offset = raw.Length >= 3 && raw[0] == 0xEF && raw[1] == 0xBB && raw[2] == 0xBF ? 3 : 0;
            return Encoding.UTF8.GetString(raw, offset, raw.Length - offset);
        }

        private static void CheckAddedMaps(string updated, string prefix)
        {
            foreach (string key in Keys)
            {
                Check(updated.IndexOf("\"" + key + "\": \"graphics/illustrations/" + key + ".png\"", StringComparison.Ordinal) >= 0, prefix + "-map-" + key);
            }
        }

        private static void TestCreateSection(string root)
        {
            string modInfo = "{\n\t\"id\":\"Polaris_Prime\",\n\t\"name\":\"Polaris Prime\",\n}\n";
            string game = MakeMod(root, "Polaris_Prime", modInfo, SettingsBlock, true, null);
            string modDir = Path.Combine(game, "mods", "Polaris_Prime");
            string settingsPath = Path.Combine(modDir, "data", "config", "settings.json");
            byte[] original = File.ReadAllBytes(settingsPath);
            SpriteMappingCompatResult first = PolarisCompatFixer.Apply(game, null);
            Check(first.Changed && first.AddedKeys.Count == 5 && first.ExistingKeys.Count == 0, "plsp-adds-five-illustrations");
            Check(first.ModDir == modDir && first.BackupPath != null && File.Exists(first.BackupPath), "plsp-mod-found-backup-created");
            byte[] backup = File.ReadAllBytes(first.BackupPath);
            bool same = backup.Length == original.Length;
            for (int i = 0; same && i < backup.Length; i++) if (backup[i] != original[i]) same = false;
            Check(same, "plsp-backup-is-original");
            byte[] updatedRaw = File.ReadAllBytes(settingsPath);
            Check(updatedRaw.Length > 3 && updatedRaw[0] == 0xEF && updatedRaw[1] == 0xBB && updatedRaw[2] == 0xBF, "plsp-bom-preserved");
            string updated = Encoding.UTF8.GetString(updatedRaw, 3, updatedRaw.Length - 3);
            Check(updated.IndexOf("# keep this comment", StringComparison.Ordinal) >= 0, "plsp-comment-preserved");
            int lf = 0, crlf = 0; for (int i = 0; i < updated.Length; i++) { if (updated[i] == '\n') { lf++; if (i > 0 && updated[i - 1] == '\r') crlf++; } }
            Check(lf > 0 && lf == crlf, "plsp-crlf-preserved");
            Check(CountOccurrences(updated, "\"illustrations\"") == 1, "plsp-single-illustrations-section");
            Check(updated.IndexOf("\"graphics\"", StringComparison.Ordinal) < updated.IndexOf("\"illustrations\"", StringComparison.Ordinal), "plsp-section-inside-graphics");
            CheckAddedMaps(updated, "plsp");
            SpriteMappingCompatResult second = PolarisCompatFixer.Apply(game, null);
            Check(!second.Changed && second.AddedKeys.Count == 0 && second.ExistingKeys.Count == 5, "plsp-idempotent");
            Check(CountBackups(modDir) == 1, "plsp-idempotent-no-new-backup");
        }

        private static void TestExistingAndMissing(string root)
        {
            string modInfo = "{\n\t\"id\":\"Polaris_Prime\"\n}\n";
            string existingSettings = SettingsBlock.Replace("\t\t\"fx\":{", "\t\t\"illustrations\":{\r\n\t\t\t\"PLSP_perun\":\"graphics/illustrations/PLSP_perun.png\"\r\n\t\t},\r\n\t\t\"fx\":{");
            string gameKeep = MakeMod(root, "Polaris_Prime", modInfo, existingSettings, true, null);
            SpriteMappingCompatResult keep = PolarisCompatFixer.Apply(gameKeep, null);
            Check(keep.Changed && keep.AddedKeys.Count == 4 && keep.ExistingKeys.Count == 1, "plsp-existing-key-skipped");
            string keepText = ReadSettings(gameKeep, "Polaris_Prime");
            Check(keepText.IndexOf("\"PLSP_perun\":\"graphics/illustrations/PLSP_perun.png\"", StringComparison.Ordinal) >= 0, "plsp-existing-map-unchanged");

            string gameMissing = MakeMod(root, "Polaris_Prime", modInfo, SettingsBlock, true, "PLSP_veles");
            SpriteMappingCompatResult missing = PolarisCompatFixer.Apply(gameMissing, null);
            Check(missing.Changed && missing.AddedKeys.Count == 4 && missing.MissingAssets.Count == 1, "plsp-missing-asset-partial");
            Check(missing.MissingAssets[0] == "graphics/illustrations/PLSP_veles.png" && missing.Message.IndexOf("缺少源贴图", StringComparison.Ordinal) >= 0, "plsp-missing-asset-message");
            string missDir = Path.Combine(gameMissing, "mods", "Polaris_Prime");
            SpriteMappingCompatResult missing2 = PolarisCompatFixer.Apply(gameMissing, null);
            Check(!missing2.Changed && missing2.AddedKeys.Count == 0 && missing2.MissingAssets.Count == 1 && CountBackups(missDir) == 1, "plsp-missing-asset-idempotent");

            string gameAllMissing = MakeMod(root, "Polaris_Prime", modInfo, SettingsBlock, true, null);
            string allDir = Path.Combine(gameAllMissing, "mods", "Polaris_Prime");
            foreach (string key in Keys) File.Delete(Path.Combine(allDir, "graphics", "illustrations", key + ".png"));
            byte[] beforeAll = File.ReadAllBytes(Path.Combine(allDir, "data", "config", "settings.json"));
            SpriteMappingCompatResult allMissing = PolarisCompatFixer.Apply(gameAllMissing, null);
            byte[] afterAll = File.ReadAllBytes(Path.Combine(allDir, "data", "config", "settings.json"));
            Check(!allMissing.Changed && allMissing.MissingAssets.Count == 5 && CountBackups(allDir) == 0 && beforeAll.Length == afterAll.Length && allMissing.Message.IndexOf("缺少源贴图", StringComparison.Ordinal) >= 0, "plsp-all-assets-missing-no-section-created");
        }

        private static void TestMalformedAndComments(string root)
        {
            string modInfo = "{\n\t\"id\":\"Polaris_Prime\"\n}\n";
            string nonObject = SettingsBlock.Replace("\t\t\"fx\":{", "\t\t\"illustrations\":\"graphics/illustrations/\",\r\n\t\t\"fx\":{");
            string gameNon = MakeMod(root, "Polaris_Prime", modInfo, nonObject, true, null);
            string nonPath = Path.Combine(gameNon, "mods", "Polaris_Prime", "data", "config", "settings.json");
            byte[] nonBefore = File.ReadAllBytes(nonPath);
            SpriteMappingCompatResult nonResult = PolarisCompatFixer.Apply(gameNon, null);
            byte[] nonAfter = File.ReadAllBytes(nonPath);
            Check(!nonResult.Changed && !string.IsNullOrEmpty(nonResult.Error) && nonBefore.Length == nonAfter.Length && CountBackups(Path.Combine(gameNon, "mods", "Polaris_Prime")) == 0, "plsp-non-object-section-fails-closed");

            string tailComment = SettingsBlock.Replace("\r\n\t},\r\n}", "\r\n\t\t# trailing\r\n\t},\r\n}");
            string gameTail = MakeMod(root, "Polaris_Prime", modInfo, tailComment, true, null);
            string tailPath = Path.Combine(gameTail, "mods", "Polaris_Prime", "data", "config", "settings.json");
            byte[] tailBefore = File.ReadAllBytes(tailPath);
            SpriteMappingCompatResult tailResult = PolarisCompatFixer.Apply(gameTail, null);
            byte[] tailAfter = File.ReadAllBytes(tailPath);
            Check(!tailResult.Changed && !string.IsNullOrEmpty(tailResult.Error) && tailBefore.Length == tailAfter.Length && CountBackups(Path.Combine(gameTail, "mods", "Polaris_Prime")) == 0, "plsp-tail-comment-fails-closed");

            string existingTail = existingIllustrationWithTail();
            string gameEx = MakeMod(root, "Polaris_Prime", modInfo, existingTail, true, null);
            string exPath = Path.Combine(gameEx, "mods", "Polaris_Prime", "data", "config", "settings.json");
            byte[] exBefore = File.ReadAllBytes(exPath);
            SpriteMappingCompatResult exResult = PolarisCompatFixer.Apply(gameEx, null);
            byte[] exAfter = File.ReadAllBytes(exPath);
            Check(!exResult.Changed && !string.IsNullOrEmpty(exResult.Error) && exBefore.Length == exAfter.Length && CountBackups(Path.Combine(gameEx, "mods", "Polaris_Prime")) == 0, "plsp-existing-section-tail-comment-fails-closed");
        }

        private static string existingIllustrationWithTail()
        {
            return "{\r\n\t\"graphics\":{\r\n\t\t\"illustrations\":{\r\n\t\t\t\"PLSP_perun\":\"graphics/illustrations/PLSP_perun.png\"\r\n\t\t\t# trailing\r\n\t\t}\r\n\t}\r\n}\r\n";
        }

        private static void TestModIdentification(string root)
        {
            string validInfo = "{\n\t\"id\":\"Polaris_Prime\"\n}\n";
            string gameF1 = MakeMod(root, "AAOtherMod", "{\n\t\"id\":\"othermod\",\n\t# \"id\":\"Polaris_Prime\",\n}\n", SettingsBlock, true, null);
            string f1Path = Path.Combine(gameF1, "mods", "AAOtherMod", "data", "config", "settings.json");
            byte[] f1Before = File.ReadAllBytes(f1Path);
            SpriteMappingCompatResult f1 = PolarisCompatFixer.Apply(gameF1, null);
            Check(!f1.Changed && f1.ModDir == null && f1Before.Length == File.ReadAllBytes(f1Path).Length && CountBackups(Path.Combine(gameF1, "mods", "AAOtherMod")) == 0, "plsp-f1-commented-id-not-matched");

            string gameF2 = MakeMod(root, "Polaris_Prime", "{\n\t\"id\":\"othermod\"\n}\n", SettingsBlock, true, null);
            string f2Path = Path.Combine(gameF2, "mods", "Polaris_Prime", "data", "config", "settings.json");
            byte[] f2Before = File.ReadAllBytes(f2Path);
            SpriteMappingCompatResult f2 = PolarisCompatFixer.Apply(gameF2, null);
            Check(!f2.Changed && f2.ModDir == null && f2Before.Length == File.ReadAllBytes(f2Path).Length && CountBackups(Path.Combine(gameF2, "mods", "Polaris_Prime")) == 0, "plsp-f2-folder-name-not-enough");

            string gameF3 = MakeMod(root, "Polaris_Prime", "{\n\t\"name\":\"no-id-mod\"\n}\n", SettingsBlock, true, null);
            SpriteMappingCompatResult f3 = PolarisCompatFixer.Apply(gameF3, null);
            Check(f3.Changed && f3.AddedKeys.Count == 5 && f3.ModDir != null, "plsp-f3-folder-fallback-without-id");

            string gameNoSettings = MakeMod(root, "Polaris_Prime", validInfo, "", false, null);
            SpriteMappingCompatResult noSettings = PolarisCompatFixer.Apply(gameNoSettings, null);
            Check(!noSettings.Changed && noSettings.Message.IndexOf("settings.json", StringComparison.Ordinal) >= 0, "plsp-no-settings-skip");

            string gameOther = Path.Combine(root, "game-other-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(Path.Combine(gameOther, "mods", "othermod"));
            File.WriteAllText(Path.Combine(gameOther, "mods", "othermod", "mod_info.json"), "{\"id\":\"othermod\"}", new UTF8Encoding(false));
            SpriteMappingCompatResult other = PolarisCompatFixer.Apply(gameOther, null);
            Check(!other.Changed && other.ModDir == null && !string.IsNullOrEmpty(other.Message), "plsp-no-mod-noop");
            SpriteMappingCompatResult noRoot = PolarisCompatFixer.Apply(Path.Combine(root, "no-such-root"), null);
            Check(!noRoot.Changed && noRoot.ModDir == null && noRoot.Error == null, "plsp-missing-root-noop");
        }

        private static void TestCrossModIsolation(string root)
        {
            string game = Path.Combine(root, "game-both-" + Guid.NewGuid().ToString("N"));
            string plsp = Path.Combine(game, "mods", "Polaris_Prime");
            string sgb = Path.Combine(game, "mods", "XXVIIBattleGroup");
            Directory.CreateDirectory(Path.Combine(plsp, "data", "config"));
            Directory.CreateDirectory(Path.Combine(sgb, "data", "config"));
            File.WriteAllText(Path.Combine(plsp, "mod_info.json"), "{\n\t\"id\":\"Polaris_Prime\"\n}\n", new UTF8Encoding(false));
            File.WriteAllText(Path.Combine(sgb, "mod_info.json"), "{\n\t\"id\":\"SGB\"\n}\n", new UTF8Encoding(false));
            File.WriteAllText(Path.Combine(plsp, "data", "config", "settings.json"), SettingsBlock, new UTF8Encoding(true));
            File.WriteAllText(Path.Combine(sgb, "data", "config", "settings.json"), SgbSettingsBlock, new UTF8Encoding(true));
            foreach (string key in Keys) WriteBytes(Path.Combine(plsp, "graphics", "illustrations", key + ".png"), Encoding.UTF8.GetBytes("PNG"));
            foreach (string key in new string[] { "SGB_Ostuon", "SGB_Ostuon_Cloud", "SGB_Ougest", "SGB_Ougest_v2" }) WriteBytes(Path.Combine(sgb, "graphics", "planets", key + ".png"), Encoding.UTF8.GetBytes("PNG"));
            byte[] sgbBefore = File.ReadAllBytes(Path.Combine(sgb, "data", "config", "settings.json"));
            SpriteMappingCompatResult plspResult = PolarisCompatFixer.Apply(game, null);
            byte[] sgbAfter = File.ReadAllBytes(Path.Combine(sgb, "data", "config", "settings.json"));
            bool same = sgbBefore.Length == sgbAfter.Length;
            for (int i = 0; same && i < sgbBefore.Length; i++) if (sgbBefore[i] != sgbAfter[i]) same = false;
            Check(plspResult.Changed && plspResult.AddedKeys.Count == 5 && same, "plsp-does-not-touch-sgb");
            SpriteMappingCompatResult sgbResult = SgbCompatFixer.Apply(game, null);
            Check(sgbResult.Changed && sgbResult.AddedKeys.Count == 4 && ReadSettings(game, "Polaris_Prime").IndexOf("\"PLSP_belobog\"", StringComparison.Ordinal) >= 0, "sgb-does-not-break-plsp");
        }

        private static void Main()
        {
            string root = Path.Combine(Path.GetTempPath(), "gk-plsp-test-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(root);
            try
            {
                TestCreateSection(root);
                TestExistingAndMissing(root);
                TestMalformedAndComments(root);
                TestModIdentification(root);
                TestCrossModIsolation(root);
            }
            catch (Exception error)
            {
                failed++;
                Console.WriteLine("FAIL plsp-exception " + error);
            }
            finally
            {
                try { Directory.Delete(root, true); } catch (Exception) { }
            }
            Console.WriteLine("POLARIS_COMPAT_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
