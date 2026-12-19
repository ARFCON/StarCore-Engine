using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Text;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private CheckedListBox modsListBox;
        private ComboBox presetBox;
        private Label modStatusLabel;
        private Label modDetailLabel;
        private Label modDetailCompatLabel;
        private readonly List<ModInfo> modList = new List<ModInfo>();
        private readonly List<ModPreset> presetList = new List<ModPreset>();
        private ModRegistry currentRegistry;
        private List<string> currentEnabled = new List<string>();

        private void BuildModsControls(Panel page)
        {
            GlassPanel listCard = new GlassPanel(); listCard.TitleText = "MODS // LIBRARY"; listCard.Location = new Point(24, 88); listCard.Size = new Size(420, 400); listCard.Padding = new Padding(10, 38, 10, 10); page.Controls.Add(listCard);
            modsListBox = new CheckedListBox(); modsListBox.Dock = DockStyle.Fill; modsListBox.Font = ConsoleTheme.MonoSmall; modsListBox.BackColor = ConsoleTheme.Background; modsListBox.ForeColor = ConsoleTheme.Text; modsListBox.BorderStyle = BorderStyle.None; modsListBox.CheckOnClick = true; modsListBox.DrawMode = DrawMode.OwnerDrawFixed; modsListBox.ItemHeight = 24; modsListBox.IntegralHeight = false; modsListBox.DrawItem += DrawModItem; modsListBox.SelectedIndexChanged += delegate { ShowSelectedMod(); }; listCard.Controls.Add(modsListBox);
            GlassPanel detailCard = new GlassPanel(); detailCard.TitleText = "MOD DETAIL // READ ONLY"; detailCard.Location = new Point(460, 88); detailCard.Size = new Size(500, 300); page.Controls.Add(detailCard);
            modDetailLabel = new Label(); modDetailLabel.Font = ConsoleTheme.MonoSmall; modDetailLabel.ForeColor = ConsoleTheme.Text; modDetailLabel.Location = new Point(14, 38); modDetailLabel.Size = new Size(472, 158); modDetailLabel.AutoSize = false; modDetailLabel.BackColor = Color.Transparent; detailCard.Controls.Add(modDetailLabel);
            modDetailCompatLabel = new Label(); modDetailCompatLabel.Font = ConsoleTheme.MonoSmall; modDetailCompatLabel.ForeColor = ConsoleTheme.Muted; modDetailCompatLabel.Location = new Point(14, 198); modDetailCompatLabel.Size = new Size(472, 94); modDetailCompatLabel.AutoSize = false; modDetailCompatLabel.BackColor = Color.Transparent; detailCard.Controls.Add(modDetailCompatLabel);
            GlassPanel compatCard = new GlassPanel(); compatCard.TitleText = "COMPATIBILITY // ALL"; compatCard.Location = new Point(460, 400); compatCard.Size = new Size(500, 170); page.Controls.Add(compatCard);
            modCompatibilityLabel = new Label(); modCompatibilityLabel.Font = ConsoleTheme.MonoSmall; modCompatibilityLabel.ForeColor = ConsoleTheme.Text; modCompatibilityLabel.Location = new Point(14, 38); modCompatibilityLabel.Size = new Size(472, 122); modCompatibilityLabel.AutoSize = false; modCompatibilityLabel.BackColor = Color.Transparent; compatCard.Controls.Add(modCompatibilityLabel);
            AddAction(page, "保存启用状态", 24, 502, SaveModSelection).Width = 170;
            AddAction(page, "刷新 Mod 列表", 204, 502, LoadMods).Width = 150;
            Label pl = new Label(); pl.Text = "预设"; pl.Font = ConsoleTheme.MonoSmall; pl.ForeColor = ConsoleTheme.Text; pl.AutoSize = true; pl.BackColor = Color.Transparent; pl.Location = new Point(24, 556); page.Controls.Add(pl);
            presetBox = new ComboBox(); presetBox.DropDownStyle = ComboBoxStyle.DropDownList; presetBox.Font = ConsoleTheme.MonoSmall; presetBox.Location = new Point(80, 552); presetBox.Width = 280; page.Controls.Add(presetBox);
            AddAction(page, "应用预设", 380, 550, ApplySelectedPreset).Width = 120;
            AddAction(page, "新建预设", 510, 550, CreatePresetFromCurrent).Width = 120;
            AddAction(page, "重命名", 640, 550, RenameSelectedPreset).Width = 100;
            AddAction(page, "删除", 750, 550, DeleteSelectedPreset).Width = 80;
            modStatusLabel = new Label(); modStatusLabel.Font = ConsoleTheme.MonoSmall; modStatusLabel.ForeColor = ConsoleTheme.Muted; modStatusLabel.Location = new Point(24, 604); modStatusLabel.Size = new Size(820, 44); modStatusLabel.AutoSize = false; modStatusLabel.BackColor = Color.Transparent; page.Controls.Add(modStatusLabel);
            AddHint(page, 24, 664, "兼容性规则", "游戏版本、缺失依赖、依赖未启用、冲突声明、重复 ID；错误/警告可确认后继续。写入前自动备份 enabled_mods.json；官方启动器可能按名称重排 Mod。应用预设会恢复启用列表、性能配置与游戏设置快照。");
        }

        private void LoadMods()
        {
            try
            {
                ModManagerService service = new ModManagerService(paths.GameRoot);
                currentRegistry = service.Scan();
                currentEnabled = service.LoadEnabled();
                modList.Clear(); modsListBox.Items.Clear();
                List<ModInfo> ordered = new List<ModInfo>(currentRegistry.Mods);
                ordered.Sort(delegate(ModInfo a, ModInfo b) { return string.Compare(a.Name, b.Name, StringComparison.OrdinalIgnoreCase); });
                HashSet<string> enabled = new HashSet<string>(currentEnabled, StringComparer.OrdinalIgnoreCase);
                foreach (ModInfo mod in ordered) { modList.Add(mod); modsListBox.Items.Add(mod.Id + "  //  " + mod.Name + "  " + mod.Version, enabled.Contains(mod.Id)); }
                UpdateModCompatibility(CheckedModIds());
                RefreshPresets(service);
                if (modsListBox.Items.Count > 0) modsListBox.SelectedIndex = 0;
                ShowSelectedMod();
                SetLabel(modStatusLabel, "Mods: " + currentRegistry.Mods.Count + "  / enabled: " + currentEnabled.Count + "（勾选后点保存；写入前备份）");
            }
            catch (Exception error) { SetLabel(modStatusLabel, "读取 Mod 失败: " + error.Message); }
        }

        private List<string> CheckedModIds()
        {
            List<string> ids = new List<string>();
            for (int i = 0; i < modList.Count && i < modsListBox.Items.Count; i++) if (modsListBox.GetItemChecked(i)) ids.Add(modList[i].Id);
            return ids;
        }

        private void DrawModItem(object sender, DrawItemEventArgs e)
        {
            if (e.Index < 0 || e.Index >= modsListBox.Items.Count) return;
            bool selected = (e.State & DrawItemState.Selected) == DrawItemState.Selected;
            bool check = modsListBox.GetItemChecked(e.Index);
            Color bg = selected ? ConsoleTheme.PanelAlt : ConsoleTheme.Panel;
            using (SolidBrush brush = new SolidBrush(bg)) e.Graphics.FillRectangle(brush, e.Bounds);
            string text = (check ? "[x] " : "[ ] ") + Convert.ToString(modsListBox.Items[e.Index]);
            Color fg = check ? ConsoleTheme.Accent : ConsoleTheme.Text;
            TextRenderer.DrawText(e.Graphics, text, ConsoleTheme.MonoSmall, e.Bounds, fg, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
        }

        private void ShowSelectedMod()
        {
            if (modsListBox == null || modDetailLabel == null) return;
            int index = modsListBox.SelectedIndex;
            if (index < 0 || index >= modList.Count) { SetLabel(modDetailLabel, "选择 Mod 查看详情"); SetLabel(modDetailCompatLabel, string.Empty); return; }
            ModInfo mod = modList[index]; bool enabled = modsListBox.GetItemChecked(index);
            string deps = mod.Dependencies.Count == 0 ? "无" : "";
            foreach (ModDependency dep in mod.Dependencies) deps += dep.Id + " ";
            string conflicts = mod.Conflicts.Count == 0 ? "无" : string.Join(", ", mod.Conflicts.ToArray());
            string description = string.IsNullOrEmpty(mod.Description) ? "(无描述)" : mod.Description.Replace("\r", " ").Replace("\n", " ");
            if (description.Length > 180) description = description.Substring(0, 180) + "...";
            string info = "ID: " + mod.Id + "   /   " + (enabled ? "已启用" : "未启用") + "\r\n名称: " + mod.Name + "  /  版本: " + mod.Version + "\r\nGame: " + mod.GameVersion + "  /  作者: " + mod.Author + "\r\n依赖: " + deps.Trim() + "\r\n冲突: " + conflicts + "\r\nJars: " + mod.Jars.Count + "  /  Plugin: " + (string.IsNullOrEmpty(mod.ModPlugin) ? "无" : mod.ModPlugin) + "\r\n描述: " + description;
            SetLabel(modDetailLabel, info);
            StringBuilder compat = new StringBuilder();
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, currentEnabled, "0.98a-RC8");
            int shown = 0;
            foreach (CompatibilityIssue issue in issues) { if (!string.Equals(issue.ModId, mod.Id, StringComparison.OrdinalIgnoreCase)) continue; if (shown++ >= 4) { compat.Append("...\r\n"); break; } compat.Append(issue.Severity == "error" ? "[ERROR] " : "[WARN ] ").Append(issue.Message).Append("\r\n"); }
            SetLabel(modDetailCompatLabel, compat.Length == 0 ? "该 Mod 当前无兼容性提示" : compat.ToString());
        }

        private void UpdateModCompatibility(List<string> ids)
        {
            if (currentRegistry == null) return;
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, ids, "0.98a-RC8");
            int errors = 0; int warnings = 0;
            foreach (CompatibilityIssue issue in issues) { if (issue.Severity == "error") errors++; else warnings++; }
            string text = "errors: " + errors + "  warnings: " + warnings + "\r\n\r\n";
            int shown = 0;
            foreach (CompatibilityIssue issue in issues) { if (shown++ >= 16) { text += "...\r\n"; break; } text += (issue.Severity == "error" ? "[ERROR] " : "[WARN ] ") + issue.Message + "\r\n"; }
            SetLabel(modCompatibilityLabel, text);
        }

        private void SaveModSelection()
        {
            if (currentRegistry == null) { LoadMods(); return; }
            List<string> ids = CheckedModIds();
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, ids, "0.98a-RC8");
            int errors = CountSeverity(issues, "error"); int warnings = CountSeverity(issues, "warning");
            if ((errors > 0 || warnings > 0) && !Confirm("存在 " + errors + " 个错误 / " + warnings + " 个警告，仍要保存启用列表吗？")) return;
            try
            {
                ModManagerService service = new ModManagerService(paths.GameRoot);
                BackupStore backup = service.SaveEnabled(currentRegistry, ids);
                log.Info("enabled_mods.json 已保存，备份: " + backup.DirectoryPath);
                LoadMods();
            }
            catch (Exception error) { SetLabel(modStatusLabel, "保存失败: " + error.Message); }
        }

        private static int CountSeverity(List<CompatibilityIssue> issues, string severity)
        {
            int count = 0; foreach (CompatibilityIssue issue in issues) if (issue.Severity == severity) count++; return count;
        }

        private bool Confirm(string message)
        {
            return MessageBox.Show(this, message, "StarCore Engine", MessageBoxButtons.YesNo, MessageBoxIcon.Warning) == DialogResult.Yes;
        }

        private void RefreshPresets(ModManagerService service)
        {
            presetList.Clear(); presetBox.Items.Clear();
            foreach (ModPreset preset in service.Presets().List()) { presetList.Add(preset); presetBox.Items.Add(preset.Name + "  (" + preset.EnabledMods.Count + ")"); }
            if (presetBox.Items.Count > 0) presetBox.SelectedIndex = 0;
        }

        private ModPreset SelectedPreset()
        {
            if (presetBox == null || presetBox.SelectedIndex < 0 || presetBox.SelectedIndex >= presetList.Count) return null;
            return presetList[presetBox.SelectedIndex];
        }

        private void CreatePresetFromCurrent()
        {
            if (currentRegistry == null) { LoadMods(); return; }
            string name = Prompt("新建预设", "预设名称", "配置 " + DateTime.Now.ToString("MM-dd HH:mm"));
            if (string.IsNullOrEmpty(name)) return;
            try
            {
                ModManagerService service = new ModManagerService(paths.GameRoot);
                ModPreset preset = service.Presets().Create(name, CheckedModIds());
                SnapshotPreset(preset);
                service.Presets().Save(preset);
                RefreshPresets(service);
                SetLabel(modStatusLabel, "预设已创建: " + name);
            }
            catch (Exception error) { SetLabel(modStatusLabel, "创建预设失败: " + error.Message); }
        }

        private void SnapshotPreset(ModPreset preset)
        {
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            Dictionary<string, object> engine = new Dictionary<string, object>();
            engine["profile"] = perf.Profile; engine["maxWorkers"] = perf.MaxWorkers; engine["parallelThreads"] = perf.ParallelThreads; engine["minParallelItems"] = perf.MinParallelItems; engine["marketDivisor"] = perf.MarketDivisor; engine["batchCommodityParallel"] = perf.BatchCommodityParallel; engine["marketCommodityParallel"] = perf.MarketCommodityParallel; engine["starSystemSchedule"] = perf.StarSystemSchedule; engine["marketEventCache"] = perf.MarketEventCache;
            preset.EngineConfig["performance"] = engine;
            Dictionary<string, string> prefs = new JavaPreferencesStore().ReadDecoded();
            foreach (string key in new string[] { "gameplaySettings", "resolution", "fullscreen", "sound", "screenScale", "numAASamples", "memory", "memoryAuto", "controlsVersion", "controls1", "controls2" }) { string value; if (prefs.TryGetValue(key, out value)) preset.GameSettings[key] = value; }
        }

        private void ApplySelectedPreset()
        {
            ModPreset preset = SelectedPreset(); if (preset == null) { SetLabel(modStatusLabel, "请先选择预设"); return; }
            if (GameRunning()) { SetLabel(modStatusLabel, "请先退出游戏和启动器，再应用预设"); return; }
            if (currentRegistry == null) LoadMods();
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, preset.EnabledMods, "0.98a-RC8");
            int errors = CountSeverity(issues, "error"); int warnings = CountSeverity(issues, "warning");
            if (!Confirm("应用预设 '" + preset.Name + "'？\n错误 " + errors + " / 警告 " + warnings + "。\n将恢复启用列表、性能配置和游戏设置；会先备份 enabled_mods 与 Java Preferences。")) return;
            RunBackground("应用预设", delegate
            {
                ModManagerService service = new ModManagerService(paths.GameRoot);
                BackupStore backup = service.ApplyPreset(preset, currentRegistry); log.Info("启用列表已恢复，备份: " + backup.DirectoryPath);
                ApplyPresetEngine(preset);
                if (preset.GameSettings.Count > 0) { GameSettingsService.ApplySnapshot(new JavaPreferencesStore(), paths.GameRoot, preset.GameSettings); log.Info("游戏设置快照已恢复"); }
                BeginInvoke((Action)delegate { LoadMods(); RefreshSettings(); });
            });
        }

        private void ApplyPresetEngine(ModPreset preset)
        {
            object raw;
            if (!preset.EngineConfig.TryGetValue("performance", out raw)) return;
            Dictionary<string, object> map = raw as Dictionary<string, object>; if (map == null) return;
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            perf.Profile = MapText(map, "profile", perf.Profile); perf.ParallelThreads = MapText(map, "parallelThreads", perf.ParallelThreads);
            perf.MaxWorkers = MapInt(map, "maxWorkers", perf.MaxWorkers); perf.MinParallelItems = MapInt(map, "minParallelItems", perf.MinParallelItems); perf.MarketDivisor = MapInt(map, "marketDivisor", perf.MarketDivisor);
            perf.BatchCommodityParallel = MapBool(map, "batchCommodityParallel", perf.BatchCommodityParallel); perf.MarketCommodityParallel = MapBool(map, "marketCommodityParallel", perf.MarketCommodityParallel);
            perf.StarSystemSchedule = MapBool(map, "starSystemSchedule", perf.StarSystemSchedule); perf.MarketEventCache = MapBool(map, "marketEventCache", perf.MarketEventCache);
            GameConfig.WritePerformance(paths, perf); log.Info("性能配置已恢复，运行安装器"); RunInstaller();
        }

        private static string MapText(Dictionary<string, object> map, string key, string fallback) { object v; return map.TryGetValue(key, out v) && v != null ? Convert.ToString(v) : fallback; }
        private static int MapInt(Dictionary<string, object> map, string key, int fallback) { object v; if (!map.TryGetValue(key, out v) || v == null) return fallback; return Convert.ToInt32(v); }
        private static bool MapBool(Dictionary<string, object> map, string key, bool fallback) { object v; if (!map.TryGetValue(key, out v) || v == null) return fallback; return Convert.ToBoolean(v); }

        private void RenameSelectedPreset()
        {
            ModPreset preset = SelectedPreset(); if (preset == null) { SetLabel(modStatusLabel, "请先选择预设"); return; }
            string name = Prompt("重命名预设", "新名称", preset.Name); if (string.IsNullOrEmpty(name)) return;
            try { ModManagerService service = new ModManagerService(paths.GameRoot); service.Presets().Rename(preset.Id, name); RefreshPresets(service); SetLabel(modStatusLabel, "预设已重命名"); } catch (Exception error) { SetLabel(modStatusLabel, "重命名失败: " + error.Message); }
        }

        private void DeleteSelectedPreset()
        {
            ModPreset preset = SelectedPreset(); if (preset == null) { SetLabel(modStatusLabel, "请先选择预设"); return; }
            if (!Confirm("删除预设 '" + preset.Name + "'？此操作只删除预设，不改 Mod 启用状态。")) return;
            try { ModManagerService service = new ModManagerService(paths.GameRoot); service.Presets().Delete(preset.Id); RefreshPresets(service); SetLabel(modStatusLabel, "预设已删除"); } catch (Exception error) { SetLabel(modStatusLabel, "删除失败: " + error.Message); }
        }

        private string Prompt(string title, string labelText, string value)
        {
            using (Form form = new Form())
            {
                form.Text = title; form.ClientSize = new Size(360, 130); form.StartPosition = FormStartPosition.CenterParent; form.FormBorderStyle = FormBorderStyle.FixedDialog; form.MaximizeBox = false; form.MinimizeBox = false; form.BackColor = ConsoleTheme.Panel; form.ForeColor = ConsoleTheme.Text; form.Font = ConsoleTheme.MonoSmall;
                Label label = new Label(); label.Text = labelText; label.AutoSize = true; label.Location = new Point(16, 18); form.Controls.Add(label);
                TextBox box = new TextBox(); box.Text = value; box.Location = new Point(16, 46); box.Width = 320; form.Controls.Add(box);
                Button ok = new Button(); ok.Text = "确定"; ok.DialogResult = DialogResult.OK; ok.Location = new Point(176, 88); ok.Width = 76; form.Controls.Add(ok);
                Button cancel = new Button(); cancel.Text = "取消"; cancel.DialogResult = DialogResult.Cancel; cancel.Location = new Point(260, 88); cancel.Width = 76; form.Controls.Add(cancel);
                form.AcceptButton = ok; form.CancelButton = cancel;
                return form.ShowDialog(this) == DialogResult.OK ? box.Text.Trim() : null;
            }
        }
    }
}
