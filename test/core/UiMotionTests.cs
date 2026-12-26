using System;
using System.Collections.Generic;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using GalaxyKernelCore.UI;

namespace GalaxyKernelCore.Tests
{
    /// <summary>Headless regression tests for D62-23 foreground-only motion detection rules.</summary>
    internal static class UiMotionTests
    {
        private static int passed;
        private static int failed;

        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static UiMotionRect Rect(int left, int top, int right, int bottom)
        {
            UiMotionRect rect;
            rect.Left = left; rect.Top = top; rect.Right = right; rect.Bottom = bottom;
            return rect;
        }

        private static UiMotionScreen OwnScreen()
        {
            UiMotionScreen screen = new UiMotionScreen();
            screen.DeviceName = "\\\\.\\DISPLAY1";
            screen.Bounds = Rect(0, 0, 1920, 1080);
            screen.WorkingArea = Rect(0, 0, 1920, 1040);
            return screen;
        }

        private static UiMotionForegroundWindow Foreground(uint pid, string className, UiMotionRect bounds, bool maximized, string screenDevice)
        {
            UiMotionForegroundWindow window = new UiMotionForegroundWindow();
            window.Handle = new IntPtr(0x1234);
            window.ProcessId = pid;
            window.ClassName = className;
            window.Visible = true;
            window.Minimized = false;
            window.Maximized = maximized;
            window.Bounds = bounds;
            window.ScreenDeviceName = screenDevice;
            return window;
        }

        private static bool Decide(UiMotionForegroundWindow foreground)
        {
            return UiMotionRules.ShouldReduceMotion(true, false, 777, OwnScreen(), foreground);
        }

        private static Timer ScrollTimer(ConsoleScrollBar bar)
        {
            FieldInfo field = typeof(ConsoleScrollBar).GetField("scrollTimer", BindingFlags.Instance | BindingFlags.NonPublic);
            return field == null ? null : (Timer)field.GetValue(bar);
        }

        private static bool ScrollAnimating(ConsoleScrollBar bar)
        {
            FieldInfo field = typeof(ConsoleScrollBar).GetField("animating", BindingFlags.Instance | BindingFlags.NonPublic);
            return field != null && (bool)field.GetValue(bar);
        }

        private static void FireScrollTick(ConsoleScrollBar bar)
        {
            Timer timer = ScrollTimer(bar);
            if (timer == null) throw new InvalidOperationException("scrollTimer field missing");
            MethodInfo onTick = typeof(Timer).GetMethod("OnTick", BindingFlags.Instance | BindingFlags.NonPublic);
            if (onTick == null) throw new InvalidOperationException("Timer.OnTick not found");
            onTick.Invoke(timer, new object[] { EventArgs.Empty });
        }

