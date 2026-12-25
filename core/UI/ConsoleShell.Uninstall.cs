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
            ShowUninstallDialog(false);
        }

        private void ShowUninstallDialog(bool smokeTest)
        {
            if (GameRunning()) { log.Error("请先退出游戏，再执行卸载/清理"); if (smokeTest) Environment.ExitCode = 1; else ConsoleDialog.Show(this, "一键卸载 / 选择性清理", "请先退出游戏和官方启动器，再执行卸载 / 清理。", DialogTone.Warning); return; }
            bool removeEngine = true, restoreJar = true;
            bool removeFr = false, removeHypernova = false, removeVram = false;
            using (ConsoleDialogForm dialog = new ConsoleDialogForm("一键卸载 / 选择性清理", 680, 456, DialogTone.Warning))
            {
                dialog.AddMessage("只删除勾选的组件；用户配置会先备份，不删除 saves 和 starcore-data 备份。\n星核不再管理或删除 Java 运行时；旧 jdk-25、jdk-28+13、mikohime 目录如需清理请手动删除。\n程序包目录（本程序所在文件夹）默认保留，卸载完成后可在日志查看路径并手动删除。", 2, 0, 628, 60);
                CheckBox engine = dialog.AddCheck("星核引擎本体（启用项、Mod、游戏根内启动器/控制台副本；恢复旧 Miko 启动 bat）", 2, 68, 620, removeEngine);
                CheckBox jar = dialog.AddCheck("同时恢复游戏 JAR 原始备份（推荐；不勾选将保留星核补丁）", 2, 98, 620, restoreJar);
                CheckBox fr = dialog.AddCheck("卸载 FR / Fast Rendering（fr.exe、fr.bat、说明与配置模板）", 2, 128, 620, removeFr);
                CheckBox hypernova = dialog.AddCheck("卸载 Hypernova Infinite Engine", 2, 158, 620, removeHypernova);
                CheckBox vram = dialog.AddCheck("卸载 VramOptimizer", 2, 188, 620, removeVram);
                Label status = new Label(); status.Font = ConsoleTheme.MonoSmall; status.ForeColor = ConsoleTheme.Warning; status.BackColor = Color.Transparent; status.Location = new Point(2, 226); status.Size = new Size(620, 22); dialog.Body.Controls.Add(status);
                Action syncJar = delegate
                {
                    if (!engine.Checked) { jar.Checked = false; jar.Enabled = false; }
                    else { if (!jar.Enabled) jar.Checked = true; jar.Enabled = true; }
                    status.Text = (engine.Checked && !jar.Checked) ? "将卸载本体但保留游戏 JAR 补丁（之后可手动恢复）" : "";
                };
                engine.CheckedChanged += delegate { syncJar(); };
                jar.CheckedChanged += delegate { status.Text = (engine.Checked && !jar.Checked) ? "将卸载本体但保留游戏 JAR 补丁（之后可手动恢复）" : ""; };
                ConsoleButton ok = dialog.AddFooterButton("开始卸载", true, DialogResult.None, 112);
                ConsoleButton cancel = dialog.AddFooterButton("取消", false, DialogResult.Cancel, 92);
                dialog.AcceptButton = ok; dialog.CancelButton = cancel;
                ok.Click += delegate
                {
                    removeEngine = engine.Checked; restoreJar = jar.Checked;
                    removeFr = fr.Checked; removeHypernova = hypernova.Checked; removeVram = vram.Checked;
                    if (!removeEngine && !restoreJar && !removeFr && !removeHypernova && !removeVram) { status.Text = "请至少勾选一项再开始卸载"; return; }
                    dialog.DialogResult = DialogResult.OK; dialog.Close();
                };
                if (smokeTest)
                {
                    dialog.Shown += delegate
                    {
                        System.Windows.Forms.Timer timer = new System.Windows.Forms.Timer(); timer.Interval = 250;
                        timer.Tick += delegate
                        {
                            timer.Stop();
                            bool passed = jar.Checked && jar.Enabled;
                            engine.Checked = false; if (jar.Checked || jar.Enabled) passed = false;
                            engine.Checked = true; if (!jar.Checked || !jar.Enabled) passed = false;
                            jar.Checked = false; if (jar.Checked || !jar.Enabled || status.Text.Length == 0) passed = false;
                            if (!passed) { Environment.ExitCode = 1; log.Error("UNINSTALL_SMOKE_FAIL"); }
                            else log.Info("UNINSTALL_SMOKE_OK");
                            dialog.DialogResult = DialogResult.Cancel; dialog.Close();
                        };
                        dialog.FormClosed += delegate { timer.Stop(); timer.Dispose(); };
                        timer.Start();
                    };
                }
                if (dialog.ShowDialog(this) != DialogResult.OK) return;
            }
            RunBackground("卸载 / 清理", delegate
            {
                RunUninstaller(removeEngine, restoreJar, removeFr, removeHypernova, removeVram);
                RefreshStatus();
                RefreshComponents();
            });
        }

        private void RunUninstaller(bool removeEngine, bool restoreJar, bool removeFr, bool removeHypernova, bool removeVram)
        {
            using (OperationLock.Acquire(paths.GameRoot)) { RunUninstallerCore(removeEngine, restoreJar, removeFr, removeHypernova, removeVram); }
        }

        private void RunUninstallerCore(bool removeEngine, bool restoreJar, bool removeFr, bool removeHypernova, bool removeVram)
        {
            string script = Path.Combine(paths.PackageRoot, "scripts", "Uninstall-GalaxyKernel.ps1");
            if (!File.Exists(script)) throw new FileNotFoundException("卸载脚本缺失", script);
            string arguments = "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\" -GameRoot \"" + paths.GameRoot + "\"";
            if (removeEngine) arguments += " -RemoveEngine";
            if (restoreJar) arguments += " -RestoreJar";
            if (removeFr) arguments += " -RemoveFr";
            if (removeHypernova) arguments += " -RemoveHypernova";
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
                if (removeEngine) log.Info("程序包目录默认保留：" + paths.PackageRoot + "（可手动删除）；其它旧启动参数文件未改动");
            }
        }
    }
}
