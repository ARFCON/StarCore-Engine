using System;
using System.Collections.Generic;
using System.Text;
using Microsoft.Win32;
using GalaxyKernelShared;

namespace GalaxyKernelCore
{
    internal sealed class SystemInfoSnapshot
    {
        public string OsName = "Windows";
        public bool Is64Bit;
        public int BuildNumber;
        public string Gpu = "未识别";
        public string Cpu = string.Empty;
        public string Memory = string.Empty;
        public string Summary = string.Empty;
        public string Short = string.Empty;
        public string State = "正常";
        public readonly List<string> Warnings = new List<string>();
    }

    /// <summary>Read-only hardware/OS compatibility snapshot; never changes drivers, registry or system settings.</summary>
    internal static class SystemInfoService
    {
        public static SystemInfoSnapshot Detect()
        {
            SystemInfoSnapshot info = new SystemInfoSnapshot();
            info.Is64Bit = Environment.Is64BitOperatingSystem;
            int build; info.OsName = ReadOsName(out build); info.BuildNumber = build;
            CpuAutoTunePlan plan = CpuAutoTune.Detect();
            info.Cpu = plan.Summary;
            MemoryAdvice advice = MemoryAdvice.Detect();
            info.Memory = advice.TotalText + "（可用 " + advice.AvailableText + "）";
            info.Gpu = ReadGpuSummary();
            if (!info.Is64Bit) info.Warnings.Add("系统不是 64 位，Starsector/Java 17+ 需要 64 位 Windows");
            if (info.BuildNumber > 0 && info.BuildNumber < 10240) info.Warnings.Add("仅支持 Windows 10/11（当前 " + info.OsName + "）");
            if (info.Gpu == "未识别" || info.Gpu.Length == 0) info.Warnings.Add("未识别到显卡驱动信息，如遇黑屏/闪烁请更新显卡驱动");
            if (advice.TotalMb > 0 && advice.TotalMb < 8192) info.Warnings.Add("物理内存低于 8G，容易内存不足；建议关闭后台程序");
            info.Short = info.OsName + " · " + (info.Warnings.Count == 0 ? "驱动信息已识别" : info.Warnings[0]);
            info.State = info.Warnings.Count == 0 ? "正常" : "注意";
            StringBuilder text = new StringBuilder();
            text.Append("系统: ").Append(info.OsName).Append(" ｜ 显卡: ").Append(info.Gpu).Append(" ｜ ").Append(info.Cpu).Append(" ｜ 内存: ").Append(info.Memory);
            if (info.Warnings.Count > 0) text.Append(" ｜ 提示: ").Append(string.Join("；", info.Warnings.ToArray()));
            else text.Append(" ｜ 兼容性提示: 只读检查通过（不改系统/驱动/注册表）");
            info.Summary = text.ToString();
            return info;
        }

        private static string ReadOsName(out int buildNumber)
        {
            string name = "Windows"; buildNumber = 0;
            try
            {
                using (RegistryKey key = Registry.LocalMachine.OpenSubKey(@"SOFTWARE\Microsoft\Windows NT\CurrentVersion"))
                {
                    if (key != null)
                    {
                        object product = key.GetValue("ProductName"); object display = key.GetValue("DisplayVersion"); object build = key.GetValue("CurrentBuildNumber");
                        if (product != null) name = Convert.ToString(product);
                        if (display != null) name += " " + Convert.ToString(display);
                        int parsed; if (build != null && int.TryParse(Convert.ToString(build), out parsed)) { buildNumber = parsed; name += " (build " + Convert.ToString(build) + ")"; }
                    }
                }
            }
            catch { }
            name += Environment.Is64BitOperatingSystem ? " x64" : " x86";
            return name;
        }

        private static string ReadGpuSummary()
        {
            List<string> parts = new List<string>();
            try
            {
                using (RegistryKey key = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}"))
                {
                    if (key != null)
                    {
                        foreach (string sub in key.GetSubKeyNames())
                        {
                            if (!char.IsDigit(sub.Length > 0 ? sub[0] : 'x')) continue;
                            try
                            {
                                using (RegistryKey adapter = key.OpenSubKey(sub))
                                {
                                    if (adapter == null) continue;
                                    object desc = adapter.GetValue("DriverDesc"); if (desc == null) continue;
                                    string name = Convert.ToString(desc); if (string.IsNullOrEmpty(name)) continue;
                                    string label = name; object ver = adapter.GetValue("DriverVersion"); if (ver != null) label += "（驱动 " + Convert.ToString(ver) + "）";
                                    bool duplicate = false; foreach (string existing in parts) if (existing.StartsWith(name, StringComparison.OrdinalIgnoreCase)) duplicate = true;
                                    if (!duplicate) parts.Add(label);
                                }
                            }
                            catch { }
                            if (parts.Count >= 3) break;
                        }
                    }
                }
            }
            catch { }
            return parts.Count == 0 ? "未识别" : string.Join(" / ", parts.ToArray());
        }
    }
}