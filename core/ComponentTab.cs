using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Windows.Forms;

namespace GalaxyKernelCore
{
    internal sealed partial class MainForm
    {
        private readonly CheckBox frBox = new CheckBox();
        private readonly CheckBox hypernovaBox = new CheckBox();
        private readonly CheckBox mikoBox = new CheckBox();
        private readonly CheckBox vramBox = new CheckBox();
        private readonly CheckBox autoLatestBox = new CheckBox();
        private readonly Label componentsStatusLabel = new Label();
        private readonly Label componentsUpdateLabel = new Label();
        private readonly ModernProgressBar progressBar = new ModernProgressBar();
        private readonly Label progressLabel = new Label();
        private readonly Button checkUpdatesButton = new ModernButton();
        private readonly Button installComponentsButton = new ModernButton();
        private readonly Button bakeLaunchButton = new ModernButton();
        private readonly Button openBakeButton = new ModernButton();
        private readonly ComboBox qualityBox = new ComboBox();
        private string latestFr;
        private string latestHypernova;
        private string latestMiko;
        private string latestVram;

        private void AddComponentsTab(TabControl tabs)
        {
            TabPage page = ConfigurePage(new TabPage("优化组件 / 烘焙"), 650);
            page.Controls.Add(new Label { Text = "选择要烘焙的优化组件", Location = new Point(24, 12), AutoSize = true, Font = UiTheme.Title, ForeColor = UiTheme.Text });
            page.Controls.Add(new Label { Text = "下载自动测速选择最快镜像；只勾选你需要的组件", Location = new Point(24, 46), AutoSize = true, Font = UiTheme.Small, ForeColor = UiTheme.Muted });
            frBox.Text = "FR / Fast Rendering（含资源缓存）"; frBox.Location = new Point(24, 74); frBox.AutoSize = true; frBox.Checked = true; frBox.Font = UiTheme.Body; frBox.BackColor = UiTheme.Background;
            hypernovaBox.Text = "Hypernova Infinite Engine（mod + agent）"; hypernovaBox.Location = new Point(24, 106); hypernovaBox.AutoSize = true; hypernovaBox.Checked = true; hypernovaBox.Font = UiTheme.Body; hypernovaBox.BackColor = UiTheme.Background;
            mikoBox.Text = "Miko / Mikohime + JDK 28"; mikoBox.Location = new Point(24, 138); mikoBox.AutoSize = true; mikoBox.Checked = true; mikoBox.Font = UiTheme.Body; mikoBox.BackColor = UiTheme.Background;
            vramBox.Text = "VramOptimizer（烘焙 mod / DDS 贴图优化）"; vramBox.Location = new Point(24, 170); vramBox.AutoSize = true; vramBox.Checked = true; vramBox.Font = UiTheme.Body; vramBox.BackColor = UiTheme.Background;
            autoLatestBox.Text = "自动获取最新版本（官方 GitHub API，自动选择最快镜像）"; autoLatestBox.Location = new Point(24, 204); autoLatestBox.AutoSize = true; autoLatestBox.Checked = true; autoLatestBox.Font = UiTheme.Body; autoLatestBox.BackColor = UiTheme.Background;
            Label qualityLabel = new Label { Text = "烘焙质量（profile）：", Location = new Point(24, 250), AutoSize = true, Font = UiTheme.Body, ForeColor = UiTheme.Text };
            qualityBox.Location = new Point(210, 246); qualityBox.Width = 300; qualityBox.DropDownStyle = ComboBoxStyle.DropDownList; qualityBox.Font = UiTheme.Body;
            qualityBox.Items.AddRange(new object[] { "安全（仅基础索引/快路径）", "均衡（经济调度）", "极限（全部优化，推荐）" }); qualityBox.SelectedIndex = 2;
            page.Controls.Add(qualityLabel); page.Controls.Add(qualityBox);
            componentsStatusLabel.Location = new Point(24, 292); componentsStatusLabel.Size = new Size(920, 90); componentsStatusLabel.BorderStyle = BorderStyle.FixedSingle;
            componentsStatusLabel.Padding = new Padding(12); componentsStatusLabel.BackColor = UiTheme.Surface; componentsStatusLabel.Font = UiTheme.Body;
            componentsUpdateLabel.Location = new Point(24, 392); componentsUpdateLabel.Size = new Size(920, 64);
            componentsUpdateLabel.Padding = new Padding(12); componentsUpdateLabel.BackColor = UiTheme.Surface; componentsUpdateLabel.Font = UiTheme.Body;
            Label description = new Label();
            description.Text = "烘焙说明：烘焙 = 把选中的优化组件安装/更新到游戏目录并校验。VramOptimizer 是「烘焙 mod」（DDS 贴图转换）；安装后可点「打开 Vram 烘焙工具」使用原版 DDSCreator 菜单烘焙。点击「开始烘焙」只安装/校验，不启动游戏。下载自动从官方 GitHub/Adoptium 获取最新版并测速选择最快镜像。";
            description.Location = new Point(24, 466); description.Size = new Size(920, 64); description.ForeColor = UiTheme.Muted; description.Font = UiTheme.Small;
            PlaceButton(checkUpdatesButton, "检查最新版本", 24, 556, page, (sender, args) => CheckUpdates());
            PlaceButton(installComponentsButton, "下载并安装选中组件", 214, 556, page, (sender, args) => InstallComponents());
            PlaceButton(bakeLaunchButton, "开始烘焙（只安装，不启动）", 404, 556, page, (sender, args) => InstallComponents());
            PlaceButton(openBakeButton, "打开 Vram 烘焙工具", 594, 556, page, (sender, args) => OpenBakeTool());
            page.Controls.AddRange(new Control[] { frBox, hypernovaBox, mikoBox, vramBox, autoLatestBox, componentsStatusLabel, componentsUpdateLabel, description, checkUpdatesButton, installComponentsButton, bakeLaunchButton, openBakeButton });
            tabs.TabPages.Add(page);
        }

