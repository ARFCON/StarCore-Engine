using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void ElevatedLaunchAction() { StartGame(false, true); }

        private void StartGame(bool highPriority, bool elevated = false)
        {
            try
            {
                LegacyMikoBatFixer.Apply(paths, delegate(string message) { log.Info(message); });
                VicCompatFixer.Apply(paths, delegate(string message) { log.Info(message); });
                ApplySpriteCompatFixes();
                string configured = GameConfig.ReadJavaPath(paths);
                JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, string.IsNullOrEmpty(configured) ? null : configured, false);
                foreach (string warning in java.Warnings) log.Warn(warning);
                if (!java.Ok)
                {
                    log.Error("未找到可用 Java 17+（任意厂商，JRE/JDK 均可）: " + java.Error);
                    ConsoleDialog.Show(this, "需要 Java 17+", "未找到可用的 Java 17+。\n\n请在「设置」中填写 Java 路径（java.exe 或 JDK/JRE 目录），或安装任意 Java 17+。\n\n" + java.Error, DialogTone.Warning);
                    return;
                }
                string launcher = ResolveLaunchLauncher();
                if (launcher == null) { log.Error("启动器缺失（游戏根/包根/包内 dist）: " + paths.GameLauncherPath + " / " + paths.PackageLauncherPath + " / " + paths.PackageDistLauncherPath); return; }
                StringBuilder args = new StringBuilder();
                args.Append("--game-root ").Append(QuoteArgument(paths.GameRoot));
                args.Append(" --package-root ").Append(QuoteArgument(paths.PackageRoot));
                args.Append(" --java ").Append(QuoteArgument(java.Exe));
                if (GameConfig.ReadPerformance(paths).SafeMode) args.Append(" --safe-mode");
                if (highPriority) args.Append(" --priority high");
                StartWithVerb(launcher, args.ToString(), elevated);
                log.Info((elevated ? "已请求管理员启动 " : "") + (highPriority ? "已优先启动 GalaxyKernelLauncher（high priority，Java " + java.Major + "）" : "已启动 GalaxyKernelLauncher（Java " + java.Major + "）"));
            }
            catch (Win32Exception cancel)
            {
                if (cancel.NativeErrorCode == 1223) log.Warn("已取消管理员授权，未启动游戏");
                else log.Error((elevated ? "管理员启动失败: " : (highPriority ? "优先启动失败: " : "启动失败: ")) + cancel.Message);
            }
            catch (Exception error) { log.Error((elevated ? "管理员启动失败: " : (highPriority ? "优先启动失败: " : "启动失败: ")) + error.Message); }
        }

        private static string QuoteArgument(string value)
        {
            if (value == null) return "\"\"";
            return "\"" + value.Replace("\"", "\\\"") + "\"";
        }
        private void StartWithVerb(string fileName, string arguments, bool elevated)
        {
            ProcessStartInfo info = new ProcessStartInfo();
            info.FileName = fileName; info.Arguments = arguments ?? string.Empty; info.WorkingDirectory = paths.GameRoot; info.UseShellExecute = true;
            if (elevated) info.Verb = "runas";
            Process.Start(info);
        }

        private string ResolveLaunchLauncher()
        {
            string gameLauncher = paths.GameLauncherPath;
            string packageLauncher = paths.PackageDistLauncherPath;
            string packageRootLauncher = paths.PackageLauncherPath;
            bool packageExists = !string.IsNullOrEmpty(packageLauncher) && File.Exists(packageLauncher);
            bool gameExists = !string.IsNullOrEmpty(gameLauncher) && File.Exists(gameLauncher);
            if (packageExists && gameExists)
            {
                try
                {
                    if (!string.Equals(HashFile(packageLauncher), HashFile(gameLauncher), StringComparison.OrdinalIgnoreCase))
                    {
                        try
                        {
                            File.Copy(packageLauncher, gameLauncher, true);
                            log.Warn("检测到游戏根目录使用旧版启动器，已自动替换为包内新版");
                            ShowFallbackAlert("检测到游戏根目录使用旧版 GalaxyKernelLauncher，已自动替换为包内新版。\n\n如仍异常，请重新运行「一键更新 / 修复」。");
                        }
                        catch
                        {
                            log.Warn("旧版启动器被占用，临时使用包内新版启动器保底启动");
                            ShowFallbackAlert("旧版启动器被占用，已临时使用包内新版启动器保底启动。\n\n请关闭旧启动器后重新运行「一键更新 / 修复」。");
                            return packageLauncher;
                        }
                    }
                }
                catch { }
                return gameLauncher;
            }
            if (gameExists) return gameLauncher;
            if (packageExists) return packageLauncher;
            if (!string.IsNullOrEmpty(packageRootLauncher) && File.Exists(packageRootLauncher)) return packageRootLauncher;
            return null;
        }

        private void ShowFallbackAlert(string message)
        {
            try { ConsoleDialog.Show(this, "StarCore Engine · 保底回退提醒", message, DialogTone.Warning, "确定"); }
            catch { }
        }

        private static string HashFile(string path)
        {
            using (SHA256 sha = SHA256.Create())
            using (FileStream stream = File.OpenRead(path))
            {
                return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", string.Empty);
            }
        }
    }
}
