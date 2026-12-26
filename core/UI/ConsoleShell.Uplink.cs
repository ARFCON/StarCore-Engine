using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;
using GalaxyKernelShared;

namespace GalaxyKernelCore.UI
{
    internal sealed partial class ConsoleShell
    {
        private ConsoleUplinkWindow uplinkWindow;
        private ConsoleUplinkPanel uplinkPanel { get { return uplinkWindow == null ? null : uplinkWindow.Panel; } }
        private CableOverlay cableOverlay;
        private Timer uplinkTimer;
        private UiFrameClock frameClock;
        private string activePage = "dashboard";
        private bool cableDirty = true;
        private UiMotionPolicy motionPolicy;
        private bool? lastMotionReduced;
        private Timer pageAnimTimer;
        private Panel pageAnimTarget;
        private int pageAnimOffset;

        private void InitializeUplink()
        {
            uplinkTimer = new Timer(); uplinkTimer.Interval = 4000; uplinkTimer.Tick += delegate { RefreshUplinkReport(); };
            motionPolicy = new UiMotionPolicy(this); motionPolicy.Changed += delegate { ApplyMotionPreference(); };
            frameClock = new UiFrameClock(this, OnUiFrame);
            Shown += delegate
            {
                try
                {
                    if (noUplink) return;
                    uplinkWindow = new ConsoleUplinkWindow(this, GetUiScale());
                    uplinkWindow.GeometryChanged += delegate { cableDirty = true; };
                    uplinkPanel.LaunchButton.Click += delegate { LaunchAction(); };
                    uplinkPanel.AdminButton.Click += delegate { ElevatedLaunchAction(); };
                    uplinkPanel.BakeButton.Click += delegate { ShowBakeDialog(); };
                    uplinkPanel.MemoryButton.Click += delegate { ShowPage("advanced"); log.Info("已打开高级页：请在「内存分配」查看推荐并调整运行内存"); };
                    uplinkPanel.ModsButton.Click += delegate { ShowPage("mods"); };
                    uplinkPanel.CopyLogsButton.Click += delegate { CopyErrorLogs(); };
                    uplinkPanel.RefreshButton.Click += delegate { RefreshUplinkReport(); log.Info("功能状态已刷新"); };
                    uplinkWindow.Show();
                }
                catch (Exception error) { log.Warn("连接器窗口显示失败: " + error.Message); }
                StartCable(); motionPolicy.Start(); ApplyMotionPreference(); frameClock.Start(uiRefreshRate); AutoApplyCpuOnStartup(); try { LegacyMikoBatFixer.Apply(paths, delegate(string message) { log.Info(message); }); } catch { } try { VicCompatFixer.Apply(paths, delegate(string message) { log.Info(message); }); } catch (Exception vicError) { log.Warn("VIC 兼容修复检查失败: " + vicError.Message); } ApplySpriteCompatFixes(); RefreshUplinkReport(); uplinkTimer.Start(); CheckLastCrashOnStartup(); };
            Activated += delegate { if (cableOverlay != null) cableOverlay.SetActive(true); cableDirty = true; };
            Move += delegate { cableDirty = true; };
            Resize += delegate { cableDirty = true; };
        }

        private float GetUiScale()
        {
            try { using (Graphics g = CreateGraphics()) return Math.Max(0.75F, Math.Min(3F, g.DpiX / 96F)); } catch { return 1F; }
        }

        private void OnUiFrame()
        {
            if (IsDisposed || cableOverlay == null) return;
            bool reduced = motionPolicy != null && motionPolicy.ReducedMotion;
            bool focused = IsAppFocused();
            if (reduced || !focused)
            {
                if (cableDirty) { cableDirty = false; cableOverlay.SyncAndRender(); }
            }
            else
            {
                cableDirty = false; cableOverlay.AdvanceAndRender();
            }
        }

        private bool IsAppFocused()
        {
            Form active = Form.ActiveForm;
            return active == this || (uplinkWindow != null && active == uplinkWindow);
        }

