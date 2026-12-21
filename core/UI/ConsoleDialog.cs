using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal enum DialogTone { Info, Warning, Error }

    /// <summary>Theme dialog host: borderless dark glass form with custom buttons and title bar.</summary>
    internal sealed class ConsoleDialogForm : Form
    {
        private readonly DialogTone tone;
        private readonly string title;
        public readonly Panel Body;
        public readonly FlowLayoutPanel Footer;
        private bool dragging; private Point dragOffset;

        public ConsoleDialogForm(string title, int width, int height, DialogTone tone)
        {
            AutoScaleMode = AutoScaleMode.Dpi; AutoScaleDimensions = new SizeF(96F, 96F);
            this.title = title ?? string.Empty; this.tone = tone;
            FormBorderStyle = FormBorderStyle.None; StartPosition = FormStartPosition.CenterParent;
            ShowInTaskbar = false; MinimizeBox = false; MaximizeBox = false; KeyPreview = true;
            BackColor = ConsoleTheme.Background; ForeColor = ConsoleTheme.Text; Font = ConsoleTheme.Body;
            ClientSize = new Size(Math.Max(360, width), Math.Max(160, height));
            DoubleBuffered = true; SetStyle(ControlStyles.OptimizedDoubleBuffer | ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.ResizeRedraw, true);
            Body = new Panel(); Body.BackColor = Color.Transparent; Body.Location = new Point(24, 66); Body.Size = new Size(ClientSize.Width - 48, ClientSize.Height - 138); Body.Anchor = AnchorStyles.Top | AnchorStyles.Bottom | AnchorStyles.Left | AnchorStyles.Right; Controls.Add(Body);
            Footer = new FlowLayoutPanel(); Footer.FlowDirection = FlowDirection.RightToLeft; Footer.WrapContents = false; Footer.BackColor = Color.Transparent; Footer.Location = new Point(24, ClientSize.Height - 58); Footer.Size = new Size(ClientSize.Width - 48, 42); Footer.Anchor = AnchorStyles.Bottom | AnchorStyles.Left | AnchorStyles.Right; Controls.Add(Footer);
            ConsoleButton close = new ConsoleButton(); close.Text = "×"; close.Font = ConsoleTheme.MonoSmall; close.Size = new Size(32, 26); close.Location = new Point(ClientSize.Width - 44, 12); close.Anchor = AnchorStyles.Top | AnchorStyles.Right; close.DialogResult = DialogResult.Cancel; Controls.Add(close);
            MouseDown += DragStart; MouseMove += DragMove; MouseUp += delegate { dragging = false; };
            Resize += delegate { ApplyRoundRegion(); };
            ApplyRoundRegion();
        }

        public void SetBodyHeight(int height)
        {
            int target = 66 + height + 74;
            ClientSize = new Size(ClientSize.Width, target);
        }

        public ConsoleButton AddFooterButton(string text, bool primary, DialogResult result, int width = 112)
        {
            ConsoleButton b = new ConsoleButton(); b.Text = text; b.Primary = primary; b.DialogResult = result; b.Size = new Size(width, 34); b.Margin = new Padding(8, 0, 0, 0); Footer.Controls.Add(b);
            return b;
        }

        public ConsoleCheckBox AddCheck(string text, int x, int y, int width, bool value)
        {
            ConsoleCheckBox box = new ConsoleCheckBox(); box.Text = text; box.AutoSize = false; box.Size = new Size(width, Math.Max(26, box.Font.Height + 8)); box.Location = new Point(x, y); box.Checked = value; box.Font = ConsoleTheme.MonoSmall; Body.Controls.Add(box); return box;
        }

        public Label AddMessage(string text, int x, int y, int width, int height)
        {
            Label label = new Label(); label.Text = text; label.AutoSize = false; label.Location = new Point(x, y); label.Size = new Size(width, height); label.Font = ConsoleTheme.Body; label.ForeColor = ConsoleTheme.Text; label.BackColor = Color.Transparent; Body.Controls.Add(label); return label;
        }

        private void DragStart(object sender, MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left || e.Y > 52) return;
            dragging = true; dragOffset = e.Location;
        }

        private void DragMove(object sender, MouseEventArgs e)
        {
            if (!dragging) return;
            Point screen = PointToScreen(e.Location);
            Location = new Point(screen.X - dragOffset.X, screen.Y - dragOffset.Y);
        }

        private void ApplyRoundRegion()
        {
            if (ClientSize.Width < 8 || ClientSize.Height < 8) return;
            using (GraphicsPath path = ConsoleTheme.Rounded(new Rectangle(0, 0, ClientSize.Width, ClientSize.Height), 10))
            { Region old = Region; Region = new Region(path); if (old != null) old.Dispose(); }
        }

        protected override void OnLoad(EventArgs e)
        {
            base.OnLoad(e);
            AutoScaleDimensions = new SizeF(96F, 96F); AutoScaleMode = AutoScaleMode.Dpi; PerformAutoScale();
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            float s = UiDpi.Factor(this);
            Rectangle rect = new Rectangle(0, 0, Math.Max(1, Width - 1), Math.Max(1, Height - 1));
            using (LinearGradientBrush fill = new LinearGradientBrush(rect, ConsoleTheme.GlassTop, ConsoleTheme.GlassBottom, 90F)) g.FillRectangle(fill, rect);
            Color accent = tone == DialogTone.Error ? ConsoleTheme.Danger : tone == DialogTone.Warning ? ConsoleTheme.Warning : ConsoleTheme.Accent;
            using (SolidBrush bar = new SolidBrush(accent)) g.FillRectangle(bar, 16 * s, 16 * s, 4 * s, 22 * s);
            using (Font f = new Font("Microsoft YaHei UI", 12F, FontStyle.Bold)) TextRenderer.DrawText(g, title, f, new Rectangle((int)(30 * s), (int)(10 * s), Math.Max(40, Width - (int)(88 * s)), (int)(34 * s)), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            using (Pen line = new Pen(Color.FromArgb(120, ConsoleTheme.Border))) g.DrawLine(line, 1, (int)(54 * s), Width - 2, (int)(54 * s));
            using (Pen border = new Pen(ConsoleTheme.GlassBorder)) g.DrawRectangle(border, 0, 0, Width - 1, Height - 1);
        }
    }

    internal static class ConsoleDialog
    {
        public static DialogResult Show(IWin32Window owner, string title, string message, DialogTone tone = DialogTone.Info, string okText = "确定", bool showCancel = false, string cancelText = "取消")
        {
            int width = 540; int textWidth = width - 112;
            Size measured = TextRenderer.MeasureText(message ?? string.Empty, ConsoleTheme.Body, new Size(textWidth, 2000), TextFormatFlags.WordBreak | TextFormatFlags.TextBoxControl);
            int textHeight = Math.Max(48, measured.Height + 10);
            using (ConsoleDialogForm form = new ConsoleDialogForm(title, width, 66 + textHeight + 74, tone))
            {
                form.AddMessage(message, 64, 4, textWidth, textHeight);
                DialogBadge badge = new DialogBadge(tone); badge.Location = new Point(4, 4); form.Body.Controls.Add(badge);
                ConsoleButton ok = form.AddFooterButton(okText, true, DialogResult.OK);
                ConsoleButton cancel = showCancel ? form.AddFooterButton(cancelText, false, DialogResult.Cancel) : null;
                form.AcceptButton = ok; form.CancelButton = cancel ?? ok;
                form.ShowDialog(owner);
                return form.DialogResult;
            }
        }

        public static bool Confirm(IWin32Window owner, string title, string message, string okText = "继续", string cancelText = "取消", DialogTone tone = DialogTone.Warning)
        {
            return Show(owner, title, message, tone, okText, true, cancelText) == DialogResult.OK;
        }

        public static string Prompt(IWin32Window owner, string title, string labelText, string value, string okText = "确定")
        {
            using (ConsoleDialogForm form = new ConsoleDialogForm(title, 460, 230, DialogTone.Info))
            {
                form.AddMessage(labelText, 2, 0, 410, 26);
                TextBox box = new TextBox(); box.Text = value ?? string.Empty; box.Location = new Point(2, 34); box.Size = new Size(410, 30); box.Font = ConsoleTheme.Body; box.BackColor = ConsoleTheme.PanelAlt; box.ForeColor = ConsoleTheme.Text; box.BorderStyle = BorderStyle.FixedSingle; form.Body.Controls.Add(box);
                ConsoleButton ok = form.AddFooterButton(okText, true, DialogResult.OK);
                ConsoleButton cancel = form.AddFooterButton("取消", false, DialogResult.Cancel);
                form.AcceptButton = ok; form.CancelButton = cancel;
                form.Shown += delegate { box.Focus(); box.SelectAll(); };
                return form.ShowDialog(owner) == DialogResult.OK ? box.Text.Trim() : null;
            }
        }
    }

    internal sealed class DialogBadge : Control
    {
        private readonly DialogTone tone;
        public DialogBadge(DialogTone tone) { this.tone = tone; Size = new Size(40, 40); TabStop = false; SetStyle(ControlStyles.UserPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true); BackColor = Color.Transparent; }
        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            Color c = tone == DialogTone.Error ? ConsoleTheme.Danger : tone == DialogTone.Warning ? ConsoleTheme.Warning : ConsoleTheme.Accent;
            using (SolidBrush fill = new SolidBrush(Color.FromArgb(40, c))) g.FillEllipse(fill, 2, 2, 36, 36);
            using (Pen pen = new Pen(c, 2F)) g.DrawEllipse(pen, 2, 2, 36, 36);
            string glyph = tone == DialogTone.Error ? "×" : tone == DialogTone.Warning ? "!" : "i";
            using (Font f = new Font("Microsoft YaHei UI", 14F, FontStyle.Bold)) TextRenderer.DrawText(g, glyph, f, ClientRectangle, c, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding);
        }
    }
}