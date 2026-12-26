using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using Microsoft.Win32;
using GalaxyKernelShared;

internal static class GalaxyKernelLauncher
{
    private const uint CreateSuspended = 0x00000004;
    private const uint ThreadSetInformation = 0x0020;
    private const uint ThreadQueryInformation = 0x0040;
    private const int ProcessorPerformanceClass = 8;
    private const int MaxJcmdPolls = 100;
    private static string logPath;

    private sealed class Options
    {
        public string GameRoot;
        public string Java;
        public string Cwd;
        public bool Silent;
        public bool Probe;
        public string Priority;
        public bool GameRootExplicit;
        public bool PrintArgs;
        public bool SafeMode;
        public bool CpuInfo;
        public string PackageRoot;
        public bool NoAutoConfig;
        public bool FallbackLaunch;
    }

    private struct StartupInfo
    {
        public int cb;
        public string reserved;
        public string desktop;
        public string title;
        public int x, y, xSize, ySize, xCountChars, yCountChars, fillAttribute, flags;
        public short showWindow, reserved2;
        public IntPtr reserved2Ptr, stdin, stdout, stderr;
    }

    private struct ProcessInformation
    {
        public IntPtr process;
        public IntPtr thread;
        public int processId;
        public int threadId;
    }

    private struct ProcessorNumber { public ushort Group; public byte Number; public byte Reserved; }

    private sealed class Selection
    {
        public int CpuIndex, Group, EfficiencyClass, PerformanceCores, EfficiencyCores, PhysicalCores, LogicalCores;
        public double Load;
        public bool IsAmd;
        public bool Fallback;
    }

    [STAThread]
    private static int Main(string[] args)
    {
        try
        {
            Options options = ParseOptions(args);
            ConfigureLog(options.GameRoot);
            Log("root=" + options.GameRoot);
            Selection selection = CpuSelector.Select();
            LogSelection(selection);
            if (options.CpuInfo)
            {
                string topology = BuildTopology(selection);
                Log("topology=" + topology);
                Log("cpu-info selected cpu=" + selection.CpuIndex + " group=" + selection.Group + " physical=" + selection.PhysicalCores + " logical=" + selection.LogicalCores + " p=" + selection.PerformanceCores + " e=" + selection.EfficiencyCores + " amd=" + (selection.IsAmd ? "true" : "false") + " fallback=" + (selection.Fallback ? "true" : "false"));
                return 0;
            }
            if (options.Probe)
            {
                return 0;
            }
            if (options.PrintArgs) return PrintLaunchPlan(options, selection);
            return Launch(options, selection);
        }
        catch (Exception failure)
        {
            Log("launcher failed: " + failure.Message);
            return 1;
        }
    }

    private static void LogSelection(Selection selection)
    {
        string fallbackText = selection.Fallback ? " fallback=true" : string.Empty;
        if (selection.IsAmd)
            Log(string.Format("selected cpu={0} group={1} load={2:F3} AMD unified physical={3} logical={4}{5}", selection.CpuIndex, selection.Group, selection.Load, selection.PhysicalCores, selection.LogicalCores, fallbackText));
        else
            Log(string.Format("selected cpu={0} efficiency={1} load={2:F3} P={3} E={4}{5}{6}", selection.CpuIndex, selection.EfficiencyClass, selection.Load, selection.PerformanceCores, selection.EfficiencyCores, selection.Group == 0 ? string.Empty : " group=" + selection.Group, fallbackText));
    }

    private static Options ParseOptions(string[] args)
    {
        Options options = new Options();
        options.GameRoot = Path.GetDirectoryName(typeof(GalaxyKernelLauncher).Assembly.Location);
        for (int index = 0; index < args.Length; index++)
        {
            string arg = args[index];
            if (arg == "--silent") options.Silent = true;
            else if (arg == "--probe") options.Probe = true;
            else if (arg == "--cpu-info") options.CpuInfo = true;
            else if (arg == "--game-root") { options.GameRoot = Next(args, ref index); options.GameRootExplicit = true; }
            else if (arg == "--java") options.Java = Next(args, ref index);
            else if (arg == "--cwd") options.Cwd = Next(args, ref index);
            else if (arg == "--priority") options.Priority = Next(args, ref index);
            else if (arg == "--print-args") options.PrintArgs = true;
            else if (arg == "--safe-mode") options.SafeMode = true;
            else if (arg == "--package-root") options.PackageRoot = Next(args, ref index);
            else if (arg == "--no-auto-config") options.NoAutoConfig = true;
            else if (arg == "--fallback-launch") options.FallbackLaunch = true;
        }
        options.GameRoot = Path.GetFullPath(CleanPath(options.GameRoot));
        if (!options.GameRootExplicit) options.GameRoot = LocateGameRoot(options.GameRoot);
        if (options.Cwd == null) options.Cwd = Path.Combine(options.GameRoot, "starsector-core");
        return options;
    }

    private static string LocateGameRoot(string startDir)
    {
        List<string> candidates = new List<string>();
        string start = Path.GetFullPath(startDir);
        DirectoryInfo current = new DirectoryInfo(start);
        for (int level = 0; current != null && level < 6; level++)
        {
            string saved = Path.Combine(current.FullName, "galaxy-kernel-game-root.txt");
            if (File.Exists(saved))
            {
                try { string root = File.ReadAllText(saved).Trim().Trim('"'); if (root.Length > 0) candidates.Add(root); } catch { }
            }
            candidates.Add(current.FullName);
            if (level < 4)
            {
                candidates.Add(Path.Combine(current.FullName, "Starsector"));
                candidates.Add(Path.Combine(current.FullName, "starsector"));
                try { foreach (string directory in Directory.GetDirectories(current.FullName, "Starsector*")) candidates.Add(directory); } catch { }
            }
            current = current.Parent;
        }
        candidates.Add(Path.GetFullPath(Path.Combine(start, "..", "Starsector")));
        string fallback = null;
        foreach (string candidate in candidates)
        {
            if (string.IsNullOrEmpty(candidate)) continue;
            string full;
            try { full = Path.GetFullPath(candidate); } catch { continue; }
            if (!File.Exists(Path.Combine(full, "starsector-core", "starfarer_obf.jar"))) continue;
            if (File.Exists(Path.Combine(full, "jre", "bin", "java.exe"))) return full;
            if (fallback == null) fallback = full;
        }
        return fallback ?? start;
    }