        private void ApplyMotionPreference()
        {
            bool reduced = motionPolicy != null && motionPolicy.ReducedMotion;
            if (cableOverlay != null) cableOverlay.SetMotionEnabled(!reduced);
            if (reduced && pageAnimTimer != null) { pageAnimTimer.Stop(); RestorePageDock(); }
            if (lastMotionReduced == null) { lastMotionReduced = reduced; return; }
            if (lastMotionReduced.Value != reduced)
            {
                lastMotionReduced = reduced;
                if (reduced) log.Info("本屏幕检测到其它应用全屏/最大化：已暂停自动播放动效（程序刷新率与游戏帧率设置不变）");
                else log.Info("本屏幕已无全屏/最大化遮挡：恢复自动动效");
            }
        }

        private void ApplyUiRefreshRate()
        {
            if (refreshRateBox == null) return;
            int hz = UiSettings.Clamp((int)refreshRateBox.Value);
            uiRefreshRate = hz; UiSettings.SaveRefreshRate(hz);
            if (frameClock != null) frameClock.Start(uiRefreshRate);
            log.Info("程序刷新率上限已设为 " + hz + " Hz（仅本控制台，不改游戏帧率）");
        }

        private void StartCable()
        {
            if (cableOverlay != null) { cableOverlay.SetActive(true); cableOverlay.StartOverlay(); return; }
            try
            {
                cableOverlay = new CableOverlay(this, CableSourcePointScreen, CableTargetPointScreen, UplinkOccluderRect);
                cableOverlay.SetActive(true); cableOverlay.StartOverlay(); cableDirty = false;
            }
            catch (Exception error) { log.Warn("数据线渲染层初始化失败: " + error.Message); }
        }

        private Point CableSourcePointScreen()
        {
            ConsoleButton button;
            if (nav.TryGetValue(activePage, out button) && button.IsHandleCreated) return button.PointToScreen(new Point(button.Width, button.Height / 2));
            if (sidePanel != null && sidePanel.IsHandleCreated) return sidePanel.PointToScreen(new Point(sidePanel.Width, sidePanel.Height / 5));
            return PointToScreen(new Point(16, 120));
        }

        private Point CableTargetPointScreen()
        {
            if (uplinkWindow == null) return PointToScreen(new Point(260, 200));
            return uplinkWindow.PortScreenPoint();
        }

        private Rectangle UplinkOccluderRect()
        {
            if (uplinkWindow == null || uplinkWindow.IsDisposed || !uplinkWindow.Visible) return Rectangle.Empty;
            return uplinkWindow.Bounds;
        }

        private void ScheduleUplinkDump(string path)
        {
            Timer dumpTimer = new Timer(); dumpTimer.Interval = 800;
            dumpTimer.Tick += delegate
            {
                dumpTimer.Stop(); dumpTimer.Dispose();
                try { WriteUplinkDump(path); }
                finally { Close(); }
            };
            dumpTimer.Start();
        }

        private void WriteUplinkDump(string path)
        {
            Rectangle bounds = uplinkWindow != null ? uplinkWindow.Bounds : Rectangle.Empty;
            Point port = uplinkWindow != null ? uplinkWindow.PortScreenPoint() : Point.Empty;
            Point source = CableSourcePointScreen();
            bool portOutside = !bounds.IsEmpty && port.X <= bounds.Left - 16;
            bool covered = !bounds.IsEmpty && bounds.Contains(source);
            System.Collections.Generic.List<string> lines = new System.Collections.Generic.List<string>(new string[]
            {
                "UPLINK_WINDOW left=" + bounds.Left + " top=" + bounds.Top + " width=" + bounds.Width + " height=" + bounds.Height,
                "UPLINK_PORT x=" + port.X + " y=" + port.Y,
                "UPLINK_SOURCE x=" + source.X + " y=" + source.Y,
                "UPLINK_PORT_OUTSIDE=" + (portOutside ? "true" : "false"),
                "UPLINK_SOURCE_COVERED=" + (covered ? "true" : "false"),
                "UPLINK_CABLE_CLIPS_WINDOW=" + (cableOverlay != null && cableOverlay.ClipsOccluder ? "true" : "false"),
                "UPLINK_COLLAPSED=" + (uplinkWindow != null && uplinkWindow.Panel.Collapsed ? "true" : "false"),
                "UPLINK_LAYOUT_VALID=" + (uplinkWindow != null && uplinkWindow.Panel.LayoutValid ? "true" : "false"),
                "UPLINK_LAYOUT_DETAIL=" + (uplinkWindow != null ? uplinkWindow.Panel.LayoutDetail : "none")
            });
            try {
                RuntimeReport moduleReport = RuntimeReportService.Build(paths);
                lines.Add("UPLINK_MODULES=" + (moduleReport.Modules == null ? 0 : moduleReport.Modules.Count));
                lines.Add("UPLINK_COMPONENTS=" + (moduleReport.Components == null ? 0 : moduleReport.Components.Count));
                lines.Add("REPORT features=" + moduleReport.Features.Count + " components=" + moduleReport.Components.Count + " modules=" + moduleReport.Modules.Count + " todos=" + moduleReport.Todos.Count);
                foreach (FeatureStateItem ci in moduleReport.Components) lines.Add("COMPONENT " + ci.Name + " = " + ci.State);
                foreach (FeatureStateItem mi in moduleReport.Modules) lines.Add("MODULE " + mi.Name + " = " + mi.State);
            } catch { }
            File.WriteAllLines(path, lines.ToArray());
        }

