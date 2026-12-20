using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using Microsoft.Win32;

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
    }

    private static int Main(string[] args)
    {
        try
        {
            Options options = ParseOptions(args);
            ConfigureLog(options.GameRoot);
            Log("root=" + options.GameRoot + " argfile=" + options.ArgFile);
            Selection selection = CpuSelector.Select();
            if (selection.IsAmd)
                Log(string.Format("selected cpu={0} group={1} load={2:F3} AMD unified physical={3} logical={4}", selection.CpuIndex, selection.Group, selection.Load, selection.PhysicalCores, selection.LogicalCores));
            else
                Log(string.Format("selected cpu={0} efficiency={1} load={2:F3} P={3} E={4}{5}", selection.CpuIndex, selection.EfficiencyClass, selection.Load, selection.PerformanceCores, selection.EfficiencyCores, selection.Group == 0 ? string.Empty : " group=" + selection.Group));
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

    private static Options ParseOptions(string[] args)
    {
        Options options = new Options();
        options.GameRoot = Path.GetDirectoryName(typeof(GalaxyKernelLauncher).Assembly.Location);
        for (int index = 0; index < args.Length; index++)
        {
            string arg = args[index];
            if (arg == "--silent") options.Silent = true;
            else if (arg == "--probe") options.Probe = true;
            else if (arg == "--game-root") { options.GameRoot = Next(args, ref index); options.GameRootExplicit = true; }
            else if (arg == "--java") options.Java = Next(args, ref index);
            else if (arg == "--argfile") options.ArgFile = Next(args, ref index);
            else if (arg == "--cwd") options.Cwd = Next(args, ref index);
            else if (arg == "--priority") options.Priority = Next(args, ref index);
        }
        options.GameRoot = Path.GetFullPath(CleanPath(options.GameRoot));
        if (!options.GameRootExplicit) options.GameRoot = LocateGameRoot(options.GameRoot);
        if (options.Java == null) options.Java = Path.Combine(options.GameRoot, "jdk-28+13", "bin", options.Silent ? "javaw.exe" : "java.exe");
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

    private static int Launch(Options options, Selection selection)
    {
        if (!File.Exists(Path.Combine(options.GameRoot, "starsector-core", "starfarer_obf.jar"))) throw new DirectoryNotFoundException("game root not found: " + options.GameRoot + " (run GalaxyKernelCore.exe, choose Starsector root, or launch from game root)");
        if (!File.Exists(options.Java)) throw new FileNotFoundException("java not found: " + options.Java, options.Java);
        if (!File.Exists(options.ArgFile)) throw new FileNotFoundException("argfile not found: " + options.ArgFile + " (install Miko prerequisite or check --game-root)", options.ArgFile);
        if (!Directory.Exists(options.Cwd)) throw new DirectoryNotFoundException(options.Cwd);
        string jcmd = Path.Combine(Path.GetDirectoryName(options.Java), "jcmd.exe");
        ProcessInformation process = StartSuspended(options.Java, "@\"" + options.ArgFile + "\"", options.Cwd);
        ApplyPriority(process.process, options.Priority);
        ThreadPin.PinMainThread(process.processId, selection, jcmd);
        uint exitCode = WaitFor(process.process, 0xFFFFFFFF);
        CloseHandle(process.process);
        Log("game exit=" + exitCode);
        return unchecked((int)exitCode);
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
        private sealed class Core { public int Efficiency; public readonly List<LogicalCpu> Threads = new List<LogicalCpu>(); }
        public static Selection Select()
        {
            List<Core> cores = ReadCores();
            List<LogicalCpu> allCpus = new List<LogicalCpu>();
            foreach (Core core in cores) allCpus.AddRange(core.Threads);
            if (allCpus.Count == 0) throw new InvalidOperationException("no logical processor found");
            ApplyLoads(allCpus);
            if (CpuInfo.IsAmd()) return SelectUnified(cores.Count, allCpus);
            return SelectPerformanceClass(cores, allCpus);
        }
        private static Selection SelectUnified(int physical, List<LogicalCpu> allCpus)
        {
            Selection best = null;
            foreach (LogicalCpu cpu in allCpus)
            {
                if (best != null && cpu.Load >= best.Load) continue;
                Selection candidate = new Selection(); candidate.CpuIndex = cpu.Number; candidate.Group = cpu.Group; candidate.Load = cpu.Load;
                candidate.IsAmd = true; candidate.PhysicalCores = physical; candidate.LogicalCores = allCpus.Count;
                best = candidate;
            }
            if (best == null) throw new InvalidOperationException("no logical processor found");
            best.PerformanceCores = physical;
            return best;
        }
        private static Selection SelectPerformanceClass(List<Core> cores, List<LogicalCpu> allCpus)
        {
            int pClass = FindPerformanceClass(cores); Selection best = null; int pCount = 0, eCount = 0;
            foreach (Core core in cores)
            {
                if (core.Efficiency == pClass) pCount++; else eCount++;
                if (core.Efficiency != pClass) continue;
                Selection candidate = BestThread(core);
                if (best == null || candidate.Load < best.Load) best = candidate;
            }
            if (best == null) throw new InvalidOperationException("no performance core found");
            best.PerformanceCores = pCount; best.EfficiencyCores = eCount;
            best.PhysicalCores = cores.Count; best.LogicalCores = allCpus.Count;
            return best;
        }
        private static int FindPerformanceClass(List<Core> cores)
        {
            int bestClass = 0;
            double bestThreads = -1.0;
            for (int klass = 0; klass < 256; klass++)
            {
                int count = 0;
                long bits = 0;
                foreach (Core core in cores)
                {
                    if (core.Efficiency != klass) continue;
                    count++; bits += core.Threads.Count;
                }
                if (count == 0) continue;
                double threadsPerCore = (double)bits / count;
                if (threadsPerCore > bestThreads) { bestThreads = threadsPerCore; bestClass = klass; }
            }
            return bestClass;
        }
        private static Selection BestThread(Core core)
        {
            Selection best = null;
            foreach (LogicalCpu cpu in core.Threads)
            {
                if (best != null && cpu.Load >= best.Load) continue;
                Selection candidate = new Selection(); candidate.CpuIndex = cpu.Number; candidate.Group = cpu.Group; candidate.Load = cpu.Load;
                candidate.EfficiencyClass = core.Efficiency;
                best = candidate;
            }
            if (best == null) throw new InvalidOperationException("empty core mask");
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
                core.Threads.Add(logical); cores.Add(core);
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
                int groupCount = Math.Max((int)(ushort)Marshal.ReadInt16(buffer, offset + 30), 1);
                for (int g = 0; g < groupCount; g++)
                {
                    int maskOffset = offset + 32 + g * GroupMaskStride();
                    if (maskOffset + GroupMaskStride() > offset + recordSize) break;
                    if (maskOffset + GroupMaskStride() > total) break;
                    long mask = ReadMask(buffer, maskOffset);
                    int group = (int)(ushort)Marshal.ReadInt16(buffer, maskOffset + GroupOffsetInMask());
                    AddThreads(core, mask, group);
                }
                if (core.Threads.Count > 0) cores.Add(core);
                offset += recordSize;
            }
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
            int threadId;
            if (!TryFindMain(processId, jcmd, out threadId)) { Log("main thread not found; affinity unchanged"); return; }
            IntPtr handle = OpenThread(ThreadSetInformation | ThreadQueryInformation, false, (uint)threadId);
            if (handle == IntPtr.Zero) { Log("OpenThread failed for main nid=" + threadId); return; }
            try
            {
                if (TrySetIdealProcessorEx(handle, selection.Group, selection.CpuIndex))
                {
                    string groupText = selection.Group == 0 ? string.Empty : " group=" + selection.Group;
                    Log("main ideal nid=" + threadId + " cpu=" + selection.CpuIndex + groupText + " (all cores enabled)");
                    return;
                }
                if (selection.Group == 0)
                {
                    uint previous = SetThreadIdealProcessor(handle, (uint)selection.CpuIndex);
                    Log(previous == 0xFFFFFFFFU ? "SetThreadIdealProcessor failed nid=" + threadId : "main ideal nid=" + threadId + " cpu=" + selection.CpuIndex + " (all cores enabled)");
                }
                else Log("SetThreadIdealProcessorEx failed group=" + selection.Group + " cpu=" + selection.CpuIndex + " nid=" + threadId + "; affinity unchanged");
            }
            finally { CloseHandle(handle); }
        }
        private static bool TrySetIdealProcessorEx(IntPtr handle, int group, int cpu)
        {
            try
            {
                ProcessorNumber ideal = new ProcessorNumber();
                ideal.Group = (ushort)group; ideal.Number = (byte)cpu;
                ProcessorNumber previous;
                return SetThreadIdealProcessorEx(handle, ref ideal, out previous);
            }
            catch (EntryPointNotFoundException) { return false; }
            catch (DllNotFoundException) { return false; }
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
    [DllImport("kernel32.dll")] private static extern bool CloseHandle(IntPtr handle);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern IntPtr OpenThread(uint access, bool inherit, uint id);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern uint SetThreadIdealProcessor(IntPtr thread, uint idealProcessor);
    [DllImport("kernel32.dll", SetLastError = true)] private static extern bool SetPriorityClass(IntPtr process, uint priorityClass);
    [DllImport("ntdll.dll")] private static extern int NtQuerySystemInformation(int cls, IntPtr buffer, int length, ref int returned);
}
