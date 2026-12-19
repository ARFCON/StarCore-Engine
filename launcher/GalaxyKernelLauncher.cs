using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;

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

    private sealed class Selection
    {
        public int CpuIndex;
        public int EfficiencyClass;
        public double Load;
        public int PerformanceCores;
        public int EfficiencyCores;
    }

    private static int Main(string[] args)
    {
        try
        {
            Options options = ParseOptions(args);
            ConfigureLog(options.GameRoot);
            Selection selection = CpuSelector.Select();
            Log(string.Format("selected cpu={0} efficiency={1} load={2:F3} P={3} E={4}", selection.CpuIndex, selection.EfficiencyClass, selection.Load, selection.PerformanceCores, selection.EfficiencyCores));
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
            else if (arg == "--game-root") options.GameRoot = Next(args, ref index);
            else if (arg == "--java") options.Java = Next(args, ref index);
            else if (arg == "--argfile") options.ArgFile = Next(args, ref index);
            else if (arg == "--cwd") options.Cwd = Next(args, ref index);
            else if (arg == "--priority") options.Priority = Next(args, ref index);
        }
        options.GameRoot = Path.GetFullPath(CleanPath(options.GameRoot));
        if (options.Java == null) options.Java = Path.Combine(options.GameRoot, "jdk-28+13", "bin", options.Silent ? "javaw.exe" : "java.exe");
        if (options.ArgFile == null) options.ArgFile = Path.Combine(options.GameRoot, "Miko_Simple.txt");
        if (options.Cwd == null) options.Cwd = Path.Combine(options.GameRoot, "starsector-core");
        return options;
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
        if (!File.Exists(options.Java)) throw new FileNotFoundException("java not found", options.Java);
        if (!File.Exists(options.ArgFile)) throw new FileNotFoundException("argfile not found", options.ArgFile);
        if (!Directory.Exists(options.Cwd)) throw new DirectoryNotFoundException(options.Cwd);
        string jcmd = Path.Combine(Path.GetDirectoryName(options.Java), "jcmd.exe");
        ProcessInformation process = StartSuspended(options.Java, "@\"" + options.ArgFile + "\"", options.Cwd);
        ApplyPriority(process.process, options.Priority);
        ThreadPin.PinMainThread(process.processId, selection.CpuIndex, jcmd);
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

    private sealed class CpuSelector
    {
        private sealed class Core
        {
            public int Efficiency;
            public long Mask;
        }

        public static Selection Select()
        {
            List<Core> cores = ReadCores();
            double[] loads = ReadLoads();
            int pClass = SelectPerformanceClass(cores);
            Selection best = null;
            int pCount = 0, eCount = 0;
            foreach (Core core in cores)
            {
                if (core.Efficiency == pClass) pCount++; else eCount++;
                if (core.Efficiency != pClass) continue;
                Selection candidate = BestThread(core, loads, cores);
                candidate.PerformanceCores = 0;
                if (best == null || candidate.Load < best.Load) best = candidate;
            }
            if (best == null) throw new InvalidOperationException("no performance core found");
            best.PerformanceCores = pCount;
            best.EfficiencyCores = eCount;
            return best;
        }

        private static int SelectPerformanceClass(List<Core> cores)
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
                    count++;
                    bits += BitCount(core.Mask);
                }
                if (count == 0) continue;
                double threadsPerCore = (double)bits / count;
                if (threadsPerCore > bestThreads) { bestThreads = threadsPerCore; bestClass = klass; }
            }
            return bestClass;
        }

        private static int BitCount(long mask)
        {
            int count = 0;
            for (int cpu = 0; cpu < 64; cpu++) if ((mask & (1L << cpu)) != 0) count++;
            return count;
        }

        private static Selection BestThread(Core core, double[] loads, List<Core> all)
        {
            Selection best = null;
            for (int cpu = 0; cpu < 64; cpu++)
            {
                if ((core.Mask & (1L << cpu)) == 0) continue;
                Selection candidate = new Selection();
                candidate.CpuIndex = cpu;
                candidate.Load = cpu < loads.Length ? loads[cpu] : 0.0;
                candidate.EfficiencyClass = core.Efficiency;
                if (best == null || candidate.Load < best.Load) best = candidate;
            }
            if (best == null) throw new InvalidOperationException("empty core mask");
            return best;
        }

        private static List<Core> ReadCores()
        {
            uint size = 0;
            GetLogicalProcessorInformationEx(0, IntPtr.Zero, ref size);
            IntPtr buffer = Marshal.AllocHGlobal((int)size);
            try
            {
                if (!GetLogicalProcessorInformationEx(0, buffer, ref size)) throw new InvalidOperationException("GetLogicalProcessorInformationEx failed");
                List<Core> cores = new List<Core>();
                int offset = 0;
                while (offset < size)
                {
                    int recordSize = Marshal.ReadInt32(buffer, offset + 4);
                    if (recordSize <= 0) break;
                    Core core = new Core();
                    core.Efficiency = Marshal.ReadByte(buffer, offset + 9);
                    core.Mask = Marshal.ReadInt64(buffer, offset + 32);
                    cores.Add(core);
                    offset += recordSize;
                }
                return cores;
            }
            finally
            {
                Marshal.FreeHGlobal(buffer);
            }
        }

        private static double[] ReadLoads()
        {
            int count = Environment.ProcessorCount;
            long[] first = ReadTimes(count);
            Thread.Sleep(350);
            long[] second = ReadTimes(count);
            double[] loads = new double[count];
            for (int cpu = 0; cpu < count; cpu++)
            {
                long idle = second[cpu * 3] - first[cpu * 3];
                long total = (second[cpu * 3 + 1] - first[cpu * 3 + 1]) + (second[cpu * 3 + 2] - first[cpu * 3 + 2]);
                loads[cpu] = total > 0 ? Math.Max(0.0, Math.Min(1.0, 1.0 - (double)idle / total)) : 0.0;
            }
            return loads;
        }

        private static long[] ReadTimes(int count)
        {
            int size = count * 48;
            IntPtr buffer = Marshal.AllocHGlobal(size);
            try
            {
                int returned = 0;
                int status = NtQuerySystemInformation(ProcessorPerformanceClass, buffer, size, ref returned);
                if (status != 0) throw new InvalidOperationException("NtQuerySystemInformation failed: " + status);
                long[] values = new long[count * 3];
                for (int cpu = 0; cpu < count; cpu++)
                {
                    int offset = cpu * 48;
                    values[cpu * 3] = Marshal.ReadInt64(buffer, offset);
                    values[cpu * 3 + 1] = Marshal.ReadInt64(buffer, offset + 8);
                    values[cpu * 3 + 2] = Marshal.ReadInt64(buffer, offset + 16);
                }
                return values;
            }
            finally
            {
                Marshal.FreeHGlobal(buffer);
            }
        }
    }

    private static class ThreadPin
    {
        public static void PinMainThread(int processId, int cpu, string jcmd)
        {
            int threadId;
            if (!TryFindMain(processId, jcmd, out threadId))
            {
                Log("main thread not found; affinity unchanged");
                return;
            }
            IntPtr handle = OpenThread(ThreadSetInformation | ThreadQueryInformation, false, (uint)threadId);
            if (handle == IntPtr.Zero)
            {
                Log("OpenThread failed for main nid=" + threadId);
                return;
            }
            try
            {
                uint previous = SetThreadIdealProcessor(handle, (uint)cpu);
                Log(previous == 0xFFFFFFFFU ? "SetThreadIdealProcessor failed nid=" + threadId : "main ideal nid=" + threadId + " cpu=" + cpu + " (all cores enabled)");
            }
            finally
            {
                CloseHandle(handle);
            }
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

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool GetLogicalProcessorInformationEx(int relationType, IntPtr buffer, ref uint size);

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
