using System;
using System.Collections.Generic;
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
        public bool HasEfficiencyData;
        public int PhysicalCores;
        public int LogicalCores;
        public int PerformanceCores;
        public int EfficiencyCores;
        public int ProcessorGroups;
        public int PrimaryGroup;
        public int PrimaryCpu;

        public string Summary()
        {
            if (IsHybrid)
            {
                return string.Format("P={0} E={1} logical={2}", PerformanceCores, EfficiencyCores, LogicalCores);
            }
            return string.Format("物理核={0} 逻辑核={1} 统一架构", PhysicalCores, LogicalCores);
        }
    }

    /// <summary>One physical core parsed from PROCESSOR_RELATIONSHIP (primary thread = lowest logical number).</summary>
    internal sealed class CoreDescriptor
    {
        public int EfficiencyClass;
        public int Group;
        public int PrimaryNumber;
        public int PrimaryIndex;
        public int PhysicalThreads;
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
            try { ReadCoreRecords(info); } catch { }
            if (info.PhysicalCores <= 0 || info.LogicalCores <= 0) ApplyFallback(info);
            return info;
        }

        private static void ApplyFallback(CpuTopologyInfo info)
        {
            int fallback = Math.Max(Environment.ProcessorCount, 1);
            info.PhysicalCores = fallback;
            info.LogicalCores = fallback;
            info.ProcessorGroups = 1;
            info.IsHybrid = false;
            info.HasEfficiencyData = false;
            info.PerformanceCores = fallback;
            info.EfficiencyCores = 0;
            info.PrimaryGroup = 0;
            info.PrimaryCpu = 0;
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
            List<CoreDescriptor> cores = new List<CoreDescriptor>();
            ParseCoreDescriptors(buffer, total, cores);
            if (cores.Count == 0) return;
            Classify(info, cores);
        }

        internal static void ParseCoreDescriptors(IntPtr buffer, int total, List<CoreDescriptor> cores)
        {
            int offset = 0;
            while (offset + 8 <= total)
            {
                if (Marshal.ReadInt32(buffer, offset) != RelationProcessorCore) break;
                int recordSize = Marshal.ReadInt32(buffer, offset + 4);
                if (recordSize < 32 || offset + recordSize > total) break;
                CoreDescriptor core = ParseCoreDescriptor(buffer, offset, recordSize, total);
                if (core != null && core.PhysicalThreads > 0) cores.Add(core);
                offset += recordSize;
            }
        }

        private static CoreDescriptor ParseCoreDescriptor(IntPtr buffer, int offset, int recordSize, int total)
        {
            CoreDescriptor core = new CoreDescriptor();
            core.EfficiencyClass = Marshal.ReadByte(buffer, offset + 9);
            int groupCount = (int)(ushort)Marshal.ReadInt16(buffer, offset + 30);
            if (groupCount <= 0) groupCount = 1;
            if (groupCount > 64) groupCount = 64;
            int bestGroup = int.MaxValue;
            int bestBit = int.MaxValue;
            for (int g = 0; g < groupCount; g++)
            {
                int maskOffset = offset + 32 + g * GroupMaskStride();
                int maskEnd = maskOffset + GroupMaskStride();
                if (maskEnd > offset + recordSize || maskEnd > total) break;
                long mask = ReadMask(buffer, maskOffset);
                core.PhysicalThreads += BitCount(mask);
                int group = (int)(ushort)Marshal.ReadInt16(buffer, maskOffset + GroupOffsetInMask());
                int bit = LowestBit(mask);
                if (bit >= 0 && (group < bestGroup || (group == bestGroup && bit < bestBit)))
                {
                    bestGroup = group;
                    bestBit = bit;
                }
            }
            if (bestBit == int.MaxValue) return core;
            core.Group = bestGroup;
            core.PrimaryNumber = bestBit;
            core.PrimaryIndex = bestGroup * 64 + bestBit;
            return core;
        }

        internal static void Classify(CpuTopologyInfo info, IList<CoreDescriptor> cores)
        {
            if (cores == null || cores.Count == 0) return;
            int logical = 0;
            int maxGroup = 1;
            for (int i = 0; i < cores.Count; i++)
            {
                CoreDescriptor core = cores[i];
                logical += core.PhysicalThreads;
                if (core.Group + 1 > maxGroup) maxGroup = core.Group + 1;
            }
            int performanceClass;
            int distinct = CountClasses(cores, out performanceClass);
            bool hybrid = !info.IsAmd && distinct > 1;
            info.PhysicalCores = cores.Count;
            info.LogicalCores = logical;
            info.ProcessorGroups = maxGroup;
            info.HasEfficiencyData = distinct > 1;
            info.IsHybrid = hybrid;
            int performance = hybrid ? CountClass(cores, performanceClass) : cores.Count;
            info.PerformanceCores = performance;
            info.EfficiencyCores = hybrid ? cores.Count - performance : 0;
            SetPrimary(info, cores, hybrid ? performanceClass : -1);
        }

        // Windows PROCESSOR_RELATIONSHIP: a higher EfficiencyClass means higher performance (P core).
        private static int CountClasses(IList<CoreDescriptor> cores, out int performanceClass)
        {
            bool[] present = new bool[256];
            int distinct = 0;
            performanceClass = 0;
            for (int i = 0; i < cores.Count; i++)
            {
                int klass = cores[i].EfficiencyClass;
                if (klass < 0 || klass >= 256 || present[klass]) continue;
                present[klass] = true;
                distinct++;
                if (distinct == 1 || klass > performanceClass) performanceClass = klass;
            }
            return distinct;
        }

        private static int CountClass(IList<CoreDescriptor> cores, int klass)
        {
            int count = 0;
            for (int i = 0; i < cores.Count; i++)
            {
                if (cores[i].EfficiencyClass == klass) count++;
            }
            return count;
        }

        private static void SetPrimary(CpuTopologyInfo info, IList<CoreDescriptor> cores, int preferredClass)
        {
            int bestIndex = int.MaxValue;
            int bestGroup = 0;
            int bestCpu = 0;
            for (int i = 0; i < cores.Count; i++)
            {
                CoreDescriptor core = cores[i];
                if (preferredClass >= 0 && core.EfficiencyClass != preferredClass) continue;
                if (core.PrimaryIndex >= bestIndex) continue;
                bestIndex = core.PrimaryIndex;
                bestGroup = core.Group;
                bestCpu = core.PrimaryNumber;
            }
            info.PrimaryGroup = bestGroup;
            info.PrimaryCpu = bestCpu;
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

        private static int LowestBit(long mask)
        {
            ulong bits = (ulong)mask;
            for (int bit = 0; bit < 64; bit++)
            {
                if ((bits & (1UL << bit)) != 0) return bit;
            }
            return -1;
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