    private static string CleanPath(string value)
    {
        string cleaned = value == null ? string.Empty : value.Trim();
        if (cleaned.Length > 1 && cleaned[0] == '"' && cleaned[cleaned.Length - 1] == '"')
        {
            cleaned = cleaned.Substring(1, cleaned.Length - 2);
        }
        if (cleaned.Length > 0 && cleaned[cleaned.Length - 1] == '"')
        {
            cleaned = cleaned.Substring(0, cleaned.Length - 1);
        }
        return cleaned;
    }

    private static string Next(string[] args, ref int index)
    {
        if (index + 1 >= args.Length) throw new ArgumentException("missing option value");
        index++;
        return args[index];
    }

    private static void ConfigureLog(string gameRoot)
    {
        logPath = Path.Combine(gameRoot, "galaxy-launcher.log");
    }

    private static void Log(string text)
    {
        string line = DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss") + " [GalaxyLauncher] " + text;
        try { File.AppendAllText(logPath, line + Environment.NewLine, Encoding.UTF8); } catch { }
        try { Console.WriteLine(line); } catch { }
    }

    private static void LogJavaResolution(JavaRuntimeResolution java)
    {
        foreach (string warning in java.Warnings) Log("JAVA_WARN " + warning);
        Log("JAVA_VERSION path=" + java.Exe + " source=" + java.Source + " version=" + java.Major + " text=" + java.VersionText);
    }

    private static int PrintLaunchPlan(Options options, Selection selection)
    {
        LogCompatWarning(options.GameRoot);
        JavaRuntimeResolution java = ResolveJava(options);
        if (!java.Ok) { Log("JAVA_FAILED " + java.Error); return 1; }
        LogJavaResolution(java);
        bool safeMode = options.SafeMode || StarCoreConfig.ReadBool(options.GameRoot, options.PackageRoot, "safeMode", false);
        string topology = BuildTopology(selection);
        GameLaunchPlan plan = GameLaunchSpec.Build(options.GameRoot, options.PackageRoot, java.Exe, java.Source, java.Major, java.VersionText, topology, safeMode);
        if (!string.IsNullOrEmpty(plan.Error)) { Log("LAUNCH_PLAN_FAILED " + plan.Error); return 1; }
        Log("LAUNCH_SPEC profile=" + GameLaunchSpec.ProfileId + " javaMajor=" + java.Major + " heapMb=" + plan.MemoryMinMb + "-" + plan.MemoryMaxMb + " agents=" + string.Join(",", plan.Agents.ToArray()) + " safeMode=" + (safeMode ? "true" : "false"));
        Log("LAUNCH_ARGS_COUNT " + plan.Args.Count);
        for (int i = 0; i < plan.Args.Count; i++) Log("LAUNCH_ARG[" + i + "]=" + plan.Args[i]);
        return 0;
    }

    private static JavaRuntimeResolution ResolveJava(Options options)
    {
        return JavaRuntime.Resolve(options.GameRoot, options.PackageRoot, options.Java, options.Silent);
    }

    private static void LogCompatWarning(string gameRoot)
    {
        try
        {
            CompatStatus compat = CompatHealth.Inspect(gameRoot);
            if (compat.Healthy)
            {
                Log("COMPAT_OK " + compat.Summary);
                return;
            }
            foreach (string warning in compat.Warnings) if (!string.IsNullOrEmpty(warning)) Log("COMPAT_WARN " + warning);
            if (compat.NeedsFrfix && !compat.CoreHasFrfix) Log("COMPAT_WARN LunaLib 需要 frfix/CsvFix.class，但核心 JAR 缺失；请先运行星核「一键修复 / 修复」，仍将尝试启动");
            if (compat.FontStaleTotal > 0) Log("COMPAT_WARN DDSCache 有过期字体缓存 " + compat.FontStaleTotal + " 条（缺 DDS " + compat.FontStaleDdsMissing + " / 尺寸不符 " + compat.FontStaleDimension + "）；请先运行星核「一键修复 / 修复」，仍将尝试启动");
            Log("COMPAT_WARN 发现兼容问题：" + compat.Summary + "（允许继续启动）");
        }
        catch (Exception failure) { Log("COMPAT_WARN 检查失败（忽略继续启动）: " + failure.Message); }
    }

    private static bool ReadSafeModeConfig(string gameRoot)
    {
        return StarCoreConfig.ReadBool(gameRoot, null, "safeMode", false);
    }

    private static string TailText(string path, int maxLines)
    {
        try
        {
            if (!File.Exists(path)) return "";
            string[] lines = File.ReadAllLines(path); int start = Math.Max(0, lines.Length - maxLines);
            StringBuilder text = new StringBuilder();
            text.AppendLine("=== " + path + " ===");
            for (int i = start; i < lines.Length; i++) text.AppendLine(lines[i]);
            return text.ToString();
        }
        catch { return ""; }
    }

