using System;
using System.Collections.Generic;
using System.IO;
using System.Text.RegularExpressions;

namespace GalaxyKernelCore.Baking
{
    /// <summary>
    /// Metadata catalog for the five audited components (FR, Hypernova, Miko, VramOptimizer, JDK 28).
    /// Read-only helpers: no network, no writes, no process launches. Download behavior is executed
    /// later through Infrastructure/TlsBootstrap; this class only projects the audited sources.
    /// </summary>
    public static class ComponentCatalog
    {
        public const string FrId = "fr";
        public const string HypernovaId = "hypernova";
        public const string MikoId = "miko";
        public const string VramOptimizerId = "vram";
        public const string Jdk28Id = "jdk28";
        public const string MikoAgentFile = "Miko_Simple.txt";
        public const string EnabledModsFile = "mods\\enabled_mods.json";
        public const string JavaHomeRelativePath = "jdk-28+13";

        public static readonly string[] Mirrors = new string[]
        {
            "https://gh-proxy.com/",
            "https://gh.moeyy.xyz/",
            "https://ghfast.top/",
            "https://ghproxy.net/"
        };

        private static readonly ComponentSpec[] Specs = BuildSpecs();

        public static ComponentSpec[] All()
        {
            return (ComponentSpec[])Specs.Clone();
        }

        public static ComponentSpec Find(string id)
        {
            if (string.IsNullOrEmpty(id)) return null;
            for (int i = 0; i < Specs.Length; i++)
            {
                if (string.Equals(Specs[i].Id, id, StringComparison.OrdinalIgnoreCase)) return Specs[i];
            }
            return null;
        }

        public static ComponentInstallState ReadInstallState(ComponentSpec spec, string gameRoot)
        {
            if (spec == null) throw new ArgumentNullException("spec");
            ComponentInstallState state = new ComponentInstallState();
            state.Spec = spec;
            if (string.IsNullOrEmpty(gameRoot)) return state;
            state.InstalledVersion = ReadInstalledVersion(spec, gameRoot);
            state.EntryPresent = AllPathsExist(spec.EntryPaths, gameRoot);
            state.AgentsConfigured = AreAgentsConfigured(spec.AgentTokens, gameRoot);
            bool dirs = AllDirectoriesExist(spec.RequiredDirectories, gameRoot);
            state.Ready = state.InstalledVersion != null && state.EntryPresent && state.AgentsConfigured && dirs;
            return state;
        }

        public static string ReadInstalledVersion(ComponentSpec spec, string gameRoot)
        {
            if (spec == null || string.IsNullOrEmpty(gameRoot)) return null;
            switch (spec.VersionSource)
            {
                case VersionSourceKind.MarkerFile:
                    return ReadMarker(gameRoot, spec.VersionMarkerPath);
                case VersionSourceKind.ModInfoJson:
                    return ReadModInfoVersion(gameRoot, spec.ModInfoPath);
                case VersionSourceKind.MarkerWithModInfoFallback:
                    return ReadMarker(gameRoot, spec.VersionMarkerPath) ?? ReadModInfoVersion(gameRoot, spec.ModInfoPath);
                case VersionSourceKind.MarkerOrDirectory:
                    return ReadMarker(gameRoot, spec.VersionMarkerPath) ?? (AnyPathExists(spec.FallbackPaths, gameRoot) ? "已安装" : null);
                case VersionSourceKind.ExecutablePresence:
                    return AllPathsExist(spec.EntryPaths, gameRoot) ? "已安装" : null;
                default:
                    return null;
            }
        }

        public static bool IsNewerVersion(string installed, string latest)
        {
            if (installed == null) return true;
            if (latest == null) return false;
            string[] left = installed.TrimStart('v', 'V').Split('.');
            string[] right = latest.TrimStart('v', 'V').Split('.');
            int first;
            if (left.Length == 0 || !int.TryParse(left[0], out first)) return true;
            int count = Math.Max(left.Length, right.Length);
            for (int index = 0; index < count; index++)
            {
                int a = 0;
                int b = 0;
                if (index < left.Length) int.TryParse(left[index], out a);
                if (index < right.Length) int.TryParse(right[index], out b);
                if (a != b) return a < b;
            }
            return false;
        }

