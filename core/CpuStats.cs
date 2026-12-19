using System;
using System.Runtime.InteropServices;

namespace GalaxyKernelCore
{
    internal static class CpuStats
    {
        private static readonly object Sync = new object();
        private static ulong lastIdle;
        private static ulong lastKernel;
        private static ulong lastUser;
        private static bool hasLast;
        private static double lastRemaining;

        [StructLayout(LayoutKind.Sequential)]
        private struct FileTime
        {
            public uint Low;
            public uint High;
        }

        [DllImport("kernel32.dll", SetLastError = true)]
        private static extern bool GetSystemTimes(out FileTime idle, out FileTime kernel, out FileTime user);

        public static string Topology()
        {
            try
            {
                return CpuTopology.Summary();
            }
            catch
            {
                return "unknown";
            }
        }

        public static double RemainingPercent()
        {
            lock (Sync)
            {
                FileTime idleTime;
                FileTime kernelTime;
                FileTime userTime;
                if (!GetSystemTimes(out idleTime, out kernelTime, out userTime)) return lastRemaining;
                ulong idle = ToUInt64(idleTime);
                ulong kernel = ToUInt64(kernelTime);
                ulong user = ToUInt64(userTime);
                if (hasLast)
                {
                    ulong idleDelta = idle >= lastIdle ? idle - lastIdle : 0;
                    ulong kernelDelta = kernel >= lastKernel ? kernel - lastKernel : 0;
                    ulong userDelta = user >= lastUser ? user - lastUser : 0;
                    ulong total = kernelDelta + userDelta;
                    if (total > 0)
                    {
                        double value = (double)idleDelta * 100.0 / total;
                        lastRemaining = Math.Max(0.0, Math.Min(100.0, value));
                    }
                }
                lastIdle = idle;
                lastKernel = kernel;
                lastUser = user;
                hasLast = true;
                return lastRemaining;
            }
        }

        private static ulong ToUInt64(FileTime time)
        {
            return ((ulong)time.High << 32) | time.Low;
        }
    }
}
