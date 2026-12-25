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
            Panel page = NewPage("主页 // HOME", "新手三步：① 选择或识别游戏目录 ② 一键安装 / 更新 ③ 启动游戏。Java 可在本页检测并更换；常用功能收进下方卡片，更多操作默认收起。");
            GlassPanel hero = new GlassPanel(); hero.Location = new Point(24, 96); hero.Size = new Size(980, 116); hero.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; hero.CornerRadius = 12; hero.TitleText = "ENGINE STATUS // 实时状态"; page.Controls.Add(hero);
            statusLine.Font = ConsoleTheme.MonoSmall; statusLine.ForeColor = ConsoleTheme.Text; statusLine.BackColor = Color.Transparent; statusLine.Location = new Point(20, 34); statusLine.Size = new Size(940, 78); statusLine.AutoSize = false; statusLine.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; hero.Controls.Add(statusLine);
            cpuLine.Font = ConsoleTheme.MonoSmall; cpuLine.ForeColor = ConsoleTheme.Muted; cpuLine.BackColor = Color.Transparent; cpuLine.Location = new Point(28, 216); cpuLine.Size = new Size(940, 20); cpuLine.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(cpuLine);
            FlowLayoutPanel quickPrimary = new FlowLayoutPanel(); quickPrimary.Location = new Point(24, 240); quickPrimary.Size = new Size(980, 42); quickPrimary.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; quickPrimary.WrapContents = false; quickPrimary.BackColor = Color.Transparent; page.Controls.Add(quickPrimary);
            installUpdateButton = AddAction(page, "一键安装 / 更新", 0, 0, InstallOrUpdateAction); installUpdateButton.Primary = true; MoveToFlow(page, quickPrimary, installUpdateButton); installUpdateButton.Size = new Size(176, 34);
            homeLaunchButton = AddAction(page, "启动游戏", 0, 0, LaunchAction); MoveToFlow(page, quickPrimary, homeLaunchButton); homeLaunchButton.Size = new Size(150, 34);
            ConsoleButton gameRoot = AddAction(page, "选择 / 识别目录", 0, 0, ShowGameRootChooser); MoveToFlow(page, quickPrimary, gameRoot); gameRoot.Size = new Size(168, 34);
            TableLayoutPanel infoCards = new TableLayoutPanel(); infoCards.Location = new Point(24, 290); infoCards.Size = new Size(980, 124); infoCards.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; infoCards.ColumnCount = 3; infoCards.RowCount = 1; infoCards.BackColor = Color.Transparent;
            for (int i = 0; i < 3; i++) infoCards.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 33.33F));
            GlassPanel gameCard = BuildInfoCard("GAME // 游戏目录", out gameCardLabel, 0); gameCard.Margin = new Padding(0, 0, 10, 0);
            GlassPanel javaCard = BuildInfoCard("JAVA // 启动环境", out javaCardLabel, 10); AddCardButton(javaCard, "更换 Java", ShowJavaManagerDialog);
            GlassPanel compCard = BuildInfoCard("COMPONENTS // 可选组件", out componentCardLabel, 0); AddCardButton(compCard, "可选组件", ShowBakeDialog);
            infoCards.Controls.Add(gameCard, 0, 0); infoCards.Controls.Add(javaCard, 1, 0); infoCards.Controls.Add(compCard, 2, 0); page.Controls.Add(infoCards);
            GlassPanel quickCard = new GlassPanel(); quickCard.Location = new Point(24, 422); quickCard.Size = new Size(980, 116); quickCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; quickCard.CornerRadius = 12; quickCard.TitleText = "QUICK ACCESS // 常用功能"; page.Controls.Add(quickCard);
            TableLayoutPanel quickGrid = new TableLayoutPanel(); quickGrid.Location = new Point(16, 36); quickGrid.Size = new Size(948, 72); quickGrid.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; quickGrid.ColumnCount = 3; quickGrid.RowCount = 2; quickGrid.BackColor = Color.Transparent;
            for (int i = 0; i < 3; i++) quickGrid.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 33.33F));
            for (int i = 0; i < 2; i++) quickGrid.RowStyles.Add(new RowStyle(SizeType.Percent, 50F));
            AddGridButton(page, quickGrid, 0, 0, "Java 管理器", ShowJavaManagerDialog); AddGridButton(page, quickGrid, 1, 0, "组件工坊", delegate { ShowPage("bake"); }); AddGridButton(page, quickGrid, 2, 0, "Mod 管理器", delegate { ShowPage("mods"); });
            AddGridButton(page, quickGrid, 0, 1, "游戏配置", delegate { ShowPage("settings"); }); AddGridButton(page, quickGrid, 1, 1, "功能与优化", delegate { ShowPage("features"); }); AddGridButton(page, quickGrid, 2, 1, "备份与回滚", delegate { ShowPage("backup"); });
            quickCard.Controls.Add(quickGrid);
            FlowLayoutPanel utilRow = new FlowLayoutPanel(); utilRow.Location = new Point(24, 546); utilRow.Size = new Size(980, 42); utilRow.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; utilRow.WrapContents = false; utilRow.BackColor = Color.Transparent; page.Controls.Add(utilRow);
            ConsoleButton moreToggle = AddAction(page, "更多操作 ▾", 0, 0, delegate { }); MoveToFlow(page, utilRow, moreToggle); moreToggle.Size = new Size(132, 36);
            ConsoleButton refresh = AddAction(page, "刷新状态", 0, 0, RefreshStatus); MoveToFlow(page, utilRow, refresh); refresh.Size = new Size(110, 36);
            Panel morePanel = new Panel(); morePanel.Location = new Point(24, 594); morePanel.Size = new Size(980, 150); morePanel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; morePanel.BackColor = Color.Transparent; morePanel.Visible = false; page.Controls.Add(morePanel);
            FlowLayoutPanel moreButtons = new FlowLayoutPanel(); moreButtons.Location = new Point(0, 0); moreButtons.Size = new Size(980, 42); moreButtons.WrapContents = false; moreButtons.BackColor = Color.Transparent; morePanel.Controls.Add(moreButtons);
            ConsoleButton admin = AddAction(page, "管理员启动", 0, 0, ElevatedLaunchAction); MoveToFlow(page, moreButtons, admin); admin.Size = new Size(126, 36);
            ConsoleButton priority = AddAction(page, "优先启动", 0, 0, PriorityLaunchAction); MoveToFlow(page, moreButtons, priority); priority.Size = new Size(116, 36);
            ConsoleButton updateSoftware = AddAction(page, "更新软件", 0, 0, UpdateSoftwareAction); MoveToFlow(page, moreButtons, updateSoftware); updateSoftware.Size = new Size(116, 36);
            ConsoleButton uninstall = AddAction(page, "一键卸载", 0, 0, ShowUninstallDialog); MoveToFlow(page, moreButtons, uninstall); uninstall.Size = new Size(116, 36);
            aggressiveBox = new ConsoleCheckBox(); aggressiveBox.Text = "激进并行（实验）"; aggressiveBox.Font = ConsoleTheme.Body; aggressiveBox.ForeColor = ConsoleTheme.Text; aggressiveBox.BackColor = Color.Transparent; aggressiveBox.FlatStyle = FlatStyle.Flat; aggressiveBox.AutoSize = true; aggressiveBox.Location = new Point(4, 50); morePanel.Controls.Add(aggressiveBox);
            aggressiveHint = new Label(); aggressiveHint.Text = "非玩家舰队 Mod AI/脚本回调在 worker 执行；默认开启，异常自动回退主线程并弹窗提醒。仅在愿意承担 Mod 兼容风险时启用。"; aggressiveHint.Font = ConsoleTheme.MonoSmall; aggressiveHint.ForeColor = ConsoleTheme.Muted; aggressiveHint.BackColor = Color.Transparent; aggressiveHint.AutoSize = true; aggressiveHint.MaximumSize = new Size(900, 0); aggressiveHint.Location = new Point(4, 78); morePanel.Controls.Add(aggressiveHint);
            aggressiveBox.Checked = GameConfig.ReadPerformance(paths).AggressiveCampaignParallel;
            aggressiveBox.CheckedChanged += delegate { ToggleAggressiveCampaign(); };
            moreToggle.Click += delegate
            {
                morePanel.Visible = !morePanel.Visible;
                moreToggle.Text = morePanel.Visible ? "收起操作 ▴" : "更多操作 ▾";
                GlassPanel gp = page as GlassPanel; if (gp != null) gp.RefreshBaseTops();
            };
            Action apply = delegate
            {
                if (UiDpi.Scaling) return;
                int width = Math.Max(620, page.ClientSize.Width - 60);
                hero.Width = width; infoCards.Width = width; quickCard.Width = width; quickGrid.Width = Math.Max(300, width - 32); utilRow.Width = width; morePanel.Width = width; moreButtons.Width = width;
                statusLine.Width = Math.Max(300, width - 40); cpuLine.Width = Math.Max(300, width - 48); quickPrimary.Width = width;
                aggressiveHint.MaximumSize = new Size(Math.Max(300, width - 48), 0);
            };
            page.Resize += delegate { apply(); };
            apply();
            RefreshHomeCards();
            return page;
        }

        private GlassPanel BuildInfoCard(string title, out Label body, int rightMargin)
        {
            GlassPanel card = new GlassPanel(); card.Dock = DockStyle.Fill; card.Margin = new Padding(0, 0, rightMargin, 0); card.CornerRadius = 12; card.TitleText = title;
            Label label = new Label(); label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Text; label.BackColor = Color.Transparent; label.Location = new Point(16, 36); label.Size = new Size(200, 46); label.AutoSize = false; label.AutoEllipsis = true;
            card.Controls.Add(label);
            card.Resize += delegate { label.Width = Math.Max(120, card.ClientSize.Width - 32); };
            body = label;
            return card;
        }

        private void AddCardButton(GlassPanel card, string text, Action handler)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Size = new Size(140, 28); button.Location = new Point(16, Math.Max(56, card.Height - 38)); button.Anchor = AnchorStyles.Left | AnchorStyles.Bottom;
            button.Click += delegate { handler(); }; card.Controls.Add(button); actionButtons.Add(button);
        }

        private void AddGridButton(Panel page, TableLayoutPanel grid, int column, int row, string text, Action handler)
        {
            ConsoleButton button = AddAction(page, text, 0, 0, handler); page.Controls.Remove(button);
            button.Dock = DockStyle.Fill; button.Margin = new Padding(0, 0, 8, 8); grid.Controls.Add(button, column, row);
        }

        private void ShowGameRootChooser()
        {
            bool auto = false; bool manual = false;
            using (ConsoleDialogForm dialog = new ConsoleDialogForm("游戏目录", 580, 280, DialogTone.Info))
            {
                string current = string.IsNullOrEmpty(paths.GameRoot) ? "（尚未选择）" : paths.GameRoot;
                dialog.AddMessage("当前游戏目录：\n" + current + "\n\n首次使用建议点「自动识别」；识别不到时再手动选择包含 starsector-core 的游戏根目录。", 2, 0, 528, 100);
                ConsoleButton autoButton = dialog.AddFooterButton("自动识别", true, DialogResult.None, 110);
                ConsoleButton manualButton = dialog.AddFooterButton("手动选择", false, DialogResult.None, 110);
                ConsoleButton cancel = dialog.AddFooterButton("取消", false, DialogResult.Cancel, 90);
                dialog.AcceptButton = autoButton; dialog.CancelButton = cancel;
                autoButton.Click += delegate { auto = true; dialog.DialogResult = DialogResult.OK; dialog.Close(); };
                manualButton.Click += delegate { manual = true; dialog.DialogResult = DialogResult.OK; dialog.Close(); };
                dialog.ShowDialog(this);
            }
            if (manual) ChooseGameRoot(); else if (auto) AutoDetectGameRoot();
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

        private Panel BuildInstall()
        {
            Panel page = NewPage("安装与修复 // INSTALL", "安装器会先恢复再 patch 游戏 JAR、完整替换 Mod 目录；已有旧版本也能覆盖更新。");
            GlassPanel checklist = new GlassPanel(); checklist.TitleText = "CHECKLIST // 安装前提"; checklist.Location = new Point(24, 104); checklist.Size = new Size(980, 134); checklist.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; checklist.CornerRadius = 14; page.Controls.Add(checklist);
            Label checkText = new Label(); checkText.Text = "1. 游戏目录正确（包含 starsector-core）   2. 关闭游戏和官方启动器   3. 任意 Java 17+ 可用（星核不下载、不安装）   4. 网络可访问 GitHub（可选组件仅在手动勾选时从 GitHub 官方发布渠道下载，VramOptimizer 按当前游戏版本选择兼容版，不强制安装）。"; checkText.Font = ConsoleTheme.MonoSmall; checkText.ForeColor = ConsoleTheme.Muted; checkText.BackColor = Color.Transparent; checkText.Location = new Point(18, 44); checkText.AutoSize = true; checkText.MaximumSize = new Size(920, 0); checklist.Controls.Add(checkText);
            FlowLayoutPanel actions = new FlowLayoutPanel(); actions.Location = new Point(24, 252); actions.Size = new Size(980, 46); actions.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; actions.WrapContents = false; actions.BackColor = Color.Transparent; page.Controls.Add(actions);
            ConsoleButton install = AddAction(page, "开始安装 / 修复", 0, 0, InstallAction); install.Primary = true; install.Size = new Size(190, 36); MoveToFlow(page, actions, install);
            ConsoleButton check = AddAction(page, "环境检查（只读）", 0, 0, CheckEnvironment); check.Size = new Size(190, 36); MoveToFlow(page, actions, check);
            GlassPanel outputCard = new GlassPanel(); outputCard.TitleText = "INSTALL LOG // 安装输出"; outputCard.Location = new Point(24, 306); outputCard.Size = new Size(980, 170); outputCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; outputCard.CornerRadius = 14; page.Controls.Add(outputCard);
            installOutputLabel = new Label(); installOutputLabel.Font = ConsoleTheme.MonoSmall; installOutputLabel.ForeColor = ConsoleTheme.Muted; installOutputLabel.BackColor = Color.Transparent; installOutputLabel.Location = new Point(18, 42); installOutputLabel.Size = new Size(940, 118); installOutputLabel.AutoSize = false; installOutputLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; outputCard.Controls.Add(installOutputLabel);
            GlassPanel rollbackCard = new GlassPanel(); rollbackCard.TitleText = "ROLLBACK // 回滚说明"; rollbackCard.Location = new Point(24, 486); rollbackCard.Size = new Size(980, 100); rollbackCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; rollbackCard.CornerRadius = 14; page.Controls.Add(rollbackCard);
            Label rollbackText = new Label(); rollbackText.Text = "安装失败可重试；游戏配置/Mod 预设写入前自动备份，失败回滚。修改 JAR 前请确认游戏已关闭；JAR 恢复走 converter restore。"; rollbackText.Font = ConsoleTheme.MonoSmall; rollbackText.ForeColor = ConsoleTheme.Muted; rollbackText.BackColor = Color.Transparent; rollbackText.Location = new Point(18, 42); rollbackText.AutoSize = true; rollbackText.MaximumSize = new Size(920, 0); rollbackCard.Controls.Add(rollbackText);
            page.Resize += delegate
            {
                if (UiDpi.Scaling) return;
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
            Panel page = NewPage("组件工坊 // COMPONENTS", "FR、Hypernova、VramOptimizer 均为可选组件，默认不安装、不强制；只在你手动勾选后从 GitHub 官方发布渠道下载（VramOptimizer 按当前游戏版本选择兼容版）。DDS 转换由外部 DDSCreator.exe 执行，不自动启动游戏。");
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
            page.Resize += delegate { if (UiDpi.Scaling) return; sub.MaximumSize = new Size(Math.Max(400, page.ClientSize.Width - 72), 0); };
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