        private void AnimatePageIn(Panel page)
        {
            if (page == null || content == null) return;
            StopPageAnimation();
            page.Dock = DockStyle.Fill;
            if (UiMotion.ReducedMotion) return;
            Rectangle target = new Rectangle(content.Padding.Left, content.Padding.Top, Math.Max(40, content.ClientSize.Width - content.Padding.Horizontal), Math.Max(40, content.ClientSize.Height - content.Padding.Vertical));
            page.Dock = DockStyle.None;
            pageAnimTarget = page; pageAnimOffset = 24;
            page.Bounds = new Rectangle(target.X + pageAnimOffset, target.Y, target.Width, target.Height);
            pageAnimTimer = new Timer(); pageAnimTimer.Interval = 15;
            pageAnimTimer.Tick += delegate
            {
                if (pageAnimTarget == null || pageAnimTarget.IsDisposed) { StopPageAnimation(); return; }
                pageAnimOffset = Math.Max(0, pageAnimOffset - 5);
                pageAnimTarget.Bounds = new Rectangle(target.X + pageAnimOffset, target.Y, target.Width, target.Height);
                if (pageAnimOffset <= 0) { pageAnimTarget.Dock = DockStyle.Fill; StopPageAnimation(); }
            };
            pageAnimTimer.Start();
        }

        private void StopPageAnimation()
        {
            if (pageAnimTimer != null) { pageAnimTimer.Stop(); pageAnimTimer.Dispose(); pageAnimTimer = null; }
            RestorePageDock();
        }

        private void RestorePageDock()
        {
            if (pageAnimTarget != null && !pageAnimTarget.IsDisposed) pageAnimTarget.Dock = DockStyle.Fill;
            pageAnimTarget = null;
        }

        private void RefreshUplinkReport()
        {
            if (uplinkPanel == null || IsDisposed) return;
            try { uplinkPanel.SetReport(RuntimeReportService.Build(paths)); cableDirty = true; }
            catch (Exception error) { log.Warn("读取功能状态失败: " + error.Message); }
        }

        private void CheckLastCrashOnStartup()
        {
            try
            {
                CrashCacheInfo crash = CrashCache.Read();
                if (crash == null || !CrashCache.NeedsNotice()) return;
                RuntimeReport report = RuntimeReportService.Build(paths);
                log.Warn("读取到上次游戏闪退缓存: " + report.LastCrashSummary + "；" + report.LastCrashAvailability);
                string message = "检测到上次游戏闪退记录（已自动读取缓存并检查当前可用性）：\n\n" + report.LastCrashSummary + "\n" + report.LastCrashAvailability + "\n\n建议复制错误日志发给开发者排查；日志只包含路径、配置与错误尾部。";
                bool copy = ConsoleDialog.Confirm(this, "检测到上次游戏闪退", message, "复制日志给开发者", "关闭", DialogTone.Warning);
                if (copy) CopyErrorLogs();
                CrashCache.Acknowledge();
            }
            catch (Exception error) { log.Warn("读取上次闪退缓存失败: " + error.Message); }
        }

        private void CopyErrorLogs()
        {
            try
            {
                string text = RuntimeReportService.CopyLogs(paths, log);
                Clipboard.SetText(text);
                log.Info("已复制错误日志到剪贴板（" + text.Length + " 字符）");
                uplinkPanel.SetNotice("已复制错误日志（" + text.Length + " 字符）");
            }
            catch (Exception error) { log.Error("复制错误日志失败: " + error.Message); if (uplinkPanel != null) uplinkPanel.SetNotice("复制失败: " + error.Message); }
        }