    private static bool IsMemoryFailure(string gameRoot)
    {
        string[] patterns = { "OutOfMemoryError", "There is insufficient memory", "Could not reserve enough space", "Java heap space", "insufficient memory for the Java Runtime", "Native memory allocation" };
        try
        {
            string log = Path.Combine(gameRoot, "starsector-core", "starsector.log");
            if (File.Exists(log))
            {
                string[] lines = File.ReadAllLines(log); int start = Math.Max(0, lines.Length - 2500);
                for (int i = start; i < lines.Length; i++) foreach (string pattern in patterns) if (lines[i].IndexOf(pattern, StringComparison.OrdinalIgnoreCase) >= 0) return true;
            }
            foreach (string file in Directory.GetFiles(gameRoot, "hs_err_pid*.log"))
            {
                try { string text = File.ReadAllText(file); foreach (string pattern in patterns) if (text.IndexOf(pattern, StringComparison.OrdinalIgnoreCase) >= 0) return true; } catch { }
            }
        }
        catch { }
        return false;
    }

    private static void ShowCrashAlert(Options options, uint exitCode)
    {
        try
        {
            string log = Path.Combine(options.GameRoot, "starsector-core", "starsector.log");
            string aggressive = Path.Combine(options.GameRoot, "starsector-core", "aggressive-errors.log");
            bool memory = IsMemoryFailure(options.GameRoot);
            string title; string text;
            if (memory)
            {
                MemoryAdvice advice = MemoryAdvice.Detect();
                title = "StarCore Engine · 内存不足提醒";
                text = "游戏因内存不足退出（exit=" + exitCode + "）。\n\n"
                    + "本机系统内存: " + advice.TotalText + "；推荐运行内存: " + advice.RecommendText + "。\n"
                    + "请打开控制台 → 高级 → 内存分配，把最大堆调高（推荐 " + advice.RecommendText + "）后重试。\n\n"
                    + "主日志: " + log + "\n\n请查看日志，或把日志发给开发者。";
            }
            else
            {
                title = "StarCore Engine · 游戏闪退提醒";
                text = "游戏异常退出（exit=" + exitCode + "）。\n\n"
                    + "可能原因：Mod 兼容、存档、激进并行阶段回退或内存不足。\n"
                    + "若发生过激进并行回退，请查看 aggressive-errors.log。\n\n"
                    + "主日志: " + log + "\n"
                    + (File.Exists(aggressive) ? "回退日志: " + aggressive + "\n" : "")
                    + "\n请查看日志，或把日志发给开发者。";
            }
            string copyText = "=== StarCore Engine 闪退日志（请发给开发者排查） ===\n" + text + "\n\n" + TailText(log, 160) + "\n" + TailText(aggressive, 120) + "\n" + TailText(Path.Combine(options.GameRoot, "galaxy-launcher.log"), 80);
            CrashCache.Write((int)exitCode, memory, title + " / exit=" + exitCode, copyText);
            StarCoreAlert.Show(title, text, "复制日志给开发者", copyText);
        }
        catch { }
    }

