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
        private ConsoleCheckList modsListBox;
        private ConsoleSelect presetBox;
        private Label modStatusLabel;
        private ConsoleTextScrollView modDetailView;
        private ConsoleTextScrollView modCompatibilityView;
        private readonly List<ModInfo> modList = new List<ModInfo>();
        private readonly List<ModPreset> presetList = new List<ModPreset>();
        private ModRegistry currentRegistry;
        private List<string> currentEnabled = new List<string>();

        private void BuildModsControls(Panel page)
        {
            page.AutoScroll = false;
            GlassPanel listCard = new GlassPanel(); listCard.TitleText = "MODS // 启用列表"; listCard.Location = new Point(24, 106); listCard.Size = new Size(500, 384); listCard.Anchor = AnchorStyles.Top | AnchorStyles.Left; listCard.Padding = new Padding(10, 38, 10, 10); page.Controls.Add(listCard);
            modsListBox = new ConsoleCheckList(); modsListBox.Dock = DockStyle.Fill; modsListBox.Font = ConsoleTheme.MonoSmall; modsListBox.BackColor = ConsoleTheme.Panel; modsListBox.ForeColor = ConsoleTheme.Text; modsListBox.SelectedIndexChanged += delegate { ShowSelectedMod(); }; listCard.Controls.Add(modsListBox);
            GlassPanel detailCard = new GlassPanel(); detailCard.TitleText = "MOD DETAIL // 详情"; detailCard.Location = new Point(544, 106); detailCard.Size = new Size(460, 196); detailCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(detailCard);
            modDetailView = new ConsoleTextScrollView(); modDetailView.Location = new Point(8, 30); modDetailView.Size = new Size(444, 158); modDetailView.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; detailCard.Controls.Add(modDetailView);
            GlassPanel compatCard = new GlassPanel(); compatCard.TitleText = "COMPATIBILITY // 兼容性（带 Mod 名称）"; compatCard.Location = new Point(544, 314); compatCard.Size = new Size(460, 182); compatCard.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(compatCard);
            modCompatibilityView = new ConsoleTextScrollView(); modCompatibilityView.Location = new Point(8, 30); modCompatibilityView.Size = new Size(444, 144); modCompatibilityView.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; compatCard.Controls.Add(modCompatibilityView);
            page.Resize += delegate { int width = Math.Max(320, page.ClientSize.Width - 544 - 24); detailCard.Width = width; compatCard.Width = width; modDetailView.Width = Math.Max(200, width - 16); modCompatibilityView.Width = Math.Max(200, width - 16); modStatusLabel.Width = Math.Max(300, page.ClientSize.Width - 48); };
            AddAction(page, "保存启用状态", 24, 506, SaveModSelection).Width = 170;
            AddAction(page, "刷新 Mod 列表", 204, 506, LoadMods).Width = 150;
            Label pl = new Label(); pl.Text = "预设"; pl.Font = ConsoleTheme.MonoSmall; pl.ForeColor = ConsoleTheme.Text; pl.AutoSize = true; pl.BackColor = Color.Transparent; pl.Location = new Point(24, 552); page.Controls.Add(pl);
            presetBox = new ConsoleSelect(); presetBox.Font = ConsoleTheme.MonoSmall; presetBox.Location = new Point(80, 546); presetBox.Width = 260; page.Controls.Add(presetBox);
            AddAction(page, "应用预设", 350, 544, ApplySelectedPreset).Width = 112;
            AddAction(page, "新建预设", 472, 544, CreatePresetFromCurrent).Width = 112;
            AddAction(page, "重命名", 594, 544, RenameSelectedPreset).Width = 96;
            AddAction(page, "删除", 700, 544, DeleteSelectedPreset).Width = 80;
            modStatusLabel = new Label(); modStatusLabel.Font = ConsoleTheme.MonoSmall; modStatusLabel.ForeColor = ConsoleTheme.Muted; modStatusLabel.Location = new Point(24, 590); modStatusLabel.Size = new Size(820, 26); modStatusLabel.AutoSize = false; modStatusLabel.BackColor = Color.Transparent; modStatusLabel.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; page.Controls.Add(modStatusLabel);
            AddHint(page, 24, 618, "兼容性规则", "版本/依赖/冲突/重复 ID 都会显示对应 Mod 名称；保存前会提示，写入前备份 enabled_mods.json。");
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
                foreach (ModInfo mod in ordered) { modList.Add(mod); modsListBox.Items.Add(mod.Id + "  ·  " + mod.Name + "  " + mod.Version, enabled.Contains(mod.Id)); }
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

        private void ShowSelectedMod()
        {
            if (modsListBox == null || modDetailView == null) return;
            int index = modsListBox.SelectedIndex;
            if (index < 0 || index >= modList.Count) { modDetailView.SetText("选择 Mod 查看详情"); return; }
            ModInfo mod = modList[index]; bool enabled = modsListBox.GetItemChecked(index);
            string deps = mod.Dependencies.Count == 0 ? "无" : "";
            foreach (ModDependency dep in mod.Dependencies) deps += dep.Id + " ";
            string conflicts = mod.Conflicts.Count == 0 ? "无" : string.Join(", ", mod.Conflicts.ToArray());
            string description = string.IsNullOrEmpty(mod.Description) ? "(无描述)" : mod.Description.Replace("\r", " ").Replace("\n", " ").Replace("\t", " ");
            if (description.Length > 96) description = description.Substring(0, 96) + "...";
            string info = "ID: " + mod.Id + "   /   " + (enabled ? "已启用" : "未启用") + "\r\n名称: " + mod.Name + "  /  版本: " + mod.Version + "\r\nGame: " + mod.GameVersion + "  /  作者: " + mod.Author + "\r\n依赖: " + deps.Trim() + "\r\n冲突: " + conflicts + "\r\nJars: " + mod.Jars.Count + "  /  Plugin: " + (string.IsNullOrEmpty(mod.ModPlugin) ? "无" : mod.ModPlugin) + "\r\n描述:\r\n" + description;
            StringBuilder compat = new StringBuilder();
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, currentEnabled, currentGameVersion);
            int shown = 0;
            foreach (CompatibilityIssue issue in issues) { if (!string.Equals(issue.ModId, mod.Id, StringComparison.OrdinalIgnoreCase)) continue; if (shown++ >= 4) { compat.Append("...\r\n"); break; } compat.Append(issue.Severity == "error" ? "[ERROR] " : "[WARN ] ").Append(issue.Message).Append("\r\n"); }
            string compatText = compat.Length == 0 ? "该 Mod 当前无兼容性提示" : compat.ToString().TrimEnd();
            modDetailView.SetText(info + "\r\n\r\n" + compatText);
        }

        private void UpdateModCompatibility(List<string> ids)
        {
            if (currentRegistry == null) return;
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, ids, currentGameVersion);
            int errors = 0; int warnings = 0;
            foreach (CompatibilityIssue issue in issues) { if (issue.Severity == "error") errors++; else warnings++; }
            string text = "errors: " + errors + "  warnings: " + warnings + "\r\n\r\n";
            int shown = 0;
            foreach (CompatibilityIssue issue in issues) { if (shown++ >= 16) { text += "...\r\n"; break; } text += (issue.Severity == "error" ? "[ERROR] " : "[WARN ] ") + issue.Message + "\r\n"; }
            modCompatibilityView.SetText(text);
        }

        private void SaveModSelection()
        {
            if (currentRegistry == null) { LoadMods(); return; }
            List<string> ids = CheckedModIds();
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, ids, currentGameVersion);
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
            return ConsoleDialog.Confirm(this, "StarCore Engine", message, "继续", "取消", DialogTone.Warning);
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
            List<CompatibilityIssue> issues = CompatibilityChecker.Check(currentRegistry, preset.EnabledMods, currentGameVersion);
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
            return ConsoleDialog.Prompt(this, title, labelText, value);
        }
    }
}