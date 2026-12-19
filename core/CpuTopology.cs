using System;
using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace GalaxyKernelCore
{
    internal sealed class CpuTopologyInfo
    {
        public string Vendor;
        public string ProcessorName;
        public bool IsAmd;
        public bool IsHybrid;
        public int PhysicalCores;
        public int LogicalCores;
        public int PerformanceCores;
        public int EfficiencyCores;
        public int ProcessorGroups;

        public string Summary()
        {
            if (IsHybrid)
            {
                return string.Format("P={0} E={1} logical={2}", PerformanceCores, EfficiencyCores, LogicalCores);
            }
            return string.Format("物理核={0} 逻辑核={1} 统一架构", PhysicalCores, LogicalCores);
        }
    }

    internal static class CpuTopology
    {
        private const int RelationProcessorCore = 0;
        private const string ProcessorRegistryPath =
                @"HKEY_LOCAL_MACHINE\HARDWARE\DESCRIPTION\System\CentralProcessor\0";
        private static readonly object Sync = new object();
        private static CpuTopologyInfo cached;
        private static bool vendorKnown;
        private static bool amdDetected;
        private static string cachedVendor;
        private static string cachedName;

        [DllImport("kernel32.dll", SetLastError = true)]
        private static extern bool GetLogicalProcessorInformationEx(int relationType, IntPtr buffer, ref uint size);

        public static CpuTopologyInfo Read()
        {
            lock (Sync)
            {
                EnsureVendor();
                if (cached == null)
                {
                    cached = BuildInfo();
                }
                return cached;
            }
        }

        public static bool IsAmd()
        {
            lock (Sync)
            {
                EnsureVendor();
                return amdDetected;
            }
        }

        public static string Vendor()
        {
            lock (Sync)
            {
                EnsureVendor();
                return cachedVendor;
            }
        }

        public static string ProcessorName()
        {
            lock (Sync)
            {
                EnsureVendor();
                return cachedName;
            }
        }

        public static string Summary()
        {
            return Read().Summary();
        }

        private static void EnsureVendor()
        {
            if (vendorKnown) return;
            string vendor = ReadRegistry("VendorIdentifier");
            string name = ReadRegistry("ProcessorNameString");
            string identifier = Environment.GetEnvironmentVariable("PROCESSOR_IDENTIFIER");
            string combined = ((vendor == null ? string.Empty : vendor) + " "
                    + (name == null ? string.Empty : name) + " "
                    + (identifier == null ? string.Empty : identifier)).ToUpperInvariant();
            amdDetected = combined.Contains("AMD")
                    || combined.Contains("RYZEN")
                    || combined.Contains("EPYC")
                    || combined.Contains("ATHLON")
                    || combined.Contains("THREADRIPPER")
                    || combined.Contains("SEMPRON")
                    || combined.Contains("OPTERON");
            cachedVendor = !string.IsNullOrEmpty(vendor) ? vendor : ExtractVendor(identifier);
            cachedName = !string.IsNullOrEmpty(name) ? name : (identifier == null ? "unknown" : identifier);
            vendorKnown = true;
        }

        private static string ExtractVendor(string identifier)
        {
            if (string.IsNullOrEmpty(identifier)) return "unknown";
            int comma = identifier.LastIndexOf(',');
            if (comma >= 0 && comma + 1 < identifier.Length)
            {
                return identifier.Substring(comma + 1).Trim();
            }
            return identifier.Trim();
        }

        private static string ReadRegistry(string valueName)
        {
            try
            {
                object value = Registry.GetValue(ProcessorRegistryPath, valueName, null);
                string text = value as string;
                if (!string.IsNullOrEmpty(text)) return text.Trim();
            }
            catch
            {
            }
            return null;
        }

        private static CpuTopologyInfo BuildInfo()
        {
            EnsureVendor();
            CpuTopologyInfo info = new CpuTopologyInfo();
            info.IsAmd = amdDetected;
            info.Vendor = cachedVendor;
            info.ProcessorName = cachedName;
            ReadCoreRecords(info);
            if (info.PhysicalCores <= 0 || info.LogicalCores <= 0)
            {
                int fallback = Math.Max(Environment.ProcessorCount, 1);
                info.PhysicalCores = fallback;
                info.LogicalCores = fallback;
                info.ProcessorGroups = 1;
                info.IsHybrid = false;
                info.PerformanceCores = fallback;
                info.EfficiencyCores = 0;
            }
            return info;
        }

        private static void ReadCoreRecords(CpuTopologyInfo info)
        {
            uint size = 0;
            GetLogicalProcessorInformationEx(RelationProcessorCore, IntPtr.Zero, ref size);
            if (size == 0) return;
            IntPtr buffer = Marshal.AllocHGlobal((int)size);
            try
            {
                if (!GetLogicalProcessorInformationEx(RelationProcessorCore, buffer, ref size)) return;
                ParseCoreRecords(buffer, (int)size, info);
            }
            finally
            {
                Marshal.FreeHGlobal(buffer);
            }
        }

        internal static void ParseCoreRecords(IntPtr buffer, int total, CpuTopologyInfo info)
        {
            int offset = 0;
            int physical = 0;
            int logical = 0;
            int maxGroup = 0;
            int[] coreCounts = new int[256];
            long[] threadCounts = new long[256];
            while (offset + 8 <= total)
            {
                if (Marshal.ReadInt32(buffer, offset) != RelationProcessorCore) break;
                int recordSize = Marshal.ReadInt32(buffer, offset + 4);
                if (recordSize < 32 || offset + recordSize > total) break;
                int efficiency = Marshal.ReadByte(buffer, offset + 9);
                long coreThreads = CountRecordThreads(buffer, offset, recordSize, ref maxGroup);
                physical++;
                logical += (int)coreThreads;
                if (efficiency >= 0 && efficiency < 256)
                {
                    coreCounts[efficiency]++;
                    threadCounts[efficiency] += coreThreads;
                }
                offset += recordSize;
            }
            if (physical <= 0 || logical <= 0) return;
            info.PhysicalCores = physical;
            info.LogicalCores = logical;
            info.ProcessorGroups = Math.Max(maxGroup, 1);
            Classify(info, coreCounts, threadCounts);
        }

        private static long CountRecordThreads(IntPtr buffer, int offset, int recordSize, ref int maxGroup)
        {
            int groupCount = (int)(ushort)Marshal.ReadInt16(buffer, offset + 30);
            if (groupCount <= 0) groupCount = 1;
            long coreThreads = 0;
            for (int groupIndex = 0; groupIndex < groupCount; groupIndex++)
            {
                int maskOffset = offset + 32 + groupIndex * GroupMaskStride();
                if (maskOffset + GroupMaskStride() > offset + recordSize) break;
                long mask = ReadMask(buffer, maskOffset);
                coreThreads += BitCount(mask);
                int group = (int)(ushort)Marshal.ReadInt16(buffer, maskOffset + GroupOffsetInMask());
                if (group + 1 > maxGroup) maxGroup = group + 1;
            }
            return coreThreads;
        }
        private static void Classify(CpuTopologyInfo info, int[] coreCounts, long[] threadCounts)
        {
            int distinct = 0;
            int perfClass = -1;
            double bestThreads = -1.0;
            for (int klass = 0; klass < 256; klass++)
            {
                if (coreCounts[klass] == 0) continue;
                distinct++;
                double threadsPerCore = (double)threadCounts[klass] / coreCounts[klass];
                if (threadsPerCore > bestThreads)
                {
                    bestThreads = threadsPerCore;
                    perfClass = klass;
                }
            }
            if (info.IsAmd || distinct <= 1)
            {
                info.IsHybrid = false;
                info.PerformanceCores = info.PhysicalCores;
                info.EfficiencyCores = 0;
                return;
            }
            int performance = perfClass >= 0 ? coreCounts[perfClass] : 0;
            info.IsHybrid = true;
            info.PerformanceCores = performance;
            info.EfficiencyCores = info.PhysicalCores - performance;
        }

        private static int GroupMaskStride()
        {
            return IntPtr.Size == 8 ? 16 : 12;
        }

        private static int GroupOffsetInMask()
        {
            return IntPtr.Size == 8 ? 8 : 4;
        }

        private static long ReadMask(IntPtr buffer, int offset)
        {
            if (IntPtr.Size == 8) return Marshal.ReadInt64(buffer, offset);
            return (long)(uint)Marshal.ReadInt32(buffer, offset);
        }

        private static int BitCount(long mask)
        {
            int count = 0;
            ulong bits = (ulong)mask;
            while (bits != 0)
            {
                bits &= bits - 1;
                count++;
            }
            return count;
        }
    }
}
