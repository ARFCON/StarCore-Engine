using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private readonly List<ConsoleButton> actionButtons = new List<ConsoleButton>();
        private Label installOutputLabel;
        private Label bakeLabel;

        private ConsoleButton installUpdateButton;

        private Panel BuildDashboard()
        {
            Panel page = NewPage("总览 // DASHBOARD", "选游戏目录 → 一键安装/更新 → 启动；组件装用一键烘焙；左侧「星核链路」可拖拽查看全部功能状态与错误日志。");
            GlassPanel hero = new GlassPanel(); hero.Location = new Point(24, 104); hero.Size = new Size(980, 198); hero.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; hero.CornerRadius = 12; hero.TitleText = "ENGINE STATUS // 实时状态"; page.Controls.Add(hero);
            statusLine.Font = ConsoleTheme.MonoSmall; statusLine.ForeColor = ConsoleTheme.Text; statusLine.BackColor = Color.Transparent; statusLine.Location = new Point(20, 40); statusLine.Size = new Size(940, 152); statusLine.AutoSize = false; statusLine.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; hero.Controls.Add(statusLine);
            cpuLine.Font = ConsoleTheme.MonoSmall; cpuLine.ForeColor = ConsoleTheme.Muted; cpuLine.BackColor = Color.Transparent; cpuLine.Location = new Point(28, 264); cpuLine.Size = new Size(940, 20); cpuLine.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(cpuLine);
            FlowLayoutPanel quickPrimary = new FlowLayoutPanel(); quickPrimary.Location = new Point(24, 330); quickPrimary.Size = new Size(980, 42); quickPrimary.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; quickPrimary.WrapContents = false; quickPrimary.BackColor = Color.Transparent; page.Controls.Add(quickPrimary);
            installUpdateButton = AddAction(page, "一键安装 / 更新", 0, 0, InstallOrUpdateAction); installUpdateButton.Primary = true; installUpdateButton.Size = new Size(160, 36); MoveToFlow(page, quickPrimary, installUpdateButton);
            ConsoleButton bake = AddAction(page, "一键烘焙", 0, 0, ShowBakeDialog); bake.Size = new Size(112, 36); MoveToFlow(page, quickPrimary, bake);
            ConsoleButton launch = AddAction(page, "启动游戏", 0, 0, LaunchAction); launch.Size = new Size(112, 36); MoveToFlow(page, quickPrimary, launch);
            ConsoleButton admin = AddAction(page, "管理员启动", 0, 0, ElevatedLaunchAction); admin.Size = new Size(122, 36); MoveToFlow(page, quickPrimary, admin);
            ConsoleButton moreToggle = AddAction(page, "更多操作 ▾", 0, 0, delegate { }); moreToggle.Size = new Size(112, 36); MoveToFlow(page, quickPrimary, moreToggle);
            bundleInstallButton = AddAction(page, "安装组件包", 0, 0, ShowBakeDialog); bundleInstallButton.Size = new Size(112, 36); bundleInstallButton.Visible = false; MoveToFlow(page, quickPrimary, bundleInstallButton);
            FlowLayoutPanel quickSecondary = new FlowLayoutPanel(); quickSecondary.Location = new Point(24, 376); quickSecondary.Size = new Size(980, 42); quickSecondary.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; quickSecondary.WrapContents = false; quickSecondary.BackColor = Color.Transparent; page.Controls.Add(quickSecondary);
            ConsoleButton autoDetect = AddAction(page, "自动识别目录", 0, 0, AutoDetectGameRoot); autoDetect.Size = new Size(130, 36); MoveToFlow(page, quickSecondary, autoDetect);
            ConsoleButton choose = AddAction(page, "选择游戏目录", 0, 0, ChooseGameRoot); choose.Size = new Size(130, 36); MoveToFlow(page, quickSecondary, choose);
            ConsoleButton features = AddAction(page, "功能与优化", 0, 0, delegate { ShowPage("features"); }); features.Size = new Size(120, 36); MoveToFlow(page, quickSecondary, features);
            ConsoleButton refresh = AddAction(page, "刷新状态", 0, 0, RefreshStatus); refresh.Size = new Size(100, 36); MoveToFlow(page, quickSecondary, refresh);
            FlowLayoutPanel morePanel = new FlowLayoutPanel(); morePanel.Location = new Point(24, 422); morePanel.Size = new Size(980, 42); morePanel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; morePanel.WrapContents = false; morePanel.BackColor = Color.Transparent; morePanel.Visible = false; page.Controls.Add(morePanel);
            ConsoleButton priority = AddAction(page, "优先启动", 0, 0, PriorityLaunchAction); priority.Size = new Size(112, 36); MoveToFlow(page, morePanel, priority);
            ConsoleButton updateSoftware = AddAction(page, "更新软件", 0, 0, UpdateSoftwareAction); updateSoftware.Size = new Size(112, 36); MoveToFlow(page, morePanel, updateSoftware);
            ConsoleButton uninstall = AddAction(page, "一键卸载", 0, 0, ShowUninstallDialog); uninstall.Size = new Size(112, 36); MoveToFlow(page, morePanel, uninstall);
            aggressiveBox = new ConsoleCheckBox(); aggressiveBox.Text = "激进并行（实验）"; aggressiveBox.Font = ConsoleTheme.Body; aggressiveBox.ForeColor = ConsoleTheme.Text; aggressiveBox.BackColor = ConsoleTheme.Background; aggressiveBox.FlatStyle = FlatStyle.Flat; aggressiveBox.AutoSize = true; aggressiveBox.Location = new Point(24, 434); page.Controls.Add(aggressiveBox);
            aggressiveHint = new Label(); aggressiveHint.Text = "非玩家舰队 Mod AI/脚本回调在 worker 执行；默认开启，异常自动回退主线程并弹窗提醒。"; aggressiveHint.Font = ConsoleTheme.MonoSmall; aggressiveHint.ForeColor = ConsoleTheme.Muted; aggressiveHint.BackColor = ConsoleTheme.Background; aggressiveHint.AutoSize = true; aggressiveHint.MaximumSize = new Size(900, 0); aggressiveHint.Location = new Point(24, 458); page.Controls.Add(aggressiveHint);
            aggressiveBox.Checked = GameConfig.ReadPerformance(paths).AggressiveCampaignParallel;
            aggressiveBox.CheckedChanged += delegate { ToggleAggressiveCampaign(); };
            TableLayoutPanel cards = new TableLayoutPanel(); cards.Location = new Point(24, 494); cards.Size = new Size(980, 152); cards.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; cards.ColumnCount = 2; cards.RowCount = 1; cards.BackColor = Color.Transparent;
            cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 50F)); cards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 50F));
            GlassPanel tipCard = BuildHintCard("✦ 小白提示", "先选远行星号根目录（含 starsector-core）→ 一键安装/更新 → 一键烘焙 → 启动游戏。已安装且最新时不会重复安装。");
            GlassPanel perfCard = BuildHintCard("默认性能", "profile=all / marketDivisor=4 / minParallelItems=256；parallelThreads=auto，按 CPU 自动识别核心上限（最多 64）。");
            cards.Controls.Add(tipCard, 0, 0); cards.Controls.Add(perfCard, 1, 0); page.Controls.Add(cards);
            moreToggle.Click += delegate
            {
                morePanel.Visible = !morePanel.Visible;
                int delta = morePanel.Visible ? 44 : 0;
                moreToggle.Text = morePanel.Visible ? "收起操作 ▴" : "更多操作 ▾";
                aggressiveBox.Top = 434 + delta; aggressiveHint.Top = 458 + delta; cards.Top = 494 + delta;
                GlassPanel gp = page as GlassPanel; if (gp != null) gp.RefreshBaseTops();
            };
            Action apply = delegate
            {
                int width = Math.Max(620, page.ClientSize.Width - 56);
                hero.Width = width; cards.Width = width; quickPrimary.Width = width; quickSecondary.Width = width; morePanel.Width = width;
                aggressiveHint.MaximumSize = new Size(Math.Max(300, width - 48), 0);
            };
            page.Resize += delegate { apply(); };
            return page;
        }

        private void ToggleAggressiveCampaign()
        {
            if (updatingAggressiveOption || aggressiveBox == null) return;
            try
            {
                PerformanceValues values = GameConfig.ReadPerformance(paths);
                if (aggressiveBox.Checked)
                {
                    bool approved = ConsoleDialog.Confirm(this, "确认启用激进并行",
                        "激进并行会把非玩家舰队的 AI、hullmod 和脚本回调放到 worker 线程。\n可能破坏 Mod 兼容、造成存档异常或崩溃。\n只在已备份且愿意测试时启用。\n\n确定写入配置？", "启用", "取消");
                    if (!approved) { updatingAggressiveOption = true; aggressiveBox.Checked = false; updatingAggressiveOption = false; return; }
                }
                values.AggressiveCampaignParallel = aggressiveBox.Checked;
                GameConfig.WritePerformance(paths, values);
                log.Info("激进并行已" + (aggressiveBox.Checked ? "启用" : "关闭") + "，写入配置；下次启动游戏生效");
                RefreshUplinkReport();
            }
            catch (Exception error)
            {
                updatingAggressiveOption = true; aggressiveBox.Checked = !aggressiveBox.Checked; updatingAggressiveOption = false;
                log.Warn("激进并行配置写入失败: " + error.Message);
            }
        }

        private void MoveToFlow(Panel page, FlowLayoutPanel host, ConsoleButton button)
        {
            page.Controls.Remove(button); button.Margin = new Padding(0, 0, 10, 8); button.Height = 36; host.Controls.Add(button);
        }

        private GlassPanel BuildHintCard(string title, string text)
        {
            bool bright = title != null && title.Contains("小白提示");
            GlassPanel card = new GlassPanel(); card.Dock = DockStyle.Fill; card.Margin = new Padding(0, 0, 8, 8); card.CornerRadius = 12; card.TitleText = title;
            if (bright) { card.TopColor = Color.FromArgb(255, 34, 45, 66); card.BottomColor = Color.FromArgb(255, 21, 28, 43); card.GlowBorder = true; }
            Label body = new Label(); body.Text = text; body.Font = bright ? ConsoleTheme.Body : ConsoleTheme.MonoSmall; body.ForeColor = bright ? ConsoleTheme.Text : ConsoleTheme.Muted; body.BackColor = Color.Transparent; body.Location = new Point(18, 44); body.AutoSize = true; body.MaximumSize = new Size(440, 0); card.Controls.Add(body);
            return card;
        }

        private Panel BuildInstall()
        {
            Panel page = NewPage("安装与修复 // INSTALL", "安装器会先恢复再 patch 游戏 JAR、完整替换 Mod 目录；已有旧版本也能覆盖更新。");
            GlassPanel checklist = new GlassPanel(); checklist.TitleText = "CHECKLIST // 安装前提"; checklist.Location = new Point(24, 104); checklist.Size = new Size(980, 134); checklist.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; checklist.CornerRadius = 14; page.Controls.Add(checklist);
            Label checkText = new Label(); checkText.Text = "1. 游戏目录正确（包含 starsector-core）   2. 关闭游戏和官方启动器   3. Java 28 存在（缺失时自动下载）   4. 网络可访问 GitHub/Adoptium。"; checkText.Font = ConsoleTheme.MonoSmall; checkText.ForeColor = ConsoleTheme.Muted; checkText.BackColor = Color.Transparent; checkText.Location = new Point(18, 44); checkText.AutoSize = true; checkText.MaximumSize = new Size(920, 0); checklist.Controls.Add(checkText);
            FlowLayoutPanel actions = new FlowLayoutPanel(); actions.Location = new Point(24, 252); actions.Size = new Size(980, 46); actions.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; actions.WrapContents = false; actions.BackColor = Color.Transparent; page.Controls.Add(actions);
            ConsoleButton install = AddAction(page, "开始安装 / 修复", 0, 0, InstallAction); install.Primary = true; install.Size = new Size(190, 36); MoveToFlow(page, actions, install);
            ConsoleButton check = AddAction(page, "环境检查（只读）", 0, 0, CheckEnvironment); check.Size = new Size(190, 36); MoveToFlow(page, actions, check);
            GlassPanel outputCard = new GlassPanel(); outputCard.TitleText = "INSTALL LOG // 安装输出"; outputCard.Location = new Point(24, 306); outputCard.Size = new Size(980, 170); outputCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; outputCard.CornerRadius = 14; page.Controls.Add(outputCard);
            installOutputLabel = new Label(); installOutputLabel.Font = ConsoleTheme.MonoSmall; installOutputLabel.ForeColor = ConsoleTheme.Muted; installOutputLabel.BackColor = Color.Transparent; installOutputLabel.Location = new Point(18, 42); installOutputLabel.Size = new Size(940, 118); installOutputLabel.AutoSize = false; installOutputLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; outputCard.Controls.Add(installOutputLabel);
            GlassPanel rollbackCard = new GlassPanel(); rollbackCard.TitleText = "ROLLBACK // 回滚说明"; rollbackCard.Location = new Point(24, 486); rollbackCard.Size = new Size(980, 100); rollbackCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; rollbackCard.CornerRadius = 14; page.Controls.Add(rollbackCard);
            Label rollbackText = new Label(); rollbackText.Text = "安装失败可重试；游戏配置/Mod 预设写入前自动备份，失败回滚。修改 JAR 前请确认游戏已关闭；JAR 恢复走 converter restore。"; rollbackText.Font = ConsoleTheme.MonoSmall; rollbackText.ForeColor = ConsoleTheme.Muted; rollbackText.BackColor = Color.Transparent; rollbackText.Location = new Point(18, 42); rollbackText.AutoSize = true; rollbackText.MaximumSize = new Size(920, 0); rollbackCard.Controls.Add(rollbackText);
            page.Resize += delegate
            {
                int width = Math.Max(620, page.ClientSize.Width - 56);
                checklist.Width = width; actions.Width = width; outputCard.Width = width; rollbackCard.Width = width;
                installOutputLabel.Width = Math.Max(300, outputCard.Width - 36);
                checkText.MaximumSize = new Size(Math.Max(300, checklist.Width - 36), 0);
                rollbackText.MaximumSize = new Size(Math.Max(300, rollbackCard.Width - 36), 0);
            };
            return page;
        }

        private Panel BuildBake()
        {
            Panel page = NewPage("组件工坊 // COMPONENTS", "统一安装/校验 FR、Hypernova、Miko/JDK28、VramOptimizer；DDS 转换由外部 DDSCreator.exe 执行，不自动启动游戏。");
            BuildBakeControls(page);
            return page;
        }

        private Panel BuildMods()
        {
            Panel page = NewPage("Mod 管理器 // MODS", "高对比度两栏视图：左侧启用列表，右侧详情与兼容性（错误带 Mod 名称）；保存前自动备份 enabled_mods.json。");
            BuildModsControls(page);
            return page;
        }

        private Panel BuildSettings()
        {
            Panel page = NewPage("游戏配置 // SETTINGS", "显示 / 音频 / 玩法 / 按键；应用前先预览 diff，写入前自动备份 Java Preferences，失败自动回滚。");
            BuildGameSettingsControls(page);
            return page;
        }

        private Panel BuildAdvanced()
        {
            Panel page = NewPage("高级 // ADVANCED", "高级菜单用于愿意调整的玩家；默认性能档保持不变，所有写入前请关闭游戏。");
            BuildAdvancedControls(page);
            return page;
        }

        private Panel NewPage(string title, string subtitle)
        {
            GlassPanel page = new GlassPanel(); page.Dock = DockStyle.Fill; page.CornerRadius = 12; page.EnableCustomScroll();
            Label heading = new Label(); heading.Text = title; heading.Font = ConsoleTheme.Title; heading.ForeColor = ConsoleTheme.Text; heading.AutoSize = true; heading.Location = new Point(24, 16); page.Controls.Add(heading);
            Label sub = new Label(); sub.Text = subtitle; sub.Font = ConsoleTheme.MonoSmall; sub.ForeColor = ConsoleTheme.Muted; sub.BackColor = Color.Transparent; sub.AutoSize = true; sub.Location = new Point(24, 54); sub.MaximumSize = new Size(900, 0); page.Controls.Add(sub);
            page.Resize += delegate { sub.MaximumSize = new Size(Math.Max(400, page.ClientSize.Width - 72), 0); };
            return page;
        }

        private ConsoleButton AddAction(Panel page, string text, int x, int y, Action handler)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Location = new Point(x, y); button.Size = new Size(180, 34); button.Click += delegate { handler(); }; page.Controls.Add(button); actionButtons.Add(button); return button;
        }

        private void AddHint(Panel page, int x, int y, string title, string text)
        {
            Label label = new Label(); label.Text = "[" + title + "]\r\n" + text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Muted; label.BackColor = Color.Transparent; label.Location = new Point(x, y); label.AutoSize = true; label.MaximumSize = new Size(860, 0); page.Controls.Add(label);
            page.Resize += delegate { label.MaximumSize = new Size(Math.Max(300, page.ClientSize.Width - 80), 0); };
        }

        private void SetActionButtons(bool enabled) { foreach (ConsoleButton button in actionButtons) button.Enabled = enabled; }
    }
}