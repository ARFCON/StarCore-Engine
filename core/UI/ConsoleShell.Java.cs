using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Threading;
using System.Windows.Forms;
using GalaxyKernelCore.Baking;
using GalaxyKernelCore.Game;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private Label gameCardLabel;
        private Label javaCardLabel;
        private Label componentCardLabel;
        private ConsoleButton homeLaunchButton;
        private JavaRuntimeResolution cachedJavaResolution;
        private string cachedJavaKey;
        private DateTime cachedJavaAt = DateTime.MinValue;
        private const int JavaCacheSeconds = 12;

        private void InvalidateJavaCache()
        {
            cachedJavaResolution = null;
            cachedJavaKey = null;
            cachedJavaAt = DateTime.MinValue;
        }

        private JavaRuntimeResolution ResolveJavaCached(bool force)
        {
            if (paths == null)
            {
                JavaRuntimeResolution missing = new JavaRuntimeResolution();
                missing.Error = "未选择游戏目录";
                return missing;
            }
            string saved = GameConfig.ReadJavaPath(paths);
            string key = (paths.GameRoot ?? string.Empty) + "\n" + (paths.PackageRoot ?? string.Empty) + "\n" + (saved ?? string.Empty)
                + "\n" + (Environment.GetEnvironmentVariable("JAVA_HOME") ?? string.Empty) + "\n" + (Environment.GetEnvironmentVariable("PATH") ?? string.Empty);
            if (!force && cachedJavaResolution != null && cachedJavaKey == key && (DateTime.UtcNow - cachedJavaAt).TotalSeconds < JavaCacheSeconds) return cachedJavaResolution;
            JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, string.IsNullOrEmpty(saved) ? null : saved, false);
            cachedJavaResolution = java; cachedJavaKey = key; cachedJavaAt = DateTime.UtcNow;
            return java;
        }

        private sealed class JavaChoice
        {
            public bool Auto;
            public bool Invalid;
            public JavaInstallation Installation;
            public string Exe;
            public string Text;
        }

        private void RefreshHomeCards()
        {
            if (IsDisposed) return;
            try
            {
                string root = paths == null ? string.Empty : paths.GameRoot;
                bool hasGame = !string.IsNullOrEmpty(root) && File.Exists(Path.Combine(root, "starsector-core", "starfarer_obf.jar"));
                if (gameCardLabel != null)
                {
                    gameCardLabel.Text = string.IsNullOrEmpty(root) ? "未选择游戏目录" : ((hasGame ? "已识别游戏目录" : "目录可能无效（缺少 starsector-core）") + "\r\n" + root);
                    gameCardLabel.ForeColor = hasGame ? ConsoleTheme.Text : ConsoleTheme.Warning;
                }
                if (javaCardLabel != null)
                {
                    if (paths == null)
                    {
                        javaCardLabel.Text = "未选择游戏目录";
                        javaCardLabel.ForeColor = ConsoleTheme.Warning;
                    }
                    else
                    {
                        string saved = GameConfig.ReadJavaPath(paths);
                        JavaRuntimeResolution java = ResolveJavaCached(false);
                        if (java.Ok)
                        {
                            javaCardLabel.Text = (string.IsNullOrEmpty(saved) ? "自动选择" : "已指定") + " · Java " + java.Major + " (" + java.VersionText + ")\r\n" + java.Source + " · " + java.Exe;
                            javaCardLabel.ForeColor = ConsoleTheme.Success;
                        }
                        else
                        {
                            javaCardLabel.Text = "未找到 Java 17+\r\n" + (java.Error ?? "请在下方检测并选择本机 Java");
                            javaCardLabel.ForeColor = ConsoleTheme.Warning;
                        }
                    }
                }
                if (componentCardLabel != null)
                {
                    string fr = ComponentManager.InstalledFr(paths);
                    string hn = ComponentManager.InstalledHypernova(paths);
                    string vo = ComponentManager.InstalledVram(paths);
                    componentCardLabel.Text = "Fast Rendering: " + (string.IsNullOrEmpty(fr) ? "未安装" : fr) + "\r\nHypernova: " + (string.IsNullOrEmpty(hn) ? "未安装" : hn) + "\r\nVramOptimizer: " + (string.IsNullOrEmpty(vo) ? "未安装" : vo);
                    componentCardLabel.ForeColor = (string.IsNullOrEmpty(fr) && string.IsNullOrEmpty(hn) && string.IsNullOrEmpty(vo)) ? ConsoleTheme.Muted : ConsoleTheme.Text;
                }
                bool installed = hasGame && File.Exists(Path.Combine(root, "mods", "galaxy-kernel", "mod_info.json"));
                if (homeLaunchButton != null) homeLaunchButton.Primary = installed;
                if (installUpdateButton != null) installUpdateButton.Primary = !installed;
            }
            catch (Exception error) { log.Warn("首页卡片刷新失败: " + error.Message); }
        }

        private void ScanJava(out List<JavaInstallation> found, out JavaRuntimeResolution auto)
        {
            string saved = paths == null ? string.Empty : GameConfig.ReadJavaPath(paths);
            string gameRoot = paths == null ? null : paths.GameRoot;
            string packageRoot = paths == null ? null : paths.PackageRoot;
            found = JavaDiscovery.Discover(gameRoot, packageRoot, saved);
            auto = JavaRuntime.ResolveAuto(gameRoot, packageRoot, false);
        }

        private List<JavaChoice> BuildJavaChoices(List<JavaInstallation> found, JavaRuntimeResolution auto, string saved)
        {
            List<JavaChoice> choices = new List<JavaChoice>();
            JavaChoice automatic = new JavaChoice(); automatic.Auto = true; automatic.Text = "自动选择（推荐）  →  " + (auto.Ok ? ("Java " + auto.Major + " (" + auto.VersionText + ") @ " + auto.Exe) : "未找到 Java 17+"); choices.Add(automatic);
            bool savedMatched = false;
            foreach (JavaInstallation item in found)
            {
                JavaChoice choice = new JavaChoice(); choice.Installation = item; choice.Exe = item.Exe;
                string prefix = string.Empty;
                if (!string.IsNullOrEmpty(saved) && string.Equals(saved, item.Exe, StringComparison.OrdinalIgnoreCase)) { prefix = "★ 当前配置 · "; savedMatched = true; }
                else if (auto.Ok && string.Equals(auto.Exe, item.Exe, StringComparison.OrdinalIgnoreCase)) prefix = "自动 · ";
                choice.Text = prefix + item.ShortText + " · " + item.Source + " · " + item.Exe + (item.Compatible ? string.Empty : "  [需 Java 17+，不兼容]");
                choices.Add(choice);
            }
            if (!string.IsNullOrEmpty(saved) && !savedMatched)
            {
                JavaChoice invalid = new JavaChoice(); invalid.Invalid = true; invalid.Exe = saved; invalid.Text = "[不可用] 已保存的路径: " + saved; choices.Add(invalid);
            }
            return choices;
        }

        private int InitialJavaChoice(List<JavaChoice> choices, string saved)
        {
            if (string.IsNullOrEmpty(saved)) return 0;
            for (int i = 0; i < choices.Count; i++) if (choices[i].Exe != null && string.Equals(choices[i].Exe, saved, StringComparison.OrdinalIgnoreCase)) return i;
            return 0;
        }

        private string DescribeJavaChoice(List<JavaChoice> choices, int index, JavaRuntimeResolution auto)
        {
            if (index < 0 || index >= choices.Count) return string.Empty;
            JavaChoice choice = choices[index];
            if (choice.Auto) return "自动顺序：" + JavaRuntime.ResolutionOrderText() + "\r\n" + (auto.Ok ? ("当前将使用：" + auto.Display) : ("当前未找到可用 Java 17+：" + (auto.Error ?? "请检查本机 Java")));
            if (choice.Invalid) return "已保存的 Java 路径当前不可用：" + choice.Exe + "\r\n请重新选择，或将 javaPath 恢复为自动选择。";
            JavaInstallation item = choice.Installation;
            return "路径: " + item.Exe + "\r\n版本: " + item.VersionText + " · 厂商: " + item.Vendor + " · 来源: " + item.Source + (item.Compatible ? string.Empty : "\r\n不兼容：星核需要 Java 17 及以上") + "\r\n选中后点「使用所选 Java」保存，下次启动游戏生效。";
        }

        private bool TryApplyJavaExe(IWin32Window owner, string exe)
        {
            JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, exe, false);
            if (!java.Ok)
            {
                bool tooLow = java.Error != null && java.Error.IndexOf("版本过低", StringComparison.Ordinal) >= 0;
                ConsoleDialog.Show(owner, tooLow ? "Java 版本不兼容" : "Java 路径无效", java.Error, DialogTone.Warning);
                return false;
            }
            if (java.Major < JavaRuntime.MinMajor) { ConsoleDialog.Show(owner, "Java 版本不兼容", "检测到 Java " + java.Major + "（" + java.VersionText + "）；星核需要 Java 17 及以上。", DialogTone.Warning); return false; }
            GameConfig.WriteJavaPath(paths, java.Exe);
            InvalidateJavaCache();
            log.Info("已切换启动用 Java: " + java.Display + "（下次启动游戏生效）");
            return true;
        }

        private bool ApplyJavaChoice(IWin32Window owner, JavaChoice choice)
        {
            if (choice.Auto)
            {
                GameConfig.WriteJavaPath(paths, "");
                InvalidateJavaCache();
                log.Info("Java 已恢复为自动选择（按游戏 jre → JAVA_HOME → PATH）");
                return true;
            }
            if (choice.Invalid || choice.Installation == null)
            {
                ConsoleDialog.Show(owner, "Java 路径不可用", "当前保存的 Java 路径无法使用。\n\n请重新选择已检测的 Java、点击「浏览 java.exe…」，或恢复自动选择。", DialogTone.Warning);
                return false;
            }
            return TryApplyJavaExe(owner, choice.Installation.Exe);
        }

        private bool BrowseAndApplyJava(IWin32Window owner)
        {
            using (OpenFileDialog dialog = new OpenFileDialog())
            {
                dialog.Title = "选择 java.exe（Java 17 及以上）";
                dialog.Filter = "Java 可执行文件 (java.exe; javaw.exe)|java.exe;javaw.exe|所有文件|*.*";
                dialog.CheckFileExists = true;
                dialog.Multiselect = false;
                string saved = GameConfig.ReadJavaPath(paths);
                try { if (!string.IsNullOrEmpty(saved) && File.Exists(saved)) dialog.InitialDirectory = Path.GetDirectoryName(saved); else dialog.InitialDirectory = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles); } catch { }
                if (dialog.ShowDialog(owner) != DialogResult.OK) return false;
                return TryApplyJavaExe(owner, dialog.FileName);
            }
        }

        private void OnJavaSelectionChanged()
        {
            string saved = GameConfig.ReadJavaPath(paths);
            if (javaPathBox != null) javaPathBox.Text = saved;
            if (javaStatusLabel != null) RefreshJavaStatus();
            RefreshStatus();
        }

        private void ShowJavaManagerDialog()
        {
            ShowJavaManagerDialog(false);
        }

        private void ShowJavaManagerDialog(bool autoClose)
        {
            if (busy) { log.Warn("已有任务正在执行，请稍后再更换 Java"); return; }
            if (paths == null) { ConsoleDialog.Show(this, "Java 运行时", "请先选择游戏目录。", DialogTone.Warning); return; }
            string saved = GameConfig.ReadJavaPath(paths);
            bool applied = false;
            bool scanning = false;
            List<JavaChoice> currentChoices = new List<JavaChoice>();
            JavaRuntimeResolution currentAuto = new JavaRuntimeResolution();
            using (ConsoleDialogForm dialog = new ConsoleDialogForm("Java 运行时 // 启动用 Java", 820, 620, DialogTone.Info))
            {
                Label info = new Label(); info.Font = ConsoleTheme.MonoSmall; info.ForeColor = ConsoleTheme.Text; info.BackColor = Color.Transparent; info.Location = new Point(2, 0); info.Size = new Size(760, 54); info.AutoSize = false; info.Text = "正在检测本机 Java（后台扫描，不阻塞界面）…\r\n检测完成后会列出全部可用 Java 17+ 与旧版本；星核不下载、不安装 Java。"; dialog.Body.Controls.Add(info);
                ListBox list = new ListBox(); list.Font = ConsoleTheme.MonoSmall; list.BackColor = ConsoleTheme.PanelAlt; list.ForeColor = ConsoleTheme.Text; list.BorderStyle = BorderStyle.FixedSingle; list.Location = new Point(2, 64); list.Size = new Size(760, 270); list.IntegralHeight = false; list.HorizontalScrollbar = true; list.Items.Clear(); dialog.Body.Controls.Add(list);
                Label detail = new Label(); detail.Font = ConsoleTheme.MonoSmall; detail.ForeColor = ConsoleTheme.Muted; detail.BackColor = Color.Transparent; detail.Location = new Point(2, 346); detail.Size = new Size(760, 90); detail.AutoSize = false; dialog.Body.Controls.Add(detail);
                ConsoleButton use = dialog.AddFooterButton("使用所选 Java", true, DialogResult.None, 140);
                ConsoleButton autoButton = dialog.AddFooterButton("恢复自动选择", false, DialogResult.None, 125);
                ConsoleButton rescanButton = dialog.AddFooterButton("重新检测", false, DialogResult.None, 105);
                ConsoleButton browse = dialog.AddFooterButton("浏览 java.exe…", false, DialogResult.None, 130);
                ConsoleButton close = dialog.AddFooterButton("关闭", false, DialogResult.Cancel, 80);
                dialog.CancelButton = close; dialog.AcceptButton = use;
                use.Enabled = false; autoButton.Enabled = false; browse.Enabled = false; rescanButton.Enabled = false;
                list.SelectedIndexChanged += delegate { detail.Text = DescribeJavaChoice(currentChoices, list.SelectedIndex, currentAuto); };
                Action startScan = null;
                startScan = delegate
                {
                    if (scanning) return;
                    scanning = true;
                    currentChoices = new List<JavaChoice>();
                    list.Items.Clear(); detail.Text = "";
                    info.Text = "正在检测本机 Java（后台扫描，不阻塞界面）…\r\n检测完成后会列出全部可用 Java 17+ 与旧版本；星核不下载、不安装 Java。";
                    use.Enabled = false; autoButton.Enabled = false; browse.Enabled = false; rescanButton.Enabled = false;
                    ThreadPool.QueueUserWorkItem(delegate
                    {
                        List<JavaInstallation> found; JavaRuntimeResolution auto;
                        try { ScanJava(out found, out auto); }
                        catch (Exception error) { found = new List<JavaInstallation>(); auto = new JavaRuntimeResolution(); auto.Error = error.Message; }
                        try
                        {
                            if (dialog.IsDisposed || !dialog.IsHandleCreated) return;
                            dialog.BeginInvoke((Action)delegate
                            {
                                if (dialog.IsDisposed) return;
                                scanning = false;
                                currentAuto = auto;
                                currentChoices = BuildJavaChoices(found, auto, saved);
                                int compatible = 0; foreach (JavaInstallation item in found) if (item.Compatible) compatible++;
                                info.Text = "检测到 " + found.Count + " 个 Java，其中 " + compatible + " 个支持 17+；当前使用：" + (string.IsNullOrEmpty(saved) ? "自动选择" : "已指定 javaPath") + "。\r\n" + (auto.Ok ? ("自动模式下将使用 Java " + auto.Major + " @ " + auto.Exe) : "自动探测未找到 Java 17+。") + " 切换后下次启动生效；星核不下载、不安装 Java。";
                                list.BeginUpdate();
                                try { list.Items.Clear(); foreach (JavaChoice choice in currentChoices) list.Items.Add(choice.Text); } finally { list.EndUpdate(); }
                                int initial = InitialJavaChoice(currentChoices, saved);
                                if (initial >= 0 && initial < list.Items.Count) list.SelectedIndex = initial;
                                detail.Text = DescribeJavaChoice(currentChoices, list.SelectedIndex, currentAuto);
                                use.Enabled = currentChoices.Count > 0;
                                autoButton.Enabled = true; browse.Enabled = true; rescanButton.Enabled = true;
                            });
                        }
                        catch { }
                    });
                };
                autoButton.Click += delegate { if (currentChoices.Count > 0 && ApplyJavaChoice(dialog, currentChoices[0])) { applied = true; dialog.DialogResult = DialogResult.OK; dialog.Close(); } };
                rescanButton.Click += delegate { startScan(); };
                browse.Click += delegate { if (BrowseAndApplyJava(dialog)) { applied = true; dialog.DialogResult = DialogResult.OK; dialog.Close(); } };
                use.Click += delegate { int index = list.SelectedIndex; if (index < 0 || index >= currentChoices.Count) return; if (ApplyJavaChoice(dialog, currentChoices[index])) { applied = true; dialog.DialogResult = DialogResult.OK; dialog.Close(); } };
                dialog.Shown += delegate
                {
                    startScan();
                    if (autoClose)
                    {
                        System.Windows.Forms.Timer closer = new System.Windows.Forms.Timer(); closer.Interval = 1800;
                        closer.Tick += delegate { closer.Stop(); if (!dialog.IsDisposed) { dialog.DialogResult = DialogResult.Cancel; dialog.Close(); } };
                        dialog.FormClosed += delegate { closer.Stop(); closer.Dispose(); };
                        closer.Start();
                    }
                };
                dialog.ShowDialog(this);
            }
            if (applied) OnJavaSelectionChanged();
        }
    }
}
