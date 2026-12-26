using System;
using System.IO;
using GalaxyKernelCore;

namespace GalaxyKernelCore.Tests
{
    internal static class RollbackReportTests
    {
        private static int passed;
        private static int failed;
        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static FeatureStateItem Find(RuntimeReport report, string name)
        {
            foreach (FeatureStateItem item in report.Features) if (item.Name == name) return item;
            return null;
        }

        private static void Main()
        {
            string root = Path.Combine(Path.GetTempPath(), "gk-rollback-report-" + Guid.NewGuid().ToString("N"));
            try
            {
                string game = Path.Combine(root, "game");
                string pkg = Path.Combine(root, "pkg");
                string core = Path.Combine(game, "starsector-core");
                string mod = Path.Combine(game, "mods", "galaxy-kernel");
                Directory.CreateDirectory(core);
                Directory.CreateDirectory(Path.Combine(mod, "agent"));
                Directory.CreateDirectory(Path.Combine(mod, "config"));
                Directory.CreateDirectory(pkg);
                File.WriteAllText(Path.Combine(core, "starfarer_obf.jar"), "core");
                File.WriteAllText(Path.Combine(core, "starfarer_obf.jar.galaxy-kernel.state"), "state");
                File.WriteAllText(Path.Combine(mod, "agent", "galaxy-kernel-agent.jar"), "agent");
                File.WriteAllText(Path.Combine(game, "mods", "enabled_mods.json"), "{\"enabledMods\":[\"galaxy_kernel\"]}");
                string cfg = string.Join("\n", new string[] {
                    "profile=all", "frameBatch=true", "genirBatch=true", "marketCommodityParallel=true",
                    "batchCommodityParallel=true", "aggressiveCampaignParallel=true", "aggressiveMarketParallel=true",
                    "aggressiveManagerParallel=true", "aggressiveEntityParallel=true", "aggressiveScriptParallel=true",
                    "mergeMarketPhases=true", "fleetMembership=true", "fleetCounts=true", "fleetStrength=true",
                    "fleetHullMod=true", "patch.wave4-ai-parallel-loop=true", "patch.listener-range-fastpath.enabled=true",
                    "feature.marketSkipGate=true", "feature.memoryAdvanceFastPath=true", "starSystemSchedule=true",
                    "marketEventCache=true", "collisionGridBvh=true", "wave4BvhCertified=true", "fastMathHypot=true",
                    "fastMathNormalizeAngle=true", "fastXmlReader=true", "fastXmlWriter=true", "collisionImpulseClamp=true",
                    "objectRepositoryBatch=true", "layeredRendererIndex=true", "combatMembership=true", "frameClock=true",
                    "contrailScratch=true", "factionRelationCache=true", "baseLocationFastAdvance=true", "fleetViewBatch=true"
                });
                File.WriteAllText(Path.Combine(mod, "config", "galaxy-kernel.properties"), cfg);
                string logPath = Path.Combine(core, "aggressive-errors.log");
                File.WriteAllText(logPath, "2026-12-26T03:16:00Z FALLBACK phase=FLEET source=legacy\n2026-12-26T03:17:00Z FALLBACK phase=MARKET source=legacy\n");
                PathOptions paths = new PathOptions();
                paths.GameRoot = game; paths.PackageRoot = pkg;
                RuntimeReport legacy = RuntimeReportService.Build(paths);
                Check(legacy.Rollbacks.Count == 0, "legacy log without session header is not current rollback");
                Check(Find(legacy, "舰队缓存") != null && Find(legacy, "舰队缓存").State == "正常", "fleet cache normal after legacy log");
                Check(Find(legacy, "市场商品并行").State == "正常" && Find(legacy, "跨市场批次并行").State == "正常", "market features normal after legacy log");
                Check(Find(legacy, "脚本并行（实验）").State == "正常" && Find(legacy, "合并市场阶段").State == "正常", "script and merge defaults enabled");
                Check(Find(legacy, "战役快路径补丁").State == "正常", "native campaign fastpath reported normal");
                FeatureStateItem retired = Find(legacy, "精灵/火焰合批（CT 0.9.5 已退役）");
                Check(retired != null && retired.State == "已退役", "retired sprite batch is marked retired");
                Check(!legacy.Disabled.Contains("精灵/火焰合批（CT 0.9.5 已退役）：未启用"), "retired item not counted as disabled");
                Check(!legacy.Todos.Exists(delegate(string t) { return t.Contains("查看激进并行回退日志") || t.Contains("开启激进并行"); }), "no stale rollback or aggressive todo");
                File.WriteAllText(logPath, "# RUN run-a 1000\n2026-12-26T08:00:00Z FALLBACK phase=MARKET source=market\n");
                RuntimeReport current = RuntimeReportService.Build(paths);
                Check(current.Rollbacks.Count == 1, "current session fallback is reported");
                Check(Find(current, "市场商品并行").State == "回退" && Find(current, "跨市场批次并行").State == "回退", "current market rollback marks market features");
                Check(current.Todos.Exists(delegate(string t) { return t.Contains("查看激进并行回退日志（1 条）"); }), "current rollback todo");
                File.WriteAllText(logPath, "# RUN run-a 1000\n2026-12-26T08:00:00Z FALLBACK phase=MARKET source=market\n# RUN run-b 2000\n");
                RuntimeReport nextRun = RuntimeReportService.Build(paths);
                Check(nextRun.Rollbacks.Count == 0, "previous run fallback cleared by new RUN header");
            }
            finally { try { Directory.Delete(root, true); } catch { } }
            Console.WriteLine("ROLLBACK_REPORT_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
