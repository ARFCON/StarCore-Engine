using System;
using System.Runtime.InteropServices;

namespace GalaxyKernelCore
{
    internal static class CpuStats
    {
        private const int ProcessorPerformanceClass = 8;
        private static long[] lastTimes;
        private static double lastRemaining;

        [DllImport("ntdll.dll")] private static extern int NtQuerySystemInformation(int cls, IntPtr buffer, int length, ref int returned);
        [DllImport("kernel32.dll")] private static extern bool GetLogicalProcessorInformationEx(int relationType, IntPtr buffer, ref uint size);

        public static string Topology()
        {
            uint size = 0;
            GetLogicalProcessorInformationEx(0, IntPtr.Zero, ref size);
            if (size == 0) return "unknown";
            IntPtr buffer = Marshal.AllocHGlobal((int)size);
            try
            {
                if (!GetLogicalProcessorInformationEx(0, buffer, ref size)) return "unknown";
                int[] cores = new int[256];
                int[] threads = new int[256];
                int offset = 0;
                while (offset < size)
                {
                    int recordSize = Marshal.ReadInt32(buffer, offset + 4);
                    if (recordSize <= 0) break;
                    int eff = Marshal.ReadByte(buffer, offset + 9);
                    long mask = Marshal.ReadInt64(buffer, offset + 32);
                    int bits = 0;
                    for (int cpu = 0; cpu < 64; cpu++) if ((mask & (1L << cpu)) != 0) bits++;
                    if (eff >= 0 && eff < 256) { cores[eff]++; threads[eff] += bits; }
                    offset += recordSize;
                }
                int perfClass = -1;
                double best = -1;
                for (int klass = 0; klass < 256; klass++)
                {
                    if (cores[klass] == 0) continue;
                    double avg = (double)threads[klass] / cores[klass];
                    if (avg > best) { best = avg; perfClass = klass; }
                }
                int p = 0, e = 0;
                for (int klass = 0; klass < 256; klass++)
                {
                    if (cores[klass] == 0) continue;
                    if (klass == perfClass) p = cores[klass]; else e += cores[klass];
                }
                return string.Format("P={0} E={1} logical={2}", p, e, Environment.ProcessorCount);
            }
            finally
            {
                Marshal.FreeHGlobal(buffer);
            }
        }

        public static double RemainingPercent()
        {
            int count = Environment.ProcessorCount;
            int size = count * 48;
            IntPtr buffer = Marshal.AllocHGlobal(size);
            try
            {
                int returned = 0;
                int status = NtQuerySystemInformation(ProcessorPerformanceClass, buffer, size, ref returned);
                if (status != 0) return lastRemaining;
                long[] current = new long[count * 3];
                for (int cpu = 0; cpu < count; cpu++)
                {
                    int offset = cpu * 48;
                    current[cpu * 3] = Marshal.ReadInt64(buffer, offset);
                    current[cpu * 3 + 1] = Marshal.ReadInt64(buffer, offset + 8);
                    current[cpu * 3 + 2] = Marshal.ReadInt64(buffer, offset + 16);
                }
                if (lastTimes != null && lastTimes.Length == current.Length)
                {
                    long idle = 0, total = 0;
                    for (int cpu = 0; cpu < count; cpu++)
                    {
                        idle += current[cpu * 3] - lastTimes[cpu * 3];
                        total += (current[cpu * 3 + 1] - lastTimes[cpu * 3 + 1])
                                + (current[cpu * 3 + 2] - lastTimes[cpu * 3 + 2]);
                    }
                    if (total > 0) lastRemaining = Math.Max(0.0, Math.Min(100.0, idle * 100.0 / total));
                }
                lastTimes = current;
                return lastRemaining;
            }
            finally
            {
                Marshal.FreeHGlobal(buffer);
            }
        }
    }
}
