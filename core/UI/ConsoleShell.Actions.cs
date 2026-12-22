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

        private void InstallOrUpdateAction()
        {
            if (busy) { log.Warn("已有任务正在执行: 一键安装 / 更新"); return; }
            RunBackground("一键安装 / 更新", delegate
            {
                if (!EngineVersion.NeedsInstallOrUpdate(paths))
                {
                    log.Info("已安装且为最新（" + EngineVersion.Packaged(paths) + "），跳过重复安装；需要强制修复请到「安装与修复」页");
                    return;
                }
                ExecuteInstall();
            });
        }

        private void RunInstall()
        {
            RunInstall("安装/修复");
        }

        private void RunInstall(string operation)
        {
            RunBackground(operation, delegate { ExecuteInstall(); });
        }

        private void ExecuteInstall()
        {
            ValidateInstallPrerequisites();
            ApplyCpuPlanBeforeInstall();
            string archiveUsed = null;
            BundledArchiveService.EnsureExtractedForInstall(paths, delegate(string message) { log.Info(message); }, out archiveUsed);
            if (!File.Exists(paths.JavaExe))
            {
                log.Info("Java 25 缺失，开始下载并安装 Azul Zulu JDK 25...");
                ComponentManager.EnsureJdk25(paths);
            }
            RunInstaller();
            if (!HasMikoArgFile(paths.GameRoot))
            {
                log.Warn("安装器返回成功，但未找到启动参数（Miko_Simple.txt / Miko_Lite.txt / vmparams），当前无法启动游戏");
                throw new InvalidOperationException("安装文件已写入，但缺少启动参数（Miko_Simple.txt / vmparams）；请检查游戏根目录后再启动");
            }
            if (archiveUsed != null)
            {
                if (BundledArchiveService.IsFullyInstalled(paths))
                {
                    string deleteError;
                    if (!BundledArchiveService.DeleteArchive(paths, archiveUsed, delegate(string message) { log.Info(message); }, out deleteError)) log.Warn(deleteError);
                }
                else log.Info("组件尚未全部安装，保留组件压缩包: " + archiveUsed);
            }
            RefreshBundleDetection();
            RefreshUplinkReport();
        }

        private void ApplyCpuPlanBeforeInstall()
        {
            try
            {
                CpuAutoTunePlan plan = CpuAutoTune.Detect();
                PerformanceValues values = GameConfig.ReadPerformance(paths);
                if (values.MaxWorkers == plan.RecommendedMaxWorkers && values.ParallelThreads == plan.ParallelThreads) return;
                values.MaxWorkers = plan.RecommendedMaxWorkers; values.ParallelThreads = plan.ParallelThreads;
                GameConfig.WritePerformance(paths, values);
                log.Info("CPU 自动识别并写入配置: " + plan.Summary);
            }
            catch (Exception error) { log.Warn("CPU 自动识别失败（继续安装）: " + error.Message); }
        }

        private void ValidateInstallPrerequisites()
        {
            if (!Directory.Exists(paths.GameRoot) || !File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")))
                throw new InvalidOperationException("游戏目录无效：缺少 starsector-core\\starfarer_obf.jar");
            if (!File.Exists(paths.Installer)) throw new FileNotFoundException("安装器缺失", paths.Installer);
            if (!Directory.Exists(Path.Combine(paths.GameRoot, "mods"))) throw new DirectoryNotFoundException("mods 目录缺失: " + Path.Combine(paths.GameRoot, "mods"));
            if (!File.Exists(Path.Combine(paths.GameRoot, "mods", "enabled_mods.json"))) throw new FileNotFoundException("enabled_mods.json 缺失；请先启动一次游戏生成，或检查 mods 目录", Path.Combine(paths.GameRoot, "mods", "enabled_mods.json"));
            if (!HasMikoArgFile(paths.GameRoot) && !File.Exists(Path.Combine(paths.GameRoot, "vmparams"))) throw new InvalidOperationException("未找到启动参数（Miko_Simple.txt / Miko_Lite.txt / vmparams），无法启动游戏；请先运行一次 Starsector 生成 vmparams 或修复安装");
        }

        private void RunInstaller()
        {
            using (OperationLock.Acquire(paths.GameRoot)) { RunInstallerCore(); }
        }

        private void RunInstallerCore()
        {
            string entry = (paths.EnvEntry != null && File.Exists(paths.EnvEntry)) ? paths.EnvEntry : paths.Installer;
            if (!File.Exists(entry)) throw new FileNotFoundException("安装器缺失", entry);
            string entryArgs = (entry == paths.EnvEntry) ? (" -Mode Auto -GameRoot \"" + paths.GameRoot + "\" -PackageRoot \"" + paths.PackageRoot + "\"") : (" -GameRoot \"" + paths.GameRoot + "\"");
            ProcessStartInfo info = new ProcessStartInfo(PowerShellLocator.Resolve(), "-NoProfile -ExecutionPolicy Bypass -File \"" + entry + "\"" + entryArgs);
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
                log.Info("Java 25: " + (File.Exists(paths.JavaExe) ? "OK" : "缺失"));
                log.Info("启动参数: " + (HasMikoArgFile(paths.GameRoot) ? "OK" : (File.Exists(Path.Combine(paths.GameRoot, "vmparams")) ? "仅 vmparams（启动时由星核模板合成）" : "缺失")));
                log.Info("mods/enabled_mods: " + (File.Exists(Path.Combine(paths.GameRoot, "mods", "enabled_mods.json")) ? "OK" : "缺失"));
                log.Info("安装器: " + (File.Exists(paths.Installer) ? "OK" : "缺失"));
                log.Info("Live JAR state: " + (File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar.galaxy-kernel.state")) ? "OK" : "未转换"));
                log.Info("包版本: " + EngineVersion.Packaged(paths) + " / 已安装: " + (EngineVersion.Installed(paths) ?? "未安装/旧版"));
                log.Info("包目录: " + paths.PackageRoot);
            });
        }

        private void LaunchAction() { StartGame(false); }

        private void PriorityLaunchAction() { StartGame(true); }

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
            string selected = ConsoleFolderDialog.Show(this, Directory.Exists(paths.GameRoot) ? paths.GameRoot : Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "选择远行星号根目录（包含 starsector-core）");
            if (string.IsNullOrEmpty(selected)) return;
            if (!GameRootLocator.IsGameRoot(selected)) { log.Error("该目录不包含 starsector-core/starfarer_obf.jar"); ConsoleDialog.Show(this, "目录无效", "所选目录不包含 starsector-core\\starfarer_obf.jar，请选择远行星号游戏根目录。", DialogTone.Warning); return; }
            paths.ApplyGameRoot(selected, "手动选择");
            try { PathOptions.SaveGameRoot(selected); } catch (Exception saveError) { log.Warn("保存游戏目录指针失败（本次仍可使用）: " + saveError.Message); }
            RefreshStatus(); log.Info("已选择游戏目录: " + selected + "（手动选择）");
        }

        private void AutoDetectGameRoot()
        {
            RunBackground("自动识别游戏目录", delegate
            {
                GameRootCandidate hit = PathOptions.AutoDetect();
                if (hit == null)
                {
                    log.Warn("未自动识别到远行星号目录（已检查程序相邻目录、Steam 库、常见路径与磁盘顶层目录）");
                    try { BeginInvoke((Action)delegate { ConsoleDialog.Show(this, "未找到远行星号目录", "未自动识别到包含 starsector-core\\starfarer_obf.jar 的目录。\n\n请点击「选择游戏目录」手动指定游戏根目录。", DialogTone.Warning); }); } catch { }
                    return;
                }
                try
                {
                    BeginInvoke((Action)delegate
                    {
                        paths.ApplyGameRoot(hit.Root, hit.Source);
                        try { PathOptions.SaveGameRoot(hit.Root); } catch { }
                        log.Info("已自动识别游戏目录: " + hit.Root + "（" + hit.Source + "）");
                        RefreshStatus();
                    });
                }
                catch { }
            });
        }

        private void RefreshComponents()
        {
            try
            {
                string text = "FR: " + Show(ComponentManager.InstalledFr(paths)) + "\r\nHypernova: " + Show(ComponentManager.InstalledHypernova(paths)) + "\r\nJDK 25: " + Show(File.Exists(paths.JavaExe) ? "已安装" : null) + "\r\nVramOptimizer: " + Show(ComponentManager.InstalledVram(paths)) + "（DDS 转换入口：外部交互式 DDSCreator.exe）";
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
                if (!File.Exists(exe)) { log.Error("未找到 VramOptimizer: " + exe + "（请先在组件工坊安装 VramOptimizer）"); return; }
                Process.Start(new ProcessStartInfo(exe) { WorkingDirectory = Path.GetDirectoryName(exe), UseShellExecute = false });
                log.Info("已打开 VramOptimizer 组件工具（外部 GUI）");
            }
            catch (Exception error) { log.Error("打开组件工具失败: " + error.Message); }
        }

        private void SetLabel(Label label, string text)
        {
            if (label == null) return;
            if (label.InvokeRequired) { label.BeginInvoke((Action)(delegate { label.Text = text; })); return; }
            label.Text = text;
        }
    }
}