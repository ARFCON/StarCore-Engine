using System;
using System.Collections.Generic;
using System.IO;
using GalaxyKernelShared;

namespace GalaxyKernelCore.Tests
{
    internal static class RenderBackendStateFileTests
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
            string root = Path.Combine(Path.GetTempPath(), "gk-render-backend-" + Guid.NewGuid().ToString("N"));
            try
            {
                string game = Path.Combine(root, "game");
                Directory.CreateDirectory(Path.Combine(game, "starsector-core"));
                Check(RenderBackendStateFile.Read(game) == null, "missing render-backend reads null");
                RenderBackendStateFile.Update(game, "gl", "applied", "vanilla");
                RenderBackendStateFile created = RenderBackendStateFile.Read(game);
                Check(created != null && created.Backend == "gl" && created.Status == "applied" && created.Reason == "vanilla", "update creates render-backend state");
                Check(!created.ShouldLaunchVulkan, "gl state does not launch Vulkan");
                Check(!string.IsNullOrEmpty(created.Updated), "update writes updated timestamp");

                string path = RenderBackendStateFile.PathFor(game);
                string[] dLines = new string[] {
                    "mode=vulkan",
                    "backend=vulkan",
                    "status=restart-required",
                    "reason=restart-to-zink",
                    "updated=2026-12-26T08:31:17.1000034Z",
                    "glVendor=",
                    "glRenderer=",
                    "glVersion=",
                    "zinkDir=D:\\y\\E\\D\\starcore-data\\vulkan\\zink",
                    "targetDir=D:\\y\\E\\D\\starsector-core",
                    "customKey=keep-me"
                };
                File.WriteAllLines(path, dLines);
                RenderBackendStateFile pending = RenderBackendStateFile.Read(game);
                Check(pending != null && pending.Mode == "vulkan" && pending.Backend == "vulkan" && pending.Status == "restart-required" && pending.Reason == "restart-to-zink", "reads D pending Vulkan state");
                Check(pending.ShouldLaunchVulkan, "vulkan restart-required launches Vulkan");
                Check(pending.GlVendor == "" && pending.GlRenderer == "" && pending.GlVersion == "", "reads empty GL fields");

                RenderBackendStateFile.Update(game, "gl", "fallback", "zink-stage-failed");
                string[] fallbackLines = File.ReadAllLines(path);
                RenderBackendStateFile fallback = RenderBackendStateFile.Read(game);
                Check(fallback.Mode == "vulkan", "fallback update preserves mode=vulkan");
                Check(fallback.Backend == "gl" && fallback.Status == "fallback" && fallback.Reason == "zink-stage-failed", "fallback update writes backend/status/reason");
                Check(!fallback.ShouldLaunchVulkan, "fallback state does not relaunch Vulkan");
                Check(ContainsLine(fallbackLines, "mode=vulkan") && ContainsLine(fallbackLines, "customKey=keep-me"), "fallback update preserves unknown and mode lines");
                Check(ContainsLine(fallbackLines, "zinkDir=" + "D:\\y\\E\\D\\starcore-data\\vulkan\\zink"), "fallback update preserves zinkDir");
                Check(!ContainsPrefix(fallbackLines, "backend=gl") || CountPrefix(fallbackLines, "backend=") == 1, "fallback update has single backend line");
                Check(CountPrefix(fallbackLines, "updated=") == 1, "fallback update has single updated line");

                RenderBackendStateFile.Update(game, "vulkan", "fallback", "zink-exit-1");
                RenderBackendStateFile fallbackVulkan = RenderBackendStateFile.Read(game);
                Check(!fallbackVulkan.ShouldLaunchVulkan, "backend=vulkan with fallback status does not launch");
                RenderBackendStateFile.Update(game, "vulkan", "restart-required", "restart-to-zink");
                RenderBackendStateFile relaunched = RenderBackendStateFile.Read(game);
                Check(relaunched.ShouldLaunchVulkan, "backend=vulkan with restart-required launches");
                Check(relaunched.Mode == "vulkan", "relaunch preserves mode");

                RenderBackendStateFile empty = RenderBackendStateFile.Parse(null);
                Check(empty != null && empty.Mode == "" && empty.Backend == "" && !empty.ShouldLaunchVulkan, "parse null safe");
                List<string> lines = new List<string>();
                lines.Add("mode=vulkan");
                lines.Add("# comment");
                lines.Add("backend=gl");
                lines.Add("status=applied");
                lines.Add("reason=old");
                lines.Add("updated=old");
                lines.Add("extra=1");
                List<string> updatedLines = RenderBackendStateFile.UpdateLines(lines, "vulkan", "restart-required", "restart-to-zink", "new");
                Check(updatedLines.Count == 7 && updatedLines.Contains("# comment") && updatedLines.Contains("extra=1"), "update lines preserves comments/unknown without extras");
                Check(updatedLines[0] == "mode=vulkan" && updatedLines[2] == "backend=vulkan" && updatedLines[3] == "status=restart-required" && updatedLines[4] == "reason=restart-to-zink" && updatedLines[5] == "updated=new", "update lines replaces keys in place");
                List<string> appended = RenderBackendStateFile.UpdateLines(new List<string>(new string[] { "mode=vanilla" }), "gl", "fallback", "x", "now");
                Check(appended.Count == 5 && appended.Contains("backend=gl") && appended.Contains("status=fallback") && appended.Contains("reason=x") && appended.Contains("updated=now"), "update lines appends missing keys");
                Check(RenderBackendStateFile.PathFor(game).EndsWith(Path.Combine("starsector-core", "render-backend"), StringComparison.OrdinalIgnoreCase), "state path is starsector-core/render-backend");
            }
            finally { try { Directory.Delete(root, true); } catch { } }
            Console.WriteLine("RENDER_BACKEND_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }

        private static bool ContainsLine(string[] lines, string expected)
        {
            foreach (string line in lines) { if (line == expected) return true; }
            return false;
        }

        private static bool ContainsPrefix(string[] lines, string prefix)
        {
            return CountPrefix(lines, prefix) > 0;
        }

        private static int CountPrefix(string[] lines, string prefix)
        {
            int count = 0;
            foreach (string line in lines) { if (line.StartsWith(prefix, StringComparison.Ordinal)) count++; }
            return count;
        }
    }
}
