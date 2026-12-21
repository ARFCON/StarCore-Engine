using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    /// <summary>Theme folder picker replacing the native FolderBrowserDialog.</summary>
    internal static class ConsoleFolderDialog
    {
        private sealed class DirEntry
        {
            public string Name;
            public string FullPath;
            public bool IsUp; public bool IsDrive;
            public override string ToString() { return Name; }
        }

        public static string Show(IWin32Window owner, string startPath, string title)
        {
            string result = null; string current = Directory.Exists(startPath) ? startPath : Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            using (ConsoleDialogForm form = new ConsoleDialogForm(title ?? "选择目录", 660, 520, DialogTone.Info))
            {
                TextBox pathBox = new TextBox(); pathBox.Font = ConsoleTheme.MonoSmall; pathBox.Location = new Point(2, 0); pathBox.Size = new Size(608, 28); pathBox.BackColor = ConsoleTheme.PanelAlt; pathBox.ForeColor = ConsoleTheme.Text; pathBox.BorderStyle = BorderStyle.FixedSingle; form.Body.Controls.Add(pathBox);
                ListBox list = new ListBox(); list.Font = ConsoleTheme.MonoSmall; list.Location = new Point(2, 36); list.Size = new Size(608, 284); list.BackColor = ConsoleTheme.Background; list.ForeColor = ConsoleTheme.Text; list.BorderStyle = BorderStyle.None; list.DrawMode = DrawMode.OwnerDrawFixed; list.ItemHeight = 26; list.IntegralHeight = false; form.Body.Controls.Add(list);
                Label status = new Label(); status.Font = ConsoleTheme.MonoSmall; status.ForeColor = ConsoleTheme.Muted; status.BackColor = Color.Transparent; status.Location = new Point(2, 326); status.Size = new Size(608, 20); status.Text = "双击进入目录；路径可直接输入后按 Enter。"; form.Body.Controls.Add(status);
                List<DirEntry> entries = new List<DirEntry>();
                Action<string> navigate = delegate(string path)
                {
                    try
                    {
                        if (string.IsNullOrEmpty(path)) path = "";
                        path = path.Trim();
                        entries.Clear(); current = path;
                        if (!string.IsNullOrEmpty(path) && Directory.Exists(path))
                        {
                            current = Path.GetFullPath(path); pathBox.Text = current;
                            string parent = null; try { parent = Directory.GetParent(current) == null ? null : Directory.GetParent(current).FullName; } catch { }
                            if (parent != null) entries.Add(new DirEntry { Name = "◂ ..（上一级）", FullPath = parent, IsUp = true });
                            string[] dirs = new string[0]; try { dirs = Directory.GetDirectories(current); } catch { status.Text = "无权限读取该目录的子文件夹"; }
                            Array.Sort(dirs, StringComparer.OrdinalIgnoreCase);
                            foreach (string dir in dirs) { entries.Add(new DirEntry { Name = "▸ " + Path.GetFileName(dir), FullPath = dir }); }
                            if (entries.Count == 0) status.Text = "该目录没有子文件夹，可直接点击「选择此目录」";
                        }
                        else
                        {
                            pathBox.Text = "";
                            foreach (DriveInfo drive in DriveInfo.GetDrives())
                            {
                                try { if (drive.IsReady) entries.Add(new DirEntry { Name = "◈ " + drive.Name + "  " + drive.VolumeLabel, FullPath = drive.RootDirectory.FullName, IsDrive = true }); } catch { }
                            }
                            status.Text = "请选择磁盘，再进入远行星号根目录（包含 starsector-core）。";
                        }
                        list.BeginUpdate(); list.Items.Clear(); foreach (DirEntry entry in entries) list.Items.Add(entry); list.EndUpdate(); if (list.Items.Count > 0) list.SelectedIndex = 0;
                    }
                    catch (Exception error) { status.Text = "读取目录失败: " + error.Message; }
                };
                list.DrawItem += delegate(object sender, DrawItemEventArgs e)
                {
                    if (e.Index < 0 || e.Index >= list.Items.Count) return;
                    DirEntry entry = list.Items[e.Index] as DirEntry; if (entry == null) return;
                    bool selected = (e.State & DrawItemState.Selected) == DrawItemState.Selected;
                    using (SolidBrush fill = new SolidBrush(selected ? ConsoleTheme.PanelAlt : ConsoleTheme.Background)) e.Graphics.FillRectangle(fill, e.Bounds);
                    TextRenderer.DrawText(e.Graphics, entry.Name, list.Font, new Rectangle(e.Bounds.X + 8, e.Bounds.Y, e.Bounds.Width - 12, e.Bounds.Height), entry.IsDrive ? ConsoleTheme.Accent2 : ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                };
                list.DoubleClick += delegate { if (list.SelectedItem == null) return; DirEntry entry = list.SelectedItem as DirEntry; if (entry != null) navigate(entry.FullPath); };
                list.KeyDown += delegate(object sender, KeyEventArgs e) { if (e.KeyCode == Keys.Enter && list.SelectedItem != null) { e.Handled = true; DirEntry entry = list.SelectedItem as DirEntry; if (entry != null) navigate(entry.FullPath); } };
                pathBox.KeyDown += delegate(object sender, KeyEventArgs e) { if (e.KeyCode == Keys.Enter) { e.Handled = true; e.SuppressKeyPress = true; string input = pathBox.Text.Trim(); if (input.Length == 0) navigate(""); else if (Directory.Exists(input)) navigate(input); else status.Text = "目录不存在: " + input; } };
                ConsoleButton choose = form.AddFooterButton("选择此目录", true, DialogResult.None, 112);
                ConsoleButton cancel = form.AddFooterButton("取消", false, DialogResult.Cancel, 86);
                ConsoleButton up = form.AddFooterButton("上一级", false, DialogResult.None, 86);
                up.Click += delegate { if (!string.IsNullOrEmpty(current)) { try { DirectoryInfo parent = Directory.GetParent(current); if (parent != null) navigate(parent.FullName); else navigate(""); } catch { navigate(""); } } else navigate(""); };
                choose.Click += delegate
                {
                    if (!Directory.Exists(current)) { status.Text = "请先进入一个有效目录"; return; }
                    result = current; form.DialogResult = DialogResult.OK; form.Close();
                };
                form.AcceptButton = choose; form.CancelButton = cancel;
                var _ = pathBox;
                form.Shown += delegate { navigate(current.Length > 0 && Directory.Exists(current) ? current : ""); };
                form.ShowDialog(owner);
            }
            return result;
        }
    }
}