        private static void CheckScrollAnimation()
        {
            UiMotion.ReducedMotion = false;
            try
            {
                using (ConsoleScrollBar bar = new ConsoleScrollBar())
                {
                    List<int> seen = new List<int>();
                    bar.ValueChanged += delegate { seen.Add(bar.Value); };
                    bar.Configure(1000, 100, 0);
                    bar.ScrollBy(100);
                    Timer timer = ScrollTimer(bar);
                    Check(timer != null && timer.Enabled && ScrollAnimating(bar), "scroll animation starts while motion allowed");
                    FireScrollTick(bar);
                    Check(bar.Value > 0 && bar.Value < 100 && seen.Count == 1, "scroll advances smoothly before motion is reduced");
                    UiMotion.ReducedMotion = true;
                    FireScrollTick(bar);
                    Check(bar.Value == 100 && seen.Count == 2 && seen[1] == 100, "mid-scroll reduced motion jumps once to target");
                    Check(!ScrollAnimating(bar) && timer != null && !timer.Enabled, "mid-scroll reduced motion stops timer and animation");
                    FireScrollTick(bar);
                    Check(bar.Value == 100 && seen.Count == 2, "stopped scroll emits no duplicate ValueChanged");
                    UiMotion.ReducedMotion = false;
                }
                using (ConsoleScrollBar bar = new ConsoleScrollBar())
                {
                    List<int> seen = new List<int>();
                    bar.ValueChanged += delegate { seen.Add(bar.Value); };
                    bar.Configure(1000, 100, 0);
                    bar.ScrollBy(120);
                    Check(ScrollAnimating(bar) && ScrollTimer(bar).Enabled, "second scroll animation active before first tick");
                    UiMotion.ReducedMotion = true;
                    FireScrollTick(bar);
                    Check(bar.Value == 120 && seen.Count == 1 && seen[0] == 120, "reduced motion before first tick jumps directly and fires once");
                    Check(!ScrollAnimating(bar) && ScrollTimer(bar) != null && !ScrollTimer(bar).Enabled, "reduced before first tick stops timer");
                    UiMotion.ReducedMotion = false;
                }
                using (ConsoleScrollBar bar = new ConsoleScrollBar())
                {
                    List<int> seen = new List<int>();
                    bar.ValueChanged += delegate { seen.Add(bar.Value); };
                    bar.Configure(1000, 100, 0);
                    UiMotion.ReducedMotion = true;
                    bar.ScrollBy(80);
                    Check(bar.Value == 80 && seen.Count == 1 && seen[0] == 80, "scroll already reduced is instant and fires once");
                    Check(!ScrollAnimating(bar) && ScrollTimer(bar) != null && !ScrollTimer(bar).Enabled, "already reduced scroll never starts timer");
                    bar.ScrollBy(-30);
                    Check(bar.Value == 50 && seen.Count == 2 && seen[1] == 50, "second reduced scroll is instant and fires once");
                    UiMotion.ReducedMotion = false;
                }
                using (ConsoleScrollBar bar = new ConsoleScrollBar())
                {
                    List<int> seen = new List<int>();
                    bar.ValueChanged += delegate { seen.Add(bar.Value); };
                    bar.Configure(1000, 100, 0);
                    bar.ScrollBy(12);
                    int ticks = 0;
                    while (ScrollTimer(bar) != null && ScrollTimer(bar).Enabled && ticks < 50) { FireScrollTick(bar); ticks++; }
                    Check(bar.Value == 12 && !ScrollAnimating(bar) && ScrollTimer(bar) != null && !ScrollTimer(bar).Enabled, "normal animation still reaches target and stops");
                    Check(ticks > 1 && seen.Count >= 2 && seen[seen.Count - 1] == 12, "normal animation still runs multiple ticks and ends at target");
                    bool monotonic = true; for (int i = 1; i < seen.Count; i++) if (seen[i] == seen[i - 1]) monotonic = false;
                    Check(monotonic, "normal animation emits ValueChanged only when value changes");
                    UiMotion.ReducedMotion = false;
                }
            }
            finally { UiMotion.ReducedMotion = false; }
        }