        private void BuildProgressUi()
        {
            Panel panel = new Panel { Dock = DockStyle.Bottom, Height = 54, BackColor = UiTheme.Surface };
            Label separator = new Label { Dock = DockStyle.Top, Height = 1, BackColor = UiTheme.Border };
            progressBar.Location = new Point(22, 22); progressBar.Size = new Size(760, 12); progressBar.Minimum = 0; progressBar.Maximum = 100;
            progressLabel.Location = new Point(796, 15); progressLabel.Size = new Size(220, 24); progressLabel.AutoEllipsis = true; progressLabel.Text = "就绪";
            progressLabel.Font = UiTheme.Small; progressLabel.ForeColor = UiTheme.Muted;
            panel.Controls.Add(progressBar); panel.Controls.Add(progressLabel); panel.Controls.Add(separator);
            Controls.Add(panel);
        }

        private void ProgressSet(string text, int percent)
        {
            if (percent < 0) percent = 0; if (percent > 100) percent = 100;
            progressBar.Value = percent; progressLabel.Text = text;
            Application.DoEvents();
        }

        private void SetComponentBusy(bool busy)
        {
            checkUpdatesButton.Enabled = !busy; installComponentsButton.Enabled = !busy; bakeLaunchButton.Enabled = !busy; openBakeButton.Enabled = !busy;
            frBox.Enabled = !busy; hypernovaBox.Enabled = !busy; mikoBox.Enabled = !busy; vramBox.Enabled = !busy; autoLatestBox.Enabled = !busy;
        }

        private void OpenBakeTool()
        {
            string tool = Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "bin", "DDSCreator.exe");
            if (!File.Exists(tool)) { MessageBox.Show("VramOptimizer 未安装，请先勾选并点击「下载并安装选中组件」。"); return; }
            Process.Start(new ProcessStartInfo { FileName = tool, WorkingDirectory = Path.GetDirectoryName(tool), UseShellExecute = true });
        }

        private void UpdateComponentsStatus()
        {
            if (componentsStatusLabel == null) return;
            ComponentStatus status = ComponentManager.Status(paths, frBox.Checked, hypernovaBox.Checked, mikoBox.Checked, vramBox.Checked);
            componentsStatusLabel.Text = status.Baked + "\r\n已装版本: " + status.Versions;
            componentsUpdateLabel.Text = "最新版本：FR=" + (latestFr ?? "未检查") + "  Hypernova=" + (latestHypernova ?? "未检查") + "  Miko=" + (latestMiko ?? "未检查") + "  VramOptimizer=" + (latestVram ?? "未检查");
        }

        private void CheckUpdates()
        {
            try
            {
                SetBusy(true);
                ProgressSet("检查 FR 最新版本...", 10);
                latestFr = ComponentManager.Latest("Halke1986/starsector-render", ".zip").Tag;
                ProgressSet("检查 Hypernova 最新版本...", 40);
                latestHypernova = ComponentManager.Latest("f25h-233/Hypernova-Infinite-Engine", ".zip").Tag;
                ProgressSet("检查 Miko 最新版本...", 70);
                latestMiko = ComponentManager.Latest("GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator", "Windows.zip").Tag;
                ProgressSet("检查 VramOptimizer 最新版本...", 85);
                latestVram = ComponentManager.Latest("DeCEll-1/VramOptimizer", "win-x64-sc.zip").Tag;
                ProgressSet("最新版本检查完成", 100);
                UpdateComponentsStatus();
            }
            catch (Exception failure) { ProgressSet("检查失败: " + failure.Message, 0); }
            finally { SetBusy(false); }
        }

