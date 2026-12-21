using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void ShowUninstallDialog()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再执行卸载/清理"); ConsoleDialog.Show(this, "一键卸载 / 选择性清理", "请先退出游戏和官方启动器，再执行卸载 / 清理。", DialogTone.Warning); return; }
            bool removeEngine = true, restoreJar = true, removeGeneratedMiko = true;
            bool removeFr = false, removeHypernova = false, removeMiko = false, removeVram = false;
            using (ConsoleDialogForm dialog = new ConsoleDialogForm("一键卸载 / 选择性清理", 680, 460, DialogTone.Warning))
            {
                dialog.AddMessage("只删除勾选的组件；启动文件/配置会先备份，不删除 saves 和 starcore-data 备份。\nMikohime/JDK28 勾选会删除 mikohime 与 jdk-28+13，保留星核时需重新安装 Java。", 2, 0, 628, 44);
                CheckBox engine = dialog.AddCheck("星核引擎本体（agent 行、启用项、Mod、启动器、控制台）", 2, 52, 620, removeEngine);
                CheckBox jar = dialog.AddCheck("同时恢复游戏 JAR 原始备份（converter restore）", 2, 82, 620, restoreJar);
                CheckBox mikoFiles = dialog.AddCheck("删除星核生成的 Miko_Simple.txt / Miko_Rouge.bat", 2, 112, 620, removeGeneratedMiko);
                CheckBox fr = dialog.AddCheck("卸载 FR / Fast Rendering", 2, 142, 620, removeFr);
                CheckBox hypernova = dialog.AddCheck("卸载 Hypernova Infinite Engine", 2, 172, 620, removeHypernova);
                CheckBox miko = dialog.AddCheck("卸载 Mikohime 配置 + JDK 28", 2, 202, 620, removeMiko);
                CheckBox vram = dialog.AddCheck("卸载 VramOptimizer", 2, 232, 620, removeVram);
                Label status = new Label(); status.Font = ConsoleTheme.MonoSmall; status.ForeColor = ConsoleTheme.Warning; status.BackColor = Color.Transparent; status.Location = new Point(2, 268); status.Size = new Size(620, 22); dialog.Body.Controls.Add(status);
                ConsoleButton ok = dialog.AddFooterButton("开始卸载", true, DialogResult.None, 112);
                ConsoleButton cancel = dialog.AddFooterButton("取消", false, DialogResult.Cancel, 92);
                dialog.AcceptButton = ok; dialog.CancelButton = cancel;
                ok.Click += delegate
                {
                    removeEngine = engine.Checked; restoreJar = jar.Checked; removeGeneratedMiko = mikoFiles.Checked;
                    removeFr = fr.Checked; removeHypernova = hypernova.Checked; removeMiko = miko.Checked; removeVram = vram.Checked;
                    if (!removeEngine && !restoreJar && !removeGeneratedMiko && !removeFr && !removeHypernova && !removeMiko && !removeVram) { status.Text = "请至少勾选一项再开始卸载"; return; }
                    dialog.DialogResult = DialogResult.OK; dialog.Close();
                };
                if (dialog.ShowDialog(this) != DialogResult.OK) return;
            }
            RunBackground("卸载 / 清理", delegate
            {
                RunUninstaller(removeEngine, restoreJar, removeGeneratedMiko, removeFr, removeHypernova, removeMiko, removeVram);
                RefreshStatus();
                RefreshComponents();
            });
        }

        private void RunUninstaller(bool removeEngine, bool restoreJar, bool removeGeneratedMiko, bool removeFr, bool removeHypernova, bool removeMiko, bool removeVram)
        {
            using (OperationLock.Acquire(paths.GameRoot)) { RunUninstallerCore(removeEngine, restoreJar, removeGeneratedMiko, removeFr, removeHypernova, removeMiko, removeVram); }
        }

        private void RunUninstallerCore(bool removeEngine, bool restoreJar, bool removeGeneratedMiko, bool removeFr, bool removeHypernova, bool removeMiko, bool removeVram)
        {
            string script = Path.Combine(paths.PackageRoot, "scripts", "Uninstall-GalaxyKernel.ps1");
            if (!File.Exists(script)) throw new FileNotFoundException("卸载脚本缺失", script);
            string arguments = "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\" -GameRoot \"" + paths.GameRoot + "\"";
            if (removeEngine) arguments += " -RemoveEngine";
            if (restoreJar) arguments += " -RestoreJar";
            if (removeGeneratedMiko) arguments += " -RemoveGeneratedMiko";
            if (removeFr) arguments += " -RemoveFr";
            if (removeHypernova) arguments += " -RemoveHypernova";
            if (removeMiko) arguments += " -RemoveMiko";
            if (removeVram) arguments += " -RemoveVram";
            ProcessStartInfo info = new ProcessStartInfo(PowerShellLocator.Resolve(), arguments);
            info.WorkingDirectory = paths.PackageRoot; info.UseShellExecute = false; info.RedirectStandardOutput = true; info.RedirectStandardError = true; info.CreateNoWindow = true;
            using (Process process = new Process())
            {
                process.StartInfo = info;
                process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (!string.IsNullOrEmpty(e.Data)) log.Info(e.Data); };
                process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs e) { if (!string.IsNullOrEmpty(e.Data)) log.Warn(e.Data); };
                try { process.Start(); } catch (Exception startError) { throw new InvalidOperationException("无法启动卸载器: " + startError.Message, startError); }
                process.BeginOutputReadLine(); process.BeginErrorReadLine();
                if (!process.WaitForExit(120000)) { try { process.Kill(); } catch { } throw new TimeoutException("卸载器超时（120s）"); }
                process.WaitForExit();
                if (process.ExitCode != 0) throw new InvalidOperationException("卸载器退出码 " + process.ExitCode);
                log.Info("卸载/清理完成");
            }
        }
    }
}