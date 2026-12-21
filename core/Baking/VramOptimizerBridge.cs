using System;
using System.IO;

namespace GalaxyKernelCore.Baking
{
    /// <summary>Pure launch descriptor for the external VramOptimizer generator.</summary>
    public sealed class VramToolLaunchRequest
    {
        public string FileName { get; internal set; }
        public string WorkingDirectory { get; internal set; }
        public string Arguments { get; internal set; }
        public bool UseShellExecute { get; internal set; }
        public string Mode { get; internal set; }
    }

    /// <summary>
    /// Bridge for VramOptimizer. Real-entry audit conclusion: the generator is the interactive
    /// executable mods\\VramOptimizer\\bin\\DDSCreator.exe; its README documents only the GUI menu
    /// (ProcessMods) and no headless/CLI batch contract is documented. Therefore this bridge is
    /// an external-tool locator/launcher descriptor: it does not implement DDS baking and must not
    /// be presented as a built-in baker.
    /// </summary>
    public static class VramOptimizerBridge
    {
        public const string InstallDirectory = "mods\\VramOptimizer";
        public const string GeneratorDirectory = "mods\\VramOptimizer\\bin";
        public const string GeneratorFileName = "DDSCreator.exe";
        public const string EntryRelativePath = "mods\\VramOptimizer\\bin\\DDSCreator.exe";
        public const string RealEntryMode = "ExternalInteractiveGui";
        public const bool IsBuiltIn = false;
        public const bool SupportsAutomatedBake = false;

        public static bool IsAvailable(string gameRoot)
        {
            return LocateEntry(gameRoot) != null;
        }

        public static string LocateEntry(string gameRoot)
        {
            if (string.IsNullOrEmpty(gameRoot)) return null;
            string path = Path.Combine(gameRoot, EntryRelativePath);
            return File.Exists(path) ? path : null;
        }

        public static VramToolLaunchRequest CreateLaunchRequest(string gameRoot)
        {
            string entry = LocateEntry(gameRoot);
            if (entry == null) return null;
            VramToolLaunchRequest request = new VramToolLaunchRequest();
            request.FileName = entry;
            request.WorkingDirectory = Path.Combine(gameRoot, GeneratorDirectory);
            request.Arguments = string.Empty;
            request.UseShellExecute = true;
            request.Mode = RealEntryMode;
            return request;
        }

        public static string DescribeAuditConclusion()
        {
            return "真实入口为 mods\\VramOptimizer\\bin\\DDSCreator.exe 的交互式菜单（README 指示使用 ProcessMods 生成 DDS）；"
                + "未发现公开的无头/批量 CLI 契约，安装器与「安装选中组件」按钮只负责安装/校验，"
                + "不调用 DDSCreator。因此本桥仅定位并按原版交互工具方式启动，不内置 DDS 转换、不伪称自动化。";
        }
    }
}
