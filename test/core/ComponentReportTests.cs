using System;
using System.IO;
using GalaxyKernelCore;

namespace GalaxyKernelCore.Tests
{
    internal static class ComponentReportTests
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
            string root = Path.Combine(Path.GetTempPath(), "gk-component-report-" + Guid.NewGuid().ToString("N"));
            try
            {
                string game = Path.Combine(root, "game");
                string pkg = Path.Combine(root, "pkg");
                string core = Path.Combine(game, "starsector-core");
                Directory.CreateDirectory(core);
                Directory.CreateDirectory(Path.Combine(game, "mods", "galaxy-kernel", "agent"));
                Directory.CreateDirectory(pkg);
                File.WriteAllText(Path.Combine(core, "starfarer_obf.jar"), "core");
                File.WriteAllText(Path.Combine(core, "fr.jar"), "fr");
                File.WriteAllText(Path.Combine(core, "fr.version.txt"), "1.0.10");
                File.WriteAllText(Path.Combine(game, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"), "agent");
                string hnDir = Path.Combine(game, "mods", "hypernova_infinite_engine");
                Directory.CreateDirectory(Path.Combine(hnDir, "jars"));
                File.WriteAllText(Path.Combine(hnDir, "mod_info.json"), "{\"major\":1,\"minor\":9,\"patch\":11}");
                File.WriteAllText(Path.Combine(hnDir, "jars", "hypernova.agent.jar"), "agent");
                string vramDir = Path.Combine(game, "mods", "VramOptimizer", "bin");
                Directory.CreateDirectory(vramDir);
                File.WriteAllText(Path.Combine(vramDir, "DDSCreator.exe"), "tool");
                File.WriteAllText(Path.Combine(game, "mods", "enabled_mods.json"), "{\"enabledMods\":[\"galaxy_kernel\",\"hypernova_infinite_engine\",\"VramOptimizer\"]}");
                PathOptions paths = new PathOptions();
                paths.GameRoot = game; paths.PackageRoot = pkg;
                RuntimeReport report = RuntimeReportService.Build(paths);
                Check(report.Modules != null && report.Modules.Count == 4, "four self-dev modules");
                if (report.Modules != null && report.Modules.Count == 4)
                {
                    Check(report.Modules[0].Name == "星核自研优化" && report.Modules[1].Name == "星核渲染" && report.Modules[2].Name == "星核资产" && report.Modules[3].Name == "星核战斗", "module names cover self-dev domains");
                }
                Check(!string.IsNullOrEmpty(report.ModuleSummary) && report.ModuleSummary.Contains("自研 4 项"), "module summary");
                Check(report.Components != null && report.Components.Count == 4, "four reported components (FR/Hypernova/Java/VramOptimizer)");
                if (report.Components != null && report.Components.Count == 4)
                {
                    Check(report.Components[0].Name == "FR" && report.Components[0].State == "已安装", "FR installed state");
                    Check(report.Components[1].Name == "Hypernova" && report.Components[1].State == "已安装", "Hypernova installed state");
                    Check(report.Components[2].Name == "Java 运行时", "Java runtime reported");
                    Check(report.Components[3].Name == "VramOptimizer" && report.Components[3].State == "已安装", "VramOptimizer installed state");
                }
                Check(report.ComponentSummary == "组件齐全且已启用", "component summary complete: " + report.ComponentSummary);
                Check(report.Todos != null && !report.Todos.Exists(delegate(string t) { return t.StartsWith("可选组件", StringComparison.Ordinal); }), "no missing-component todo when installed");
            }
            finally { try { Directory.Delete(root, true); } catch { } }
            Console.WriteLine("COMPONENT_REPORT_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}