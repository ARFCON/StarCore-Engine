using System;
using System.Runtime.InteropServices;

namespace GalaxyKernelShared
{
    /// <summary>Dynamic physical-RAM advisor: 8 GB is usually enough; above 12 GB risks performance/stability issues.</summary>
    public sealed class MemoryAdvice
    {
        public const int HardMaxMb = 12288;
        public const int MinHeapMb = 512;
        public const int LowAvailableMb = 4096;
        private const string BaseNote = "一般 8G 足够；超过 12G 左右可能引发性能问题或其他错误";

        public int TotalMb;
        public int AvailableMb;
        public int RecommendMinMb;
        public int RecommendMaxMb;
        public bool IsFallback;

        public string TotalText { get { return (TotalMb / 1024.0).ToString("F0") + " GB"; } }
        public string AvailableText { get { return (AvailableMb / 1024.0).ToString("F1") + " GB"; } }
        public string RecommendText { get { return FormatGb(RecommendMinMb) + "–" + FormatGb(RecommendMaxMb) + " GB"; } }
        public bool LowAvailable { get { return TotalMb > 0 && AvailableMb < LowAvailableMb; } }
        public int RoundedTotalGb { get { return (int)Math.Round(Math.Max(0, TotalMb) / 1024.0); } }
        public string Note { get { return BaseNote + DynamicSuffix(); } }
        public string Warning { get { return DynamicWarning(); } }
        public string Summary { get { return "系统内存 " + TotalText + "（可用 " + AvailableText + "）· 推荐 " + RecommendText + " · " + Note; } }

        public static string FormatGb(int mb)
        {
            double gb = mb / 1024.0;
            return gb.ToString(gb == Math.Floor(gb) ? "F0" : "F1");
        }

        public static MemoryAdvice Detect()
        {
            MemoryAdvice advice = new MemoryAdvice();
            ulong total, avail;
            PhysicalMemory(out total, out avail);
            advice.TotalMb = (int)Math.Min(int.MaxValue, (long)(total / 1048576UL));
            advice.AvailableMb = (int)Math.Min(int.MaxValue, (long)(avail / 1048576UL));
            Normalize(advice);
            Recommend(advice.TotalMb, advice.AvailableMb, out advice.RecommendMinMb, out advice.RecommendMaxMb);
            return advice;
        }

        private static void Normalize(MemoryAdvice advice)
        {
            if (advice.TotalMb <= 0)
            {
                advice.TotalMb = 16384;
                advice.AvailableMb = 8192;
                advice.IsFallback = true;
                return;
            }
            if (advice.AvailableMb < 0) advice.AvailableMb = 0;
            if (advice.AvailableMb > advice.TotalMb) advice.AvailableMb = advice.TotalMb;
        }

        public static void Recommend(int totalMb, out int minMb, out int maxMb)
        {
            Recommend(totalMb, totalMb / 2, out minMb, out maxMb);
        }

        /// <summary>Formula based on total RAM plus currently available RAM; max never exceeds 12 GB (12288 MB).</summary>
        public static void Recommend(int totalMb, int availableMb, out int minMb, out int maxMb)
        {
            double totalGb = Math.Round(Math.Max(0.0, totalMb / 1024.0));
            double availGb = Math.Max(0.0, Math.Min(availableMb, Math.Max(totalMb, 0)) / 1024.0);
            double highGb = Math.Min(BaseHighGb(totalGb), Math.Max(0.5, totalGb - 2.0));
            if (availGb < LowAvailableMb / 1024.0) highGb = Math.Min(highGb, AvailabilityCapGb(availGb));
            highGb = Math.Min(highGb, HardMaxMb / 1024.0);
            int high = highGb >= 1.0 ? (int)Math.Floor(highGb) * 1024 : MinHeapMb;
            if (high > HardMaxMb) high = HardMaxMb;
            if (high < MinHeapMb) high = MinHeapMb;
            int low = LowForHigh(high);
            if (low > high) low = high;
            minMb = low; maxMb = high;
        }