        private void DumpUiTree(string path)
        {
            try
            {
                System.Text.StringBuilder text = new System.Text.StringBuilder();
                text.AppendLine("FORM " + ClientSize.Width + "x" + ClientSize.Height + " dpi=" + (IsHandleCreated ? CreateGraphics().DpiX : 0) + " autoscaleDim=" + AutoScaleDimensions.Width + " current=" + CurrentAutoScaleDimensions.Width + " mode=" + AutoScaleMode);
                DumpControl(text, uplinkWindow, 0);
                DumpControl(text, pagePnl(activePage), 0);
                try
                {
                    RuntimeReport rep = RuntimeReportService.Build(paths);
                    text.AppendLine("REPORT features=" + rep.Features.Count + " components=" + rep.Components.Count + " modules=" + rep.Modules.Count + " todos=" + rep.Todos.Count);
                    text.AppendLine("MEM " + rep.MemorySummary);
                    text.AppendLine("LASTCRASH " + rep.LastCrashSummary + " | " + rep.LastCrashAvailability);
                    text.AppendLine("SYS " + rep.SystemSummary);
                    foreach (FeatureStateItem fi in rep.Features) text.AppendLine("FEATURE " + fi.Name + " = " + fi.State);
                    foreach (FeatureStateItem ci in rep.Components) text.AppendLine("COMPONENT " + ci.Name + " = " + ci.State);
                    foreach (FeatureStateItem mi in rep.Modules) text.AppendLine("MODULE " + mi.Name + " = " + mi.State);
                    foreach (string todo in rep.Todos) text.AppendLine("TODO " + todo);
                }
                catch (Exception ex) { text.AppendLine("REPORT_ERR " + ex.Message); }
                try
                {
                    string savedJava = GameConfig.ReadJavaPath(paths);
                    JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, string.IsNullOrEmpty(savedJava) ? null : savedJava, false);
                    text.AppendLine("JAVA_CURRENT ok=" + java.Ok + " major=" + java.Major + " source=" + java.Source + " exe=" + java.Exe);
                    if (dumpJavaList)
                    {
                        List<JavaInstallation> detected = JavaDiscovery.Discover(paths.GameRoot, paths.PackageRoot, savedJava);
                        text.AppendLine("JAVA_DETECTED count=" + detected.Count);
                        foreach (JavaInstallation item in detected) text.AppendLine("JAVA_CANDIDATE major=" + item.Major + " vendor=" + item.Vendor + " exe=" + item.Exe + " source=" + item.Source);
                    }
                }
                catch (Exception ex) { text.AppendLine("JAVA_ERR " + ex.Message); }
                File.WriteAllText(path, text.ToString());
            }
            catch { }
        }

        private Panel pagePnl(string key) { Panel p; return pages.TryGetValue(key, out p) ? p : null; }

        private void DumpControl(System.Text.StringBuilder text, Control control, int depth)
        {
            if (control == null || depth > 5) return;
            text.AppendLine(new string(' ', depth * 2) + control.GetType().Name + " bounds=" + control.Bounds + " font=" + (control.Font == null ? "null" : control.Font.Name + "/" + control.Font.SizeInPoints.ToString("F1")) + " text=" + (control.Text ?? string.Empty).Replace("\r", " ").Replace("\n", " "));
            foreach (Control child in control.Controls) DumpControl(text, child, depth + 1);
        }

        private void ShutdownUplink()
        {
            if (uplinkTimer != null) { uplinkTimer.Stop(); uplinkTimer.Dispose(); uplinkTimer = null; }
            if (frameClock != null) { frameClock.Dispose(); frameClock = null; }
            if (pageAnimTimer != null) { pageAnimTimer.Stop(); pageAnimTimer.Dispose(); pageAnimTimer = null; }
            if (motionPolicy != null) { motionPolicy.Dispose(); motionPolicy = null; }
            if (cableOverlay != null) { try { cableOverlay.StopOverlay(); cableOverlay.Dispose(); } catch { } cableOverlay = null; }
            if (uplinkWindow != null && !uplinkWindow.IsDisposed) { try { uplinkWindow.SaveState(); uplinkWindow.Close(); } catch { } uplinkWindow = null; }
        }
    }
}
