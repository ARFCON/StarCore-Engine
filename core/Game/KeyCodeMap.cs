using System;
using System.Collections.Generic;
using System.Windows.Forms;

namespace GalaxyKernelCore.Game
{
    /// <summary>Maps Windows Forms keys to/from LWJGL key codes used by Starsector controls JSON.</summary>
    internal static class KeyCodeMap
    {
        private static readonly Dictionary<Keys, int> Codes = new Dictionary<Keys, int>();
        private static readonly Dictionary<int, string> Names = new Dictionary<int, string>();

        static KeyCodeMap()
        {
            Add(Keys.A, 30, "A"); Add(Keys.B, 48, "B"); Add(Keys.C, 46, "C"); Add(Keys.D, 32, "D"); Add(Keys.E, 18, "E"); Add(Keys.F, 33, "F"); Add(Keys.G, 34, "G");
            Add(Keys.H, 35, "H"); Add(Keys.I, 23, "I"); Add(Keys.J, 36, "J"); Add(Keys.K, 37, "K"); Add(Keys.L, 38, "L"); Add(Keys.M, 50, "M"); Add(Keys.N, 49, "N");
            Add(Keys.O, 24, "O"); Add(Keys.P, 25, "P"); Add(Keys.Q, 16, "Q"); Add(Keys.R, 19, "R"); Add(Keys.S, 31, "S"); Add(Keys.T, 20, "T"); Add(Keys.U, 22, "U");
            Add(Keys.V, 47, "V"); Add(Keys.W, 17, "W"); Add(Keys.X, 45, "X"); Add(Keys.Y, 21, "Y"); Add(Keys.Z, 44, "Z");
            Add(Keys.D1, 2, "1"); Add(Keys.D2, 3, "2"); Add(Keys.D3, 4, "3"); Add(Keys.D4, 5, "4"); Add(Keys.D5, 6, "5"); Add(Keys.D6, 7, "6"); Add(Keys.D7, 8, "7"); Add(Keys.D8, 9, "8"); Add(Keys.D9, 10, "9"); Add(Keys.D0, 11, "0");
            Add(Keys.F1, 59, "F1"); Add(Keys.F2, 60, "F2"); Add(Keys.F3, 61, "F3"); Add(Keys.F4, 62, "F4"); Add(Keys.F5, 63, "F5"); Add(Keys.F6, 64, "F6"); Add(Keys.F7, 65, "F7"); Add(Keys.F8, 66, "F8"); Add(Keys.F9, 67, "F9"); Add(Keys.F10, 68, "F10"); Add(Keys.F11, 87, "F11"); Add(Keys.F12, 88, "F12");
            Add(Keys.Escape, 1, "Esc"); Add(Keys.Space, 57, "空格"); Add(Keys.Enter, 28, "回车"); Add(Keys.Tab, 15, "Tab"); Add(Keys.Back, 14, "退格"); Add(Keys.CapsLock, 58, "大写锁定");
            Add(Keys.LShiftKey, 42, "左 Shift"); Add(Keys.RShiftKey, 54, "右 Shift"); Add(Keys.ShiftKey, 42, "Shift"); Add(Keys.LControlKey, 29, "左 Ctrl"); Add(Keys.RControlKey, 157, "右 Ctrl"); Add(Keys.ControlKey, 29, "Ctrl"); Add(Keys.LMenu, 56, "左 Alt"); Add(Keys.RMenu, 184, "右 Alt"); Add(Keys.Menu, 56, "Alt");
            Add(Keys.Up, 200, "↑"); Add(Keys.Down, 208, "↓"); Add(Keys.Left, 203, "←"); Add(Keys.Right, 205, "→"); Add(Keys.Insert, 210, "Insert"); Add(Keys.Delete, 211, "Delete"); Add(Keys.Home, 199, "Home"); Add(Keys.End, 207, "End"); Add(Keys.PageUp, 201, "PageUp"); Add(Keys.PageDown, 209, "PageDown");
            Add(Keys.OemMinus, 12, "-"); Add(Keys.Oemplus, 13, "="); Add(Keys.OemOpenBrackets, 26, "["); Add(Keys.OemCloseBrackets, 27, "]"); Add(Keys.Oem5, 43, "\\"); Add(Keys.Oem1, 39, ";"); Add(Keys.OemQuotes, 40, "'"); Add(Keys.Oemcomma, 51, ","); Add(Keys.OemPeriod, 52, "."); Add(Keys.OemQuestion, 53, "/"); Add(Keys.Oemtilde, 41, "`");
            Add(Keys.NumLock, 69, "NumLock"); Add(Keys.Scroll, 70, "ScrollLock"); Add(Keys.Multiply, 55, "小键盘 *"); Add(Keys.Add, 78, "小键盘 +"); Add(Keys.Subtract, 74, "小键盘 -"); Add(Keys.Decimal, 83, "小键盘 ."); Add(Keys.Divide, 181, "小键盘 /");
            Add(Keys.NumPad7, 71, "小键盘 7"); Add(Keys.NumPad8, 72, "小键盘 8"); Add(Keys.NumPad9, 73, "小键盘 9"); Add(Keys.NumPad4, 75, "小键盘 4"); Add(Keys.NumPad5, 76, "小键盘 5"); Add(Keys.NumPad6, 77, "小键盘 6"); Add(Keys.NumPad1, 79, "小键盘 1"); Add(Keys.NumPad2, 80, "小键盘 2"); Add(Keys.NumPad3, 81, "小键盘 3"); Add(Keys.NumPad0, 82, "小键盘 0");
            Add(Keys.PrintScreen, 183, "PrintScreen"); Add(Keys.Pause, 197, "Pause"); Add(Keys.LWin, 219, "左 Win"); Add(Keys.RWin, 220, "右 Win"); Add(Keys.Apps, 221, "菜单键");
        }

        private static void Add(Keys key, int code, string name)
        {
            Codes[key] = code; if (!Names.ContainsKey(code)) Names[code] = name;
        }

        public static bool TryMap(Keys keyData, out int code)
        {
            code = -1; Keys key = keyData & Keys.KeyCode;
            if (key == Keys.Back || key == Keys.Delete) { code = -1; return true; }
            if (Codes.TryGetValue(key, out code)) return true;
            return false;
        }

        public static string NameFromCode(int code)
        {
            if (code < 0) return "未绑定";
            string name; if (Names.TryGetValue(code, out name)) return name;
            return "键码 " + code;
        }
    }
}
