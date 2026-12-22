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
        public string ArgFile;
        public string Cwd;
        public bool Silent;
        public bool Probe;
        public string Priority;
        public bool GameRootExplicit;
        public bool CheckArgFile;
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
            Log("root=" + options.GameRoot + " argfile=" + options.ArgFile);
            if (options.CheckArgFile) return CheckArgFile(options);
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
            else if (arg == "--argfile") options.ArgFile = Next(args, ref index);
            else if (arg == "--cwd") options.Cwd = Next(args, ref index);
            else if (arg == "--priority") options.Priority = Next(args, ref index);
            else if (arg == "--check-argfile") options.CheckArgFile = true;
            else if (arg == "--safe-mode") options.SafeMode = true;
            else if (arg == "--package-root") options.PackageRoot = Next(args, ref index);
            else if (arg == "--no-auto-config") options.NoAutoConfig = true;
            else if (arg == "--fallback-launch") options.FallbackLaunch = true;
        }
        options.GameRoot = Path.GetFullPath(CleanPath(options.GameRoot));
        if (!options.GameRootExplicit) options.GameRoot = LocateGameRoot(options.GameRoot);
        if (options.Java == null) options.Java = Path.Combine(options.GameRoot, JvmArgumentSanitizer.JavaDirName, "bin", options.Silent ? "javaw.exe" : "java.exe");
        if (options.ArgFile == null) options.ArgFile = FindArgFile(options.GameRoot);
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
            if (File.Exists(FindArgFile(full))) return full;
            if (fallback == null) fallback = full;
        }
        return fallback ?? start;
    }

    private static string FindArgFile(string gameRoot)
    {
        string simple = Path.Combine(gameRoot, "Miko_Simple.txt");
        if (File.Exists(simple)) return simple;
        string lite = Path.Combine(gameRoot, "Miko_Lite.txt");
        if (File.Exists(lite)) return lite;
        try
        {
            foreach (string file in Directory.GetFiles(gameRoot, "Miko_*.txt"))
            {
                try { if (File.ReadAllText(file).IndexOf("StarfarerLauncher", StringComparison.Ordinal) >= 0) return file; } catch { }
            }
        }
        catch { }
        string vmparams = Path.Combine(gameRoot, "vmparams");
        if (File.Exists(vmparams)) return vmparams;
        return simple;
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

    private static int CheckArgFile(Options options)
    {
        if (!File.Exists(options.ArgFile))
        {
            Log("argfile check failed: missing " + options.ArgFile + "；未找到启动参数文件（Miko_Simple.txt / Miko_Lite.txt / vmparams）。请运行“一键安装 / 修复”，或用 --argfile 指定。");
            return 1;
        }
        RequireJava(options);
        PreflightOtherLaunchFiles(options);
        bool safeMode = options.SafeMode || ReadSafeModeConfig(options.GameRoot);
        if (safeMode) Log("SAFE_MODE source=" + (options.SafeMode ? "cli" : "config"));
        Jdk25ProfileResult profile = Jdk25LaunchProfile.Build(File.ReadAllLines(options.ArgFile), options.GameRoot, safeMode, options.Java);
        int removed = profile.Replaced + profile.Sanitized;
        if (removed > 0) Log("ARG_SANITIZED removed=" + removed + " file=" + options.ArgFile);
        else Log("ARG_OK file=" + options.ArgFile);
        Log("PROFILE_ARGS profile=" + Jdk25LaunchProfile.ProfileId + " keptUser=" + profile.KeptUser + " addedDefaults=" + profile.AddedDefaults + " reordered=" + profile.Reordered + " heapMb=" + profile.HeapMb + " heapSource=" + profile.HeapSource + " gcSource=" + profile.GcSource + " replaced=" + profile.Replaced + " sanitized=" + profile.Sanitized + " lines=" + profile.Lines.Length + " safeMode=" + (safeMode ? "true" : "false") + (profile.HeapOutOfRange ? " heapWarn=" + profile.HeapNote : ""));
        if (safeMode) Log("SAFE_MODE applied=" + profile.SafeModeApplied.Length + " props=" + string.Join(",", profile.SafeModeApplied));
        string error;
        if (!JvmArgumentSanitizer.ValidateJvmArguments(profile.Lines, options.Java, out error))
        {
            Log("ARG_VALIDATE_FAILED file=" + options.ArgFile + " error=" + error + "；星核 JDK25 启动参数仍无法通过校验。原启动参数文件未被修改。");
            return 1;
        }
        return 0;
    }

    private static bool ReadSafeModeConfig(string gameRoot)
    {
        try
        {
            string[] candidates = new string[]
            {
                Path.Combine(gameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties"),
                Path.Combine(gameRoot, "config", "galaxy-kernel.properties")
            };
            foreach (string path in candidates)
            {
                if (!File.Exists(path)) continue;
                foreach (string raw in File.ReadAllLines(path))
                {
                    string line = raw.Trim();
                    if (line.Length == 0 || line.StartsWith("#")) continue;
                    if (line.StartsWith("safeMode=", StringComparison.Ordinal)) return line.Substring("safeMode=".Length).Trim() == "true";
                }
            }
        }
        catch { }
        return false;
    }

    private static JavaInfo RequireJava(Options options)
    {
        if (!File.Exists(options.Java))
        {
            throw new FileNotFoundException("java not found: " + options.Java + "；未找到 Java 25（需要 jdk-25\\bin\\java.exe）。请在星核控制台执行“一键安装 / 修复”，或将完整 JDK 25 解压到游戏根目录 jdk-25 后重试。", options.Java);
        }
        JavaInfo info = JvmArgumentSanitizer.InspectJava(options.Java);
        if (info == null || !info.VersionKnown)
        {
            string reason = info != null && info.TimedOut ? "探测超时" : "无法读取版本";
            Log("JAVA_VERSION unknown path=" + options.Java + " reason=" + reason);
            throw new InvalidOperationException("java probe failed: " + options.Java + "（" + reason + "）；无法探测 Java 版本，可能不是有效的 JDK、文件被占用或启动超时。请在星核控制台执行“一键安装 / 修复”，或重新安装 JDK 25 后重试。");
        }
        Log("JAVA_VERSION version=" + info.MajorVersion + " text=" + info.VersionText + " probeOk=" + info.PrintFlagsOk);
        if (!JvmArgumentSanitizer.IsSupportedJavaMajor(info.MajorVersion))
        {
            throw new InvalidOperationException("java too old: " + options.Java + " (detected Java " + info.MajorVersion + " \"" + info.VersionText + "\")；检测到旧 Java " + info.MajorVersion + "，本作需要 Java 25（JDK 25）。请在星核控制台执行“一键安装 / 修复”，或安装 JDK 25（jdk-25）后重试。");
        }
        if (!info.PrintFlagsOk || info.ProbeFailed) Log("JAVA_PROBE_WARN path=" + options.Java + "；JDK25 参数探针未完全成功，将使用静态保底规则；若启动仍报参数错误请修复/重装 JDK 25。");
        return info;
    }

    private static void PreflightOtherLaunchFiles(Options options)
    {
        List<string> files = new List<string>();
        try { foreach (string file in Directory.GetFiles(options.GameRoot, "Miko_*.txt")) files.Add(file); } catch { }
        AddExistingLaunchFile(files, Path.Combine(options.GameRoot, "vmparams"));
        AddExistingLaunchFile(files, Path.Combine(options.GameRoot, "fr.vmparams"));
        files.Sort(StringComparer.OrdinalIgnoreCase);
        string selected = null;
        try { selected = Path.GetFullPath(options.ArgFile); } catch { }
        foreach (string file in files)
        {
            string full;
            try { full = Path.GetFullPath(file); } catch { continue; }
            if (selected != null && string.Equals(full, selected, StringComparison.OrdinalIgnoreCase)) continue;
            PreflightOneLaunchFile(file, options);
        }
    }

    private static void AddExistingLaunchFile(List<string> files, string path)
    {
        if (File.Exists(path) && !files.Contains(path)) files.Add(path);
    }

    private static void PreflightOneLaunchFile(string file, Options options)
    {
        try
        {
            int removed;
            string[] cleaned = JvmArgumentSanitizer.SanitizeLines(File.ReadAllLines(file), options.Java, out removed);
            string error;
            bool valid = JvmArgumentSanitizer.ValidateJvmArguments(cleaned, options.Java, out error);
            Log("ARG_PREFLIGHT file=" + file + " removed=" + removed + " status=" + (valid ? "OK" : "INVALID"));
            if (removed > 0) Log("JDK25 参数预检：其他启动参数文件 " + Path.GetFileName(file) + " 含 " + removed + " 个冲突参数；原文件保持不变，启动器不会修改它。");
            if (!valid) Log("ARG_PREFLIGHT_WARN file=" + file + " error=" + error + "；该文件仍有无法自动净化的参数（原文件未修改），启动器不会使用它。");
        }
        catch (Exception failure)
        {
            Log("ARG_PREFLIGHT_WARN file=" + file + "；读取/预检失败: " + failure.Message);
        }
    }

    private static string PrepareArgFile(Options options, out string tempPath)
    {
        bool safeMode = options.SafeMode || ReadSafeModeConfig(options.GameRoot);
        if (safeMode) Log("SAFE_MODE source=" + (options.SafeMode ? "cli" : "config"));
        Jdk25ProfileResult profile = Jdk25LaunchProfile.Build(File.ReadAllLines(options.ArgFile), options.GameRoot, safeMode, options.Java);
        tempPath = Path.Combine(Path.GetTempPath(), "galaxy-kernel-args-" + Process.GetCurrentProcess().Id + "-" + Guid.NewGuid().ToString("N") + ".txt");
        File.WriteAllLines(tempPath, profile.Lines, new UTF8Encoding(false));
        Log("PROFILE_ARGS profile=" + Jdk25LaunchProfile.ProfileId + " keptUser=" + profile.KeptUser + " addedDefaults=" + profile.AddedDefaults + " reordered=" + profile.Reordered + " heapMb=" + profile.HeapMb + " heapSource=" + profile.HeapSource + " gcSource=" + profile.GcSource + " replaced=" + profile.Replaced + " sanitized=" + profile.Sanitized + " lines=" + profile.Lines.Length + " safeMode=" + (safeMode ? "true" : "false") + (profile.HeapOutOfRange ? " heapWarn=" + profile.HeapNote : ""));
        if (profile.Replaced > 0 || profile.Sanitized > 0) Log("JDK25 参数配置：已生成星核自有启动参数（替换 " + profile.Replaced + " 行、净化 " + profile.Sanitized + " 项），原文件保持不变：" + options.ArgFile);
        if (safeMode) Log("SAFE_MODE applied=" + profile.SafeModeApplied.Length + " props=" + string.Join(",", profile.SafeModeApplied));
        return tempPath;
    }

    private static void CleanupTempArgFile(string tempPath)
    {
        if (tempPath == null) return;
        try { File.Delete(tempPath); } catch { }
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
        if (!File.Exists(Path.Combine(options.GameRoot, "starsector-core", "starfarer_obf.jar"))) throw new DirectoryNotFoundException("game root not found: " + options.GameRoot + " (run GalaxyKernelCore.exe, choose Starsector root, or launch from game root)；未找到有效的 Starsector 游戏根（需要 starsector-core\\starfarer_obf.jar），请用星核控制台选择游戏根目录后重试。");
        EnsureEnvironment(options);
        if (!File.Exists(options.Java)) throw new FileNotFoundException("java not found: " + options.Java + "；未找到 Java 25（需要 jdk-25\\bin\\java.exe）。请在星核控制台执行“一键安装 / 修复”，或将完整 JDK 25 解压到游戏根目录 jdk-25 后重试。", options.Java);
        if (!File.Exists(options.ArgFile)) throw new FileNotFoundException("argfile not found: " + options.ArgFile + " (install Miko prerequisite or check --game-root)；未找到启动参数文件（Miko_Simple.txt / Miko_Lite.txt / vmparams）。请运行“一键安装 / 修复”生成，或使用 --argfile 指定后重试。", options.ArgFile);
        if (!Directory.Exists(options.Cwd)) throw new DirectoryNotFoundException(options.Cwd + "；未找到 starsector-core 工作目录。请确认游戏根目录完整，或运行“一键安装 / 修复”。");
        RequireJava(options);
        PreflightOtherLaunchFiles(options);
        string jcmd = Path.Combine(Path.GetDirectoryName(options.Java), "jcmd.exe");
        string topology = BuildTopology(selection);
        Log("topology=" + topology);
        string tempArgFile = null;
        try
        {
            string effectiveArgFile = PrepareArgFile(options, out tempArgFile);
            string error;
            if (!JvmArgumentSanitizer.ValidateJvmArguments(File.ReadAllLines(effectiveArgFile), options.Java, out error))
                throw new InvalidOperationException("argfile validation failed: " + error + "；星核 JDK25 启动参数未通过校验，已取消启动。请运行“一键安装 / 修复”；原启动参数文件未被修改。");
            ProcessInformation process = StartSuspended(options.Java, "-Dstarsector.galaxy.topology=" + topology + " @\"" + effectiveArgFile + "\"", options.Cwd);
            ApplyPriority(process.process, options.Priority);
            try { ThreadPin.PinMainThread(process.processId, selection, jcmd); }
            catch (Exception pinFailure) { Log("pin main thread failed: " + pinFailure.Message + "; continuing"); }
            uint exitCode = WaitFor(process.process, 0xFFFFFFFF);
            CloseHandle(process.process);
            Log("game exit=" + exitCode);
            if (exitCode != 0 && !options.Probe) ShowCrashAlert(options, exitCode);
            return unchecked((int)exitCode);
        }
        finally { CleanupTempArgFile(tempArgFile); }
    }

    private static void EnsureEnvironment(Options options)
    {
        try
        {
            if (options.CheckArgFile) return;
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