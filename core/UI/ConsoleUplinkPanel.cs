using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleUplinkPanel : Panel
    {
        public const float BaseWidth = 440F;
        public const float BaseHeight = 680F;
        public const float MinBaseHeight = 640F;
        public const float CollapsedSize = 54F;
        public readonly ConsoleButton LaunchButton;
        public readonly ConsoleButton AdminButton;
        public readonly ConsoleButton BakeButton;
        public readonly ConsoleButton MemoryButton;
        public readonly ConsoleButton ModsButton;
        public readonly ConsoleButton CopyLogsButton;
        public readonly ConsoleButton RefreshButton;
        public readonly ConsoleButton CollapseButton;
        public bool Collapsed;
        private RuntimeReport report;
        private string notice;
        private DateTime noticeUntil;
        private bool hovered;
        private bool layoutOverlap;
        private bool lastLayoutValid;
        private string lastLayoutDetail = "unpainted";
        private readonly Font headerFont = new Font("Microsoft YaHei UI", 9.5F, FontStyle.Bold);
        private readonly Font sectionFont = new Font("Microsoft YaHei UI", 8.5F, FontStyle.Bold);

        public ConsoleUplinkPanel()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = Color.Transparent; Size = new Size(440, 680);
            CollapseButton = MakeButton("–", true);
            LaunchButton = MakeButton("启动游戏", false);
            AdminButton = MakeButton("管理员启动", true);
            BakeButton = MakeButton("组件工坊", true);
            MemoryButton = MakeButton("内存设置", true);
            ModsButton = MakeButton("Mod 管理", true);
            CopyLogsButton = MakeButton("复制日志", true);
            RefreshButton = MakeButton("刷新", true);
            MouseEnter += delegate { hovered = true; Invalidate(); };
            MouseLeave += delegate { hovered = false; Invalidate(); };
        }

        private ConsoleButton MakeButton(string text, bool small)
        {
            ConsoleButton b = new ConsoleButton(); b.Text = text; b.Font = small ? ConsoleTheme.MonoSmall : ConsoleTheme.Body; Controls.Add(b); return b;
        }

        public void SetReport(RuntimeReport value) { report = value; Invalidate(); }

        public void SetNotice(string text) { notice = text; noticeUntil = DateTime.UtcNow.AddSeconds(5); Invalidate(); }

        public void SetCollapsed(bool value)
        {
            if (Collapsed == value) return;
            Collapsed = value;
            foreach (Control c in Controls) c.Visible = !value;
            LayoutControls(); Invalidate();
        }

        public float ScaleFactor { get { return Math.Max(0.5F, Width / BaseWidth); } }
        public bool LayoutValid { get { return lastLayoutValid; } }
        public string LayoutDetail { get { return lastLayoutDetail; } }

        protected override void OnResize(EventArgs e) { base.OnResize(e); LayoutControls(); }

        public void LayoutControls()
        {
            if (CollapseButton == null || LaunchButton == null || AdminButton == null || BakeButton == null) return;
            float k = ScaleFactor; int w = Width; int h = Height;
            CollapseButton.Bounds = R(w - 38F * k, 6F * k, 28F * k, 26F * k);
            if (Collapsed) return;
            int margin = (int)Math.Round(16F * k); int gap = (int)Math.Round(6F * k);
            int gripReserve = (int)Math.Round(28F * k);
            int launchH = (int)Math.Round(36F * k); int launchY = h - (int)Math.Round(10F * k) - launchH;
            int adminW = (int)Math.Round(96F * k); int right = w - margin - gripReserve;
            LaunchButton.Bounds = new Rectangle(margin, launchY, Math.Max(40, right - margin - gap - adminW), launchH);
            AdminButton.Bounds = new Rectangle(right - adminW, launchY, adminW, launchH);
            int actH = (int)Math.Round(30F * k); int actY = launchY - (int)Math.Round(8F * k) - actH;
            int gapA = (int)Math.Round(5F * k); int total = w - margin * 2 - gapA * 4; int each = Math.Max(28, total / 5);
            ConsoleButton[] row = { BakeButton, MemoryButton, ModsButton, CopyLogsButton, RefreshButton };
            int x = margin;
            for (int i = 0; i < row.Length; i++)
            {
                int bw = i == row.Length - 1 ? Math.Max(20, w - margin - x) : each;
                row[i].Bounds = new Rectangle(x, actY, bw, actH); x += bw + gapA;
            }
        }

        private static Rectangle R(float x, float y, float w, float h)
        {
            return new Rectangle((int)Math.Round(x), (int)Math.Round(y), Math.Max(1, (int)Math.Round(w)), Math.Max(1, (int)Math.Round(h)));
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            float k = ScaleFactor; int w = Width; int h = Height;
            if (Collapsed) { DrawCollapsedBall(g, w, h); return; }
            Rectangle rect = new Rectangle(0, 0, w - 1, h - 1);
            using (GraphicsPath path = ConsoleTheme.Rounded(rect, (int)(14F * k)))
            {
                using (LinearGradientBrush fill = new LinearGradientBrush(rect, Color.FromArgb(250, 25, 33, 48), Color.FromArgb(250, 13, 17, 26), 90F)) g.FillPath(fill, path);
                using (Pen border = new Pen(hovered ? ConsoleTheme.Accent2 : Color.FromArgb(255, 52, 68, 96), 1.4F)) g.DrawPath(border, path);
            }
            using (LinearGradientBrush glow = new LinearGradientBrush(new Rectangle(0, 0, w, Math.Max(2, (int)(64F * k))), Color.FromArgb(40, ConsoleTheme.Accent), Color.FromArgb(0, ConsoleTheme.Accent), 90F)) g.FillRectangle(glow, 0, 0, w, Math.Max(2, (int)(64F * k)));
            using (SolidBrush accent = new SolidBrush(ConsoleTheme.Accent)) g.FillRectangle(accent, 14F * k, 11F * k, 4F * k, 17F * k);
            TextRenderer.DrawText(g, "STAR UPLINK // 星核链路", headerFont, R(24F * k, 6F * k, w - 92F * k, 28F * k), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            using (Pen line = new Pen(Color.FromArgb(120, ConsoleTheme.Border))) g.DrawLine(line, 1, (int)(38F * k), w - 2, (int)(38F * k));
            DrawStatusDot(g, w - 58F * k, 19F * k, k);
            if (Collapsed) return;
            DrawModCard(g, k, w);
            float componentTitleY, componentStartY, resTitleY, resStartY, todosTop; int featureRows;
            ComputeLayout(k, out componentTitleY, out componentStartY, out resTitleY, out resStartY, out todosTop, out featureRows);
            layoutOverlap = false;
            DrawSectionTitle(g, "功能状态（全部优化）", 120F * k, w, k, FeatureSummary());
            DrawFeatures(g, 134F * k, w, k);
            DrawSectionTitle(g, "组件 / 烘焙", componentTitleY, w, k, report == null ? string.Empty : report.ComponentSummary);
            DrawComponents(g, componentStartY, w, k);
            DrawSectionTitle(g, "资源 / 调优", resTitleY, w, k, string.Empty);
            DrawResource(g, "运行内存", report == null ? string.Empty : report.MemoryShort, report == null ? "" : report.MemoryState, resStartY, w, k);
            DrawResource(g, "CPU 调优", report == null ? string.Empty : report.CpuShort, report == null ? "" : FeatureState("CPU 自动调优"), resStartY + 17F * k, w, k);
            DrawResource(g, "系统兼容", report == null ? string.Empty : report.SystemShort, report == null ? "" : report.SystemState, resStartY + 34F * k, w, k);
            int launchY = h - (int)Math.Round(10F * k) - (int)Math.Round(36F * k);
            int actionsY = launchY - (int)Math.Round(8F * k) - (int)Math.Round(30F * k);
            int reportY = actionsY - (int)Math.Round(8F * k) - (int)Math.Round(52F * k);
            int componentCount = report == null || report.Components == null ? 0 : Math.Min(4, report.Components.Count);
            float featureBottom = (134F + featureRows * 13F) * k;
            bool flowOk = componentTitleY >= featureBottom && componentStartY >= componentTitleY + 13F * k
                && resTitleY >= componentStartY + ((componentCount + 1) / 2) * 17F * k
                && todosTop <= reportY - 8F * k;
            lastLayoutValid = flowOk && !layoutOverlap;
            lastLayoutDetail = "featureRows=" + featureRows + " featureBottom=" + (int)(featureBottom / k) + " componentTitleY=" + (int)(componentTitleY / k) + " componentCount=" + componentCount + " todosTop=" + (int)(todosTop / k) + " flowOk=" + (flowOk ? "true" : "false") + " textOverlap=" + (layoutOverlap ? "true" : "false");
            DrawTodos(g, todosTop, w, k, reportY - (int)Math.Round(8F * k));
            DrawReport(g, reportY, w, k);
            DrawResizeGrip(g, w, h, k);
        }

        private void ComputeLayout(float k, out float componentTitleY, out float componentStartY, out float resTitleY, out float resStartY, out float todosTop, out int featureRows)
        {
            int featureCount = report == null || report.Features == null ? 0 : report.Features.Count;
            featureRows = (featureCount + 1) / 2;
            float featureBottom = (134F + featureRows * 13F) * k;
            componentTitleY = featureBottom + 5F * k;
            componentStartY = componentTitleY + 14F * k;
            int componentCount = report == null || report.Components == null ? 0 : Math.Min(4, report.Components.Count);
            int componentRows = (componentCount + 1) / 2;
            resTitleY = componentStartY + componentRows * 17F * k + 5F * k;
            resStartY = resTitleY + 14F * k;
            todosTop = resStartY + 3F * 17F * k + 5F * k;
        }

        private string FeatureState(string name)
        {
            if (report == null) return "";
            foreach (FeatureStateItem item in report.Features) if (item.Name == name) return item.State;
            return "";
        }

        private string FeatureSummary()
        {
            if (report == null) return string.Empty;
            int normal = 0, disabled = 0, error = 0;
            foreach (FeatureStateItem item in report.Features)
            {
                if (item.State == "正常") normal++;
                else if (item.State == "未启用") disabled++;
                else if (item.State == "已退役") continue;
                else error++;
            }
            return "正常 " + normal + " · 未启用 " + disabled + " · 异常/回退 " + error;
        }

        private void DrawCollapsedBall(Graphics g, int w, int h)
        {
            int inset = Math.Max(2, w / 16); Rectangle orb = new Rectangle(inset, inset, Math.Max(1, w - inset * 2 - 1), Math.Max(1, h - inset * 2 - 1));
            using (System.Drawing.Drawing2D.GraphicsPath path = new System.Drawing.Drawing2D.GraphicsPath())
            {
                path.AddEllipse(orb);
                using (System.Drawing.Drawing2D.LinearGradientBrush fill = new System.Drawing.Drawing2D.LinearGradientBrush(orb, Color.FromArgb(255, 118, 166, 255), Color.FromArgb(255, 22, 36, 70), 125F)) g.FillPath(fill, path);
                using (Pen inner = new Pen(Color.FromArgb(70, 255, 255, 255), Math.Max(1F, w * 0.018F))) g.DrawEllipse(inner, orb.X + inset, orb.Y + inset, orb.Width - inset * 2, orb.Height - inset * 2);
                bool hasIssue = report != null && (report.Todos.Count > 0 || report.Rollbacks.Count > 0 || !report.ModEnabled);
                using (Pen ring = new Pen(hasIssue ? ConsoleTheme.Warning : ConsoleTheme.Accent2, Math.Max(1.8F, w * 0.035F))) g.DrawPath(ring, path);
            }
            using (SolidBrush highlight = new SolidBrush(Color.FromArgb(55, 255, 255, 255))) g.FillEllipse(highlight, w * 0.22F, h * 0.16F, w * 0.40F, h * 0.30F);
            float cx = w / 2F, cy = h / 2F; float arm = w * 0.24F; float waist = w * 0.065F;
            PointF[] star = new PointF[] { new PointF(cx, cy - arm), new PointF(cx + waist, cy - waist), new PointF(cx + arm, cy), new PointF(cx + waist, cy + waist), new PointF(cx, cy + arm), new PointF(cx - waist, cy + waist), new PointF(cx - arm, cy), new PointF(cx - waist, cy - waist) };
            using (SolidBrush glow = new SolidBrush(Color.FromArgb(70, ConsoleTheme.Accent2))) g.FillEllipse(glow, cx - arm * 0.9F, cy - arm * 0.9F, arm * 1.8F, arm * 1.8F);
            using (SolidBrush starFill = new SolidBrush(Color.White)) g.FillPolygon(starFill, star);
            Color dotColor = report != null && report.ModEnabled && report.Todos.Count == 0 ? ConsoleTheme.Success : ConsoleTheme.Warning;
            float dot = w * 0.20F; float dx = w - dot - w * 0.10F; float dy = h - dot - h * 0.10F;
            using (SolidBrush back = new SolidBrush(Color.FromArgb(255, 14, 20, 32))) g.FillEllipse(back, dx - dot * 0.20F, dy - dot * 0.20F, dot * 1.40F, dot * 1.40F);
            using (SolidBrush dotFill = new SolidBrush(dotColor)) g.FillEllipse(dotFill, dx, dy, dot, dot);
        }

        private void DrawModCard(Graphics g, float k, int w)
        {
            Rectangle box = R(16F * k, 44F * k, w - 32F * k, 72F * k);
            FillCard(g, box, 10F * k, Color.FromArgb(90, ConsoleTheme.PanelAlt), Color.FromArgb(110, ConsoleTheme.Border));
            TextRenderer.DrawText(g, "请启用优化 Mod", ConsoleTheme.MonoSmall, R(26F * k, 48F * k, w - 52F * k, 16F * k), ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            TextRenderer.DrawText(g, "Galaxy Kernel 多核无损性能优化", ConsoleTheme.BodyBold, R(26F * k, 64F * k, w - 52F * k, 20F * k), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            bool enabled = report != null && report.ModEnabled;
            string state = report == null ? "正在检查 galaxy_kernel…" : (enabled ? "galaxy_kernel · 已启用" : "galaxy_kernel · 未启用，请到 Mod 管理勾选");
            TextRenderer.DrawText(g, state, ConsoleTheme.MonoSmall, R(26F * k, 86F * k, w - 52F * k, 16F * k), enabled ? ConsoleTheme.Success : ConsoleTheme.Warning, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            string root = report == null || string.IsNullOrEmpty(report.GameRoot) ? "游戏目录: 未识别" : "游戏目录: " + report.GameRoot;
            TextRenderer.DrawText(g, root, ConsoleTheme.MonoSmall, R(26F * k, 100F * k, w - 52F * k, 14F * k), ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.PathEllipsis | TextFormatFlags.NoPrefix);
        }

        private static void FillCard(Graphics g, Rectangle box, float radius, Color fillColor, Color borderColor)
        {
            using (GraphicsPath path = ConsoleTheme.Rounded(box, (int)radius))
            {
                using (SolidBrush fill = new SolidBrush(fillColor)) g.FillPath(fill, path);
                using (Pen border = new Pen(borderColor, 1F)) g.DrawPath(border, path);
            }
        }

        private void DrawSectionTitle(Graphics g, string title, float y, int w, float k, string right)
        {
            using (SolidBrush bar = new SolidBrush(ConsoleTheme.Accent)) g.FillRectangle(bar, 16F * k, y + 3F * k, 3F * k, 10F * k);
            Size measured = TextRenderer.MeasureText(g, title, sectionFont, new Size(int.MaxValue, int.MaxValue), TextFormatFlags.NoPrefix);
            Rectangle titleRect = R(24F * k, y - 2F * k, measured.Width + 2, 18F * k);
            TextRenderer.DrawText(g, title, sectionFont, titleRect, ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            if (string.IsNullOrEmpty(right)) return;
            int rightX = titleRect.Right + (int)Math.Round(8F * k);
            int rightW = w - rightX - (int)Math.Round(16F * k);
            if (rightW < (int)Math.Round(36F * k)) { layoutOverlap = true; return; }
            Rectangle rightRect = new Rectangle(rightX, titleRect.Top, rightW, titleRect.Height);
            if (titleRect.IntersectsWith(rightRect)) layoutOverlap = true;
            TextRenderer.DrawText(g, right, ConsoleTheme.MonoSmall, rightRect, ConsoleTheme.Muted, TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
        }

        private void DrawFeatures(Graphics g, float startY, int w, float k)
        {
            if (report == null) return;
            float rowH = 13F * k; float gap = 8F * k; float margin = 16F * k; float colW = (w - margin * 2F - gap) / 2F;
            for (int i = 0; i < report.Features.Count; i++)
            {
                FeatureStateItem item = report.Features[i];
                int col = i % 2; int row = i / 2;
                float x = margin + col * (colW + gap); float y = startY + row * rowH;
                Color c = StateColor(item.State);
                using (SolidBrush dot = new SolidBrush(c)) g.FillEllipse(dot, x + 1F * k, y + 5F * k, 4.5F * k, 4.5F * k);
                TextRenderer.DrawText(g, item.Name, ConsoleTheme.MonoSmall, R(x + 9F * k, y, colW - 60F * k, rowH), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                TextRenderer.DrawText(g, item.State, ConsoleTheme.MonoSmall, R(x + colW - 54F * k, y, 54F * k, rowH), c, TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }

        private void DrawComponents(Graphics g, float startY, int w, float k)
        {
            if (report == null) return;
            float cellW = (w - 32F * k - 8F * k) / 2F; float rowH = 17F * k;
            for (int i = 0; i < report.Components.Count && i < 4; i++)
            {
                FeatureStateItem item = report.Components[i];
                float x = 16F * k + (i % 2) * (cellW + 8F * k); float y = startY + (i / 2) * rowH;
                Color c = StateColor(item.State);
                using (SolidBrush dot = new SolidBrush(c)) g.FillEllipse(dot, x + 2F * k, y + 6F * k, 5F * k, 5F * k);
                TextRenderer.DrawText(g, item.Name, ConsoleTheme.MonoSmall, R(x + 11F * k, y, cellW - 64F * k, rowH), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                TextRenderer.DrawText(g, item.State, ConsoleTheme.MonoSmall, R(x + cellW - 58F * k, y, 58F * k, rowH), c, TextFormatFlags.Right | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }

        private void DrawResource(Graphics g, string name, string detail, string state, float y, int w, float k)
        {
            float rowH = 17F * k; Color c = StateColor(state);
            using (SolidBrush dot = new SolidBrush(c)) g.FillEllipse(dot, 18F * k, y + 6F * k, 5F * k, 5F * k);
            TextRenderer.DrawText(g, name, ConsoleTheme.MonoSmall, R(28F * k, y, 74F * k, rowH), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            TextRenderer.DrawText(g, state, ConsoleTheme.MonoSmall, R(104F * k, y, 66F * k, rowH), c, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            TextRenderer.DrawText(g, detail, ConsoleTheme.MonoSmall, R(174F * k, y, w - 190F * k, rowH), ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
        }

        private void DrawTodos(Graphics g, float y, int w, float k, int bottom)
        {
            Rectangle box = R(16F * k, y, w - 32F * k, Math.Max(20, bottom - (int)y));
            FillCard(g, box, 9F * k, Color.FromArgb(100, ConsoleTheme.PanelAlt), Color.FromArgb(100, ConsoleTheme.Border));
            int count = report == null || report.Todos == null ? 0 : report.Todos.Count;
            Color titleColor = count == 0 ? ConsoleTheme.Success : ConsoleTheme.Warning;
            TextRenderer.DrawText(g, count == 0 ? "未做的优化 // TODO" : "未做的优化 // TODO（" + count + " 项）", sectionFont, R(26F * k, y + 5F * k, w - 52F * k, 16F * k), titleColor, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            if (report == null) return;
            float lineH = 14F * k; float ty = y + 22F * k; int maxLines = Math.Max(1, (int)((box.Height - 26F * k) / lineH));
            if (count == 0) { TextRenderer.DrawText(g, "推荐优化已全部启用 ✓ 可继续启动游戏", ConsoleTheme.MonoSmall, R(26F * k, ty, w - 52F * k, 16F * k), ConsoleTheme.Success, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix); return; }
            int shown = Math.Min(count, maxLines); if (count > shown && shown > 0) shown--;
            for (int i = 0; i < shown; i++)
            {
                TextRenderer.DrawText(g, "• " + report.Todos[i], ConsoleTheme.MonoSmall, R(26F * k, ty, w - 52F * k, lineH), ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                ty += lineH;
            }
            if (count > shown) TextRenderer.DrawText(g, "… 还有 " + (count - shown) + " 项（点复制日志或功能与优化查看）", ConsoleTheme.MonoSmall, R(26F * k, ty, w - 52F * k, lineH), ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
        }

        private void DrawReport(Graphics g, int y, int w, float k)
        {
            Rectangle box = R(16F * k, y, w - 32F * k, 52F * k);
            FillCard(g, box, 9F * k, Color.FromArgb(90, ConsoleTheme.Background), Color.FromArgb(100, ConsoleTheme.Border));
            string line1, line2, line3;
            if (notice != null && DateTime.UtcNow < noticeUntil) { line1 = notice; line2 = "错误日志已写入剪贴板"; line3 = "请粘贴发给开发者排查"; }
            else if (report == null) { line1 = "等待状态读取…"; line2 = string.Empty; line3 = string.Empty; }
            else
            {
                line1 = report.Rollbacks.Count == 0 ? "错误回退：无" : "错误回退：" + report.Rollbacks.Count + " 条（最近 " + ShortPhase(report.Rollbacks[report.Rollbacks.Count - 1]) + "）";
                line2 = report.LastCrashSummary;
                line3 = report.LastCrashAvailability + " · 可复制日志发给开发者";
            }
            TextRenderer.DrawText(g, line1, ConsoleTheme.MonoSmall, R(26F * k, y + 5F * k, w - 52F * k, 14F * k), report != null && report.Rollbacks.Count > 0 ? ConsoleTheme.Warning : ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            TextRenderer.DrawText(g, line2, ConsoleTheme.MonoSmall, R(26F * k, y + 20F * k, w - 52F * k, 14F * k), report != null && report.HasLastCrash ? ConsoleTheme.Accent2 : ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
            TextRenderer.DrawText(g, line3, ConsoleTheme.MonoSmall, R(26F * k, y + 35F * k, w - 52F * k, 14F * k), report != null && report.HasLastCrash && report.LastCrashMemory ? ConsoleTheme.Warning : ConsoleTheme.Muted, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
        }

        private static string ShortPhase(string line)
        {
            if (string.IsNullOrEmpty(line)) return "-";
            int phase = line.IndexOf("phase=", StringComparison.OrdinalIgnoreCase);
            if (phase < 0) return line.Length > 24 ? line.Substring(0, 24) : line;
            int end = line.IndexOf(' ', phase); return end < 0 ? line.Substring(phase) : line.Substring(phase, end - phase);
        }

        private static Color StateColor(string state)
        {
            if (state == "正常") return ConsoleTheme.Success;
            if (state == "回退") return ConsoleTheme.Warning;
            if (state == "异常") return ConsoleTheme.Danger;
            if (state == "未安装" || state == "未更新" || state == "未启用" || state == "建议调整" || state == "部分启用") return ConsoleTheme.Warning;
            return ConsoleTheme.Muted;
        }

        private void DrawStatusDot(Graphics g, float x, float y, float k)
        {
            bool ok = report != null && report.ModEnabled;
            Color c = ok ? ConsoleTheme.Success : ConsoleTheme.Warning;
            using (SolidBrush halo = new SolidBrush(Color.FromArgb(50, c))) g.FillEllipse(halo, x - 6F * k, y - 6F * k, 12F * k, 12F * k);
            using (SolidBrush dot = new SolidBrush(c)) g.FillEllipse(dot, x - 2.5F * k, y - 2.5F * k, 5F * k, 5F * k);
        }

        private static void DrawResizeGrip(Graphics g, int w, int h, float k)
        {
            using (Pen pen = new Pen(Color.FromArgb(170, ConsoleTheme.Muted), 1.6F * k))
            {
                for (int i = 0; i < 3; i++)
                {
                    float offset = (6F + i * 5F) * k;
                    g.DrawLine(pen, w - 8F * k - offset, h - 8F * k, w - 8F * k, h - 8F * k - offset);
                }
            }
        }

    }
}
