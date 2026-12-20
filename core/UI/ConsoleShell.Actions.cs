using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void InstallAction() { RunInstall(); }

        private void RunInstall()
        {
            RunBackground("安装/修复", delegate
            {
                if (!File.Exists(paths.JavaExe))
                {
                    log.Info("Java 28 缺失，开始下载并安装 Adoptium JDK 28...");
                    ComponentManager.EnsureJdk28(paths);
                }
                RunInstaller();
            });
        }

        private void RunInstaller()
        {
            if (!File.Exists(paths.Installer)) throw new FileNotFoundException("安装器缺失", paths.Installer);
            ProcessStartInfo info = new ProcessStartInfo(PowerShellLocator.Resolve(), "-NoProfile -ExecutionPolicy Bypass -File \"" + paths.Installer + "\" -GameRoot \"" + paths.GameRoot + "\"");
            info.WorkingDirectory = paths.PackageRoot; info.UseShellExecute = false; info.RedirectStandardOutput = true; info.RedirectStandardError = true; info.CreateNoWindow = true;
            using (Process process = new Process())
            {
                process.StartInfo = info;
                process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (!string.IsNullOrEmpty(e.Data)) log.Info(e.Data); };
                process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (!string.IsNullOrEmpty(e.Data)) log.Warn(e.Data); };
                try { process.Start(); } catch (Exception startError) { throw new InvalidOperationException("无法启动安装器（PowerShell 缺失或被系统拦截）: " + startError.Message, startError); }
                process.BeginOutputReadLine(); process.BeginErrorReadLine();
                if (!process.WaitForExit(240000)) { try { process.Kill(); } catch { } throw new TimeoutException("安装器超时（240s）"); }
                process.WaitForExit();
                if (process.ExitCode != 0) throw new InvalidOperationException("安装器退出码 " + process.ExitCode);
                log.Info("安装器完成，状态已刷新");
            }
        }

        private void CheckEnvironment()
        {
            RunBackground("环境检查", delegate
            {
                log.Info("游戏核心: " + (File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")) ? "OK" : "缺失"));
                log.Info("Java 28: " + (File.Exists(paths.JavaExe) ? "OK" : "缺失"));
                log.Info("安装器: " + (File.Exists(paths.Installer) ? "OK" : "缺失"));
                log.Info("包目录: " + paths.PackageRoot);
            });
        }

        private void LaunchAction()
        {
            try
            {
                if (!File.Exists(paths.JavaExe)) { log.Error("Java 28 尚未安装，请先点一键安装/修复"); return; }
                if (!HasMikoArgFile(paths.GameRoot)) { log.Error("未找到 Miko 启动参数（Miko_Simple.txt / Miko_Lite.txt）；请先安装 Miko 前置，或检查游戏目录: " + paths.GameRoot); return; }
                string bat = Path.Combine(paths.GameRoot, "Miko_Rouge.bat");
                if (File.Exists(bat)) { Process.Start(new ProcessStartInfo { FileName = bat, WorkingDirectory = paths.GameRoot, UseShellExecute = true }); log.Info("已启动 Miko_Rouge.bat"); return; }
                string launcher = Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe");
                if (!File.Exists(launcher)) { log.Error("启动器缺失: " + launcher); return; }
                Process.Start(new ProcessStartInfo { FileName = launcher, Arguments = "--game-root \"" + paths.GameRoot + "\"", WorkingDirectory = paths.GameRoot, UseShellExecute = true });
                log.Info("已启动 GalaxyKernelLauncher");
            }
            catch (Exception error) { log.Error("启动失败: " + error.Message); }
        }

        private void PriorityLaunchAction()
        {
            try
            {
                if (!File.Exists(paths.JavaExe)) { log.Error("Java 28 尚未安装，请先点一键安装/修复"); return; }
                if (!HasMikoArgFile(paths.GameRoot)) { log.Error("未找到 Miko 启动参数（Miko_Simple.txt / Miko_Lite.txt）；请先安装 Miko 前置，或检查游戏目录: " + paths.GameRoot); return; }
                string launcher = Path.Combine(paths.GameRoot, "GalaxyKernelLauncher.exe");
                if (!File.Exists(launcher)) { log.Error("启动器缺失: " + launcher); return; }
                Process.Start(new ProcessStartInfo { FileName = launcher, Arguments = "--game-root \"" + paths.GameRoot + "\" --priority high", WorkingDirectory = paths.GameRoot, UseShellExecute = true });
                log.Info("已优先启动 GalaxyKernelLauncher（high priority）");
            }
            catch (Exception error) { log.Error("优先启动失败: " + error.Message); }
        }

        private static bool HasMikoArgFile(string gameRoot)
        {
            if (File.Exists(Path.Combine(gameRoot, "Miko_Simple.txt")) || File.Exists(Path.Combine(gameRoot, "Miko_Lite.txt"))) return true;
            try
            {
                foreach (string file in Directory.GetFiles(gameRoot, "Miko_*.txt"))
                {
                    try { if (File.ReadAllText(file).Contains("StarfarerLauncher")) return true; } catch { }
                }
            }
            catch { }
            return false;
        }

        private void ChooseGameRoot()
        {
            using (FolderBrowserDialog dialog = new FolderBrowserDialog())
            {
                dialog.Description = "选择 Starsector 根目录（包含 starsector-core）";
                dialog.SelectedPath = paths.GameRoot;
                if (dialog.ShowDialog(this) != DialogResult.OK) return;
                if (!File.Exists(Path.Combine(dialog.SelectedPath, "starsector-core", "starfarer_obf.jar"))) { log.Error("该目录不包含 starsector-core/starfarer_obf.jar"); return; }
                paths = PathOptions.Detect(new string[] { "--game-root", dialog.SelectedPath, "--package-root", paths.PackageRoot });
                PathOptions.SaveGameRoot(dialog.SelectedPath);
                RefreshStatus(); log.Info("已选择游戏目录: " + dialog.SelectedPath);
            }
        }

        private void RefreshComponents()
        {
            try
            {
                string text = "FR: " + Show(ComponentManager.InstalledFr(paths)) + "\r\nHypernova: " + Show(ComponentManager.InstalledHypernova(paths)) + "\r\nMiko/JDK: " + Show(ComponentManager.InstalledMiko(paths)) + "\r\nVramOptimizer: " + Show(ComponentManager.InstalledVram(paths)) + "\r\n\r\nVramOptimizer 入口: 交互式 DDSCreator.exe（外部 GUI，无公开无头 CLI）";
                SetLabel(bakeLabel, text);
            }
            catch (Exception error) { SetLabel(bakeLabel, "读取组件状态失败: " + error.Message); }
        }

        private static string Show(string value) { return string.IsNullOrEmpty(value) ? "未安装" : value; }

        private void OpenBakeTool()
        {
            try
            {
                string exe = Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "bin", "DDSCreator.exe");
                if (!File.Exists(exe)) { log.Error("未找到 VramOptimizer: " + exe + "（请先安装 VramOptimizer 组件）"); return; }
                Process.Start(new ProcessStartInfo(exe) { WorkingDirectory = Path.GetDirectoryName(exe), UseShellExecute = false });
                log.Info("已打开 VramOptimizer 烘焙工具（外部 GUI）");
            }
            catch (Exception error) { log.Error("打开烘焙工具失败: " + error.Message); }
        }

        private void SetLabel(Label label, string text)
        {
            if (label == null) return;
            if (label.InvokeRequired) { label.BeginInvoke((Action)(delegate { label.Text = text; })); return; }
            label.Text = text;
        }
    }
}
