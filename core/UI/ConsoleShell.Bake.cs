using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Baking;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private ProgressBar bakeProgressBar;
        private Label bakeStageLabel;
        private ConsoleButton bakeCancelButton;
        private ConsoleButton bakeRetryButton;
        private BakeJob activeBakeJob;

        private void BuildBakeProgressControls(Panel page, ref int y)
        {
            bakeProgressBar = new ProgressBar(); bakeProgressBar.Minimum = 0; bakeProgressBar.Maximum = 100; bakeProgressBar.Location = new Point(24, y); bakeProgressBar.Size = new Size(620, 16); bakeProgressBar.Anchor = AnchorStyles.Top | AnchorStyles.Left; bakeProgressBar.Visible = false; page.Controls.Add(bakeProgressBar);
            bakeStageLabel = new Label(); bakeStageLabel.Font = ConsoleTheme.MonoSmall; bakeStageLabel.ForeColor = ConsoleTheme.Text; bakeStageLabel.BackColor = Color.Transparent; bakeStageLabel.Location = new Point(24, y + 22); bakeStageLabel.Size = new Size(800, 22); bakeStageLabel.AutoSize = false; bakeStageLabel.AutoEllipsis = true; bakeStageLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(bakeStageLabel);
            bakeProgressButtons = new FlowLayoutPanel(); bakeProgressButtons.Location = new Point(24, y + 48); bakeProgressButtons.Size = new Size(980, 40); bakeProgressButtons.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; bakeProgressButtons.WrapContents = false; bakeProgressButtons.BackColor = Color.Transparent; page.Controls.Add(bakeProgressButtons);
            bakeCancelButton = new ConsoleButton(); bakeCancelButton.Text = "取消任务"; bakeCancelButton.Size = new Size(120, 34); bakeCancelButton.Enabled = false; bakeCancelButton.Click += delegate { CancelBake(); }; MoveToFlow(page, bakeProgressButtons, bakeCancelButton);
            bakeRetryButton = new ConsoleButton(); bakeRetryButton.Text = "重试上次任务"; bakeRetryButton.Size = new Size(140, 34); bakeRetryButton.Enabled = false; bakeRetryButton.Click += delegate { StartBake(lastBakeRequest ?? CaptureBakeRequest()); }; MoveToFlow(page, bakeProgressButtons, bakeRetryButton);
            y += 94;
        }

        private BakeRequest lastBakeRequest;

        private void StartBake()
        {
            StartBake(CaptureBakeRequest());
        }

        private void StartBake(BakeRequest request)
        {
            if (GameRunning()) { log.Error("请先退出游戏，再安装组件"); return; }
            if (request == null) request = CaptureBakeRequest();
            if (request.ComponentIds == null || request.ComponentIds.Length == 0) { log.Warn("未选择任何组件"); return; }
            lastBakeRequest = request;
            BakeJob job = new BakeJob(request.Profile, request.ComponentIds); activeBakeJob = job; job.ProgressChanged += OnBakeProgress;
            SetBakeUi(job, true);
            RunBackground("组件工坊", delegate
            {
                using (OperationLock.Acquire(paths.GameRoot))
                {
                    BackupStore snapshot = BackupBakeState();
                    List<BakeStep> steps = BuildBakeSteps(job, request);
                    BakeJob result = BakeJobRunner.Run(job, steps);
                    if (result.Status != BakeJobStatus.Succeeded)
                    {
                        try { snapshot.Restore(); log.Info("启动配置/启用列表已回滚"); } catch (Exception error) { log.Error("回滚失败: " + error.Message); }
                        log.Warn("组件二进制文件未自动回滚（使用组件自身备份或重新安装）；状态: " + result.Status + " " + result.ErrorMessage);
                    }
                    BeginInvoke((Action)(delegate { SetBakeUi(job, false); RefreshComponents(); RefreshUplinkReport(); }));
                }
            });
        }

        private string[] SelectedBakeComponents()
        {
            List<string> ids = new List<string>();
            if (frBox.Checked) ids.Add(ComponentCatalog.FrId);
            if (hypernovaBox.Checked) ids.Add(ComponentCatalog.HypernovaId);
            if (vramBox.Checked) ids.Add(ComponentCatalog.VramOptimizerId);
            return ids.ToArray();
        }

        private static bool HasComponent(BakeRequest request, string id)
        {
            if (request == null || request.ComponentIds == null) return false;
            foreach (string item in request.ComponentIds) if (string.Equals(item, id, StringComparison.OrdinalIgnoreCase)) return true;
            return false;
        }

        private BackupStore BackupBakeState()
        {
            BackupStore backup = new BackupStore(paths.GameRoot, "bake");
            string[] files = new string[] { "mods\\enabled_mods.json", "mods\\galaxy-kernel\\config\\galaxy-kernel.properties" };
            foreach (string rel in files) backup.SaveFile(Path.Combine(paths.GameRoot, rel), rel.Replace('\\', '/'));
            backup.Commit(); return backup;
        }

        private List<BakeStep> BuildBakeSteps(BakeJob job, BakeRequest request)
        {
            List<BakeStep> steps = new List<BakeStep>();
            if (HasComponent(request, ComponentCatalog.FrId)) steps.Add(FrStep());
            if (HasComponent(request, ComponentCatalog.HypernovaId)) steps.Add(HypernovaStep());
            if (HasComponent(request, ComponentCatalog.VramOptimizerId)) steps.Add(VramStep());
            return steps;
        }

        private BakeStep StepFor(string name, string id, BakeStage stage, Action<BakeStepContext> execute)
        {
            BakeStep step = new BakeStep(name, stage, id, execute); step.MaxAttempts = 2; step.Weight = 2;
            step.Rollback = delegate(BakeStepContext context) { context.Log("回滚步骤占位（配置/启用列表在任务外层恢复）"); };
            return step;
        }

        private BakeStep FrStep()
        {
            return StepFor("FR / Fast Rendering", ComponentCatalog.FrId, BakeStage.Install, delegate(BakeStepContext context)
            {
                context.ThrowIfCancellationRequested(); context.Report("检查官方最新版 FR（GitHub Releases）", 5);
                TryUpdateFr(context);
                if (ComponentManager.InstalledFr(paths) == null) throw new InvalidOperationException("FR 未安装且官方最新版下载失败（仅支持官方最新版渠道，星核不内置组件包）");
                context.Report("FR 完成", 100);
            });
        }

        private void TryUpdateFr(BakeStepContext context)
        {
            try
            {
                ReleaseInfo release = ComponentManager.Latest("Halke1986/starsector-render", ".zip");
                string installed = ComponentManager.InstalledFr(paths);
                if (installed == null || ComponentManager.IsNewer(installed, release.Tag))
                {
                    context.Report("下载并安装官方最新 FR", 50);
                    ComponentManager.InstallFr(paths, release);
                    context.Log("已安装官方最新 FR " + release.Tag);
                }
                else context.Log("FR 已是最新版本 " + installed + "（可选组件，不强制安装）");
            }
            catch (Exception error)
            {
                if (ComponentManager.InstalledFr(paths) == null) throw;
                context.Log("官方最新 FR 获取失败，保留现有版本（可选组件，不强制安装）: " + error.Message);
            }
        }

        private BakeStep HypernovaStep()
        {
            return StepFor("Hypernova", ComponentCatalog.HypernovaId, BakeStage.Install, delegate(BakeStepContext context)
            {
                context.ThrowIfCancellationRequested(); context.Report("检查官方最新版 Hypernova（GitHub Releases）", 5);
                TryUpdateHypernova(context);
                if (ComponentManager.InstalledHypernova(paths) == null) throw new InvalidOperationException("Hypernova 未安装且官方最新版下载失败（仅支持官方最新版渠道，星核不内置组件包）");
                context.Report("Hypernova 完成", 100);
            });
        }

        private void TryUpdateHypernova(BakeStepContext context)
        {
            try
            {
                ReleaseInfo release = ComponentManager.Latest("f25h-233/Hypernova-Infinite-Engine", ".zip");
                string installed = ComponentManager.InstalledHypernova(paths);
                if (installed == null || ComponentManager.IsNewer(installed, release.Tag))
                {
                    context.Report("下载并安装官方最新 Hypernova", 50);
                    ComponentManager.InstallHypernova(paths, release);
                    context.Log("已安装官方最新 Hypernova " + release.Tag);
                }
                else context.Log("Hypernova 已是最新版本 " + installed + "（可选组件，不强制安装）");
            }
            catch (Exception error)
            {
                if (ComponentManager.InstalledHypernova(paths) == null) throw;
                context.Log("官方最新 Hypernova 获取失败，保留现有版本（可选组件，不强制安装）: " + error.Message);
            }
        }

        private BakeStep VramStep()
        {
            return StepFor("VramOptimizer", ComponentCatalog.VramOptimizerId, BakeStage.Install, delegate(BakeStepContext context)
            {
                context.ThrowIfCancellationRequested(); context.Report("检查与当前游戏版本兼容的 VramOptimizer（GitHub Releases）", 5);
                TryUpdateVram(context);
                if (ComponentManager.InstalledVram(paths) == null) throw new InvalidOperationException("VramOptimizer 未安装且没有兼容当前游戏版本的官方发布下载成功（仅支持官方发布渠道，星核不内置组件包）");
                context.Report("VramOptimizer 完成（DDS 转换由 DDSCreator GUI 执行）", 100);
            });
        }

        private void TryUpdateVram(BakeStepContext context)
        {
            string gameVersion = null;
            try
            {
                gameVersion = GameVersionReader.Read(paths.GameRoot);
                if (string.IsNullOrEmpty(gameVersion)) throw new InvalidOperationException("无法读取当前游戏版本（starsector-core/starfarer_obf.jar -> com.fs.starfarer.Version.versionOnly）；为避免装错 VramOptimizer，已取消自动安装/更新");
                VramReleaseChoice choice = VramReleaseResolver.Resolve(gameVersion);
                context.Report("当前游戏 " + gameVersion + " -> VramOptimizer " + choice.Tag + "（目标 " + choice.GameVersion + "）", 15);
                ApplyVramChoice(context, gameVersion, choice);
            }
            catch (Exception error)
            {
                context.Log("VramOptimizer 兼容版检查/安装失败: " + error.Message);
                if (!HasUsableVram(gameVersion)) throw new InvalidOperationException("没有可用的兼容 VramOptimizer：" + error.Message, error);
                context.Log("保留现有兼容 VramOptimizer（可选组件，不强制安装）");
            }
        }

        private bool HasUsableVram(string gameVersion)
        {
            string installed = ComponentManager.InstalledVram(paths);
            if (installed == null) return false;
            string installedGameVersion = ComponentManager.InstalledVramGameVersion(paths);
            if (string.IsNullOrEmpty(gameVersion) || string.IsNullOrEmpty(installedGameVersion)) return true;
            return VramReleasePolicy.IsCompatible(installedGameVersion, gameVersion);
        }

        private void ApplyVramChoice(BakeStepContext context, string gameVersion, VramReleaseChoice choice)
        {
            string installed = ComponentManager.InstalledVram(paths);
            string installedGameVersion = ComponentManager.InstalledVramGameVersion(paths);
            if (!VramReleasePolicy.ShouldInstall(installed, installedGameVersion, choice.Tag, gameVersion))
            {
                context.Log("VramOptimizer 已是当前游戏 " + gameVersion + " 的兼容版本 " + (installed ?? choice.Tag) + "（目标 " + choice.GameVersion + "），无需更新");
                return;
            }
            if (!string.IsNullOrEmpty(installed) && !string.IsNullOrEmpty(installedGameVersion) && !VramReleasePolicy.IsCompatible(installedGameVersion, gameVersion))
                context.Log("现有 VramOptimizer " + installed + " 面向 " + installedGameVersion + "，与当前 " + gameVersion + " 不兼容，改为安装兼容版 " + choice.Tag + "（目标 " + choice.GameVersion + "）");
            else
                context.Log("安装兼容版 VramOptimizer " + choice.Tag + "（目标游戏版本 " + choice.GameVersion + "）");
            context.Report("下载并安装兼容版 VramOptimizer " + choice.Tag, 50);
            ReleaseInfo release = new ReleaseInfo();
            release.Tag = choice.Tag;
            release.Url = choice.Url;
            ComponentManager.InstallVram(paths, release);
            context.Log("已安装兼容当前游戏版本 " + gameVersion + " 的 VramOptimizer " + choice.Tag + "（目标 " + choice.GameVersion + "）");
        }

        private void OnBakeProgress(object sender, BakeProgressEventArgs e)
        {
            Invoke((Action)(delegate
            {
                if (bakeProgressBar != null) bakeProgressBar.Value = Math.Max(0, Math.Min(100, e.Percent));
                SetLabel(bakeStageLabel, e.Stage + " " + (e.StepName ?? string.Empty) + " — " + e.Message);
                log.Add(e.IsError ? "ERROR" : "INFO", e.ToLogLine());
            }));
        }

        private void SetBakeUi(BakeJob job, bool running)
        {
            if (bakeCancelButton != null) bakeCancelButton.Enabled = running;
            if (bakeRetryButton != null) bakeRetryButton.Enabled = !running;
            if (bakeStageLabel != null && running) bakeStageLabel.Text = "准备安装组件: " + string.Join(",", job.ComponentIds);
            if (bakeProgressBar != null) { bakeProgressBar.Visible = running; if (running) bakeProgressBar.Value = 0; }
        }

        private void CancelBake()
        {
            BakeJob job = activeBakeJob; if (job == null) return;
            job.RequestCancel(); log.Warn("已请求取消组件任务（当前步骤内不可中断，步骤边界生效）");
        }
    }
}
