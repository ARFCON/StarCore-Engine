using System;
using System.Collections.Generic;
using System.Drawing;
using System.Globalization;
using System.Text;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private TextBox resolutionBox; private CheckBox fullscreenBox; private TextBox screenScaleBox; private TextBox aaBox;
        private TextBox musicBox; private TextBox soundBox; private TextBox difficultyBox; private CheckBox autosaveBox;
        private NumericUpDown battleSizeBox; private NumericUpDown autosaveDurBox; private TextBox keybindJsonBox;
        private TextBox tooltipDelayBox;
        private CheckBox whiteoutBox; private CheckBox uiNoiseBox; private CheckBox damageFloatiesBox; private CheckBox disabledFloatiesBox;
        private CheckBox autoturnBox; private CheckBox strafeLockBox; private CheckBox pauseBattlesBox; private CheckBox pauseOtherBox; private CheckBox pauseMapBox; private CheckBox speedupBox;
        private Label settingsDiffLabel; private Label settingsStatusLabel; private ComboBox settingsBackupBox;
        private readonly List<PreferencesBackupInfo> settingsBackups = new List<PreferencesBackupInfo>();
        private GameplaySettingsDocument currentGameplay;

        private void BuildGameSettingsControls(Panel page)
        {
            int y = 86;
            AddTitle(page, "显示", ref y);
            resolutionBox = AddText(page, "分辨率（如 2560x1440）", "", ref y);
            fullscreenBox = AddCheck(page, "全屏 fullscreen", ref y);
            screenScaleBox = AddText(page, "UI 缩放 screenScale", "", ref y);
            aaBox = AddText(page, "抗锯齿 numAASamples", "0", ref y);
            AddTitle(page, "玩法 / 音频（只修改下列字段，其余已加载字段保留）", ref y);
            battleSizeBox = AddNumber(page, "战场规模 battleSize", 2000, 200, 5000, ref y);
            autosaveBox = AddCheck(page, "自动保存 autosaveOn", ref y);
            autosaveDurBox = AddNumber(page, "自动保存间隔（分钟）autosaveDur", 30, 1, 120, ref y);
            musicBox = AddText(page, "音乐音量 musicVolume（0-1）", "0.5", ref y);
            soundBox = AddText(page, "音效音量 soundVolume（0-1）", "1.0", ref y);
            difficultyBox = AddText(page, "战役难度 campaignDiff", "normal", ref y);
            tooltipDelayBox = AddText(page, "提示延迟 tooltipDelay（秒）", "0.3", ref y);
            whiteoutBox = AddCheck(page, "舰船爆炸白闪 enableShipExplosionWhiteout", ref y);
            uiNoiseBox = AddCheck(page, "UI 音效 uiNoise", ref y);
            damageFloatiesBox = AddCheck(page, "伤害飘字 damageFloaties", ref y);
            disabledFloatiesBox = AddCheck(page, "禁用飘字 disabledFloaties", ref y);
            autoturnBox = AddCheck(page, "自动转向 autoturnMode", ref y);
            strafeLockBox = AddCheck(page, "平移锁定 strafeLock", ref y);
            pauseBattlesBox = AddCheck(page, "战斗后暂停 pauseAfterBattles", ref y);
            pauseOtherBox = AddCheck(page, "其他事件后暂停 pauseAfterOther", ref y);
            pauseMapBox = AddCheck(page, "地图后暂停 pauseAfterMap", ref y);
            speedupBox = AddCheck(page, "加速开关 speedupToggle", ref y);
            AddTitle(page, "按键映射（complete JSON，保留未知动作与字段）", ref y);
            keybindJsonBox = new TextBox(); keybindJsonBox.Multiline = true; keybindJsonBox.ScrollBars = ScrollBars.Vertical; keybindJsonBox.Font = ConsoleTheme.MonoSmall; keybindJsonBox.BackColor = ConsoleTheme.Panel; keybindJsonBox.ForeColor = ConsoleTheme.Text; keybindJsonBox.Location = new Point(24, y); keybindJsonBox.Size = new Size(800, 90); page.Controls.Add(keybindJsonBox); y += 98;
            AddAction(page, "生成改动预览", 24, y, ComputeSettingsDiff).Width = 150;
            ConsoleButton apply = AddAction(page, "应用设置（先备份）", 184, y, ApplyGameSettings); apply.Primary = true; apply.Width = 190;
            AddAction(page, "读取当前设置", 384, y, RefreshSettings).Width = 150; y += 42;
            settingsDiffLabel = new Label(); settingsDiffLabel.Font = ConsoleTheme.MonoSmall; settingsDiffLabel.ForeColor = ConsoleTheme.Text; settingsDiffLabel.Location = new Point(24, y); settingsDiffLabel.Size = new Size(800, 84); settingsDiffLabel.AutoSize = false; page.Controls.Add(settingsDiffLabel); y += 90;
            Label bl = new Label(); bl.Text = "最近设置备份"; bl.Font = ConsoleTheme.MonoSmall; bl.ForeColor = ConsoleTheme.Text; bl.AutoSize = true; bl.Location = new Point(24, y + 4); page.Controls.Add(bl);
            settingsBackupBox = new ComboBox(); settingsBackupBox.DropDownStyle = ComboBoxStyle.DropDownList; settingsBackupBox.Font = ConsoleTheme.MonoSmall; settingsBackupBox.Location = new Point(150, y); settingsBackupBox.Width = 360; page.Controls.Add(settingsBackupBox);
            AddAction(page, "回滚选中备份", 524, y - 2, RollbackSettingsBackup).Width = 160; y += 40;
            settingsStatusLabel = new Label(); settingsStatusLabel.Font = ConsoleTheme.MonoSmall; settingsStatusLabel.ForeColor = ConsoleTheme.Muted; settingsStatusLabel.Location = new Point(24, y); settingsStatusLabel.Size = new Size(800, 24); settingsStatusLabel.AutoSize = false; page.Controls.Add(settingsStatusLabel); y += 30;
            AddHint(page, 24, y, "安全约束", "写入前必须关闭游戏/启动器；每次应用前自动备份 Java Preferences；失败自动恢复；未知键保留原始编码；按键 controls1/controls2 成对写入。");
        }

        private void RefreshSettings()
        {
            try
            {
                JavaPreferencesStore store = new JavaPreferencesStore();
                Dictionary<string, string> values = store.ReadDecoded();
                string text; values.TryGetValue("gameplaySettings", out text); currentGameplay = GameplaySettingsDocument.Parse(text);
                SetText(resolutionBox, Get(values, "resolution")); SetChecked(fullscreenBox, Get(values, "fullscreen") == "true");
                SetText(screenScaleBox, Get(values, "screenScale")); SetText(aaBox, Get(values, "numAASamples"));
                SetNumber(battleSizeBox, currentGameplay.GetInt("battleSize")); SetChecked(autosaveBox, currentGameplay.GetBool("autosaveOn")); SetNumber(autosaveDurBox, (int)Math.Round(currentGameplay.GetDouble("autosaveDur")));
                SetText(musicBox, currentGameplay.GetDouble("musicVolume").ToString("0.###", CultureInfo.InvariantCulture)); SetText(soundBox, currentGameplay.GetDouble("soundVolume").ToString("0.###", CultureInfo.InvariantCulture)); SetText(difficultyBox, currentGameplay.GetString("campaignDiff"));
                SetText(tooltipDelayBox, currentGameplay.GetDouble("tooltipDelay").ToString("0.###", CultureInfo.InvariantCulture));
                SetChecked(whiteoutBox, currentGameplay.GetBool("enableShipExplosionWhiteout")); SetChecked(uiNoiseBox, currentGameplay.GetBool("uiNoise")); SetChecked(damageFloatiesBox, currentGameplay.GetBool("damageFloaties")); SetChecked(disabledFloatiesBox, currentGameplay.GetBool("disabledFloaties"));
                SetChecked(autoturnBox, currentGameplay.GetBool("autoturnMode")); SetChecked(strafeLockBox, currentGameplay.GetBool("strafeLock")); SetChecked(pauseBattlesBox, currentGameplay.GetBool("pauseAfterBattles")); SetChecked(pauseOtherBox, currentGameplay.GetBool("pauseAfterOther")); SetChecked(pauseMapBox, currentGameplay.GetBool("pauseAfterMap")); SetChecked(speedupBox, currentGameplay.GetBool("speedupToggle"));
                string c1; string c2; values.TryGetValue("controls1", out c1); values.TryGetValue("controls2", out c2); KeybindDocument keys = KeybindDocument.Parse(c1, c2); SetText(keybindJsonBox, keys.ToJson());
                RefreshSettingsBackups(); SetLabel(settingsDiffLabel, "尚未修改"); SetLabel(settingsStatusLabel, "已读取当前 Java Preferences（只读预览）");
            }
            catch (Exception error) { SetLabel(settingsStatusLabel, "读取设置失败: " + error.Message); }
        }

        private string Get(Dictionary<string, string> values, string key) { string v; return values.TryGetValue(key, out v) ? v : string.Empty; }
        private void SetText(TextBox box, string value) { if (box != null) box.Text = value ?? string.Empty; }
        private void SetChecked(CheckBox box, bool value) { if (box != null) box.Checked = value; }
        private void SetNumber(NumericUpDown box, int value) { if (box != null) { if (value < box.Minimum) value = (int)box.Minimum; if (value > box.Maximum) value = (int)box.Maximum; box.Value = value; } }

        private GameplaySettingsDocument BuildGameplayFromFields()
        {
            GameplaySettingsDocument doc = currentGameplay == null ? new GameplaySettingsDocument() : GameplaySettingsDocument.Parse(currentGameplay.Serialize());
            doc.SetInt("battleSize", (int)battleSizeBox.Value); doc.SetBool("autosaveOn", autosaveBox.Checked); doc.SetDouble("autosaveDur", (int)autosaveDurBox.Value);
            doc.SetDouble("musicVolume", ParseDouble(musicBox.Text, "musicVolume")); doc.SetDouble("soundVolume", ParseDouble(soundBox.Text, "soundVolume")); doc.SetString("campaignDiff", difficultyBox.Text.Trim());
            doc.SetDouble("tooltipDelay", ParseDouble(tooltipDelayBox.Text, "tooltipDelay"));
            doc.SetBool("enableShipExplosionWhiteout", whiteoutBox.Checked); doc.SetBool("uiNoise", uiNoiseBox.Checked); doc.SetBool("damageFloaties", damageFloatiesBox.Checked); doc.SetBool("disabledFloaties", disabledFloatiesBox.Checked);
            doc.SetBool("autoturnMode", autoturnBox.Checked); doc.SetBool("strafeLock", strafeLockBox.Checked); doc.SetBool("pauseAfterBattles", pauseBattlesBox.Checked); doc.SetBool("pauseAfterOther", pauseOtherBox.Checked); doc.SetBool("pauseAfterMap", pauseMapBox.Checked); doc.SetBool("speedupToggle", speedupBox.Checked);
            return doc;
        }

        private static double ParseDouble(string text, string name)
        {
            double value; if (!double.TryParse(text.Trim(), NumberStyles.Float, CultureInfo.InvariantCulture, out value)) throw new InvalidOperationException(name + " 不是有效数字"); return value;
        }

        private void ComputeSettingsDiff()
        {
            try { SetLabel(settingsDiffLabel, BuildSettingsDiff()); } catch (Exception error) { SetLabel(settingsDiffLabel, "预览失败: " + error.Message); }
        }

        private string BuildSettingsDiff()
        {
            StringBuilder diff = new StringBuilder();
            GameplaySettingsDocument next = BuildGameplayFromFields();
            AddDiff(diff, "battleSize", currentGameplay.GetInt("battleSize"), next.GetInt("battleSize"));
            AddDiff(diff, "autosaveOn", currentGameplay.GetBool("autosaveOn"), next.GetBool("autosaveOn"));
            AddDiff(diff, "autosaveDur", currentGameplay.GetDouble("autosaveDur"), next.GetDouble("autosaveDur"));
            AddDiff(diff, "musicVolume", currentGameplay.GetDouble("musicVolume"), next.GetDouble("musicVolume"));
            AddDiff(diff, "soundVolume", currentGameplay.GetDouble("soundVolume"), next.GetDouble("soundVolume"));
            AddDiff(diff, "campaignDiff", currentGameplay.GetString("campaignDiff"), next.GetString("campaignDiff"));
            AddDiff(diff, "tooltipDelay", currentGameplay.GetDouble("tooltipDelay"), next.GetDouble("tooltipDelay"));
            AddDiff(diff, "enableShipExplosionWhiteout", currentGameplay.GetBool("enableShipExplosionWhiteout"), next.GetBool("enableShipExplosionWhiteout")); AddDiff(diff, "uiNoise", currentGameplay.GetBool("uiNoise"), next.GetBool("uiNoise"));
            AddDiff(diff, "damageFloaties", currentGameplay.GetBool("damageFloaties"), next.GetBool("damageFloaties")); AddDiff(diff, "disabledFloaties", currentGameplay.GetBool("disabledFloaties"), next.GetBool("disabledFloaties"));
            AddDiff(diff, "autoturnMode", currentGameplay.GetBool("autoturnMode"), next.GetBool("autoturnMode")); AddDiff(diff, "strafeLock", currentGameplay.GetBool("strafeLock"), next.GetBool("strafeLock"));
            AddDiff(diff, "pauseAfterBattles", currentGameplay.GetBool("pauseAfterBattles"), next.GetBool("pauseAfterBattles")); AddDiff(diff, "pauseAfterOther", currentGameplay.GetBool("pauseAfterOther"), next.GetBool("pauseAfterOther"));
            AddDiff(diff, "pauseAfterMap", currentGameplay.GetBool("pauseAfterMap"), next.GetBool("pauseAfterMap")); AddDiff(diff, "speedupToggle", currentGameplay.GetBool("speedupToggle"), next.GetBool("speedupToggle"));
            JavaPreferencesStore store = new JavaPreferencesStore(); Dictionary<string, string> values = store.ReadDecoded();
            AddDiff(diff, "resolution", Get(values, "resolution"), resolutionBox.Text.Trim());
            AddDiff(diff, "fullscreen", Get(values, "fullscreen"), fullscreenBox.Checked ? "true" : "false");
            AddDiff(diff, "screenScale", Get(values, "screenScale"), screenScaleBox.Text.Trim());
            AddDiff(diff, "numAASamples", Get(values, "numAASamples"), aaBox.Text.Trim());
            string currentKeys = KeybindDocument.Parse(Get(values, "controls1"), Get(values, "controls2")).ToJson();
            if (!string.Equals(currentKeys, keybindJsonBox.Text.Trim(), StringComparison.Ordinal)) diff.Append("按键映射: 有改动\r\n");
            return diff.Length == 0 ? "无改动" : diff.ToString();
        }

        private static void AddDiff(StringBuilder diff, string name, object oldValue, object newValue)
        {
            string a = Convert.ToString(oldValue, CultureInfo.InvariantCulture); string b = Convert.ToString(newValue, CultureInfo.InvariantCulture);
            if (!string.Equals(a, b, StringComparison.Ordinal)) diff.Append(name).Append(": ").Append(a).Append(" -> ").Append(b).Append("\r\n");
        }

        private void ApplyGameSettings()
        {
            if (GameRunning()) { SetLabel(settingsStatusLabel, "请先退出游戏和启动器"); return; }
            try
            {
                string diff = BuildSettingsDiff(); if (diff == "无改动") { SetLabel(settingsStatusLabel, "没有改动"); return; } SetLabel(settingsDiffLabel, diff);
                if (!Confirm("将修改以下设置：\n" + diff + "\n确定应用吗？")) return;
                JavaPreferencesStore store = new JavaPreferencesStore();
                GameplaySettingsDocument next = BuildGameplayFromFields(); KeybindDocument keys = KeybindDocument.ParseJson(keybindJsonBox.Text.Trim());
                PreferencesBackupInfo outer = GameSettingsService.Backup(store, paths.GameRoot, "apply-settings");
                try
                {
                    GameSettingsService.ApplyGameplay(store, paths.GameRoot, next);
                    GameSettingsService.ApplyDisplay(store, paths.GameRoot, resolutionBox.Text.Trim(), fullscreenBox.Checked, screenScaleBox.Text.Trim(), aaBox.Text.Trim());
                    GameSettingsService.ApplyKeybinds(store, paths.GameRoot, keys);
                    log.Info("设置已应用，备份: " + outer.Path); RefreshSettings();
                }
                catch (Exception failure)
                {
                    GameSettingsService.Restore(store, outer.Path); SetLabel(settingsStatusLabel, "应用失败，已回滚: " + failure.Message); log.Error("设置应用失败并回滚: " + failure.Message); RefreshSettings();
                }
            }
            catch (Exception error) { SetLabel(settingsStatusLabel, "应用失败: " + error.Message); }
        }

        private void RefreshSettingsBackups()
        {
            settingsBackups.Clear(); settingsBackupBox.Items.Clear();
            foreach (PreferencesBackupInfo backup in GameSettingsService.ListBackups(paths.GameRoot)) { settingsBackups.Add(backup); settingsBackupBox.Items.Add(backup.CreatedAt + "  " + backup.Label); }
            if (settingsBackupBox.Items.Count > 0) settingsBackupBox.SelectedIndex = 0;
        }

        private void RollbackSettingsBackup()
        {
            if (settingsBackupBox == null || settingsBackupBox.SelectedIndex < 0 || settingsBackupBox.SelectedIndex >= settingsBackups.Count) { SetLabel(settingsStatusLabel, "没有可回滚的备份"); return; }
            if (!Confirm("回滚到备份: " + settingsBackups[settingsBackupBox.SelectedIndex].CreatedAt + " ？")) return;
            try { JavaPreferencesStore store = new JavaPreferencesStore(); GameSettingsService.Restore(store, settingsBackups[settingsBackupBox.SelectedIndex].Path); log.Info("已回滚 Java Preferences"); RefreshSettings(); SetLabel(settingsStatusLabel, "已回滚选中备份"); }
            catch (Exception error) { SetLabel(settingsStatusLabel, "回滚失败: " + error.Message); }
        }
    }
}
