using System;
using System.Collections.Generic;
using System.Drawing;
using System.Windows.Forms;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private ConsoleKeybindEditor keybindEditor;
        private KeybindDocument currentKeybindDoc;
        private Label keybindStatusLabel;
        private string keybindBaselineJson = string.Empty;

        private Panel BuildKeybindPage()
        {
            Panel page = new ConsoleBufferedPanel(); page.Dock = DockStyle.Fill; page.BackColor = ConsoleTheme.Background;
            Label heading = new Label(); heading.Text = "按键映射 // KEY BINDINGS"; heading.Font = ConsoleTheme.Title; heading.ForeColor = ConsoleTheme.Text; heading.BackColor = Color.Transparent; heading.AutoSize = true; heading.Location = new Point(24, 14); page.Controls.Add(heading);
            Label sub = new Label(); sub.Text = "点击任意一行，然后直接按下键盘上的按键即可改键；冲突会提示。修改后点「保存按键」写入（自动备份，可回滚）。"; sub.Font = ConsoleTheme.MonoSmall; sub.ForeColor = ConsoleTheme.Muted; sub.BackColor = Color.Transparent; sub.AutoSize = true; sub.Location = new Point(24, 56); page.Controls.Add(sub);
            FlowLayoutPanel actions = new FlowLayoutPanel(); actions.Location = new Point(24, 88); actions.Size = new Size(980, 44); actions.Anchor = AnchorStyles.Top | AnchorStyles.Left | AnchorStyles.Right; actions.WrapContents = false; actions.BackColor = Color.Transparent; page.Controls.Add(actions);
            ConsoleButton save = AddAction(page, "保存按键", 0, 0, SaveKeybindPage); save.Primary = true; save.Size = new Size(130, 36); MoveToFlow(page, actions, save);
            ConsoleButton reload = AddAction(page, "读取当前", 0, 0, LoadKeybindPage); reload.Size = new Size(120, 36); MoveToFlow(page, actions, reload);
            ConsoleButton discard = AddAction(page, "撤销修改", 0, 0, LoadKeybindPage); discard.Size = new Size(120, 36); MoveToFlow(page, actions, discard);
            ConsoleButton toSettings = AddAction(page, "前往游戏配置", 0, 0, delegate { ShowPage("settings"); }); toSettings.Size = new Size(140, 36); MoveToFlow(page, actions, toSettings);
            keybindStatusLabel = new Label(); keybindStatusLabel.Font = ConsoleTheme.MonoSmall; keybindStatusLabel.ForeColor = ConsoleTheme.Warning; keybindStatusLabel.BackColor = Color.Transparent; keybindStatusLabel.AutoSize = true; keybindStatusLabel.Location = new Point(24, 138); keybindStatusLabel.Text = "点击一行后直接按下键盘按键即可改键，仅显示中文名称。"; page.Controls.Add(keybindStatusLabel);
            keybindEditor = new ConsoleKeybindEditor(); keybindEditor.Location = new Point(24, 174); keybindEditor.Size = new Size(900, 460); keybindEditor.Anchor = AnchorStyles.Top | AnchorStyles.Bottom | AnchorStyles.Left | AnchorStyles.Right; keybindEditor.KeyCaptureHandler = HandleKeybindCapture; page.Controls.Add(keybindEditor);
            page.Resize += delegate
            {
                int width = Math.Max(400, page.ClientSize.Width - 48);
                sub.MaximumSize = new Size(width, 0); actions.Width = width;
                keybindEditor.Width = width;
                keybindEditor.Height = Math.Max(200, page.ClientSize.Height - keybindEditor.Top - 16);
            };
            return page;
        }

        private void RefreshKeybindPage() { LoadKeybindPage(); }

        private void LoadKeybindPage()
        {
            try
            {
                JavaPreferencesStore store = new JavaPreferencesStore(); Dictionary<string, string> values = store.ReadDecoded();
                string c1 = Get(values, "controls1"); string c2 = Get(values, "controls2");
                currentKeybindDoc = KeybindDocument.Parse(c1, c2); keybindBaselineJson = currentKeybindDoc.ToJson();
                if (keybindEditor != null) keybindEditor.SetDocument(currentKeybindDoc);
                if (keybindStatusLabel != null) keybindStatusLabel.Text = "已读取当前按键映射（" + currentKeybindDoc.ActionIds().Count + " 个动作，共两列）";
            }
            catch (Exception error)
            {
                if (keybindStatusLabel != null) keybindStatusLabel.Text = "读取按键映射失败: " + error.Message;
                log.Error("读取按键映射失败: " + error.Message);
            }
        }

        private void SaveKeybindPage()
        {
            if (GameRunning()) { log.Error("请先退出游戏，再保存按键映射"); keybindStatusLabel.Text = "请先退出游戏和官方启动器，再保存按键"; return; }
            if (currentKeybindDoc == null) { LoadKeybindPage(); return; }
            try
            {
                string nextJson = currentKeybindDoc.ToJson();
                if (string.Equals(nextJson, keybindBaselineJson, StringComparison.Ordinal)) { keybindStatusLabel.Text = "没有改动"; return; }
                if (!Confirm("将保存以下按键映射改动（自动备份，写入 Java Preferences）：\n确定保存吗？")) return;
                JavaPreferencesStore store = new JavaPreferencesStore();
                PreferencesBackupInfo backup = GameSettingsService.Backup(store, paths.GameRoot, "apply-keybinds");
                try
                {
                    GameSettingsService.ApplyKeybinds(store, paths.GameRoot, currentKeybindDoc);
                    keybindBaselineJson = nextJson;
                    keybindStatusLabel.Text = "按键映射已保存，备份: " + backup.Path;
                    log.Info("按键映射已保存，备份: " + backup.Path);
                }
                catch (Exception failure)
                {
                    GameSettingsService.Restore(store, backup.Path);
                    keybindStatusLabel.Text = "保存失败，已回滚: " + failure.Message;
                    log.Error("按键映射保存失败并回滚: " + failure.Message);
                }
            }
            catch (Exception error) { keybindStatusLabel.Text = "保存失败: " + error.Message; log.Error("保存按键映射失败: " + error.Message); }
        }

        private bool HandleKeybindCapture(string actionId, int oldCode, int newCode)
        {
            if (currentKeybindDoc == null) return false;
            if (newCode >= 0)
            {
                List<string> conflicts = new List<string>();
                foreach (string other in currentKeybindDoc.ActionIds())
                {
                    if (string.Equals(other, actionId, StringComparison.Ordinal)) continue;
                    int code; if (int.TryParse(currentKeybindDoc.GetActionCode(other), out code) && code == newCode) conflicts.Add(ConsoleKeybindEditor.DisplayLabel(other));
                }
                if (conflicts.Count > 0)
                {
                    string list = string.Join("\n", conflicts.ToArray());
                    bool replace = ConsoleDialog.Confirm(this, "按键冲突", "按键「" + KeyCodeMap.NameFromCode(newCode) + "」已被以下动作使用：\n" + list + "\n\n是否改绑到当前动作「" + ConsoleKeybindEditor.DisplayLabel(actionId) + "」并解除旧绑定？", "改绑并解除旧绑定", "取消", DialogTone.Warning);
                    if (!replace) { keybindEditor.SetDocument(currentKeybindDoc); return false; }
                    foreach (string other in currentKeybindDoc.ActionIds())
                    {
                        if (string.Equals(other, actionId, StringComparison.Ordinal)) continue;
                        int code; if (int.TryParse(currentKeybindDoc.GetActionCode(other), out code) && code == newCode) currentKeybindDoc.SetActionCode(other, "-1");
                    }
                }
            }
            currentKeybindDoc.SetActionCode(actionId, newCode.ToString());
            keybindEditor.SetDocument(currentKeybindDoc);
            keybindStatusLabel.Text = "已修改：" + (KeybindChineseNames.Resolve(actionId) ?? actionId) + " → " + KeyCodeMap.NameFromCode(newCode) + "（点「保存按键」生效）";
            return true;
        }
    }
}