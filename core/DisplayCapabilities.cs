using System;
using System.Runtime.InteropServices;

namespace GalaxyKernelCore
{
    /// <summary>Reads the current monitor refresh rate and max supported mode for default FPS cap.</summary>
    internal static class DisplayCapabilities
    {
        private static readonly object Sync = new object();
        private static int cached = -1;

        public static int MaxRefreshRate()
        {
            lock (Sync)
            {
                if (cached > 0) return cached;
                int current = 0; int highest = 0;
                try
                {
                    DevMode mode = new DevMode(); mode.dmSize = (short)Marshal.SizeOf(typeof(DevMode));
                    if (EnumDisplaySettings(null, -1, ref mode) && mode.dmDisplayFrequency > 1) { current = mode.dmDisplayFrequency; highest = current; }
                    for (int index = 0; index < 400; index++)
                    {
                        DevMode candidate = new DevMode(); candidate.dmSize = (short)Marshal.SizeOf(typeof(DevMode));
                        if (!EnumDisplaySettings(null, index, ref candidate)) break;
                        int hz = candidate.dmDisplayFrequency;
                        if (hz > 1 && hz <= 1000 && hz > highest) highest = hz;
                    }
                }
                catch { }
                if (highest <= 1) highest = current > 1 ? current : 60;
                if (highest < 30) highest = 60;
                cached = highest; return cached;
            }
        }

        [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Ansi)] private struct DevMode
        {
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string dmDeviceName;
            public short dmSpecVersion, dmDriverVersion, dmSize, dmDriverExtra; public int dmFields;
            public int dmPositionX, dmPositionY, dmDisplayOrientation, dmDisplayFixedOutput;
            public short dmColor, dmDuplex, dmYResolution, dmTTOption, dmCollate;
            [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string dmFormName;
            public short dmLogPixels; public int dmBitsPerPel, dmPelsWidth, dmPelsHeight, dmDisplayFlags, dmDisplayFrequency, dmICMMethod, dmICMIntent, dmMediaType, dmDitherType, dmReserved1, dmReserved2, dmPanningWidth, dmPanningHeight;
        }
        [DllImport("user32.dll", CharSet = CharSet.Ansi)] private static extern bool EnumDisplaySettings(string deviceName, int modeNum, ref DevMode devMode);
    }
}
