using System;
using System.IO;
using System.IO.Compression;
using GalaxyKernelCore;

namespace GalaxyKernelCore.Tests
{
    internal static class ComponentImportTests
    {
        private static int passed;
        private static int failed;
        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static void Main()
        {
            string temp = Path.Combine(Path.GetTempPath(), "gk-component-import-" + Guid.NewGuid().ToString("N"));
            try
            {
                string game = Path.Combine(temp, "game");
                Directory.CreateDirectory(Path.Combine(game, "starsector-core"));
                File.WriteAllText(Path.Combine(game, "starsector-core", "starfarer_obf.jar"), "core");
                Directory.CreateDirectory(Path.Combine(game, "mods"));
                File.WriteAllText(Path.Combine(game, "mods", "enabled_mods.json"), "{\"enabledMods\":[\"galaxy_kernel\"]}");
                PathOptions paths = new PathOptions(); paths.GameRoot = game; paths.PackageRoot = Path.Combine(temp, "pkg");
                string frZip = BuildZip(temp, "fr-local.zip", new string[] { "fr/fr.jar", "fr/fr.version.txt", "fr/fr.exe" }, "local-fr");
                string message;
                Check(ComponentManager.ImportLocalZip(paths, "fr", frZip, out message), "FR local zip import succeeds: " + message);
                Check(File.Exists(Path.Combine(game, "starsector-core", "fr.jar")) && message.IndexOf("FR", StringComparison.Ordinal) >= 0, "FR files installed and message names FR");
                Check(File.Exists(frZip), "local zip kept after import");
                string hnZip = BuildZip(temp, "hypernova-local.zip", new string[] { "hypernova_infinite_engine/mod_info.json", "hypernova_infinite_engine/jars/hypernova.agent.jar", "hypernova_infinite_engine/data/config/settings.json" }, "hypernova_infinite_engine new-default");
                string userConfig = Path.Combine(game, "mods", "hypernova_infinite_engine", "data", "config", "settings.json");
                Directory.CreateDirectory(Path.GetDirectoryName(userConfig));
                File.WriteAllText(userConfig, "USER-CONFIG");
                Check(ComponentManager.ImportLocalZip(paths, "hypernova", hnZip, out message), "Hypernova local zip import succeeds: " + message);
                Check(File.Exists(Path.Combine(game, "mods", "hypernova_infinite_engine", "jars", "hypernova.agent.jar")) && File.ReadAllText(userConfig) == "USER-CONFIG", "Hypernova installed and user config preserved");
                string vramZip = BuildZip(temp, "vram-local.zip", new string[] { "VramOptimizer/bin/DDSCreator.exe", "VramOptimizer/mod_info.json", "VramOptimizer/data/config/settings.json" }, "vram");
                Check(ComponentManager.ImportLocalZip(paths, "vram", vramZip, out message), "VramOptimizer local zip import succeeds: " + message);
                string marker = Path.Combine(game, "mods", "VramOptimizer", "galaxy-kernel-component-version.txt");
                Check(File.Exists(marker) && File.ReadAllText(marker).StartsWith("local-vram-local", StringComparison.Ordinal), "VramOptimizer marker records local import tag: " + (File.Exists(marker) ? File.ReadAllText(marker) : "missing"));
                string enabled = File.ReadAllText(Path.Combine(game, "mods", "enabled_mods.json"));
                Check(enabled.IndexOf("hypernova_infinite_engine", StringComparison.Ordinal) >= 0 && enabled.IndexOf("VramOptimizer", StringComparison.Ordinal) >= 0, "imported components enabled in enabled_mods.json");
                string badZip = Path.Combine(temp, "bad.zip"); File.WriteAllBytes(badZip, new byte[] { 1, 2, 3, 4 });
                Check(!ComponentManager.ImportLocalZip(paths, "fr", badZip, out message) && message.IndexOf("不是有效的 zip", StringComparison.Ordinal) >= 0, "invalid local zip rejected");
                Check(!ComponentManager.ImportLocalZip(paths, "fr", Path.Combine(temp, "missing.zip"), out message) && message.IndexOf("找不到本地压缩包", StringComparison.Ordinal) >= 0, "missing local zip rejected");
                string valid = BuildZip(temp, "unknown-local.zip", new string[] { "x/file.txt" }, "x");
                Check(!ComponentManager.ImportLocalZip(paths, "unknown", valid, out message) && message.IndexOf("未知组件类型", StringComparison.Ordinal) >= 0, "unknown component id rejected");
            }
            catch (Exception ex) { failed++; Console.WriteLine("IMPORT_TEST_ERROR " + ex.GetType().FullName + ": " + ex.Message); }
            finally { try { Directory.Delete(temp, true); } catch { } }
            Console.WriteLine("COMPONENT_IMPORT_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }

        private static string BuildZip(string dir, string name, string[] entries, string content)
        {
            string path = Path.Combine(dir, name);
            using (FileStream stream = new FileStream(path, FileMode.Create, FileAccess.Write))
            using (ZipArchive archive = new ZipArchive(stream, ZipArchiveMode.Create))
            {
                for (int i = 0; i < entries.Length; i++)
                {
                    ZipArchiveEntry entry = archive.CreateEntry(entries[i]);
                    using (StreamWriter writer = new StreamWriter(entry.Open())) writer.Write(content);
                }
            }
            return path;
        }
    }
}