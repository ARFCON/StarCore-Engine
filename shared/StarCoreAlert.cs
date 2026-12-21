using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelShared
{
    /// <summary>Theme alert used by the launcher process (crash / fallback), replacing the native MessageBox.</summary>
    public static class StarCoreAlert
    {
        public static void Show(string title, string message, string copyLabel, string copyText)
        {
            try { Run(title, message, copyLabel, copyText); }
            catch { try { MessageBox.Show(message, title, MessageBoxButtons.OK, MessageBoxIcon.Warning); } catch { } }
        }

        private static void Run(string title, string message, string copyLabel, string copyText)
        {
            Color background = Color.FromArgb(12, 15, 21); Color panelTop = Color.FromArgb(30, 39, 56); Color panelBottom = Color.FromArgb(18, 23, 34);
            Color border = Color.FromArgb(48, 59, 78); Color text = Color.FromArgb(232, 236, 244); Color muted = Color.FromArgb(154, 164, 184); Color accent = Color.FromArgb(231, 183, 111);
            using (Form form = new Form())
            {
                form.Text = title; form.FormBorderStyle = FormBorderStyle.None; form.StartPosition = FormStartPosition.CenterScreen;
                form.ShowInTaskbar = false; form.TopMost = true; form.BackColor = background; form.ForeColor = text; form.Font = new Font("Microsoft YaHei UI", 10F);
                int width = 620;
                Size measured = TextRenderer.MeasureText(message ?? string.Empty, form.Font, new Size(width - 120, 2000), TextFormatFlags.WordBreak | TextFormatFlags.TextBoxControl);
                int height = Math.Max(220, 126 + measured.Height + 70);
                form.ClientSize = new Size(width, height);
                form.Paint += delegate(object sender, PaintEventArgs e)
                {
                    Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
                    Rectangle rect = new Rectangle(0, 0, width - 1, height - 1);
                    using (LinearGradientBrush fill = new LinearGradientBrush(rect, panelTop, panelBottom, 90F)) g.FillRectangle(fill, rect);
                    using (Pen pen = new Pen(border, 2F)) g.DrawRectangle(pen, 1, 1, width - 3, height - 3);
                    using (SolidBrush bar = new SolidBrush(accent)) g.FillRectangle(bar, 18, 18, 4, 22);
                    using (Font titleFont = new Font("Microsoft YaHei UI", 12F, FontStyle.Bold)) TextRenderer.DrawText(g, title, titleFont, new Rectangle(32, 14, width - 100, 32), text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                    using (Pen line = new Pen(Color.FromArgb(120, border))) g.DrawLine(line, 2, 56, width - 3, 56);
                    using (SolidBrush halo = new SolidBrush(Color.FromArgb(40, accent))) g.FillEllipse(halo, 22, 78, 40, 40);
                    using (Pen ring = new Pen(accent, 2F)) g.DrawEllipse(ring, 22, 78, 40, 40);
                    using (Font glyphFont = new Font("Microsoft YaHei UI", 15F, FontStyle.Bold)) TextRenderer.DrawText(g, "!", glyphFont, new Rectangle(22, 78, 40, 40), accent, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding);
                };
                Label body = new Label(); body.Text = message ?? string.Empty; body.AutoSize = false; body.Location = new Point(78, 74); body.Size = new Size(width - 104, measured.Height + 12); body.ForeColor = text; body.BackColor = Color.Transparent; form.Controls.Add(body);
                int footerY = height - 58;
                Button ok = MakeButton("确定", width - 112, footerY, 92, true, accent);
                ok.Click += delegate { form.Close(); }; form.Controls.Add(ok);
                if (!string.IsNullOrEmpty(copyText))
                {
                    Button copy = MakeButton(string.IsNullOrEmpty(copyLabel) ? "复制日志" : copyLabel, width - 232, footerY, 112, false, accent);
                    copy.Click += delegate
                    {
                        try { Clipboard.SetText(copyText); copy.Text = "已复制"; } catch { copy.Text = "复制失败"; }
                    };
                    form.Controls.Add(copy);
                }
                form.AcceptButton = ok; form.CancelButton = ok; form.KeyPreview = true;
                form.KeyDown += delegate(object sender, KeyEventArgs e) { if (e.KeyCode == Keys.Escape) form.Close(); };
                form.Shown += delegate { try { form.Activate(); ok.Focus(); } catch { } };
                form.ShowDialog();
            }
        }

        private static Button MakeButton(string text, int x, int y, int width, bool primary, Color accent)
        {
            Button button = new Button(); button.Text = text; button.Location = new Point(x, y); button.Size = new Size(width, 34);
            button.FlatStyle = FlatStyle.Flat; button.FlatAppearance.BorderSize = 1; button.FlatAppearance.BorderColor = primary ? accent : Color.FromArgb(48, 59, 78);
            button.BackColor = primary ? Color.FromArgb(96, 146, 240) : Color.FromArgb(29, 36, 50); button.ForeColor = Color.White; button.Font = new Font("Microsoft YaHei UI", 9.5F);
            button.UseVisualStyleBackColor = false; button.Cursor = Cursors.Hand;
            return button;
        }
    }
}