        private static double BaseHighGb(double totalGb)
        {
            if (totalGb >= 32.0) return 12.0;
            if (totalGb >= 16.0) return 9.0 + (totalGb - 16.0) * 3.0 / 16.0;
            if (totalGb >= 8.0) return totalGb / 2.0 + 1.0;
            if (totalGb >= 4.0) return 2.0 + (totalGb - 4.0) * 0.75;
            return Math.Max(0.5, totalGb / 2.0);
        }

        private static double AvailabilityCapGb(double availGb)
        {
            return Math.Max(0.5, availGb + Math.Min(2.0, availGb + 1.0));
        }

        private static int LowForHigh(int highMb)
        {
            if (highMb > 9216) return 8192;
            if (highMb >= 2048) return Math.Max(2048, highMb - 1024);
            return MinHeapMb;
        }

        public bool IsWithinRecommended(int currentMaxMb)
        {
            return currentMaxMb >= RecommendMinMb && currentMaxMb <= RecommendMaxMb && currentMaxMb <= HardMaxMb;
        }

        /// <summary>Advice for the currently configured heap (evaluated on max heap, aligned with RuntimeReportService).</summary>
        public string Evaluate(int currentMinMb, int currentMaxMb)
        {
            string head;
            if (currentMaxMb > HardMaxMb)
                head = "当前配置最大堆 " + FormatGb(currentMaxMb) + " GB 超过 12G 上限，可能造成性能下降或其他错误，建议调低到推荐 " + RecommendText;
            else if (currentMaxMb > RecommendMaxMb)
                head = "当前配置最大堆 " + FormatGb(currentMaxMb) + " GB 高于推荐上限 " + FormatGb(RecommendMaxMb) + " GB，建议调低到推荐 " + RecommendText;
            else if (currentMaxMb < RecommendMinMb)
                head = "当前配置最大堆 " + FormatGb(currentMaxMb) + " GB 低于推荐下限 " + FormatGb(RecommendMinMb) + " GB，建议调高到推荐 " + RecommendText;
            else
                head = "当前配置 " + FormatGb(currentMinMb) + "–" + FormatGb(currentMaxMb) + " GB 在推荐区间内（" + RecommendText + "）";
            string warning = Warning;
            return warning.Length == 0 ? head : head + "；" + warning;
        }

        private string DynamicSuffix()
        {
            if (IsFallback) return "；系统内存读取失败，按 16G 估算";
            string suffix = string.Empty;
            if (RoundedTotalGb < 8) suffix += "；系统总内存不足 8G，推荐已保守下调";
            if (LowAvailable) suffix += "；可用内存偏低，已下调推荐";
            return suffix;
        }

        private string DynamicWarning()
        {
            if (IsFallback) return "无法读取系统内存，已按总内存 16G / 可用 8G 估算";
            string total = RoundedTotalGb < 8 ? "系统总内存偏低（" + TotalText + "，不足 8G），推荐已按总量保守下调" : string.Empty;
            string avail = LowAvailable ? "当前可用内存偏低（" + AvailableText + "，低于 4G），推荐上限已下调，建议关闭占用内存的程序后再启动游戏" : string.Empty;
            if (total.Length > 0 && avail.Length > 0) return total + "；" + avail;
            return total.Length > 0 ? total : avail;
        }

        private static void PhysicalMemory(out ulong total, out ulong available)
        {
            total = 0; available = 0;
            try
            {
                MemoryStatusEx status = new MemoryStatusEx(); status.dwLength = (uint)Marshal.SizeOf(typeof(MemoryStatusEx));
                if (GlobalMemoryStatusEx(ref status)) { total = status.ullTotalPhys; available = status.ullAvailPhys; }
            }
            catch { }
        }

        [StructLayout(LayoutKind.Sequential)] private struct MemoryStatusEx { public uint dwLength; public uint dwMemoryLoad; public ulong ullTotalPhys; public ulong ullAvailPhys; public ulong ullTotalPageFile; public ulong ullAvailPageFile; public ulong ullTotalVirtual; public ulong ullAvailVirtual; public ulong ullAvailExtendedVirtual; }
        [DllImport("kernel32.dll", SetLastError = true)] private static extern bool GlobalMemoryStatusEx(ref MemoryStatusEx buffer);
    }
}
