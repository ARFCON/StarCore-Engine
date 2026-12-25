using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using GalaxyKernelCore.Baking;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private sealed class BakeRequest
        {
            public string[] ComponentIds;
            public BakeProfile Profile = BakeProfile.Extreme;
        }

        private BakeRequest CaptureBakeRequest()
        {
            BakeRequest request = new BakeRequest();
            request.ComponentIds = SelectedBakeComponents();
            request.Profile = qualityBox == null || qualityBox.SelectedIndex < 0 ? BakeProfile.Extreme : qualityBox.SelectedIndex == 0 ? BakeProfile.Safe : qualityBox.SelectedIndex == 1 ? BakeProfile.Balanced : BakeProfile.Extreme;
            return request;
        }

        private void ShowBakeDialog()
        {
            if (GameRunning())
            {
                log.Error("请先退出游戏，再打开组件工坊");
                ConsoleDialog.Show(this, "组件工坊", "请先退出游戏和官方启动器，再打开组件工坊。", DialogTone.Warning);
                return;
            }
            BakeRequest request = null;
            using (ConsoleDialogForm form = new ConsoleDialogForm("StarCore Engine · 组件工坊（可选组件）", 660, 620, DialogTone.Info))
            {
                form.AddMessage("FR、Hypernova、VramOptimizer 均为可选组件，默认不勾选、不强制安装；星核不内置组件包，只在你手动勾选后通过 GitHub Releases 官方发布渠道获取：FR / Hypernova 取最新版，VramOptimizer 按当前游戏版本选择兼容版。", 2, 0, 596, 44);
                CheckBox fr = form.AddCheck("FR / Fast Rendering（帧率与渲染优化；可选，默认不勾选）", 2, 50, 590, false);
                CheckBox hyper = form.AddCheck("Hypernova Infinite Engine（无限引擎，Mod + Agent；可选，默认不勾选）", 2, 76, 590, false);
                CheckBox vram = form.AddCheck("VramOptimizer（显存 / DDS 贴图优化组件；可选，默认不勾选）", 2, 102, 590, false);
                Label hint = new Label(); hint.Text = "未勾选任何组件时不会下载或安装任何第三方组件；Java 17+ 需自行准备（星核不下载、不安装）。"; hint.Font = ConsoleTheme.MonoSmall; hint.ForeColor = ConsoleTheme.Muted; hint.BackColor = Color.Transparent; hint.AutoSize = false; hint.Location = new Point(2, 134); hint.Size = new Size(596, 22); form.Body.Controls.Add(hint);
                Label ql = new Label(); ql.Text = "安装档位"; ql.Font = ConsoleTheme.MonoSmall; ql.ForeColor = ConsoleTheme.Text; ql.BackColor = Color.Transparent; ql.Location = new Point(2, 166); ql.AutoSize = true; form.Body.Controls.Add(ql);
                ConsoleSelect quality = new ConsoleSelect(); quality.Font = ConsoleTheme.MonoSmall; quality.Location = new Point(164, 158); quality.Size = new Size(310, 34); quality.Items.AddRange(new object[] { "安全（基础索引/快路径）", "均衡（经济调度）", "极限（全部优化，推荐）" }); quality.SelectedIndex = 2; form.Body.Controls.Add(quality);
                Panel tips = BuildBeginnerTipsPanel(0, 202, 600, 150);
                form.Body.Controls.Add(tips);
                Label status = new Label(); status.Font = ConsoleTheme.MonoSmall; status.ForeColor = ConsoleTheme.Warning; status.BackColor = Color.Transparent; status.Location = new Point(2, 360); status.Size = new Size(596, 22); status.Text = string.Empty; form.Body.Controls.Add(status);
                ConsoleButton start = form.AddFooterButton("下载并安装选中组件", true, DialogResult.None, 190);
                ConsoleButton cancel = form.AddFooterButton("取消", false, DialogResult.Cancel, 96);
                form.AcceptButton = start; form.CancelButton = cancel;
                start.Click += delegate
                {
                    List<string> ids = new List<string>();
                    if (fr.Checked) ids.Add(ComponentCatalog.FrId);
                    if (hyper.Checked) ids.Add(ComponentCatalog.HypernovaId);
                    if (vram.Checked) ids.Add(ComponentCatalog.VramOptimizerId);
                    if (ids.Count == 0) { status.Text = "请先勾选要安装的可选组件（不勾选即不安装）"; return; }
                    request = new BakeRequest();
                    request.ComponentIds = ids.ToArray();
                    request.Profile = quality.SelectedIndex == 0 ? BakeProfile.Safe : quality.SelectedIndex == 1 ? BakeProfile.Balanced : BakeProfile.Extreme;
                    form.DialogResult = DialogResult.OK; form.Close();
                };
                if (form.ShowDialog(this) != DialogResult.OK || request == null) return;
            }
            StartBake(request);
        }

        private static Panel BuildBeginnerTipsPanel(int x, int y, int width, int height)
        {
            Panel panel = new Panel(); panel.Location = new Point(x, y); panel.Size = new Size(width, height); panel.BackColor = Color.FromArgb(255, 24, 32, 49);
            panel.Paint += delegate(object s, PaintEventArgs e)
            {
                Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
                Rectangle rect = new Rectangle(0, 0, panel.Width - 1, panel.Height - 1);
                using (GraphicsPath path = ConsoleTheme.Rounded(rect, 10))
                {
                    using (LinearGradientBrush fill = new LinearGradientBrush(rect, Color.FromArgb(255, 34, 45, 66), Color.FromArgb(255, 22, 30, 46), 90F)) g.FillPath(fill, path);
                    using (Pen border = new Pen(Color.FromArgb(220, ConsoleTheme.Warning), 1.5F)) g.DrawPath(border, path);
                }
                using (SolidBrush bar = new SolidBrush(ConsoleTheme.Warning)) g.FillRectangle(bar, 14, 14, 4, 18);
            };
            Label title = new Label(); title.Text = "小白提示 · 照着做就行"; title.Font = new Font("Microsoft YaHei UI", 10F, FontStyle.Bold); title.ForeColor = ConsoleTheme.Warning; title.BackColor = Color.Transparent; title.AutoSize = true; title.Location = new Point(26, 10); panel.Controls.Add(title);
            Label body = new Label(); body.Text = "1. 先关闭游戏和官方启动器；三个组件默认不勾选、不强制安装；Java 17+ 需自行准备（星核不下载、不安装）。\r\n2. 需要某个组件时再勾选它：星核通过 GitHub 官方发布渠道查询下载，不内置任何组件包；VramOptimizer 会按当前游戏版本选择兼容的官方发行版。\r\n3. 失败/取消会回滚启用列表与配置（组件二进制需重装）。\r\n4. 完成后看左侧「星核链路」：再点底部「启动游戏」。"; body.Font = ConsoleTheme.MonoSmall; body.ForeColor = ConsoleTheme.Text; body.BackColor = Color.Transparent; body.AutoSize = false; body.Location = new Point(26, 40); body.Size = new Size(width - 44, height - 48); panel.Controls.Add(body);
            return panel;
        }
    }
}
