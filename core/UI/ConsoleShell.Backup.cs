using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private ConsoleSelect backupFilesBox;
        private ConsoleSelect backupPrefsBox;
        private Label backupStatusLabel;
        private readonly List<string> backupDirs = new List<string>();
        private readonly List<BackupManifest> backupManifests = new List<BackupManifest>();
        private readonly List<PreferencesBackupInfo> backupPrefs = new List<PreferencesBackupInfo>();

        private Panel BuildBackup()
        {
            Panel page = NewPage("备份与回滚 // BACKUP", "统一查看文件/状态备份与 Java Preferences 备份；恢复前会确认，不会自动覆盖。");
            Label fl = new Label(); fl.Text = "文件/状态备份"; fl.Font = ConsoleTheme.MonoSmall; fl.ForeColor = ConsoleTheme.Text; fl.AutoSize = true; fl.Location = new Point(24, 106); page.Controls.Add(fl);
            backupFilesBox = new ConsoleSelect(); backupFilesBox.Font = ConsoleTheme.MonoSmall; backupFilesBox.Location = new Point(160, 102); backupFilesBox.Width = 560; page.Controls.Add(backupFilesBox);
            AddAction(page, "恢复文件备份", 24, 142, RestoreFileBackup).Width = 160;
            AddAction(page, "刷新备份列表", 200, 142, RefreshBackups).Width = 160;
            AddAction(page, "打开备份目录", 376, 142, OpenBackupFolder).Width = 160;
            Label pl = new Label(); pl.Text = "偏好备份"; pl.Font = ConsoleTheme.MonoSmall; pl.ForeColor = ConsoleTheme.Text; pl.AutoSize = true; pl.Location = new Point(24, 202); page.Controls.Add(pl);
            backupPrefsBox = new ConsoleSelect(); backupPrefsBox.Font = ConsoleTheme.MonoSmall; backupPrefsBox.Location = new Point(160, 198); backupPrefsBox.Width = 560; page.Controls.Add(backupPrefsBox);
            AddAction(page, "恢复偏好备份", 24, 238, RestorePrefsBackup).Width = 160;
            AddAction(page, "恢复游戏 JAR 备份", 200, 238, RestoreJarBackup).Width = 180;
            backupStatusLabel = new Label(); backupStatusLabel.Font = ConsoleTheme.MonoSmall; backupStatusLabel.ForeColor = ConsoleTheme.Muted; backupStatusLabel.Location = new Point(24, 292); backupStatusLabel.Size = new Size(820, 60); backupStatusLabel.AutoSize = false; backupStatusLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(backupStatusLabel);
            page.Resize += delegate { int width = Math.Max(280, page.ClientSize.Width - 160 - 56); backupFilesBox.Width = width; backupPrefsBox.Width = width; backupStatusLabel.Width = Math.Max(400, page.ClientSize.Width - 56); };
            AddHint(page, 24, 366, "说明", "文件备份包括 Mod/组件工坊/偏好目录等 manifest 备份；偏好备份来自 Java Preferences；恢复 JAR 会调用转换器 restore，把 live JAR 恢复为原始备份。组件二进制文件回滚不在本页自动处理（重装组件或使用组件自身备份）。");
            RefreshBackups();
            return page;
        }

        private void RefreshBackups()
        {
            backupDirs.Clear(); backupManifests.Clear(); backupFilesBox.Items.Clear();
            string root = PathLayout.BackupsRoot(paths.GameRoot);
            if (Directory.Exists(root))
            {
                foreach (string dir in Directory.GetDirectories(root))
                {
                    if (string.Equals(Path.GetFileName(dir), "preferences", StringComparison.OrdinalIgnoreCase)) continue;
                    string manifestPath = Path.Combine(dir, "manifest.json");
                    if (!File.Exists(manifestPath)) continue;
                    try { BackupManifest manifest = BackupStore.ReadManifest(dir); backupDirs.Add(dir); backupManifests.Add(manifest); backupFilesBox.Items.Add(manifest.CreatedAt + "  " + manifest.Label + "  (" + manifest.Files.Count + ")"); } catch { }
                }
            }
            if (backupFilesBox.Items.Count > 0) backupFilesBox.SelectedIndex = 0;
            backupPrefs.Clear(); backupPrefsBox.Items.Clear();
            foreach (PreferencesBackupInfo info in GameSettingsService.ListBackups(paths.GameRoot)) { backupPrefs.Add(info); backupPrefsBox.Items.Add(info.CreatedAt + "  " + info.Label); }
            if (backupPrefsBox.Items.Count > 0) backupPrefsBox.SelectedIndex = 0;
            SetLabel(backupStatusLabel, "文件备份: " + backupDirs.Count + "  偏好备份: " + backupPrefs.Count + "  目录: " + root);
        }

        private void RestoreFileBackup()
        {
            int index = backupFilesBox == null ? -1 : backupFilesBox.SelectedIndex;
            if (index < 0 || index >= backupDirs.Count) { SetLabel(backupStatusLabel, "没有可恢复的文件备份"); return; }
            if (!Confirm("恢复文件备份 '" + backupManifests[index].Label + "'？会覆盖对应文件。")) return;
            try { BackupStore.RestoreDirectory(backupDirs[index]); log.Info("已恢复文件备份: " + backupDirs[index]); RefreshBackups(); }
            catch (Exception error) { SetLabel(backupStatusLabel, "恢复失败: " + error.Message); }
        }

        private void RestorePrefsBackup()
        {
            int index = backupPrefsBox == null ? -1 : backupPrefsBox.SelectedIndex;
            if (index < 0 || index >= backupPrefs.Count) { SetLabel(backupStatusLabel, "没有可恢复的偏好备份"); return; }
            if (!Confirm("恢复 Java Preferences 备份 '" + backupPrefs[index].Label + "'？")) return;
            try { JavaPreferencesStore store = new JavaPreferencesStore(); GameSettingsService.Restore(store, backupPrefs[index].Path); log.Info("已恢复偏好备份: " + backupPrefs[index].Id); RefreshBackups(); }
            catch (Exception error) { SetLabel(backupStatusLabel, "恢复失败: " + error.Message); }
        }

        private void RestoreJarBackup()
        {
            if (GameRunning()) { SetLabel(backupStatusLabel, "请先退出游戏和启动器"); return; }
            if (!Confirm("恢复游戏 JAR 到转换器备份？此操作会替换 live JAR。")) return;
            RunBackground("恢复游戏 JAR", delegate
            {
                string script = Path.Combine(paths.PackageRoot, "scripts", "Convert-GalaxyKernel.ps1");
                if (!File.Exists(script)) throw new FileNotFoundException("转换脚本缺失", script);
                ProcessStartInfo info = new ProcessStartInfo(PowerShellLocator.Resolve(), "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\" -Action restore -GameRoot \"" + paths.GameRoot + "\"");
                info.UseShellExecute = false; info.RedirectStandardOutput = true; info.RedirectStandardError = true; info.CreateNoWindow = true;
                using (Process process = Process.Start(info))
                {
                    string output = process.StandardOutput.ReadToEnd() + process.StandardError.ReadToEnd();
                    if (!process.WaitForExit(120000))
                    {
                        try { process.Kill(); } catch { }
                        throw new TimeoutException("JAR 恢复超时（120s），未确认恢复成功");
                    }
                    if (process.ExitCode != 0) throw new InvalidOperationException("restore 退出码 " + process.ExitCode + ": " + output);
                    log.Info("JAR 恢复完成");
                }
            });
        }

        private void OpenBackupFolder()
        {
            string root = PathLayout.BackupsRoot(paths.GameRoot); Directory.CreateDirectory(root);
            Process.Start(new ProcessStartInfo("explorer.exe", "\"" + root + "\"") { UseShellExecute = true });
        }
    }
}
