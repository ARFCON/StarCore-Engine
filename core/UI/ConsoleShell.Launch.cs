using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text;
using System.Windows.Forms;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void ElevatedLaunchAction() { StartGame(false, true); }

        private void StartGame(bool highPriority, bool elevated = false)
        {
            try
            {
                if (!File.Exists(paths.JavaExe)) { log.Error("Java 25 尚未安装，请先点一键安装/修复"); return; }
                if (!HasMikoArgFile(paths.GameRoot) && !File.Exists(Path.Combine(paths.GameRoot, "vmparams")))
                {
                    log.Error("未找到启动参数（Miko_Simple.txt / Miko_Lite.txt / vmparams）；请运行一键安装 / 修复，或检查游戏目录: " + paths.GameRoot);
                    return;
                }
                string argFile = FindLaunchArgFile();
                string launcher = ResolveLaunchLauncher();
                string args = "--game-root \"" + paths.GameRoot + "\" --package-root \"" + paths.PackageRoot + "\"";
                if (argFile != null) args += " --argfile \"" + argFile + "\"";
                if (GameConfig.ReadPerformance(paths).SafeMode) args += " --safe-mode";
                if (highPriority) args += " --priority high";
                if (launcher != null)
                {
                    StartWithVerb(launcher, args, elevated);
                    log.Info((elevated ? "已请求管理员启动 " : "") + (highPriority ? "已优先启动 GalaxyKernelLauncher（high priority）" : "已启动 GalaxyKernelLauncher"));
                    return;
                }
                string bat = Path.Combine(paths.GameRoot, "Miko_Rouge.bat");
                if (File.Exists(bat))
                {
                    log.Warn("GalaxyKernelLauncher 缺失，回退启动 Miko_Rouge.bat（兼容旧名）");
                    StartWithVerb(bat, string.Empty, elevated);
                    return;
                }
                log.Error("启动器缺失: " + Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe"));
            }
            catch (Win32Exception cancel)
            {
                if (cancel.NativeErrorCode == 1223) log.Warn("已取消管理员授权，未启动游戏");
                else log.Error((elevated ? "管理员启动失败: " : (highPriority ? "优先启动失败: " : "启动失败: ")) + cancel.Message);
            }
            catch (Exception error) { log.Error((elevated ? "管理员启动失败: " : (highPriority ? "优先启动失败: " : "启动失败: ")) + error.Message); }
        }

        private void StartWithVerb(string fileName, string arguments, bool elevated)
        {
            ProcessStartInfo info = new ProcessStartInfo();
            info.FileName = fileName; info.Arguments = arguments ?? string.Empty; info.WorkingDirectory = paths.GameRoot; info.UseShellExecute = true;
            if (elevated) info.Verb = "runas";
            Process.Start(info);
        }

        private string FindLaunchArgFile()
        {
            string simple = Path.Combine(paths.GameRoot, "Miko_Simple.txt");
            if (File.Exists(simple)) return simple;
            string lite = Path.Combine(paths.GameRoot, "Miko_Lite.txt");
            if (File.Exists(lite)) return lite;
            try
            {
                foreach (string file in Directory.GetFiles(paths.GameRoot, "Miko_*.txt"))
                {
                    try { if (File.ReadAllText(file).Contains("StarfarerLauncher")) return file; } catch { }
                }
            }
            catch { }
            return null;
        }

        private string ResolveLaunchLauncher()
        {
            string gameLauncher = Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe");
            string packageLauncher = Path.Combine(paths.PackageRoot, "dist", "GalaxyKernelLauncher.exe");
            bool packageExists = File.Exists(packageLauncher);
            bool gameExists = File.Exists(gameLauncher);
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