using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore.UI
{
    /// <summary>Borderless two-column key rebinding surface: click a row and press a key.</summary>
    internal sealed class ConsoleKeybindEditor : Control
    {
        private sealed class Entry { public string ActionId; public string Label; public int Code; }
        private readonly List<Entry> entries = new List<Entry>();
        private readonly ConsoleScrollBar scrollBar = new ConsoleScrollBar();
        private KeybindDocument document;
        private int selected = -1; private int hover = -1; private bool capturing; private string captureMessage = string.Empty;
        private float dpiScale = 1F;
        public Func<string, int, int, bool> KeyCaptureHandler;

        public ConsoleKeybindEditor()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw | ControlStyles.Selectable | ControlStyles.SupportsTransparentBackColor, true);
            BackColor = ConsoleTheme.Background; ForeColor = ConsoleTheme.Text; Font = ConsoleTheme.MonoSmall; TabStop = true;
            scrollBar.Dock = DockStyle.Right; scrollBar.ValueChanged += delegate { Invalidate(); }; Controls.Add(scrollBar);
        }

        private int RowHeight { get { return (int)(36F * dpiScale); } }
        private int HintHeight { get { return (int)(30F * dpiScale); } }
        private int TotalRows { get { return (entries.Count + 1) / 2; } }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            try { using (Graphics g = CreateGraphics()) dpiScale = Math.Max(0.75F, Math.Min(3F, g.DpiX / 96F)); } catch { dpiScale = 1F; }
            scrollBar.Width = Math.Max(14, (int)(16F * dpiScale));
            SyncScroll();
        }

        protected override void OnResize(EventArgs e) { base.OnResize(e); SyncScroll(); }

        public void SetDocument(KeybindDocument value)
        {
            string selectedId = selected >= 0 && selected < entries.Count ? entries[selected].ActionId : null;
            document = value; entries.Clear();
            if (document != null)
            {
                foreach (string actionId in document.ActionIds())
                {
                    Entry entry = new Entry(); entry.ActionId = actionId; entry.Label = DisplayLabel(actionId);
                    int code; if (!int.TryParse(document.GetActionCode(actionId), out code)) code = -1;
                    entry.Code = code; entries.Add(entry);
                }
                entries.Sort(delegate(Entry a, Entry b) { int cmp = string.Compare(a.Label, b.Label, StringComparison.CurrentCulture); return cmp != 0 ? cmp : string.CompareOrdinal(a.ActionId, b.ActionId); });
            }
            selected = -1;
            if (selectedId != null) for (int i = 0; i < entries.Count; i++) if (entries[i].ActionId == selectedId) { selected = i; break; }
            SyncScroll(); Invalidate();
        }

        private void SyncScroll()
        {
            scrollBar.Configure(TotalRows * RowHeight + 8, Math.Max(1, ClientSize.Height - HintHeight), scrollBar.Value);
        }

        private int ColumnAt(int x)
        {
            int listWidth = Math.Max(10, ClientSize.Width - scrollBar.Width);
            return x < listWidth / 2 ? 0 : 1;
        }

        private int IndexAt(int x, int y)
        {
            if (y >= ClientSize.Height - HintHeight) return -1;
            int listY = y - 4 + scrollBar.Value; if (listY < 0) return -1;
            int row = listY / Math.Max(1, RowHeight); int col = ColumnAt(x); int index = row * 2 + col;
            return index >= 0 && index < entries.Count ? index : -1;
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            if (e.Button != MouseButtons.Left) return;
            Focus();
            int index = IndexAt(e.X, e.Y);
            if (index < 0) return;
            selected = index; capturing = true; captureMessage = string.Empty;
            EnsureVisible(index); Invalidate();
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            int index = IndexAt(e.X, e.Y); if (index != hover) { hover = index; Invalidate(); }
            Cursor = index >= 0 ? Cursors.Hand : Cursors.Default;
        }

        protected override void OnMouseLeave(EventArgs e) { if (hover != -1) { hover = -1; Invalidate(); } }

        protected override void OnMouseWheel(MouseEventArgs e) { scrollBar.ScrollBy(-Math.Sign(e.Delta) * RowHeight * 3); Invalidate(); }

        protected override bool IsInputKey(Keys keyData) { return true; }

        protected override void OnKeyDown(KeyEventArgs e)
        {
            if (capturing) { HandleCapturedKey(e.KeyData); e.Handled = true; e.SuppressKeyPress = true; return; }
            base.OnKeyDown(e);
        }

        protected override bool ProcessCmdKey(ref Message msg, Keys keyData)
        {
            if (capturing && selected >= 0 && selected < entries.Count) { HandleCapturedKey(keyData); return true; }
            return base.ProcessCmdKey(ref msg, keyData);
        }

        private void HandleCapturedKey(Keys keyData)
        {
            Keys key = keyData & Keys.KeyCode;
            if (key == Keys.Escape) { capturing = false; captureMessage = string.Empty; Invalidate(); return; }
            int code;
            if (key == Keys.Back || key == Keys.Delete) code = -1;
            else if (!KeyCodeMap.TryMap(keyData, out code)) { captureMessage = "暂不支持该按键，请换一个（Esc 取消）"; Invalidate(); return; }
            Entry entry = entries[selected]; capturing = false; captureMessage = string.Empty;
            Func<string, int, int, bool> handler = KeyCaptureHandler;
            if (handler != null) handler(entry.ActionId, entry.Code, code);
            Invalidate();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics; g.SmoothingMode = SmoothingMode.AntiAlias;
            g.Clear(ConsoleTheme.Background);
            int width = Math.Max(10, ClientSize.Width - scrollBar.Width);
            int rowH = RowHeight; int offset = scrollBar.Value; int listHeight = Math.Max(1, ClientSize.Height - HintHeight);
            int gap = (int)(16 * dpiScale); int colW = (width - gap) / 2; int half = width / 2;
            int first = Math.Max(0, offset / Math.Max(1, rowH)); int last = Math.Min(TotalRows - 1, (offset + listHeight) / Math.Max(1, rowH) + 1);
            for (int row = first; row <= last; row++)
            {
                int y = row * rowH - offset + 4; if (y + rowH > listHeight + 2) break;
                for (int col = 0; col < 2; col++)
                {
                    int index = row * 2 + col; if (index >= entries.Count) continue;
                    Entry entry = entries[index];
                    int x = col == 0 ? 0 : half + gap / 2; int cellW = col == 0 ? half - gap / 2 : width - x;
                    Rectangle rowRect = new Rectangle(x, y, cellW, rowH);
                    if (index == selected) using (SolidBrush b = new SolidBrush(Color.FromArgb(255, 37, 52, 80))) { using (GraphicsPath p = ConsoleTheme.Rounded(rowRect, (int)(7 * dpiScale))) g.FillPath(b, p); }
                    else if (index == hover) using (SolidBrush b = new SolidBrush(Color.FromArgb(120, ConsoleTheme.PanelAlt))) { using (GraphicsPath p = ConsoleTheme.Rounded(rowRect, (int)(7 * dpiScale))) g.FillPath(b, p); }
                    bool activeCapture = index == selected && capturing;
                    string keyName = activeCapture ? "按按键…" : KeyCodeMap.NameFromCode(entry.Code);
                    Size keySize = TextRenderer.MeasureText(keyName, Font);
                    int capH = (int)(26 * dpiScale); int capW = Math.Max((int)(72 * dpiScale), keySize.Width + (int)(22 * dpiScale));
                    int capX = x + cellW - capW - (int)(8 * dpiScale); int capY = y + (rowH - capH) / 2;
                    int labelX = x + (int)(12 * dpiScale);
                    TextRenderer.DrawText(g, entry.Label, Font, new Rectangle(labelX, y, Math.Max(20, capX - labelX - (int)(6 * dpiScale)), rowH), index == selected ? Color.White : ConsoleTheme.Text, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                    Rectangle cap = new Rectangle(capX, capY, capW, capH);
                    using (GraphicsPath path = ConsoleTheme.Rounded(cap, (int)(6 * dpiScale)))
                    {
                        using (SolidBrush fill = new SolidBrush(activeCapture ? Color.FromArgb(100, ConsoleTheme.Warning) : (index == selected ? Color.FromArgb(255, 54, 76, 118) : ConsoleTheme.PanelAlt))) g.FillPath(fill, path);
                        using (Pen border = new Pen(activeCapture ? ConsoleTheme.Warning : (index == selected ? ConsoleTheme.Accent2 : ConsoleTheme.Border), 1F)) g.DrawPath(border, path);
                    }
                    TextRenderer.DrawText(g, keyName, Font, cap, activeCapture ? ConsoleTheme.Warning : (entry.Code < 0 ? ConsoleTheme.Muted : Color.White), TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
                }
            }
            using (Pen sep = new Pen(Color.FromArgb(150, ConsoleTheme.Border))) g.DrawLine(sep, 0, listHeight, width, listHeight);
            string hint = captureMessage.Length > 0 ? captureMessage : (capturing ? "请在键盘上按下一个按键…（Esc 取消，Backspace 清除绑定）" : "点击一行后直接按下键盘按键即可改键；按键冲突会提示；Esc 取消。");
            Color hintColor = captureMessage.Length > 0 ? ConsoleTheme.Warning : (capturing ? ConsoleTheme.Accent2 : ConsoleTheme.Muted);
            TextRenderer.DrawText(g, hint, ConsoleTheme.MonoSmall, new Rectangle((int)(12 * dpiScale), ClientSize.Height - HintHeight + 2, width - (int)(20 * dpiScale), HintHeight - 4), hintColor, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix);
        }

        private void EnsureVisible(int index)
        {
            int row = index / 2; int top = row * RowHeight; int height = Math.Max(1, ClientSize.Height - HintHeight);
            if (top < scrollBar.Value) scrollBar.Value = top; else if (top + RowHeight > scrollBar.Value + height) scrollBar.Value = top + RowHeight - height;
        }

        private static readonly Dictionary<string, string> TokenNames = new Dictionary<string, string>
        {
            {"C2","指挥"},{"CMENU","战役菜单"},{"CANCEL","取消"},{"ASSIGNMENT","指派"},{"CREATE","创建"},{"GROUP","组"},{"FULL","全力"},{"RETREAT","撤退"},{"PAN","视角"},{"DOWN","下"},{"LEFT","左"},{"RIGHT","右"},{"UP","上"},{"SEARCH","搜索"},{"AND","与"},{"DESTROY","摧毁"},{"SELECT","选择"},{"SHOW","显示"},{"REINFORCEMENTS","增援"},{"TOGGLE","切换"},{"AUTOPILOT","自动驾驶"},{"VIDEO","视频"},{"FEED","画面"},{"QUICK","快速"},{"ASSAULT","突击"},{"AVOID","规避"},{"CAPTURE","占领"},{"DEFEND","防守"},{"DESTROYER","驱逐舰"},{"ESCORT","护航"},{"DIRECT","直接"},{"ENGAGE","交战"},{"HARASS","袭扰"},{"IGNORE","忽略"},{"INTERCEPT","拦截"},{"LIGHT","轻型"},{"RALLY","集结"},{"CIVILIAN","民用"},{"TASK","任务"},{"FORCE","部队"},{"RESCIND","撤销"},{"STRIKE","打击"},{"TARGET","目标"},{"XFER","转移"},{"COMMAND","指令"},{"CORE","核心"},{"ABILITY","技能"},{"BAR","栏"},{"FAST","快速"},{"FORWARD","前进"},{"GENERAL","通用"},{"CODEX","图鉴"},{"EXPAND","展开"},{"TOOLTIP","提示"},{"PAUSE","暂停"},{"SCREENSHOT","截图"},{"UI","界面"},{"ZOOM","缩放"},{"IN","放大"},{"OUT","缩小"},{"GO","前往"},{"SLOW","慢速"},{"LOAD","读取"},{"SAVE","保存"},{"SHIP","舰船"},{"ACCELERATE","加速"},{"BACKWARDS","向后"},{"DECELERATE","减速"},{"FIRE","开火"},{"HOLD","保持"},{"PULL","召回"},{"BACK","返回"},{"FIGHTERS","战机"},{"SHIELDS","护盾"},{"WARROOM","作战室"},{"STRAFE","平移"},{"KEY","键"},{"NOTURN","不转向"},{"WEAPON","武器"},{"ARCS","射界"},{"XPAN","扩展"},{"MODE","模式"},{"TURN","转向"},{"USE","使用"},{"SYSTEM","系统"},{"VENT","排散"},{"FLUX","幅能"}
        };

        internal static string DisplayLabel(string actionId)
        {
            string label = FriendlyName(actionId);
            if (actionId != null && actionId.EndsWith("_1", StringComparison.Ordinal)) return label + "（键1）";
            if (actionId != null && actionId.EndsWith("_2", StringComparison.Ordinal)) return label + "（键2）";
            return label;
        }

        private static string FriendlyName(string actionId)
        {
            if (string.IsNullOrEmpty(actionId)) return "其他动作";
            string resolved = KeybindChineseNames.Resolve(actionId);
            if (!string.IsNullOrEmpty(resolved)) return resolved;
            string[] parts = actionId.Split('_'); List<string> output = new List<string>();
            foreach (string part in parts)
            {
                if (part.Length == 0) continue; string value;
                if (TokenNames.TryGetValue(part, out value)) output.Add(value);
                else if (part.Length > 0 && char.IsDigit(part[0])) output.Add(part);
                else output.Add("其他");
            }
            return output.Count == 0 ? "其他动作" : string.Join(" ", output.ToArray());
        }
    }
}