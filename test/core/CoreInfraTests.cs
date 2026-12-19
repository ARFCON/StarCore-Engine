using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Tests
{
    internal static class CoreInfraTests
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
            Dictionary<string, object> model = new Dictionary<string, object>();
            model["name"] = "星核引擎";
            model["count"] = 3;
            string json = Json.Serialize(model);
            Dictionary<string, object> back = Json.Deserialize<Dictionary<string, object>>(json);
            Check(back != null && (string)back["name"] == "星核引擎", "json roundtrip unicode");
            Check((int)back["count"] == 3, "json roundtrip number");

            string tempRoot = Path.Combine(Path.GetTempPath(), "gk-core-test-" + Guid.NewGuid().ToString("N"));
            string gameRoot = Path.Combine(tempRoot, "game");
            Directory.CreateDirectory(gameRoot);
            string file = Path.Combine(gameRoot, "settings.txt");
            File.WriteAllText(file, "old");
            FileTransaction.WriteAllTextAtomic(file, "new");
            Check(File.ReadAllText(file) == "new", "atomic write");

            BackupStore backup = new BackupStore(gameRoot, "test");
            backup.SaveFile(file, "settings.txt");
            backup.Commit();
            File.WriteAllText(file, "changed");
            backup.Restore();
            Check(File.ReadAllText(file) == "new", "backup restore");
            Check(File.Exists(Path.Combine(backup.DirectoryPath, "manifest.json")), "manifest exists");

            JobLog log = new JobLog();
            int events = 0;
            log.EntryAdded += delegate { events++; };
            log.Info("hello");
            log.Error("oops");
            Check(events == 2 && log.Snapshot().Length == 2, "job log");

            try { Directory.Delete(tempRoot, true); } catch { }
            Console.WriteLine("CORE_INFRA_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
