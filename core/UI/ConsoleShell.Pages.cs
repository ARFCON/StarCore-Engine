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
        private Label modCompatibilityLabel;

        private Panel BuildDashboard()
        {
            Panel page = NewPage("总览 // DASHBOARD", "选游戏目录 → 一键安装/修复 → 启动。默认只保留小白需要的动作，复杂设置在高级菜单。");
            statusLine.Font = ConsoleTheme.MonoSmall; statusLine.ForeColor = ConsoleTheme.Text; statusLine.Location = new Point(24, 88); statusLine.Size = new Size(680, 104); statusLine.AutoSize = false; page.Controls.Add(statusLine);
            cpuLine.Font = ConsoleTheme.MonoSmall; cpuLine.ForeColor = ConsoleTheme.Muted; cpuLine.Location = new Point(24, 198); cpuLine.Size = new Size(680, 24); page.Controls.Add(cpuLine);
            ConsoleButton install = AddAction(page, "一键安装 / 修复", 24, 238, InstallAction); install.Primary = true; install.Width = 180;
            AddAction(page, "启动游戏", 216, 238, LaunchAction).Width = 150;
            AddAction(page, "优先启动", 378, 238, PriorityLaunchAction).Width = 150;
            AddAction(page, "选择游戏目录", 540, 238, ChooseGameRoot).Width = 160;
            AddAction(page, "刷新状态", 712, 238, RefreshStatus).Width = 120;
            AddHint(page, 24, 292, "小白提示", "先选择包含 starsector-core 的游戏根目录；然后点一键安装/修复。安装完成后可从游戏根目录的 GalaxyKernelCore.exe 或 GalaxyKernelLauncher.exe 启动。");
            AddHint(page, 24, 362, "当前默认性能", "profile=all / marketDivisor=4 / maxWorkers=24 / minParallelItems=256；不会自动切换到激进配置。高级菜单可查看并调整。");
            return page;
        }

        private Panel BuildInstall()
        {
            Panel page = NewPage("安装与修复 // INSTALL", "安装器会先恢复再 patch 游戏 JAR、完整替换 Mod 目录；已有旧版本也能覆盖更新。");
            AddHint(page, 24, 88, "环境检查", "1. 游戏目录正确   2. 关闭游戏和官方启动器   3. Java 28 存在（缺失时自动下载）   4. 网络可访问 GitHub/Adoptium。");
            ConsoleButton install = AddAction(page, "开始安装 / 修复", 24, 190, InstallAction); install.Primary = true; install.Width = 190;
            AddAction(page, "仅检查 Java / 不修改游戏", 228, 190, CheckEnvironment).Width = 230;
            installOutputLabel = new Label(); installOutputLabel.Font = ConsoleTheme.MonoSmall; installOutputLabel.ForeColor = ConsoleTheme.Muted; installOutputLabel.Location = new Point(24, 240); installOutputLabel.Size = new Size(720, 160); installOutputLabel.AutoSize = false; page.Controls.Add(installOutputLabel);
            AddHint(page, 24, 420, "回滚", "安装失败可重试；游戏配置/Mod 预设的写入与回滚将在配置页提供。修改 JAR 前请确认游戏已关闭。");
            return page;
        }

        private Panel BuildBake()
        {
            Panel page = NewPage("烘焙工作台 // BAKE", "组件由 exe 统一管理；VramOptimizer 提供交互式 DDSCreator.exe，本页启动它并记录步骤，不伪造无头烘焙。");
            BuildBakeControls(page);
            return page;
        }

        private Panel BuildMods()
        {
            Panel page = NewPage("Mod 管理器 // MODS", "勾选启用、保存前检查兼容性；预设支持新建/重命名/删除/应用。写入前自动备份 enabled_mods.json。");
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
            GlassPanel page = new GlassPanel(); page.Dock = DockStyle.Fill; page.CornerRadius = 16; page.ShowGrid = true; page.AutoScroll = true;
            Label heading = new Label(); heading.Text = title; heading.Font = ConsoleTheme.Title; heading.ForeColor = ConsoleTheme.Accent; heading.AutoSize = true; heading.Location = new Point(24, 16); page.Controls.Add(heading);
            Label sub = new Label(); sub.Text = subtitle; sub.Font = ConsoleTheme.MonoSmall; sub.ForeColor = ConsoleTheme.Muted; sub.AutoSize = false; sub.Location = new Point(24, 50); sub.Size = new Size(860, 30); page.Controls.Add(sub);
            return page;
        }

        private ConsoleButton AddAction(Panel page, string text, int x, int y, Action handler)
        {
            ConsoleButton button = new ConsoleButton(); button.Text = text; button.Location = new Point(x, y); button.Size = new Size(180, 34); button.Click += delegate { handler(); }; page.Controls.Add(button); actionButtons.Add(button); return button;
        }

        private void AddHint(Panel page, int x, int y, string title, string text)
        {
            Label label = new Label(); label.Text = "[" + title + "]\r\n" + text; label.Font = ConsoleTheme.MonoSmall; label.ForeColor = ConsoleTheme.Muted; label.Location = new Point(x, y); label.Size = new Size(820, 64); label.AutoSize = false; page.Controls.Add(label);
        }

        private void SetActionButtons(bool enabled) { foreach (ConsoleButton button in actionButtons) button.Enabled = enabled; }
    }
}
