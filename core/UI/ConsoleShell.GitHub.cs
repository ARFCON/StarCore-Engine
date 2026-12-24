using System;
using System.IO;
using System.Threading;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private volatile string githubLatest;
        private volatile string githubError;
        private int githubCheckInFlight;
        private string lastGitHubLog;

        private void ApplyStatusLine()
        {
            if (IsDisposed) return;
            EngineVersionInspection engine = EngineVersion.Inspect(paths, githubLatest, githubError);
            statusLine.Text = "游戏目录: " + paths.GameRoot + "\r\n" + engine.StatusLine
                + "\r\nJava 运行时: " + JavaStatusText()
                + "\r\nLive JAR: " + ShortHash(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar"))
                + "\r\nAgent: " + ShortHash(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"));
        }

        private string JavaStatusText()
        {
            JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, null, true);
            return java.Ok ? ("Java " + java.Major + " @ " + java.Exe) : "未找到 Java 17+（可在设置中指定路径）";
        }

        private void StartGitHubVersionCheck()
        {
            if (Interlocked.CompareExchange(ref githubCheckInFlight, 1, 0) != 0) return;
            ThreadPool.QueueUserWorkItem(delegate
            {
                string error;
                string latest = EngineVersion.GetGitHubLatest(out error);
                githubLatest = latest;
                githubError = error;
                try
                {
                    if (!IsDisposed && IsHandleCreated)
                    {
                        BeginInvoke((Action)delegate
                        {
                            Interlocked.Exchange(ref githubCheckInFlight, 0);
                            ApplyStatusLine();
                            string signature = latest != null ? "latest=" + latest : "error=" + error;
                            if (signature != lastGitHubLog)
                            {
                                lastGitHubLog = signature;
                                if (latest != null) log.Info("GitHub 最新版本: " + latest);
                                else if (!string.IsNullOrEmpty(error)) log.Warn("GitHub 最新版本检查失败: " + error);
                            }
                        });
                    }
                    else Interlocked.Exchange(ref githubCheckInFlight, 0);
                }
                catch { Interlocked.Exchange(ref githubCheckInFlight, 0); }
            });
        }
    }
}