        /// <summary>Preserves ComponentManager.DownloadFast mirror logic: GitHub URLs try mirrors first, then direct.</summary>
        public static string[] BuildDownloadCandidates(string releaseUrl)
        {
            List<string> candidates = new List<string>();
            if (!string.IsNullOrEmpty(releaseUrl) && releaseUrl.IndexOf("github.com", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                for (int i = 0; i < Mirrors.Length; i++) candidates.Add(Mirrors[i] + releaseUrl);
            }
            if (!string.IsNullOrEmpty(releaseUrl)) candidates.Add(releaseUrl);
            return candidates.ToArray();
        }

        public static string[] GetDirectDownloadUrls(ComponentSpec spec)
        {
            if (spec == null || spec.DirectDownloadUrls == null) return new string[0];
            return (string[])spec.DirectDownloadUrls.Clone();
        }

        private static ComponentSpec[] BuildSpecs()
        {
            return new ComponentSpec[]
            {
                CreateFrSpec(),
                CreateHypernovaSpec(),
                CreateMikoSpec(),
                CreateVramSpec(),
                CreateJdk28Spec()
            };
        }

        private static ComponentSpec CreateFrSpec()
        {
            ComponentSpec spec = new ComponentSpec();
            spec.Id = FrId;
            spec.DisplayName = "FR / Fast Rendering（含资源缓存）";
            spec.Description = "fast rendering / 资源缓存 agent；安装 zip 内的 fr.jar 及同目录文件到 starsector-core。";
            spec.Kind = ComponentKind.Renderer;
            spec.GithubRepo = "Halke1986/starsector-render";
            spec.AssetMatch = ".zip";
            spec.VersionSource = VersionSourceKind.MarkerFile;
            spec.VersionMarkerPath = "starsector-core\\fr.version.txt";
            spec.EntryPaths = new string[0];
            spec.RequiredDirectories = new string[0];
            spec.AgentTokens = new string[] { "fr.jar" };
            spec.AgentLines = new string[] { "-javaagent:fr.jar", "-javaagent:fr-resource-cache-agent.jar" };
            spec.InstallDirectory = "starsector-core";
            spec.EntryNote = "入口为 Miko_Simple.txt 的 -javaagent:fr.jar 行；安装器把 fr.jar 所在目录复制到 starsector-core。";
            spec.IsBuiltIn = false;
            spec.SupportsAutomatedBake = true;
            return spec;
        }

        private static ComponentSpec CreateHypernovaSpec()
        {
            ComponentSpec spec = new ComponentSpec();
            spec.Id = HypernovaId;
            spec.DisplayName = "Hypernova Infinite Engine（mod + agent）";
            spec.Description = "运行时纹理预取 mod 及 agent；安装 mods\\hypernova_infinite_engine 并启用 mod。";
            spec.Kind = ComponentKind.Mod;
            spec.GithubRepo = "f25h-233/Hypernova-Infinite-Engine";
            spec.AssetMatch = ".zip";
            spec.VersionSource = VersionSourceKind.ModInfoJson;
            spec.ModInfoPath = "mods\\hypernova_infinite_engine\\mod_info.json";
            spec.EntryPaths = new string[] { "mods\\hypernova_infinite_engine\\jars\\hypernova.agent.jar" };
            spec.AgentTokens = new string[] { "hypernova.agent.jar" };
            spec.AgentLines = new string[] { "-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar" };
            spec.EnabledModId = "hypernova_infinite_engine";
            spec.InstallDirectory = "mods\\hypernova_infinite_engine";
            spec.EntryNote = "入口为 Miko_Simple.txt 的 hypernova.agent.jar 行与 enabled_mods.json 的 mod id；版本来自 mod_info.json。";
            spec.IsBuiltIn = false;
            spec.SupportsAutomatedBake = true;
            return spec;
        }

        private static ComponentSpec CreateMikoSpec()
        {
            ComponentSpec spec = new ComponentSpec();
            spec.Id = MikoId;
            spec.DisplayName = "Miko / Mikohime + JDK 28";
            spec.Description = "Mikohime 汉化/优化配置与原生 DLL；依赖 JDK 28 安装到游戏根 jdk-28+13。";
            spec.Kind = ComponentKind.Mod;
            spec.GithubRepo = "GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator";
            spec.AssetMatch = "Windows.zip";
            spec.VersionSource = VersionSourceKind.MarkerOrDirectory;
            spec.VersionMarkerPath = "mikohime\\galaxy-kernel-component-version.txt";
            spec.FallbackPaths = new string[] { "Miko_Info.txt", "mikohime" };
            spec.EntryPaths = new string[] { "jdk-28+13\\bin\\java.exe" };
            spec.RequiredDirectories = new string[] { "mikohime" };
            spec.AgentTokens = new string[0];
            spec.AgentLines = new string[0];
            spec.InstallDirectory = "mikohime";
            spec.EntryNote = "安装器复制 mikohime.properties、miko_jxp.properties、.rouge_owo 与 windows DLL，并调用 JDK 28 安装流程。";
            spec.IsBuiltIn = false;
            spec.SupportsAutomatedBake = true;
            return spec;
        }

        private static ComponentSpec CreateVramSpec()
        {
            ComponentSpec spec = new ComponentSpec();
            spec.Id = VramOptimizerId;
            spec.DisplayName = "VramOptimizer（烘焙 mod / DDS 贴图优化）";
            spec.Description = "外部交互式 DDS 烘焙工具 + 运行时 mod；安装 zip 到 mods\\VramOptimizer。";
            spec.Kind = ComponentKind.Tool;
            spec.GithubRepo = "DeCEll-1/VramOptimizer";
            spec.AssetMatch = "win-x64-sc.zip";
            spec.VersionSource = VersionSourceKind.MarkerWithModInfoFallback;
            spec.VersionMarkerPath = "mods\\VramOptimizer\\galaxy-kernel-component-version.txt";
            spec.ModInfoPath = "mods\\VramOptimizer\\mod_info.json";
            spec.EntryPaths = new string[] { VramOptimizerBridge.EntryRelativePath };
            spec.AgentTokens = new string[0];
            spec.AgentLines = new string[0];
            spec.EnabledModId = "VramOptimizer";
            spec.InstallDirectory = VramOptimizerBridge.InstallDirectory;
            spec.EntryNote = VramOptimizerBridge.DescribeAuditConclusion();
            spec.IsBuiltIn = false;
            spec.SupportsAutomatedBake = false;
            return spec;
        }

        private static ComponentSpec CreateJdk28Spec()
        {
            ComponentSpec spec = new ComponentSpec();
            spec.Id = Jdk28Id;
            spec.DisplayName = "JDK 28（Adoptium）";
            spec.Description = "Adoptium JDK 28 GA/EA Windows x64 压缩包；解压到游戏根 jdk-28+13。";
            spec.Kind = ComponentKind.Runtime;
            spec.DirectDownloadUrls = new string[]
            {
                "https://api.adoptium.net/v3/binary/latest/28/ga/windows/x64/jdk/hotspot/normal/eclipse",
                "https://api.adoptium.net/v3/binary/latest/28/ea/windows/x64/jdk/hotspot/normal/eclipse"
            };
            spec.VersionSource = VersionSourceKind.ExecutablePresence;
            spec.EntryPaths = new string[] { "jdk-28+13\\bin\\java.exe" };
            spec.AgentTokens = new string[0];
            spec.InstallDirectory = JavaHomeRelativePath;
            spec.EntryNote = "当前版本检测仅判断 jdk-28+13\\bin\\java.exe 是否存在，未解析 java -version；下载顺序 GA 后 EA。";
            spec.IsBuiltIn = false;
            spec.SupportsAutomatedBake = true;
            return spec;
        }

        private static string ReadMarker(string gameRoot, string relativePath)
        {
            if (string.IsNullOrEmpty(relativePath)) return null;
            string path = Path.Combine(gameRoot, relativePath);
            return File.Exists(path) ? File.ReadAllText(path).Trim() : null;
        }

        private static string ReadModInfoVersion(string gameRoot, string relativePath)
        {
            if (string.IsNullOrEmpty(relativePath)) return null;
            string path = Path.Combine(gameRoot, relativePath);
            if (!File.Exists(path)) return null;
            string text = File.ReadAllText(path);
            Match major = Regex.Match(text, "\"major\"\\s*:\\s*(\\d+)");
            Match minor = Regex.Match(text, "\"minor\"\\s*:\\s*(\\d+)");
            Match patch = Regex.Match(text, "\"patch\"\\s*:\\s*(\\d+)");
            if (!major.Success || !minor.Success) return null;
            return major.Groups[1].Value + "." + minor.Groups[1].Value + "." + (patch.Success ? patch.Groups[1].Value : "0");
        }

        private static bool AllPathsExist(string[] relativePaths, string gameRoot)
        {
            if (relativePaths == null) return true;
            for (int i = 0; i < relativePaths.Length; i++)
            {
                if (!File.Exists(Path.Combine(gameRoot, relativePaths[i]))) return false;
            }
            return true;
        }

        private static bool AnyPathExists(string[] relativePaths, string gameRoot)
        {
            if (relativePaths == null) return false;
            for (int i = 0; i < relativePaths.Length; i++)
            {
                string path = Path.Combine(gameRoot, relativePaths[i]);
                if (File.Exists(path) || Directory.Exists(path)) return true;
            }
            return false;
        }

        private static bool AllDirectoriesExist(string[] relativePaths, string gameRoot)
        {
            if (relativePaths == null) return true;
            for (int i = 0; i < relativePaths.Length; i++)
            {
                if (!Directory.Exists(Path.Combine(gameRoot, relativePaths[i]))) return false;
            }
            return true;
        }

        private static bool AreAgentsConfigured(string[] agentTokens, string gameRoot)
        {
            if (agentTokens == null || agentTokens.Length == 0) return true;
            string path = Path.Combine(gameRoot, MikoAgentFile);
            if (!File.Exists(path)) return false;
            string text = File.ReadAllText(path);
            for (int i = 0; i < agentTokens.Length; i++)
            {
                if (text.IndexOf(agentTokens[i], StringComparison.OrdinalIgnoreCase) < 0) return false;
            }
            return true;
        }
    }
}