    private static int Launch(Options options, Selection selection)
    {
        if (!File.Exists(Path.Combine(options.GameRoot, "starsector-core", "starfarer_obf.jar"))) throw new DirectoryNotFoundException("game root not found: " + options.GameRoot + "；未找到有效的 Starsector 游戏根（需要 starsector-core\\starfarer_obf.jar），请用星核控制台选择游戏根目录后重试。");
        EnsureEnvironment(options);
        try
        {
            SpriteMappingCompatResult sgb = SgbCompatFixer.Apply(options.GameRoot, null);
            if (sgb.Changed) Log("SGB_COMPAT fixed=" + sgb.AddedKeys.Count + " " + sgb.Message);
            else if (sgb.MissingAssets.Count > 0 || !string.IsNullOrEmpty(sgb.Error)) Log("SGB_COMPAT_WARN " + sgb.Message);
        }
        catch (Exception sgbError) { Log("SGB_COMPAT_WARN " + sgbError.Message); }
        try
        {
            SpriteMappingCompatResult plsp = PolarisCompatFixer.Apply(options.GameRoot, null);
            if (plsp.Changed) Log("POLARIS_COMPAT fixed=" + plsp.AddedKeys.Count + " " + plsp.Message);
            else if (plsp.MissingAssets.Count > 0 || !string.IsNullOrEmpty(plsp.Error)) Log("POLARIS_COMPAT_WARN " + plsp.Message);
        }
        catch (Exception plspError) { Log("POLARIS_COMPAT_WARN " + plspError.Message); }
        LogCompatWarning(options.GameRoot);
        if (!Directory.Exists(options.Cwd)) throw new DirectoryNotFoundException(options.Cwd + "；未找到 starsector-core 工作目录。请确认游戏根目录完整。");
        JavaRuntimeResolution java = ResolveJava(options);
        if (!java.Ok) { Log("JAVA_FAILED " + java.Error); throw new InvalidOperationException(java.Error); }
        LogJavaResolution(java);
        bool safeMode = options.SafeMode || ReadSafeModeConfig(options.GameRoot);
        if (safeMode) Log("SAFE_MODE source=" + (options.SafeMode ? "cli" : "config"));
        string topology = BuildTopology(selection);
        Log("topology=" + topology);
        GameLaunchPlan plan = GameLaunchSpec.Build(options.GameRoot, options.PackageRoot, java.Exe, java.Source, java.Major, java.VersionText, topology, safeMode);
        if (!string.IsNullOrEmpty(plan.Error)) throw new InvalidOperationException("launch plan failed: " + plan.Error);
        Log("LAUNCH_SPEC profile=" + GameLaunchSpec.ProfileId + " javaMajor=" + java.Major + " heapMb=" + plan.MemoryMinMb + "-" + plan.MemoryMaxMb + " agents=" + string.Join(",", plan.Agents.ToArray()) + " safeMode=" + (safeMode ? "true" : "false"));
        if (safeMode) Log("SAFE_MODE applied=" + GameLaunchSpec.SafeModeProperties.Length + " props=" + string.Join(",", GameLaunchSpec.SafeModeProperties));
        string jcmd = Path.Combine(Path.GetDirectoryName(java.Exe), "jcmd.exe");
        string agentJar = FindAgentJar(options);
        RenderBackendStateFile backendFile = RenderBackendStateFile.Read(options.GameRoot);
        bool vulkanLaunch = backendFile != null && backendFile.ShouldLaunchVulkan;
        bool zinkStaged = false;
        string oldGallium = Environment.GetEnvironmentVariable("GALLIUM_DRIVER");
        string oldMesa = Environment.GetEnvironmentVariable("MESA_LOADER_DRIVER_OVERRIDE");
        if (vulkanLaunch)
        {
            if (agentJar == null)
            {
                Log("ZINK_LAUNCH fallback=agent-jar-missing");
                RenderBackendStateFile.Update(options.GameRoot, "gl", "fallback", "zink-agent-jar-missing");
                vulkanLaunch = false;
            }
            else if (!RunZinkCli(java, agentJar, "stage", options))
            {
                Log("ZINK_LAUNCH fallback=stage-failed");
                RunZinkCli(java, agentJar, "restore", options);
                RenderBackendStateFile.Update(options.GameRoot, "gl", "fallback", "zink-stage-failed");
                vulkanLaunch = false;
            }
            else
            {
                zinkStaged = true;
                Environment.SetEnvironmentVariable("GALLIUM_DRIVER", "zink");
                Environment.SetEnvironmentVariable("MESA_LOADER_DRIVER_OVERRIDE", "zink");
                int cpIndex = plan.Args.IndexOf("-classpath");
                if (cpIndex < 0) cpIndex = plan.Args.Count;
                plan.Args.Insert(cpIndex, "-Dstarsector.galaxy.renderBackend=vulkan");
                Log("ZINK_LAUNCH backend=vulkan staged=true agentJar=" + agentJar);
            }
        }
        else if (agentJar != null && File.Exists(ZinkManifestPath(options.GameRoot)))
        {
            Log("ZINK_CLEANUP previous-staged");
            RunZinkCli(java, agentJar, "restore", options);
        }
        uint exitCode = 0;
        bool gameExited = false;
        try
        {
            ProcessInformation process = StartSuspended(java.Exe, GameLaunchSpec.JoinArgs(plan), options.Cwd);
            ApplyPriority(process.process, options.Priority);
            if (File.Exists(jcmd))
            {
                try { ThreadPin.PinMainThread(process.processId, selection, jcmd); }
                catch (Exception pinFailure) { Log("pin main thread failed: " + pinFailure.Message + "; continuing"); }
            }
            else Log("pin main thread skipped: jcmd not found (selected Java has no jcmd; JRE is supported)");
            exitCode = WaitFor(process.process, 0xFFFFFFFF);
            CloseHandle(process.process);
            gameExited = true;
            Log("game exit=" + exitCode);
        }
        finally
        {
            Environment.SetEnvironmentVariable("GALLIUM_DRIVER", oldGallium);
            Environment.SetEnvironmentVariable("MESA_LOADER_DRIVER_OVERRIDE", oldMesa);
            if (zinkStaged && agentJar != null) RunZinkCli(java, agentJar, "restore", options);
            if (vulkanLaunch && (!gameExited || exitCode != 0))
            {
                string reason = "zink-" + (gameExited ? "exit-" + exitCode : "launch-failed");
                Log("ZINK_LAUNCH fallback=" + reason);
                RenderBackendStateFile.Update(options.GameRoot, "gl", "fallback", reason);
            }
        }
        return (int)exitCode;
    }

    private static string ZinkManifestPath(string gameRoot)
    {
        return Path.Combine(gameRoot, "starcore-data", "vulkan", "zink-staging.properties");
    }