        private static void Main()
        {
            const string own = "\\\\.\\DISPLAY1";
            const string other = "\\\\.\\DISPLAY2";
            const uint otherApp = 4242;

            Check(Rect(0, 0, 100, 100).Contains(Rect(0, 0, 100, 100)), "rect contains equal bounds");
            Check(!Rect(0, 0, 100, 100).Contains(Rect(0, 0, 100, 101)), "rect rejects larger bounds");
            Check(!Rect(0, 0, 100, 100).Contains(Rect(10, 10, 200, 200)), "rect rejects partial overlap");
            Check(Rect(-8, -8, 108, 108).Contains(Rect(0, 0, 100, 100)), "rect overscan contains inner");

            Check(!Decide(Foreground(otherApp, "Notepad", Rect(100, 100, 900, 700), false, own)), "foreground small window keeps motion");
            Check(Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), false, own)), "foreground borderless fullscreen pauses motion");
            Check(Decide(Foreground(otherApp, "Game", Rect(-8, -8, 1928, 1088), false, own)), "foreground fullscreen with overscan pauses motion");
            Check(Decide(Foreground(otherApp, "Chrome_WidgetWin_1", Rect(-8, -8, 1928, 1040), true, own)), "foreground maximized covering work area pauses motion");
            Check(!Decide(Foreground(otherApp, "Chrome_WidgetWin_1", Rect(0, 0, 1000, 700), true, own)), "foreground maximized not covering work area keeps motion");
            Check(!Decide(Foreground(otherApp, "Notepad", Rect(0, 0, 1920, 1040), false, own)), "foreground normal window covering only work area keeps motion");
            Check(!Decide(Foreground(otherApp, "Notepad", Rect(0, 0, 1700, 1000), false, own)), "foreground normal window covering most screen keeps motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(1920, 0, 3840, 1080), false, other)), "foreground fullscreen on other screen keeps motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(1912, -8, 3848, 1040), true, other)), "foreground maximized on other screen keeps motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), false, other)), "screen device mismatch is rejected before geometry");
            Check(!Decide(Foreground(777, "Game", Rect(0, 0, 1920, 1080), true, own)), "own process fullscreen foreground keeps motion");
            Check(!Decide(Foreground(0, "Game", Rect(0, 0, 1920, 1080), true, own)), "zero process id keeps motion");

            UiMotionForegroundWindow noHandle = Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own);
            noHandle.Handle = IntPtr.Zero;
            Check(!Decide(noHandle), "missing foreground handle keeps motion");
            UiMotionForegroundWindow hidden = Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own);
            hidden.Visible = false;
            Check(!Decide(hidden), "invisible foreground keeps motion");
            UiMotionForegroundWindow iconic = Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own);
            iconic.Minimized = true;
            Check(!Decide(iconic), "minimized foreground keeps motion");

            Check(!Decide(Foreground(otherApp, "Progman", Rect(0, 0, 1920, 1080), true, own)), "Progman shell keeps motion");
            Check(!Decide(Foreground(otherApp, "WorkerW", Rect(0, 0, 1920, 1080), true, own)), "WorkerW shell keeps motion");
            Check(!Decide(Foreground(otherApp, "Shell_TrayWnd", Rect(0, 0, 1920, 1080), true, own)), "taskbar shell keeps motion");
            Check(!Decide(Foreground(otherApp, "Shell_SecondaryTrayWnd", Rect(0, 0, 1920, 1080), true, own)), "secondary taskbar shell keeps motion");
            Check(!UiMotionRules.IsShellWindow("progman"), "shell class match is case sensitive");
            Check(!UiMotionRules.IsShellWindow("Chrome_WidgetWin_1"), "regular window class is not shell");
            Check(!UiMotionRules.IsShellWindow(null) && !UiMotionRules.IsShellWindow(""), "null or empty class is not shell");
            Check(UiMotionRules.IsShellWindow("Progman") && UiMotionRules.IsShellWindow("WorkerW") && UiMotionRules.IsShellWindow("Shell_TrayWnd") && UiMotionRules.IsShellWindow("Shell_SecondaryTrayWnd"), "all shell classes recognized");

            Check(!UiMotionRules.ShouldReduceMotion(false, false, 777, OwnScreen(), Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own)), "form without handle keeps motion");
            Check(!UiMotionRules.ShouldReduceMotion(true, true, 777, OwnScreen(), Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own)), "minimized own form keeps motion");
            Check(Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), false, "\\\\.\\display1")), "screen device match is case insensitive");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), false, "")), "empty screen device names keep motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 0, 0), true, own)), "zero-area foreground bounds keep motion");

            Check(!UiMotionRules.ShouldReduceMotion(true, false, 0, OwnScreen(), Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own)), "unknown own process id keeps motion");
            Check(Decide(Foreground(otherApp, "Chrome_WidgetWin_1", Rect(0, 0, 1920, 1040), true, own)), "maximized exact work-area bounds pauses motion");
            Check(!Decide(Foreground(otherApp, "Chrome_WidgetWin_1", Rect(0, 0, 1919, 1040), true, own)), "maximized one pixel short of work area keeps motion");
            Check(Decide(Foreground(otherApp, "Game", Rect(0, 0, 1921, 1081), false, own)), "fullscreen larger than monitor pauses motion");
            Check(Decide(Foreground(otherApp, "Notepad", Rect(0, 0, 1920, 1080), false, own)), "non-maximized window covering full monitor pauses motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), false, "")), "empty foreground screen name keeps motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 0, 1080), false, own)), "zero-width foreground bounds keep motion");
            Check(!Decide(Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, " ")), "whitespace screen name keeps motion");
            UiMotionScreen noDevice = OwnScreen(); noDevice.DeviceName = "";
            Check(!UiMotionRules.ShouldReduceMotion(true, false, 777, noDevice, Foreground(otherApp, "Game", Rect(0, 0, 1920, 1080), true, own)), "empty own screen name keeps motion");

            CheckScrollAnimation();

            Check(UiMotionPolicy.PollIntervalMs == 400, "poll interval constant is 400ms");
            Type policyType = typeof(UiMotionPolicy);
            Check(policyType.GetEvent("Changed") != null, "Changed event preserved");
            Check(policyType.GetProperty("ReducedMotion") != null, "ReducedMotion property preserved");
            Check(policyType.GetConstructor(new Type[] { typeof(Form) }) != null, "Form constructor preserved");
            Check(policyType.GetMethod("Start") != null, "Start method preserved");
            Check(policyType.GetMethod("Dispose") != null, "Dispose method preserved");
            BindingFlags nonPublicStatic = BindingFlags.NonPublic | BindingFlags.Static;
            Check(policyType.GetMethod("EnumWindows", nonPublicStatic) == null, "background window enumeration removed");
            Check(policyType.GetMethod("GetForegroundWindow", nonPublicStatic) != null, "foreground window API used");
            List<string> imports = new List<string>();
            foreach (MethodInfo method in policyType.GetMethods(BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic | BindingFlags.DeclaredOnly))
            {
                DllImportAttribute attribute = (DllImportAttribute)Attribute.GetCustomAttribute(method, typeof(DllImportAttribute));
                if (attribute != null) imports.Add(string.IsNullOrEmpty(attribute.EntryPoint) ? method.Name : attribute.EntryPoint);
            }
            Check(imports.Contains("GetForegroundWindow"), "foreground handle lookup is imported");
            Check(!imports.Contains("EnumWindows"), "EnumWindows P/Invoke is absent from policy");
            Check(!imports.Contains("FindWindow") && !imports.Contains("FindWindowEx") && !imports.Contains("GetTopWindow") && !imports.Contains("GetWindow"), "no background-window enumeration API imported");
            Check(imports.Count == 7, "policy imports only the seven UI snapshot natives (actual=" + imports.Count + ")");
            bool hasEnumProc = false;
            foreach (Type nested in policyType.GetNestedTypes(BindingFlags.Public | BindingFlags.NonPublic)) if (nested.Name == "EnumWindowsProc") hasEnumProc = true;
            Check(!hasEnumProc, "EnumWindowsProc delegate is absent");

            using (Form probeForm = new Form())
            {
                using (UiMotionPolicy policy = new UiMotionPolicy(probeForm))
                {
                    FieldInfo pollField = policyType.GetField("poll", BindingFlags.Instance | BindingFlags.NonPublic);
                    Timer timer = pollField == null ? null : (Timer)pollField.GetValue(policy);
                    Check(timer != null && timer.Interval == UiMotionPolicy.PollIntervalMs, "policy timer interval matches 400ms constant");
                    Check(!policy.ReducedMotion && !UiMotion.ReducedMotion, "new policy starts with motion enabled");
                    FieldInfo reducedField = policyType.GetField("reduced", BindingFlags.Instance | BindingFlags.NonPublic);
                    if (reducedField != null) reducedField.SetValue(policy, true);
                    UiMotion.ReducedMotion = true;
                    policy.Dispose();
                    Check(!policy.ReducedMotion && !UiMotion.ReducedMotion, "dispose clears reduced-motion state");
                }
            }

            Console.WriteLine("UI_MOTION_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
