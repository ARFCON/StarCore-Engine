using System;
using System.Diagnostics;
using System.IO;
using System.Threading;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private void UpdateSoftwareAction()
        {
            if (busy) { log.Warn("已有任务正在执行: 更新软件"); return; }
            SetBusy(true);
            log.Info("任务开始: 更新软件");
            Thread thread = new Thread(delegate()
            {
                try
                {
                    log.Info("正在检查 GitHub 最新版本...");
                    EngineRelease release = EngineUpdater.FetchLatest();
                    string current = EngineVersion.Packaged(paths);
                    log.Info("GitHub 最新软件版本: v" + release.Version + "（当前 v" + current + "）");
                    if (!EngineUpdater.IsNewer(release.Version, current))
                    {
                        log.Info("当前已是最新软件版本: v" + current);
                        ShowInfoFromWorker("当前已是最新软件版本: v" + current + "\nGitHub 最新: v" + release.Version);
                        return;
                    }
                    bool approved = false;
                    using (ManualResetEvent done = new ManualResetEvent(false))
                    {
                        try
                        {
                            BeginInvoke((Action)delegate
                            {
                                approved = ConsoleDialog.Confirm(this, "StarCore Engine · 更新软件", "发现新版本 v" + release.Version + "（当前 v" + current + "）。\n\n将先对 GitHub 直连与多个国内镜像测速，再使用最快源多线程下载完整包；下载完成后会自动关闭控制台、应用更新并重新打开。\n\n是否继续？", "继续更新", "取消", DialogTone.Info);
                                done.Set();
                            });
                        }
                        catch { }
                        done.WaitOne();
                    }
                    if (!approved) { log.Info("已取消软件更新"); return; }
                    string zip = EngineUpdater.DownloadLatest(release, delegate(string message) { log.Info(message); });
                    string staging = EngineUpdater.ExtractRelease(zip, delegate(string message) { log.Info(message); });
                    string logPath = EngineUpdater.EnsureUpdateLogPath();
                    try
                    {
                        BeginInvoke((Action)delegate
                        {
                            try
                            {
                                EngineUpdater.StartApplyScript(paths, staging, logPath);
                                log.Info("更新已下载并准备应用；控制台将关闭、自动更新并重新打开。更新日志: " + logPath);
                                BeginInvoke((Action)delegate { this.Close(); });
                            }
                            catch (Exception error) { log.Error("启动更新失败: " + error.Message); }
                        });
                    }
                    catch (Exception error) { log.Error("调度更新失败: " + error.Message); }
                }
                catch (Exception error) { log.Error("更新软件失败: " + error.Message); }
                finally
                {
                    try { BeginInvoke((Action)delegate { if (!IsDisposed) { SetBusy(false); RefreshStatus(); } }); } catch { }
                }
            });
            thread.IsBackground = true; thread.Start();
        }

        private void ShowInfoFromWorker(string message)
        {
            try
            {
                if (IsDisposed || !IsHandleCreated) return;
                BeginInvoke((Action)delegate { ConsoleDialog.Show(this, "StarCore Engine", message, DialogTone.Info); });
            }
            catch { }
        }
    }
}