        private void LoadComponentsUi()
        {
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            if (perf.Profile == "safe") qualityBox.SelectedIndex = 0;
            else if (perf.Profile == "aggressive") qualityBox.SelectedIndex = 1;
            else qualityBox.SelectedIndex = 2;
            qualityBox.Enabled = true;
        }

        private string QualityProfile()
        {
            if (qualityBox.SelectedIndex == 0) return "safe";
            if (qualityBox.SelectedIndex == 1) return "aggressive";
            return "all";
        }

        private void InstallComponents()
        {
            if (GameRunning()) { MessageBox.Show("请先退出游戏，再下载/安装/烘焙组件。"); return; }
            SetBusy(true);
            try
            {
                if (frBox.Checked)
                {
                    ProgressSet("检查 FR 最新版本...", 5);
                    ReleaseInfo fr = ComponentManager.Latest("Halke1986/starsector-render", ".zip");
                    latestFr = fr.Tag;
                    string installed = ComponentManager.InstalledFr(paths);
                    if (autoLatestBox.Checked ? ComponentManager.IsNewer(installed, fr.Tag) : installed == null)
                    {
                        ProgressSet("安装 FR " + fr.Tag + "...", 15);
                        ComponentManager.InstallFr(paths, fr);
                    }
                }
                if (hypernovaBox.Checked)
                {
                    ProgressSet("检查 Hypernova 最新版本...", 25);
                    ReleaseInfo hyper = ComponentManager.Latest("f25h-233/Hypernova-Infinite-Engine", ".zip");
                    latestHypernova = hyper.Tag;
                    string installed = ComponentManager.InstalledHypernova(paths);
                    if (autoLatestBox.Checked ? ComponentManager.IsNewer(installed, hyper.Tag) : installed == null)
                    {
                        ProgressSet("安装 Hypernova " + hyper.Tag + "...", 35);
                        ComponentManager.InstallHypernova(paths, hyper);
                    }
                }
                if (mikoBox.Checked)
                {
                    ProgressSet("检查 Miko / JDK 28...", 50);
                    ReleaseInfo miko = ComponentManager.Latest("GaiusCassiusL/Starsector_Mikohime-Unofficial-Java28-Configurator", "Windows.zip");
                    latestMiko = miko.Tag;
                    if (File.Exists(paths.JavaExe) == false) { ProgressSet("下载 JDK 28...", 55); ComponentManager.EnsureJdk28(paths); }
                    string installed = ComponentManager.InstalledMiko(paths);
                    if (autoLatestBox.Checked ? ComponentManager.IsNewer(installed, miko.Tag) : installed == null)
                    {
                        ProgressSet("安装 Miko " + miko.Tag + "...", 65);
                        ComponentManager.InstallMiko(paths, miko);
                    }
                }
                PerformanceValues perf = GameConfig.ReadPerformance(paths);
                perf.Profile = QualityProfile();
                GameConfig.WritePerformance(paths, perf);
                if (vramBox.Checked)
                {
                    ProgressSet("检查 VramOptimizer 最新版本...", 68);
                    ReleaseInfo vram = ComponentManager.Latest("DeCEll-1/VramOptimizer", "win-x64-sc.zip");
                    latestVram = vram.Tag;
                    string installedVram = ComponentManager.InstalledVram(paths);
                    if (autoLatestBox.Checked ? ComponentManager.IsNewer(installedVram, vram.Tag) : installedVram == null)
                    {
                        ProgressSet("安装 VramOptimizer " + vram.Tag + "...", 72);
                        ComponentManager.InstallVram(paths, vram);
                    }
                }
                ProgressSet("烘焙 Galaxy Kernel live JAR / Mod / agent...", 80);
                string output; int code = RunInstaller(out output);
                UpdateComponentsStatus();
                RefreshStatus();
                ProgressSet("烘焙完成 (安装器 exit=" + code + ")", 100);
                ComponentStatus status = ComponentManager.Status(paths, frBox.Checked, hypernovaBox.Checked, mikoBox.Checked, vramBox.Checked);
                MessageBox.Show(status.Baked + "; 烘焙完成，可点击「启动游戏」或「优先启动」。");
            }
            catch (Exception failure) { ProgressSet("安装失败: " + failure.Message, 0); MessageBox.Show("组件安装/烘焙失败: " + failure.Message); }
            finally { SetBusy(false); }
        }
    }
}
