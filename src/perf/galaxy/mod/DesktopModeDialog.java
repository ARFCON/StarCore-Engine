/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.mod;

import java.awt.Color;
import java.awt.Frame;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import perf.galaxy.render.BattleRenderGuidance;
import perf.galaxy.render.RenderBackendState;

/** External always-on-top render mode chooser (replaces the in-game Vulkan menu). */
final class DesktopModeDialog {
    private static final Color BACKGROUND = new Color(18, 24, 32);
    private static final String OPTION_VULKAN = "Vulkan B（推荐）";
    private static final String OPTION_A = "方式 A · GL 合批";
    private static final String OPTION_VANILLA = "原版 OpenGL";
    private static final String OPTION_CLOSE = "沿用已选并关闭";
    private static volatile boolean showing;

    private DesktopModeDialog() { }

    static boolean isShowing() { return showing; }

    static synchronized boolean show(final BattleModePromptPlugin plugin, final String selected,
                                     final BattleRenderGuidance.Status status) {
        if (showing) return false;
        showing = true;
        try {
            SwingUtilities.invokeLater(new Runnable() {
                @Override public void run() { showNow(plugin, selected, status); }
            });
        } catch (Throwable failure) {
            showing = false;
            BattleModePromptPlugin.log("desktop mode dialog schedule failed: " + failure);
            return false;
        }
        return true;
    }

    private static void showNow(final BattleModePromptPlugin plugin, final String selected,
                                final BattleRenderGuidance.Status status) {
        try {
            JPanel panel = buildPanel(selected, status);
            Object[] options = new Object[] { OPTION_VULKAN, OPTION_A, OPTION_VANILLA, OPTION_CLOSE };
            JOptionPane pane = new JOptionPane(panel, JOptionPane.PLAIN_MESSAGE,
                    JOptionPane.DEFAULT_OPTION, null, options, options[0]);
            JDialog dialog = pane.createDialog((Frame) null, BattleRenderGuidance.TITLE);
            dialog.setAlwaysOnTop(true);
            dialog.setModal(true);
            dialog.setVisible(true);
            Object value = pane.getValue();
            BattleModePromptPlugin.log("desktop mode dialog choice=" + value);
            String mode = modeFor(value);
            if (mode != null) plugin.queueModeSelection(mode);
        } catch (Throwable failure) {
            BattleModePromptPlugin.log("desktop mode dialog failed: " + failure);
        } finally {
            showing = false;
        }
    }

    private static JPanel buildPanel(final String selected, final BattleRenderGuidance.Status status) {
        StringBuilder html = new StringBuilder(1024);
        html.append("<html><body style='width:620px;font-family:Microsoft YaHei UI;color:#d6e4f0'>");
        html.append("<span style='font-size:20px;font-weight:bold;color:#ffc440'>")
                .append(esc(BattleRenderGuidance.RECOMMENDATION)).append("</span><br><br>");
        html.append(esc(BattleRenderGuidance.VULKAN_SUBTITLE)).append("<br><br>");
        html.append("<b>当前选择：</b>").append(esc(BattleRenderGuidance.modeLabel(selected)))
                .append("　<b>状态：</b>").append(esc(status.headline)).append("<br>");
        html.append(esc(status.detail)).append("<br><br>");
        html.append("<b>").append(esc(BattleRenderGuidance.VULKAN_STEPS)).append("</b><br><br>");
        html.append(esc(BattleRenderGuidance.VULKAN_NOTE)).append("<br>");
        html.append(esc(BattleRenderGuidance.TEMP_SAVE_NOTE)).append("<br>");
        html.append(esc(BattleRenderGuidance.ENCOUNTER_TIMING_NOTE));
        html.append("</body></html>");
        JLabel label = new JLabel(html.toString());
        label.setFont(new Font("Microsoft YaHei UI", Font.PLAIN, 14));
        label.setForeground(BattleRenderGuidance.TEXT_COLOR);
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(BACKGROUND);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));
        panel.add(label);
        return panel;
    }

    private static String modeFor(final Object value) {
        if (OPTION_VULKAN.equals(value)) return RenderBackendState.MODE_VULKAN;
        if (OPTION_A.equals(value)) return RenderBackendState.MODE_A;
        if (OPTION_VANILLA.equals(value)) return RenderBackendState.MODE_VANILLA;
        return null;
    }

    private static String esc(final String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