    private static string FindAgentJar(Options options)
    {
        string installed = Path.Combine(options.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
        if (File.Exists(installed)) return installed;
        if (!string.IsNullOrEmpty(options.PackageRoot))
        {
            string packaged = Path.Combine(options.PackageRoot, "mod", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
            if (File.Exists(packaged)) return packaged;
        }
        return null;
    }

    private static bool RunZinkCli(JavaRuntimeResolution java, string agentJar, string command, Options options)
    {
        try
        {
            string argLine = "-cp \"" + agentJar + "\" perf.galaxy.render.ZinkDriverCli " + command + " --game-root \"" + options.GameRoot + "\"";
            ProcessStartInfo info = new ProcessStartInfo(java.Exe, argLine);
            info.WorkingDirectory = options.Cwd; info.UseShellExecute = false; info.CreateNoWindow = true;
            info.RedirectStandardOutput = true; info.RedirectStandardError = true;
            using (Process process = new Process())
            {
                process.StartInfo = info;
                process.Start();
                string stdout = process.StandardOutput.ReadToEnd();
                string stderr = process.StandardError.ReadToEnd();
                if (!process.WaitForExit(60000)) { try { process.Kill(); } catch { } Log("ZINK_CLI timeout command=" + command); return false; }
                string summary = (stdout + " " + stderr).Replace('\r', ' ').Replace('\n', ' ').Trim();
                Log("ZINK_CLI command=" + command + " exit=" + process.ExitCode + (summary.Length == 0 ? "" : " out=" + summary));
                return process.ExitCode == 0;
            }
        }
        catch (Exception failure) { Log("ZINK_CLI error command=" + command + " " + failure.Message); return false; }
    }

    private static void EnsureEnvironment(Options options)
    {
        try
        {
            if (options.NoAutoConfig || options.FallbackLaunch)
            {
                Log("ENV_AUTO_CONFIG_SKIPPED reason=" + (options.FallbackLaunch ? "fallback-launch" : "no-auto-config"));
                if (options.FallbackLaunch) Log("ENV_FALLBACK_LAUNCH");
                return;
            }
            if (EnvContract.QuickStatus(options.GameRoot, options.PackageRoot)) { Log("ENV_STATUS ready"); return; }
            string packageRoot = EnvContract.ResolvePackageRoot(options.GameRoot, options.PackageRoot);
            if (packageRoot == null) { Log("ENV_AUTO_CONFIG_FAILED reason=package-root-not-found"); return; }
            string script = Path.Combine(packageRoot, "scripts", "Configure-GalaxyEnv.ps1");
            if (!File.Exists(script)) { Log("ENV_AUTO_CONFIG_FAILED reason=env-script-missing path=" + script); return; }
            Log("ENV_FIRSTRUN_START package=" + packageRoot);
            ProcessStartInfo info = new ProcessStartInfo("powershell.exe", "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\" -Mode FirstRun -GameRoot \"" + options.GameRoot + "\" -PackageRoot \"" + packageRoot + "\" -Silent");
            info.WorkingDirectory = packageRoot; info.UseShellExecute = false; info.CreateNoWindow = true; info.RedirectStandardOutput = true; info.RedirectStandardError = true;
            using (Process process = new Process())
            {
                process.StartInfo = info;
                try { process.Start(); } catch (Exception startError) { Log("ENV_AUTO_CONFIG_FAILED reason=start " + startError.Message); return; }
                bool exited = process.WaitForExit(90000);
                if (!exited) { try { process.Kill(); } catch { } Log("ENV_AUTO_CONFIG_FAILED exit=timeout"); return; }
                string stdout = process.StandardOutput.ReadToEnd();
                string stderr = process.StandardError.ReadToEnd();
                int code = process.ExitCode;
                string firstLine = FirstNonEmptyLine(stdout);
                if (code == 0)
                {
                    if (firstLine != null && firstLine.IndexOf("ENV_NOOP", StringComparison.Ordinal) >= 0) Log("ENV_NOOP mode=FirstRun");
                    else Log("ENV_FIRSTRUN_OK exit=0");
                }
                else Log("ENV_AUTO_CONFIG_FAILED exit=" + code + (string.IsNullOrEmpty(stderr) ? "" : " stderr=" + stderr.Trim().Replace('\r', ' ').Replace('\n', ' ')));
            }
        }
        catch (Exception failure) { Log("ENV_AUTO_CONFIG_FAILED error=" + failure.Message); }
    }

    private static string FirstNonEmptyLine(string text)
    {
        if (string.IsNullOrEmpty(text)) return null;
        foreach (string line in text.Split(new char[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
        {
            string trimmed = line.Trim();
            if (trimmed.Length > 0) return trimmed;
        }
        return null;
    }

    private static string BuildTopology(Selection selection)
    {
        return "logical=" + selection.LogicalCores
            + ",physical=" + selection.PhysicalCores
            + ",p=" + selection.PerformanceCores
            + ",e=" + selection.EfficiencyCores
            + ",amd=" + (selection.IsAmd ? "true" : "false");
    }

    private static void ApplyPriority(IntPtr process, string priority)
    {
        if (string.IsNullOrEmpty(priority)) return;
        uint value = 0;
        if (string.Equals(priority, "high", StringComparison.OrdinalIgnoreCase)) value = 0x00000080U;
        else if (string.Equals(priority, "above-normal", StringComparison.OrdinalIgnoreCase)) value = 0x00008000U;
        if (value == 0 || !SetPriorityClass(process, value)) return;
        Log("process priority=" + priority);
    }

    private static uint WaitFor(IntPtr process, uint milliseconds)
    {
        WaitForSingleObject(process, milliseconds);
        uint code;
        if (!GetExitCodeProcess(process, out code)) throw new InvalidOperationException("GetExitCodeProcess failed");
        return code;
    }

    private static ProcessInformation StartSuspended(string java, string arguments, string cwd)
    {
        StartupInfo info = new StartupInfo();
        info.cb = Marshal.SizeOf(typeof(StartupInfo));
        ProcessInformation process;
        StringBuilder commandLine = new StringBuilder("\"" + java + "\" " + arguments);
        bool ok = CreateProcess(java, commandLine, IntPtr.Zero, IntPtr.Zero, false, CreateSuspended, IntPtr.Zero, cwd, ref info, out process);
        if (!ok) throw new InvalidOperationException("CreateProcess failed: " + Marshal.GetLastWin32Error());
        ResumeThread(process.thread);
        CloseHandle(process.thread);
        return process;
    }

    private sealed class LogicalCpu { public int Group, Number, GlobalIndex; public double Load; }
    private sealed class CpuSelector
    {
        private sealed class Core { public int Efficiency; public readonly List<LogicalCpu> Threads = new List<LogicalCpu>(); public LogicalCpu Primary; }
        public static Selection Select()
        {
            try
            {
                List<Core> cores = ReadCores();
                List<LogicalCpu> allCpus = Flatten(cores);
                if (cores.Count == 0 || allCpus.Count == 0) return Fallback("no logical processor found");
                ApplyLoads(allCpus);
                Selection chosen = Choose(cores, allCpus, SafeIsAmd());
                return chosen ?? Fallback("no selectable primary core");
            }
            catch (Exception failure)
            {
                return Fallback(failure.Message);
            }
        }
        private static bool SafeIsAmd()
        {
            try { return CpuInfo.IsAmd(); }
            catch { return false; }
        }
        private static Selection Fallback(string reason)
        {
            int logical = Math.Max(Environment.ProcessorCount, 1);
            Selection fallback = new Selection();
            fallback.CpuIndex = 0; fallback.Group = 0; fallback.Load = 0.0; fallback.EfficiencyClass = 0;
            fallback.IsAmd = SafeIsAmd(); fallback.PhysicalCores = logical; fallback.LogicalCores = logical;
            fallback.PerformanceCores = logical; fallback.EfficiencyCores = 0; fallback.Fallback = true;
            Log("cpu select fallback reason=" + reason + " cpu=0 group=0 logical=" + logical);
            return fallback;
        }
        private static List<LogicalCpu> Flatten(List<Core> cores)
        {
            List<LogicalCpu> all = new List<LogicalCpu>();
            foreach (Core core in cores) all.AddRange(core.Threads);
            return all;
        }
        private static Selection Choose(List<Core> cores, List<LogicalCpu> allCpus, bool isAmd)
        {
            int performanceClass;
            int distinct = CountClasses(cores, out performanceClass);
            bool hybrid = !isAmd && distinct > 1;
            int count = cores.Count;
            int[] efficiency = new int[count];
            int[] groups = new int[count];
            int[] cpus = new int[count];
            double[] loads = new double[count];
            for (int index = 0; index < count; index++)
            {
                Core core = cores[index];
                LogicalCpu primary = core.Primary;
                efficiency[index] = core.Efficiency;
                groups[index] = primary == null ? 0 : primary.Group;
                cpus[index] = primary == null ? -1 : primary.Number;
                loads[index] = primary == null ? 2.0 : primary.Load;
            }
            int best = BestPrimaryIndex(hybrid, performanceClass, efficiency, groups, cpus, loads);
            if (best < 0) return null;
            return BuildSelection(cores[best], allCpus, cores, hybrid, performanceClass, isAmd);
        }
        private static Selection BuildSelection(Core best, List<LogicalCpu> allCpus, List<Core> cores, bool hybrid, int performanceClass, bool isAmd)
        {
            int performance = hybrid ? CountClass(cores, performanceClass) : cores.Count;
            LogicalCpu primary = best.Primary;
            Selection selection = new Selection();
            selection.CpuIndex = primary.Number; selection.Group = primary.Group; selection.Load = primary.Load;
            selection.EfficiencyClass = hybrid ? best.Efficiency : 0;
            selection.IsAmd = isAmd; selection.PhysicalCores = cores.Count; selection.LogicalCores = allCpus.Count;
            selection.PerformanceCores = performance; selection.EfficiencyCores = hybrid ? cores.Count - performance : 0;
            return selection;
        }
        // Windows PROCESSOR_RELATIONSHIP: a higher EfficiencyClass means higher performance (P core).
        private static int CountClasses(List<Core> cores, out int performanceClass)
        {
            bool[] present = new bool[256];
            int distinct = 0; performanceClass = 0;
            foreach (Core core in cores)
            {
                int klass = core.Efficiency;
                if (klass < 0 || klass >= 256 || present[klass]) continue;
                present[klass] = true; distinct++;
                if (distinct == 1 || klass > performanceClass) performanceClass = klass;
            }
            return distinct;
        }
        private static int CountClass(List<Core> cores, int klass)
        {
            int count = 0;
            foreach (Core core in cores) if (core.Efficiency == klass) count++;
            return count;
        }
        /// <summary>Pure policy: hybrid prefers performance-class primary threads; unified only sees per-core primary threads; lowest load wins, tie-break lowest (group,cpu).</summary>
        private static int BestPrimaryIndex(bool hybrid, int performanceClass, int[] efficiency, int[] group, int[] cpu, double[] load)
        {
            int best = -1;
            for (int index = 0; index < cpu.Length; index++)
            {
                if (cpu[index] < 0) continue;
                if (hybrid && efficiency[index] != performanceClass) continue;
                if (best < 0) { best = index; continue; }
                if (load[index] > load[best]) continue;
                if (load[index] == load[best] && group[index] > group[best]) continue;
                if (load[index] == load[best] && group[index] == group[best] && cpu[index] >= cpu[best]) continue;
                best = index;
            }
            return best;
        }
        private static List<Core> ReadCores()
        {
            List<Core> cores = new List<Core>();
            try
            {
                uint size = 0;
                GetLogicalProcessorInformationEx(0, IntPtr.Zero, ref size);
                IntPtr buffer = size > 0 ? Marshal.AllocHGlobal((int)size) : IntPtr.Zero;
                try { if (buffer != IntPtr.Zero && GetLogicalProcessorInformationEx(0, buffer, ref size)) ParseCores(buffer, (int)size, cores); }
                finally { if (buffer != IntPtr.Zero) Marshal.FreeHGlobal(buffer); }
            }
            catch { cores.Clear(); }
            return cores.Count == 0 ? FallbackCores() : cores;
        }
        private static List<Core> FallbackCores()
        {
            List<Core> cores = new List<Core>();
            int count = Math.Max(Environment.ProcessorCount, 1);
            for (int cpu = 0; cpu < count; cpu++)
            {
                Core core = new Core();
                LogicalCpu logical = new LogicalCpu();
                logical.Number = cpu; logical.GlobalIndex = cpu;
                core.Threads.Add(logical); core.Primary = logical; cores.Add(core);
            }
            return cores;
        }
        private static void ParseCores(IntPtr buffer, int total, List<Core> cores)
        {
            int offset = 0;
            while (offset + 8 <= total)
            {
                if (Marshal.ReadInt32(buffer, offset) != 0) break;
                int recordSize = Marshal.ReadInt32(buffer, offset + 4);
                if (recordSize < 32 || offset + recordSize > total) break;
                Core core = new Core(); core.Efficiency = Marshal.ReadByte(buffer, offset + 9);
                int groupCount = (int)(ushort)Marshal.ReadInt16(buffer, offset + 30);
                if (groupCount <= 0) groupCount = 1;
                if (groupCount > 64) groupCount = 64;
                for (int g = 0; g < groupCount; g++)
                {
                    int maskOffset = offset + 32 + g * GroupMaskStride();
                    if (maskOffset + GroupMaskStride() > offset + recordSize || maskOffset + GroupMaskStride() > total) break;
                    long mask = ReadMask(buffer, maskOffset);
                    int group = (int)(ushort)Marshal.ReadInt16(buffer, maskOffset + GroupOffsetInMask());
                    AddThreads(core, mask, group);
                }
                if (core.Threads.Count > 0) { core.Primary = PickPrimary(core.Threads); cores.Add(core); }
                offset += recordSize;
            }
        }
        private static LogicalCpu PickPrimary(List<LogicalCpu> threads)
        {
            LogicalCpu best = null;
            foreach (LogicalCpu cpu in threads)
            {
                if (best == null || cpu.GlobalIndex < best.GlobalIndex) best = cpu;
            }
            return best;
        }
        private static void AddThreads(Core core, long mask, int group)
        {
            for (int bit = 0; bit < 64; bit++)
            {
                if ((mask & (1L << bit)) == 0) continue;
                LogicalCpu logical = new LogicalCpu();
                logical.Group = group; logical.Number = bit; logical.GlobalIndex = group * 64 + bit; core.Threads.Add(logical);
            }
        }
        private static int GroupMaskStride() { return IntPtr.Size == 8 ? 16 : 12; }
        private static int GroupOffsetInMask() { return IntPtr.Size == 8 ? 8 : 4; }
        private static long ReadMask(IntPtr buffer, int offset) { return IntPtr.Size == 8 ? Marshal.ReadInt64(buffer, offset) : (long)(uint)Marshal.ReadInt32(buffer, offset); }
        private static double[] ReadLoads()
        {
            try
            {
                int count = Math.Max(Environment.ProcessorCount, 1);
                long[] first = ReadTimes(count); Thread.Sleep(350); long[] second = ReadTimes(count);
                int entries = Math.Min(first.Length, second.Length) / 3;
                double[] loads = new double[entries];
                for (int cpu = 0; cpu < entries; cpu++)
                {
                    long idle = second[cpu * 3] - first[cpu * 3];
                    long total = (second[cpu * 3 + 1] - first[cpu * 3 + 1]) + (second[cpu * 3 + 2] - first[cpu * 3 + 2]);
                    loads[cpu] = total > 0 ? Math.Max(0.0, Math.Min(1.0, 1.0 - (double)idle / total)) : 0.0;
                }
                return loads;
            }
            catch { return null; }
        }
        private static void ApplyLoads(List<LogicalCpu> cpus)
        {
            double[] loads = ReadLoads();
            if (loads == null) Log("cpu load sampling failed; falling back to lowest-index logical core");
            foreach (LogicalCpu cpu in cpus)
            {
                double load = 0.0;
                if (loads != null)
                {
                    int index = cpu.GlobalIndex;
                    if (index >= 0 && index < loads.Length) load = loads[index];
                    else if (cpu.Group == 0 && cpu.Number >= 0 && cpu.Number < loads.Length) load = loads[cpu.Number];
                    else load = 1.0;
                }
                cpu.Load = load;
            }
        }
        private static long[] ReadTimes(int count)
        {
            const int entrySize = 48;
            int bytes = Math.Max(count, 1) * entrySize;
            int returned = 0;
            IntPtr buffer = IntPtr.Zero;
            try
            {
                buffer = Marshal.AllocHGlobal(bytes);
                int status = NtQuerySystemInformation(ProcessorPerformanceClass, buffer, bytes, ref returned);
                if (status != 0 && returned > bytes)
                {
                    Marshal.FreeHGlobal(buffer); bytes = returned; buffer = Marshal.AllocHGlobal(bytes); returned = 0;
                    status = NtQuerySystemInformation(ProcessorPerformanceClass, buffer, bytes, ref returned);
                }
                if (status != 0) throw new InvalidOperationException("NtQuerySystemInformation failed: " + status);
                int entries = bytes / entrySize;
                if (returned > 0 && returned <= bytes) entries = returned / entrySize;
                if (entries <= 0) entries = bytes / entrySize;
                return ToTimeValues(buffer, entries);
            }
            finally { if (buffer != IntPtr.Zero) Marshal.FreeHGlobal(buffer); }
        }
        private static long[] ToTimeValues(IntPtr buffer, int entries)
        {
            long[] values = new long[entries * 3];
            for (int cpu = 0; cpu < entries; cpu++)
            {
                int offset = cpu * 48;
                values[cpu * 3] = Marshal.ReadInt64(buffer, offset);
                values[cpu * 3 + 1] = Marshal.ReadInt64(buffer, offset + 8);
                values[cpu * 3 + 2] = Marshal.ReadInt64(buffer, offset + 16);
            }
            return values;
        }
    }
    private static class ThreadPin
    {
        public static void PinMainThread(int processId, Selection selection, string jcmd)
        {
            try
            {
                if (selection == null) { Log("main ideal skipped: no cpu selection"); return; }
                int threadId;
                if (!TryFindMain(processId, jcmd, out threadId))
                {
                    Log("main thread not found (" + FindFailureDetail(jcmd) + "); ideal processor unchanged cpu=" + selection.CpuIndex + " group=" + selection.Group);
                    return;
                }
                IntPtr handle = OpenThread(ThreadSetInformation | ThreadQueryInformation, false, (uint)threadId);
                if (handle == IntPtr.Zero)
                {
                    Log("OpenThread failed for main nid=" + threadId + " win32=" + Marshal.GetLastWin32Error() + "; ideal processor unchanged");
                    return;
                }
                try { ApplyIdeal(handle, selection, threadId); }
                finally { CloseHandle(handle); }
            }
            catch (Exception failure)
            {
                Log("pin main thread failed: " + failure.Message + "; continuing");
            }
        }
        private static string FindFailureDetail(string jcmd)
        {
            return File.Exists(jcmd) ? "jcmd thread dump had no main" : "jcmd missing: " + jcmd;
        }
        private static void ApplyIdeal(IntPtr handle, Selection selection, int threadId)
        {
            int error;
            if (TrySetIdealProcessorEx(handle, selection.Group, selection.CpuIndex, out error))
            {
                string groupText = selection.Group == 0 ? string.Empty : " group=" + selection.Group;
                Log("main ideal nid=" + threadId + " cpu=" + selection.CpuIndex + groupText + " (all cores enabled)");
                return;
            }
            if (selection.Group == 0)
            {
                uint previous = SetThreadIdealProcessor(handle, (uint)selection.CpuIndex);
                if (previous == 0xFFFFFFFFU) Log("SetThreadIdealProcessorEx failed win32=" + error + "; SetThreadIdealProcessor fallback failed win32=" + Marshal.GetLastWin32Error() + " nid=" + threadId + "; ideal processor unchanged");
                else Log("main ideal nid=" + threadId + " cpu=" + selection.CpuIndex + " (all cores enabled, SetThreadIdealProcessor fallback)");
                return;
            }
            Log("SetThreadIdealProcessorEx failed group=" + selection.Group + " cpu=" + selection.CpuIndex + " nid=" + threadId + " win32=" + error + "; affinity and ideal processor unchanged");
        }
        private static bool TrySetIdealProcessorEx(IntPtr handle, int group, int cpu, out int error)
        {
            error = 0;
            if (group < 0 || group > ushort.MaxValue || cpu < 0 || cpu > 63) { error = 87; return false; }
            try
            {
                ProcessorNumber ideal = new ProcessorNumber();
                ideal.Group = (ushort)group; ideal.Number = (byte)cpu;
                ProcessorNumber previous;
                if (SetThreadIdealProcessorEx(handle, ref ideal, out previous)) return true;
                error = Marshal.GetLastWin32Error();
                return false;
            }
            catch (EntryPointNotFoundException) { error = 50; return false; }
            catch (DllNotFoundException) { error = 50; return false; }
        }
        private static bool TryFindMain(int processId, string jcmd, out int threadId)
        {
            threadId = 0;
            if (!File.Exists(jcmd)) return false;
            for (int poll = 0; poll < MaxJcmdPolls; poll++)
            {
                string text = RunJcmd(jcmd, processId);
                Match match = Regex.Match(text, "(?m)^\"main\".*?nid=(\\d+)");
                if (match.Success && int.TryParse(match.Groups[1].Value, out threadId)) return true;
                Thread.Sleep(300);
            }
            return false;
        }
        private static string RunJcmd(string jcmd, int processId)
        {
            try
            {
                ProcessStartInfo info = new ProcessStartInfo(jcmd, processId + " Thread.print");
                info.UseShellExecute = false;
                info.CreateNoWindow = true;
                info.RedirectStandardOutput = true;
                info.RedirectStandardError = true;
                using (Process process = Process.Start(info))
                {
                    string output = process.StandardOutput.ReadToEnd();
                    process.WaitForExit(5000);
                    return output;
                }
            }
            catch
            {
                return string.Empty;
            }
        }
    }
    private static class CpuInfo
    {
        private const string ProcessorKey = @"HARDWARE\DESCRIPTION\System\CentralProcessor\0";
        private static bool detected;
        private static bool amd;
        public static bool IsAmd()
        {
            if (!detected) { amd = DetectAmd(); detected = true; }
            return amd;
        }
        private static bool DetectAmd()
        {
            string combined = ((ReadRegistry("VendorIdentifier") ?? string.Empty) + " "
                    + (ReadRegistry("ProcessorNameString") ?? string.Empty) + " "
                    + (Environment.GetEnvironmentVariable("PROCESSOR_IDENTIFIER") ?? string.Empty)).ToUpperInvariant();
            return combined.Contains("AMD") || combined.Contains("RYZEN") || combined.Contains("EPYC") || combined.Contains("ATHLON")
                    || combined.Contains("THREADRIPPER") || combined.Contains("SEMPRON") || combined.Contains("OPTERON");
        }
        private static string ReadRegistry(string name)
        { try { object value = Registry.GetValue(@"HKEY_LOCAL_MACHINE\" + ProcessorKey, name, null); return value as string; } catch { return null; } }
    }
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool GetLogicalProcessorInformationEx(int relationType, IntPtr buffer, ref uint size);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool SetThreadIdealProcessorEx(IntPtr thread, ref ProcessorNumber idealProcessor, out ProcessorNumber previousIdealProcessor);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool CreateProcess(string application, StringBuilder commandLine, IntPtr processAttributes, IntPtr threadAttributes, bool inherit, uint flags, IntPtr environment, string currentDirectory, ref StartupInfo startup, out ProcessInformation process);
    [DllImport("kernel32.dll")] private static extern uint ResumeThread(IntPtr thread);
    [DllImport("kernel32.dll")] private static extern uint WaitForSingleObject(IntPtr handle, uint milliseconds);
    [DllImport("kernel32.dll")] private static extern bool GetExitCodeProcess(IntPtr process, out uint code);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern int MessageBoxW(IntPtr hWnd, string text, string caption, uint type);
    [DllImport("kernel32.dll")] private static extern bool CloseHandle(IntPtr handle);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern IntPtr OpenThread(uint access, bool inherit, uint id);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern uint SetThreadIdealProcessor(IntPtr thread, uint idealProcessor);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool SetPriorityClass(IntPtr process, uint priorityClass);
    [DllImport("ntdll.dll")] private static extern int NtQuerySystemInformation(int cls, IntPtr buffer, int length, ref int returned);
}
