using System;
using System.Collections.Generic;
using System.IO;
using System.Text;

namespace GalaxyKernelShared
{
    public sealed class GameLaunchPlan
    {
        public string JavaExe;
        public string JavaSource;
        public int JavaMajor;
        public string JavaVersion;
        public string Classpath;
        public int MemoryMinMb;
        public int MemoryMaxMb;
        public bool SafeMode;
        public List<string> Agents = new List<string>();
        public List<string> Args = new List<string>();
        public string Error;
    }

    /// <summary>Single source for the StarCore-built Java 17+ launch command line. No argfile/vmparams/Miko files are read or written.</summary>
    public static class GameLaunchSpec
    {
        public const string MainClass = "com.fs.starfarer.StarfarerLauncher";
        public const string ProfileId = "starcore-java17";
        public const string MemoryMinKey = "memoryMinMb";
        public const string MemoryMaxKey = "memoryMaxMb";
        public static readonly string[] SafeModeProperties = new string[]
        {
            "starsector.galaxy.hotspotProbe=false",
            "starsector.galaxy.genirBatch=false",
            "starsector.galaxy.frameBatch=false",
            "starsector.galaxy.aggressiveCampaignParallel=false",
            "starsector.galaxy.aggressiveManagerParallel=false",
            "starsector.galaxy.aggressiveEntityParallel=false",
            "starsector.galaxy.aggressiveMarketParallel=false",
            "starsector.galaxy.aggressiveScriptParallel=false",
            "starsector.galaxy.mergeMarketPhases=false",
            "starsector.galaxy.fleetViewBatch=false",
            "starsector.galaxy.parallelMetrics=false",
            "starsector.galaxy.fleetCacheMetrics=false",
            "hypernova.frameProbe=false"
        };
        public static readonly string[] AddOpens = new string[]
        {
            "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
            "--add-opens=java.base/java.nio=ALL-UNNAMED",
            "--add-opens=java.base/java.util=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent.locks=ALL-UNNAMED",
            "--add-opens=java.base/jdk.internal.ref=ALL-UNNAMED",
            "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
            "--add-opens=java.base/java.lang.ref=ALL-UNNAMED",
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.management/javax.management=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED",
            "--add-opens=java.base/java.text=ALL-UNNAMED",
            "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
            "--add-opens=java.desktop/java.awt=ALL-UNNAMED"
        };
        // Starsector's obfuscated StarfarerLauncher (and other vanilla classes) contain illegal
        // method names such as "new.super"; Java 17+ rejects them while loading unless bytecode
        // verification is disabled, exactly as vanilla starsector.bat does. UnlockDiagnosticVMOptions
        // must precede the two diagnostic BytecodeVerification flags.
        public static readonly string[] VerificationDisabledFlags = new string[]
        {
            "-noverify",
            "-XX:+UnlockDiagnosticVMOptions",
            "-XX:-BytecodeVerificationLocal",
            "-XX:-BytecodeVerificationRemote"
        };
        // Vanilla starsector.bat passes this because DisplayManager's resolution comparator
        // violates the TimSort contract on Java 17+; without it GLLauncher.createUI logs
        // IllegalArgumentException: Comparison method violates its general contract!
        public const string LegacyMergeSortProperty = "-Djava.util.Arrays.useLegacyMergeSort=true";
        public const string FrPresentProperty = "-Dstarsector.galaxy.frPresent=true";
        // Classpath mirrors vanilla Starsector; FR is prepended when present, matching prior releases.
        // VramOptimizer 1.0.48 detects FR via java.class.path.contains("fr.jar"); without it VOpt
        // tries its own legacy DDS path and crashes during mod init on modern FR/Java 17.
        private static readonly string[] BaseJars = new string[]
        {
            "janino.jar", "commons-compiler.jar", "commons-compiler-jdk.jar", "starfarer.api.jar", "starfarer_obf.jar",
            "jogg-0.0.7.jar", "jorbis-0.0.15.jar", "json.jar", "lwjgl.jar", "jinput.jar", "log4j-1.2.9.jar",
            "lwjgl_util.jar", "fs.sound_obf.jar", "fs.common_obf.jar", "xstream-1.4.10.jar", "txw2-3.0.2.jar",
            "jaxb-api-2.4.0-b180830.0359.jar", "webp-imageio-0.1.6.jar"
        };
        // Each entry: game-relative jar path; javaagent token relative to starsector-core cwd; display name.
        private static readonly string[][] AgentDefs = new string[][]
        {
            new string[] { "mods/galaxy-kernel/agent/galaxy-kernel-agent.jar", "-javaagent:../mods/galaxy-kernel/agent/galaxy-kernel-agent.jar=../mods/galaxy-kernel/config/combat_turbo.properties", "galaxy-kernel-agent.jar" },
            new string[] { "mods/hypernova_infinite_engine/jars/hypernova.agent.jar", "-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar", "hypernova.agent.jar" },
            new string[] { "starsector-core/fr.jar", "-javaagent:fr.jar", "fr.jar" }
        };

