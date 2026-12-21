using System;
using System.Collections.Generic;

namespace GalaxyKernelCore.Game
{
    /// <summary>
    /// 本地汉化包中按键动作 ID 的精确中文名（来源：游戏内置本地化资源）。
    /// </summary>
    internal static class KeybindChineseNames
    {
        private static readonly Dictionary<string, string> Names = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase)