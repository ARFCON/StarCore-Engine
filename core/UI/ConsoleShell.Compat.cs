using System;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void ApplySpriteCompatFixes()
        {
            ApplyCompatFix("SGB", SgbCompatFixer.Apply);
            ApplyCompatFix("Polaris Prime", PolarisCompatFixer.Apply);
        }

        private void ApplyCompatFix(string label, Func<string, Action<string>, SpriteMappingCompatResult> apply)
        {
            try
            {
                SpriteMappingCompatResult result = apply(paths.GameRoot, null);
                if (result.Changed) log.Info(result.Message);
                else if (result.MissingAssets.Count > 0 || !string.IsNullOrEmpty(result.Error)) log.Warn(result.Message);
            }
            catch (Exception error) { log.Warn(label + " 兼容修复检查失败: " + error.Message); }
        }
    }
}