        public static int ResolveHeapMb(MemoryAdvice advice)
        {
            int min = advice != null ? advice.RecommendMinMb : 0;
            int max = advice != null ? advice.RecommendMaxMb : 0;
            if (min <= 0) min = 2048;
            if (max < min) max = min;
            long mid = ((long)min + max) / 2;
            int heap = (int)((mid / 1024) * 1024);
            if (heap < MemoryAdvice.MinHeapMb) heap = MemoryAdvice.MinHeapMb;
            if (heap > MemoryAdvice.HardMaxMb) heap = MemoryAdvice.HardMaxMb;
            return heap;
        }

        public static void ReadConfiguredMemory(string gameRoot, string packageRoot, out int minMb, out int maxMb)
        {
            MemoryAdvice advice = MemoryAdvice.Detect();
            int heap = ResolveHeapMb(advice);
            minMb = StarCoreConfig.ReadInt(gameRoot, packageRoot, MemoryMinKey, heap);
            maxMb = StarCoreConfig.ReadInt(gameRoot, packageRoot, MemoryMaxKey, heap);
            if (minMb < MemoryAdvice.MinHeapMb) minMb = MemoryAdvice.MinHeapMb;
            if (maxMb < MemoryAdvice.MinHeapMb) maxMb = MemoryAdvice.MinHeapMb;
            if (maxMb < minMb) maxMb = minMb;
            if (minMb > 2000000000) minMb = 2000000000;
            if (maxMb > 2000000000) maxMb = 2000000000;
        }

        public static GameLaunchPlan Build(string gameRoot, string packageRoot, string javaExe, string javaSource, int javaMajor, string javaVersion, string topology, bool safeMode)
        {
            GameLaunchPlan plan = new GameLaunchPlan();
            plan.JavaExe = javaExe; plan.JavaSource = javaSource; plan.JavaMajor = javaMajor; plan.JavaVersion = javaVersion; plan.SafeMode = safeMode;
            string coreDir = Path.Combine(gameRoot, "starsector-core");
            if (!Directory.Exists(coreDir)) { plan.Error = "game core not found: " + coreDir; return plan; }
            List<string> cp = new List<string>();
            if (File.Exists(Path.Combine(coreDir, "fr.jar"))) cp.Add("fr.jar");
            foreach (string jar in BaseJars) { if (File.Exists(Path.Combine(coreDir, jar))) cp.Add(jar); }
            if (!cp.Contains("starfarer_obf.jar")) { plan.Error = "starsector-core\\starfarer_obf.jar missing"; return plan; }
            plan.Classpath = string.Join(";", cp.ToArray());
            int minMb, maxMb; ReadConfiguredMemory(gameRoot, packageRoot, out minMb, out maxMb);
            plan.MemoryMinMb = minMb; plan.MemoryMaxMb = maxMb;
            List<string> args = new List<string>();
            foreach (string flag in VerificationDisabledFlags) args.Add(flag);
            args.Add(LegacyMergeSortProperty);
            args.Add("-Xms" + minMb + "m");
            args.Add("-Xmx" + maxMb + "m");
            args.Add("-Xss4m");
            args.Add("-Djava.library.path=native\\windows");
            args.Add("-Dcom.fs.starfarer.settings.paths.saves=..\\saves");
            args.Add("-Dcom.fs.starfarer.settings.paths.screenshots=..\\screenshots");
            args.Add("-Dcom.fs.starfarer.settings.paths.mods=..\\mods");
            args.Add("-Dcom.fs.starfarer.settings.paths.logs=.");
            string liveConfig = Path.GetFullPath(Path.Combine(gameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties"));
            if (File.Exists(liveConfig)) args.Add("-Dstarsector.galaxy.config=" + liveConfig);
            if (safeMode) { foreach (string prop in SafeModeProperties) args.Add("-D" + prop); }
            foreach (string[] def in AgentDefs)
            {
                string jar = Path.Combine(gameRoot, def[0].Replace('/', Path.DirectorySeparatorChar));
                if (File.Exists(jar))
                {
                    plan.Agents.Add(def[2]); args.Add(def[1]);
                    if (string.Equals(def[2], "fr.jar", StringComparison.Ordinal)) args.Add(FrPresentProperty);
                }
            }
            foreach (string opt in AddOpens) args.Add(opt);
            args.Add("--enable-native-access=ALL-UNNAMED");
            args.Add("-Djdk.xml.maxElementDepth=300");
            args.Add("-Dsun.reflect.inflationThreshold=2147483647");
            if (!string.IsNullOrEmpty(topology)) args.Add("-Dstarsector.galaxy.topology=" + topology);
            args.Add("-classpath");
            args.Add(plan.Classpath);
            args.Add(MainClass);
            plan.Args = args;
            return plan;
        }

        public static string JoinArgs(GameLaunchPlan plan)
        {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < plan.Args.Count; i++)
            {
                if (i > 0) text.Append(' ');
                string arg = plan.Args[i];
                if (arg.IndexOf(' ') >= 0 || arg.IndexOf('\t') >= 0 || arg.Length == 0) text.Append('"').Append(arg.Replace("\"", "\\\"")).Append('"');
                else text.Append(arg);
            }
            return text.ToString();
        }
    }
}
