using System;
using System.Drawing;
using System.Text;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private ConsoleTextScrollView featureStatusView;
        private CheckBox featAggressive, featMarket, featBatch, featStar, featEvent, featSafeMode;
        private Label featureCpuLabel;

        private Panel BuildFeatures()
        {
            Panel page = NewPage("星核自研优化 // ENGINE", "自研优化 / 渲染 / 资产 / 战斗随星核本体提供；FR / Hypernova / VramOptimizer 为可选组件，可在「组件工坊」手动安装。集中查看全部功能状态，关键开关可在此调整并写回配置（重启游戏生效）。");
            GlassPanel statusCard = new GlassPanel(); statusCard.TitleText = "ENGINE STATUS // 自研模块与功能状态"; statusCard.Location = new Point(24, 104); statusCard.Size = new Size(980, 196); statusCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; statusCard.CornerRadius = 14; page.Controls.Add(statusCard);
            featureStatusView = new ConsoleTextScrollView(); featureStatusView.Location = new Point(8, 30); featureStatusView.Size = new Size(964, 160); featureStatusView.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; statusCard.Controls.Add(featureStatusView);
            GlassPanel toggleCard = new GlassPanel(); toggleCard.TitleText = "TOGGLES // 开关（写回单一配置源）"; toggleCard.Location = new Point(24, 314); toggleCard.Size = new Size(980, 326); toggleCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; toggleCard.CornerRadius = 14; page.Controls.Add(toggleCard);
            featAggressive = AddFeatureCheck(toggleCard, "激进并行（aggressiveCampaignParallel）— 异常自动回退主线程，默认开启", 42);
            featMarket = AddFeatureCheck(toggleCard, "市场商品循环并行（marketCommodityParallel）", 72);
            featBatch = AddFeatureCheck(toggleCard, "跨市场批次并行（batchCommodityParallel）", 102);
            featStar = AddFeatureCheck(toggleCard, "星系调度（starSystemSchedule）", 132);
            featEvent = AddFeatureCheck(toggleCard, "市场事件缓存（marketEventCache）", 162);
            featSafeMode = AddFeatureCheck(toggleCard, "安全模式（关闭诊断探针/渲染合批/帧批次/激进并行/脚本并行/市场合批；启动时由星核启动器直接追加 -D…=false，不读取或改写旧启动参数文件）", 192);
            ButtonRowTo(toggleCard, 232, new string[] { "应用功能开关", "自动识别 CPU 并应用", "复制错误日志", "刷新状态" }, new int[] { 150, 210, 140, 110 }, new Action[] { ApplyFeatureToggles, ApplyCpuAutoTune, CopyErrorLogs, RefreshFeaturesPage });
            featureCpuLabel = new Label(); featureCpuLabel.Font = ConsoleTheme.MonoSmall; featureCpuLabel.ForeColor = ConsoleTheme.Text; featureCpuLabel.BackColor = Color.Transparent; featureCpuLabel.Location = new Point(20, 280); featureCpuLabel.Size = new Size(940, 22); featureCpuLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; toggleCard.Controls.Add(featureCpuLabel);
            AddHint(page, 24, 656, "说明", "状态来自配置、组件文件、Live JAR state 与 aggressive-errors.log 的静态检查；未启用/回退/异常会列在左侧星核链路。自研优化 / 渲染 / 资产 / 战斗随星核本体提供；FR / Hypernova / VramOptimizer 为可选组件，仅在「组件工坊」手动勾选或本地 zip 导入时安装。诊断类探针默认关闭（parallelMetrics/fleetCacheMetrics=false；hotspotProbe 仅安全模式强制关）；aggressiveScriptParallel/mergeMarketPhases 默认开启（异常按阶段回退）；allowRetiredExperimental 默认关；帧级批次与渲染批处理由 JVM -D 开关控制。");
            page.Resize += delegate { int width = Math.Max(620, page.ClientSize.Width - 56); statusCard.Width = width; toggleCard.Width = width; featureStatusView.Width = Math.Max(300, width - 16); featureCpuLabel.Width = Math.Max(300, width - 40); };
            return page;
        }

        private static CheckBox AddFeatureCheck(Panel host, string text, int y)
        {
            CheckBox box = new ConsoleCheckBox(); box.Text = text; box.AutoSize = true; box.Font = ConsoleTheme.MonoSmall; box.ForeColor = ConsoleTheme.Text; box.BackColor = ConsoleTheme.Background; box.FlatStyle = FlatStyle.Flat; box.Location = new Point(20, y); host.Controls.Add(box); return box;
        }

        private void ButtonRowTo(Panel host, int y, string[] labels, int[] widths, Action[] handlers)
        {
            FlowLayoutPanel row = new FlowLayoutPanel(); row.Location = new Point(16, y); row.Size = new Size(940, 42); row.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; row.WrapContents = false; row.BackColor = Color.Transparent; host.Controls.Add(row);
            for (int i = 0; i < labels.Length; i++)
            {
                int index = i;
                ConsoleButton button = new ConsoleButton(); button.Text = labels[index]; button.Size = new Size(widths[index], 34); button.Margin = new Padding(0, 0, 8, 0); button.Click += delegate { handlers[index](); }; row.Controls.Add(button);
            }
        }

        private void RefreshFeaturesPage()
        {
            if (featureStatusView == null) return;
            try
            {
                RuntimeReport report = RuntimeReportService.Build(paths);
                StringBuilder text = new StringBuilder();
                foreach (FeatureStateItem item in report.Modules) text.Append("[").Append(item.State).Append("] ").Append(item.Name).Append(" — ").Append(item.Detail).AppendLine();
                text.AppendLine();
                foreach (FeatureStateItem item in report.Components) text.Append("[").Append(item.State).Append("] 组件 ").Append(item.Name).Append(" — ").Append(item.Detail).AppendLine();
                if (report.Components.Count > 0) text.AppendLine();
                text.AppendLine("系统兼容: " + report.SystemSummary);
                text.AppendLine();
                foreach (FeatureStateItem item in report.Features)
                {
                    text.Append("[").Append(item.State).Append("] ").Append(item.Name).Append(" — ").Append(item.Detail).AppendLine();
                }
                text.AppendLine();
                text.AppendLine(report.Rollbacks.Count == 0 ? "错误回退记录: 无" : "错误回退记录（最近 " + report.Rollbacks.Count + " 条）:");
                foreach (string line in report.Rollbacks) text.AppendLine("  " + line);
                featureStatusView.SetText(text.ToString());
                PerformanceValues perf = GameConfig.ReadPerformance(paths);
                if (featAggressive != null) featAggressive.Checked = perf.AggressiveCampaignParallel;
                if (featMarket != null) featMarket.Checked = perf.MarketCommodityParallel;
                if (featBatch != null) featBatch.Checked = perf.BatchCommodityParallel;
                if (featStar != null) featStar.Checked = perf.StarSystemSchedule;
                if (featEvent != null) featEvent.Checked = perf.MarketEventCache;
                if (featSafeMode != null) featSafeMode.Checked = perf.SafeMode;
                if (featureCpuLabel != null) featureCpuLabel.Text = "CPU 自动识别: " + CpuAutoTune.Detect().Summary;
            }
            catch (Exception error) { featureStatusView.SetText("读取功能状态失败: " + error.Message); }
        }

        private void ApplyFeatureToggles()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再应用功能开关"); ConsoleDialog.Show(this, "应用功能开关", "请先退出游戏和官方启动器，再应用功能开关。", DialogTone.Warning); return; }
            try
            {
                PerformanceValues values = GameConfig.ReadPerformance(paths);
                if (featAggressive.Checked && !values.AggressiveCampaignParallel)
                {
                    if (!ConsoleDialog.Confirm(this, "确认启用激进并行", "激进并行会把非玩家舰队的 AI、hullmod 和脚本回调放到 worker 线程。\n可能破坏 Mod 兼容、造成存档异常或崩溃。\n只在已备份且愿意测试时启用。\n\n确定写入配置？", "启用", "取消")) return;
                }
                values.AggressiveCampaignParallel = featAggressive.Checked;
                values.MarketCommodityParallel = featMarket.Checked; values.BatchCommodityParallel = featBatch.Checked;
                values.StarSystemSchedule = featStar.Checked; values.MarketEventCache = featEvent.Checked;
                values.SafeMode = featSafeMode != null && featSafeMode.Checked;
                GameConfig.WritePerformance(paths, values);
                if (aggressiveBox != null) { updatingAggressiveOption = true; aggressiveBox.Checked = values.AggressiveCampaignParallel; updatingAggressiveOption = false; }
                log.Info("功能开关已写入配置，重启游戏生效");
                RefreshUplinkReport(); RefreshFeaturesPage();
            }
            catch (Exception error) { log.Error("应用功能开关失败: " + error.Message); ConsoleDialog.Show(this, "应用失败", "应用功能开关失败: " + error.Message, DialogTone.Error); }
        }

        private void ApplyCpuAutoTune()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再自动识别 CPU 核心"); ConsoleDialog.Show(this, "CPU 自动识别", "请先退出游戏和官方启动器，再修改核心上限配置。", DialogTone.Warning); return; }
            try
            {
                CpuAutoTunePlan plan = CpuAutoTune.Detect();
                PerformanceValues values = GameConfig.ReadPerformance(paths);
                values.MaxWorkers = plan.RecommendedMaxWorkers; values.ParallelThreads = plan.ParallelThreads;
                GameConfig.WritePerformance(paths, values);
                if (maxWorkersBox != null) maxWorkersBox.Value = Clamp(plan.RecommendedMaxWorkers, 4, 64);
                if (parallelThreadsBox != null) parallelThreadsBox.Text = plan.ParallelThreads;
                log.Info("CPU 自动识别并应用: " + plan.Summary + "，重启游戏生效");
                RefreshUplinkReport(); RefreshFeaturesPage();
            }
            catch (Exception error) { log.Error("CPU 自动识别失败: " + error.Message); }
        }

        private void AutoApplyCpuOnStartup()
        {
            try
            {
                string installed = CpuAutoTune.InstalledConfigPath(paths.GameRoot);
                if (!System.IO.File.Exists(installed)) return;
                CpuAutoTuneResult result = CpuAutoTune.Apply(paths);
                if (result.Applied) log.Info("CPU 自动识别已更新配置: " + result.Message);
            }
            catch (Exception error) { log.Warn("CPU 自动识别失败: " + error.Message); }
        }
    }
}
