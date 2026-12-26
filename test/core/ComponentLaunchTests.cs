using System;
using System.IO;
using GalaxyKernelShared;

namespace GalaxyKernelCore.Tests
{
    internal static class ComponentLaunchTests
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
            string root = Path.Combine(Path.GetTempPath(), "gk-component-launch-" + Guid.NewGuid().ToString("N"));
            try
            {
                string game = Path.Combine(root, "game");
                string core = Path.Combine(game, "starsector-core");
                string pkg = Path.Combine(root, "pkg");
                Directory.CreateDirectory(core);
                Directory.CreateDirectory(pkg);
                File.WriteAllText(Path.Combine(core, "starfarer_obf.jar"), "core");
                File.WriteAllText(Path.Combine(core, "fr.jar"), "fr");
                File.WriteAllText(Path.Combine(core, "fr-resource-cache-agent.jar"), "legacy-frc");
                string gkAgent = Path.Combine(game, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
                Directory.CreateDirectory(Path.GetDirectoryName(gkAgent));
                File.WriteAllText(gkAgent, "agent");
                string hnAgent = Path.Combine(game, "mods", "hypernova_infinite_engine", "jars", "hypernova.agent.jar");
                Directory.CreateDirectory(Path.GetDirectoryName(hnAgent));
                File.WriteAllText(hnAgent, "hypernova");
                string liveConfig = Path.Combine(game, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties");
                Directory.CreateDirectory(Path.GetDirectoryName(liveConfig));
                File.WriteAllText(liveConfig, "battle.renderMode=a\n");
                GameLaunchPlan plan = GameLaunchSpec.Build(game, pkg, "java.exe", "test", 17, "17.0.10", "topology", true);
                Check(string.IsNullOrEmpty(plan.Error), "launch plan built");
                Check(plan.Agents.Count == 3 && plan.Agents[0] == "galaxy-kernel-agent.jar" && plan.Agents[1] == "hypernova.agent.jar" && plan.Agents[2] == "fr.jar", "agents order galaxy-kernel,hypernova,fr");
                string joined = GameLaunchSpec.JoinArgs(plan);
                Check(plan.Classpath.Contains("starfarer_obf.jar") && plan.Classpath.StartsWith("fr.jar;", StringComparison.Ordinal), "fr.jar first on classpath for VOpt FR detection");
                Check(joined.Contains("-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties"), "galaxy-kernel agent token");
                Check(joined.Contains("-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar"), "hypernova agent token");
                Check(joined.Contains("-javaagent:fr.jar"), "fr agent token");
                Check(joined.Contains("-Dstarsector.galaxy.frPresent=true"), "frPresent property with fr agent");
                Check(joined.IndexOf("fr-resource-cache-agent", StringComparison.OrdinalIgnoreCase) < 0, "args exclude fr resource cache agent");
                Check(joined.Contains("-Dhypernova.frameProbe=false"), "safe mode disables hypernova probe");
                string configArg = "-Dstarsector.galaxy.config=" + Path.GetFullPath(liveConfig);
                Check(plan.Args.Contains(configArg), "live galaxy-kernel config passed as absolute -D property");
                Check(plan.Args.IndexOf(configArg) >= 0 && plan.Args.IndexOf(configArg) < plan.Args.IndexOf("-Dstarsector.galaxy.hotspotProbe=false"), "live config precedes safe mode overrides");
                Check(joined.Contains("-Dstarsector.galaxy.genirBatch=false") && joined.Contains("-Dstarsector.galaxy.hotspotProbe=false"), "safe mode keeps core optimization toggles");
                Check(GameLaunchSpec.FrPresentProperty == "-Dstarsector.galaxy.frPresent=true", "frPresent constant contract");
                File.Delete(Path.Combine(core, "fr.jar"));
                GameLaunchPlan noFr = GameLaunchSpec.Build(game, pkg, "java.exe", "test", 17, "17.0.10", "topology", false);
                string noFrJoined = GameLaunchSpec.JoinArgs(noFr);
                Check(noFr.Agents.Count == 2 && noFr.Agents[0] == "galaxy-kernel-agent.jar" && noFr.Agents[1] == "hypernova.agent.jar", "missing fr.jar skips fr agent");
                Check(!noFr.Classpath.Contains("fr.jar"), "missing fr.jar skips fr classpath entry");
                Check(!noFrJoined.Contains("-Dstarsector.galaxy.frPresent=true") && !noFrJoined.Contains("-javaagent:fr.jar"), "missing fr.jar skips frPresent property");
                File.Delete(hnAgent);
                GameLaunchPlan gkOnly = GameLaunchSpec.Build(game, pkg, "java.exe", "test", 17, "17.0.10", "topology", false);
                Check(gkOnly.Agents.Count == 1 && gkOnly.Agents[0] == "galaxy-kernel-agent.jar" && !GameLaunchSpec.JoinArgs(gkOnly).Contains("hypernova"), "missing hypernova agent skipped");
                File.Delete(liveConfig);
                GameLaunchPlan noConfig = GameLaunchSpec.Build(game, pkg, "java.exe", "test", 17, "17.0.10", "topology", true);
                Check(!GameLaunchSpec.JoinArgs(noConfig).Contains("-Dstarsector.galaxy.config="), "missing live config skips -D property");
            }
            finally { try { Directory.Delete(root, true); } catch { } }
            Console.WriteLine("COMPONENT_LAUNCH_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}