/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.fs.starfarer.api.Global
 *  com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin
 *  com.fs.starfarer.api.campaign.CustomUIPanelPlugin
 *  com.fs.starfarer.api.campaign.CustomVisualDialogDelegate
 *  com.fs.starfarer.api.campaign.CustomVisualDialogDelegate$DialogCallbacks
 *  com.fs.starfarer.api.campaign.InteractionDialogAPI
 *  com.fs.starfarer.api.campaign.InteractionDialogPlugin
 *  com.fs.starfarer.api.campaign.rules.MemoryAPI
 *  com.fs.starfarer.api.combat.EngagementResultAPI
 *  com.fs.starfarer.api.input.InputEventAPI
 *  com.fs.starfarer.api.ui.Alignment
 *  com.fs.starfarer.api.ui.ButtonAPI
 *  com.fs.starfarer.api.ui.ButtonAPI$UICheckboxSize
 *  com.fs.starfarer.api.ui.CustomPanelAPI
 *  com.fs.starfarer.api.ui.CutStyle
 *  com.fs.starfarer.api.ui.PositionAPI
 *  com.fs.starfarer.api.ui.TooltipMakerAPI
 *  com.fs.starfarer.api.ui.UIComponentAPI
 *  com.fs.starfarer.api.util.Misc
 */
package io.combatturbo.mod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CustomVisualDialogDelegate;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import io.combatturbo.mod.TurboStateBridge;
import java.awt.Color;
import java.util.List;
import java.util.Map;

final class TurboControlDialogPlugin
implements InteractionDialogPlugin {
    private static final String BTN_TOGGLE_AI = "TOGGLE_AI_LIVE";
    private static final String BTN_SAVE = "SAVE";
    private static final String BTN_RESET = "RESET";
    private static final String BTN_DUMP = "DUMP";
    private static final String BTN_CLOSE = "CLOSE";
    private static volatile boolean open = false;

    TurboControlDialogPlugin() {
    }

    static boolean isOpen() {
        return open;
    }

    public void init(InteractionDialogAPI interactionDialogAPI) {
        open = true;
        float f = Math.min(760.0f, Math.max(560.0f, Global.getSettings().getScreenWidth() * 0.78f));
        float f2 = Math.min(620.0f, Math.max(480.0f, Global.getSettings().getScreenHeight() * 0.8f));
        interactionDialogAPI.showCustomVisualDialog(f, f2, (CustomVisualDialogDelegate)new PanelDelegate(interactionDialogAPI, f, f2));
    }

    public void optionSelected(String string, Object object) {
    }

    public void optionMousedOver(String string, Object object) {
    }

    public void advance(float f) {
    }

    public void backFromEngagement(EngagementResultAPI engagementResultAPI) {
    }

    public Object getContext() {
        return null;
    }

    public Map<String, MemoryAPI> getMemoryMap() {
        return null;
    }

    private static final class PanelDelegate
    implements CustomVisualDialogDelegate {
        private final InteractionDialogAPI dialog;
        private final float width;
        private final float height;
        private final boolean cjk;
        private final PanelPlugin plugin;
        private CustomPanelAPI root;
        private CustomVisualDialogDelegate.DialogCallbacks callbacks;
        private TooltipMakerAPI scrollEl;
        private TooltipMakerAPI headerEl;
        private TooltipMakerAPI footerEl;
        private ButtonAPI chkMaster;
        private ButtonAPI chkAi;
        private ButtonAPI chkCombat;
        private ButtonAPI chkCampaign;
        private ButtonAPI chkDiag;
        private TurboStateBridge.UserPrefs draftPrefs;
        private String feedbackMsg = "";
        private Color feedbackColor = Misc.getHighlightColor();

        PanelDelegate(InteractionDialogAPI interactionDialogAPI, float f, float f2) {
            this.dialog = interactionDialogAPI;
            this.width = f;
            this.height = f2;
            this.cjk = TurboStateBridge.isCjk();
            this.plugin = new PanelPlugin(this);
        }

        public void init(CustomPanelAPI customPanelAPI, CustomVisualDialogDelegate.DialogCallbacks dialogCallbacks) {
            this.root = customPanelAPI;
            this.callbacks = dialogCallbacks;
            this.draftPrefs = TurboStateBridge.loadUserPrefs();
            this.rebuild();
        }

        public CustomUIPanelPlugin getCustomPanelPlugin() {
            return this.plugin;
        }

        public float getNoiseAlpha() {
            return 0.35f;
        }

        public void advance(float f) {
        }

        public void reportDismissed(int n) {
            open = false;
            try {
                this.dialog.dismiss();
            }
            catch (RuntimeException runtimeException) {
                // empty catch block
            }
        }

        private void captureCheckboxes() {
            if (this.chkMaster == null) {
                return;
            }
            this.draftPrefs = new TurboStateBridge.UserPrefs(this.chkMaster.isChecked(), this.chkAi.isChecked(), this.chkCombat.isChecked(), this.chkCampaign.isChecked(), this.chkDiag.isChecked());
        }

        private void rebuild() {
            Object object;
            Object object2;
            Object object3;
            Object object4;
            String string;
            if (this.root == null) {
                return;
            }
            if (this.headerEl != null) {
                this.root.removeComponent((UIComponentAPI)this.headerEl);
            }
            if (this.scrollEl != null) {
                this.root.removeComponent((UIComponentAPI)this.scrollEl);
            }
            if (this.footerEl != null) {
                this.root.removeComponent((UIComponentAPI)this.footerEl);
            }
            TurboStateBridge.Status status = TurboStateBridge.readStatus();
            Color color = Misc.getBasePlayerColor();
            Color color2 = Misc.getDarkPlayerColor();
            Color color3 = Misc.getGrayColor();
            Color color4 = Misc.getPositiveHighlightColor();
            Color color5 = Misc.getNegativeHighlightColor();
            Color color6 = Misc.getHighlightColor();
            float f = this.width - 20.0f;
            this.headerEl = this.root.createUIElement(f, 38.0f, false);
            String string2 = this.cjk ? "\u591a\u6838\u65e0\u635f\u6027\u80fd\u4f18\u5316 \u00b7 \u63a7\u5236\u9762\u677f  [Ctrl+Shift+F7]" : "Starsector Multicore Optimizer  [Ctrl+Shift+F7]";
            this.headerEl.addSectionHeading(string2, color, color2, Alignment.MID, 4.0f);
            this.root.addUIElement(this.headerEl).inTL(10.0f, 8.0f);
            float f2 = this.height - 122.0f;
            this.scrollEl = this.root.createUIElement(f, f2, true);
            String string3 = this.cjk ? "\u8fd0\u884c\u72b6\u6001\uff08\u53ea\u8bfb\uff09" : "Runtime Status (Read-Only)";
            this.scrollEl.addSectionHeading(string3, color, color2, Alignment.LMID, 2.0f);
            if (status.active) {
                string = status.version.isEmpty() ? "" : " v" + status.version;
                this.scrollEl.addPara(this.cjk ? "Agent \u72b6\u6001\uff1a\u5df2\u6302\u8f7d\u6fc0\u6d3b" + string : "Agent Status: ACTIVE" + string, 4.0f, color4, new String[]{status.version.isEmpty() ? "ACTIVE" : "v" + status.version});
            } else {
                string = status.inactiveReason == null ? "unknown" : status.inactiveReason;
                this.scrollEl.addPara(this.cjk ? "\u5f15\u64ce\u4f18\u5316\u6a21\u5757\uff1a\u672a\u542f\u7528\uff08" + string + "\uff09\u3002\u8bf7\u53cc\u51fb\u6a21\u7ec4\u76ee\u5f55\u4e2d\u7684 install.bat \u4e00\u952e\u542f\u7528\u540e\u91cd\u542f\u6e38\u620f\u3002" : "Agent Status: INACTIVE (" + string + "). Double-click install.bat in the mod folder and restart.", 4.0f, color5, new String[]{this.cjk ? "\u672a\u6302\u8f7d" : "INACTIVE"});
            }
            String string4 = string = this.cjk ? String.format("\u8865\u4e01\u7edf\u8ba1\uff1a\u5df2\u751f\u6548 %d / \u5df2\u5173\u95ed %d / \u8df3\u8fc7 %d / \u5931\u8d25 %d", status.applied, status.disabled, status.skipped, status.failed) : String.format("Patches: Applied %d / Disabled %d / Skipped %d / Failed %d", status.applied, status.disabled, status.skipped, status.failed);
            Color color7 = status.skipped > 0 || status.failed > 0 ? color5 : (status.active ? color4 : color3);
            this.scrollEl.addPara(string, color7, 3.0f);
            if (status.active && status.cflhStrictDotted) {
                object4 = System.getProperty("java.version", "");
                object3 = this.cjk ? "Java \u7248\u672c\u4fdd\u62a4\uff1a\u5f53\u524d JVM\uff08" + (String)(((String)object4).isEmpty() ? "\u4e25\u683c\u6821\u9a8c\u6a21\u5f0f" : "Java " + (String)object4) + "\uff09\u5bf9 -javaagent \u5f3a\u5236\u6821\u9a8c\u539f\u7248\u6df7\u6dc6\u5b57\u6bb5\u540d\uff0c\u5df2\u81ea\u52a8\u8df3\u8fc7\u542b\u70b9\u53f7\u7684\u6838\u5fc3\u7c7b\u4ee5\u9632\u6b62\u5d29\u6e83\u3002\u5982\u9700\u542f\u7528\u5168\u90e8 31 \u9879\u4f18\u5316\uff08\u542b 6 \u6838 AI \u5e76\u884c\uff09\uff0c\u8bf7\u4f7f\u7528 Java 17 / 21 / 23 / 24\u3002" : "Java Guard: This JVM (" + (String)(((String)object4).isEmpty() ? "strict CFLH mode" : "Java " + (String)object4) + ") strictly enforces field/method name verification for -javaagent; dotted obfuscated core classes were skipped safely to prevent crashes. Use Java 17 / 21 / 23 / 24 for all 31 patches.";
                this.scrollEl.addPara((String)object3, color5, 3.0f);
            }
            if (!status.active || !status.aiRequested) {
                object4 = this.cjk ? "\u591a\u6838 AI \u8c03\u5ea6\u5668\uff1a\u672a\u542f\u7528\uff08\u5355\u7ebf\u7a0b\u539f\u7248\u8def\u5f84\uff09" : "Multi-core AI Scheduler: Disabled (owner thread only)";
                object3 = color3;
            } else if (status.aiTrippedCount > 0) {
                object2 = status.aiLastTrip.isEmpty() ? "" : " - " + status.aiLastTrip;
                object4 = this.cjk ? "\u591a\u6838 AI \u8c03\u5ea6\u5668\uff1a\u5df2\u7194\u65ad " + status.aiTrippedCount + " \u6b21\uff08\u5df2\u81ea\u52a8\u56de\u9000\u4e3b\u7ebf\u7a0b\uff09" + (String)object2 : "Multi-core AI Scheduler: Tripped " + status.aiTrippedCount + " time(s) (safe fallback)" + (String)object2;
                object3 = color5;
            } else if (status.aiPaused) {
                object4 = this.cjk ? "\u591a\u6838 AI \u8c03\u5ea6\u5668\uff1a\u5b9e\u65f6\u6682\u505c\u4e2d\uff08\u914d\u7f6e\u7ebf\u7a0b\u6570 " + status.aiWorkers + "\uff09" : "Multi-core AI Scheduler: LIVE PAUSED (" + status.aiWorkers + " configured workers)";
                object3 = color6;
            } else {
                object4 = this.cjk ? "\u591a\u6838 AI \u8c03\u5ea6\u5668\uff1a\u8fd0\u884c\u4e2d\uff08" + status.aiWorkers + " \u5de5\u4f5c\u7ebf\u7a0b\uff0c\u96f6\u7194\u65ad\uff09" : "Multi-core AI Scheduler: Running (" + status.aiWorkers + " worker threads, 0 trips)";
                object3 = color4;
            }
            this.scrollEl.addPara((String)object4, (Color)object3, 3.0f);
            object2 = this.cjk ? "\u914d\u7f6e\u6765\u6e90\uff1a" + (String)(status.userConfigLoaded ? "\u5df2\u52a0\u8f7d\u7528\u6237\u8986\u76d6 " + status.userConfigPath : "\u6a21\u7ec4\u5185\u7f6e\u9ed8\u8ba4\u914d\u7f6e") : "Config Source: " + (String)(status.userConfigLoaded ? "User override loaded (" + status.userConfigPath + ")" : "Built-in mod defaults");
            this.scrollEl.addPara((String)object2, color3, 3.0f);
            if (!status.configWarning.isEmpty()) {
                this.scrollEl.addPara((this.cjk ? "\u914d\u7f6e\u8b66\u544a\uff1a" : "Config Warning: ") + status.configWarning, color5, 3.0f);
            }
            if (status.active && status.aiRequested) {
                String string5 = status.aiPaused ? (this.cjk ? "\u7acb\u5373\u6062\u590d\u591a\u6838 AI \u5e76\u884c\uff08\u514d\u91cd\u542f\uff09" : "Resume Multi-core AI Now (No Restart)") : (this.cjk ? "\u7acb\u5373\u6682\u505c\u591a\u6838 AI \u5e76\u884c\uff08\u514d\u91cd\u542f\uff09" : "Pause Multi-core AI Now (No Restart)");
                ButtonAPI toggleButton = this.scrollEl.addButton(string5, (Object)TurboControlDialogPlugin.BTN_TOGGLE_AI, color, color2, Alignment.MID, CutStyle.ALL, 300.0f, 24.0f, 6.0f);
                toggleButton.setEnabled(true);
            }
            this.scrollEl.addSpacer(8.0f);
            this.scrollEl.addSectionHeading(this.cjk ? "\u914d\u7f6e\u5206\u7ec4\u5f00\u5173\uff08\u4fdd\u5b58\u540e\u9700\u91cd\u542f\u6e38\u620f\u751f\u6548\uff09" : "Feature Groups (Restart Required After Save)", color, color2, Alignment.LMID, 4.0f);
            float f3 = f - 28.0f;
            this.chkMaster = this.addOption(this.scrollEl, f3, this.draftPrefs.masterEnabled, "OPT_MASTER", this.cjk ? "\u542f\u7528\u6027\u80fd\u4f18\u5316\u603b\u5f00\u5173" : "Enable Optimizer (Master Switch)", this.cjk ? "\u5173\u95ed\u540e\u4e0b\u6b21\u542f\u52a8\u4fdd\u7559\u5168\u90e8\u539f\u7248\u4ee3\u7801\uff0c\u4e0d\u6267\u884c\u4efb\u4f55\u5b57\u8282\u7801\u8865\u4e01\u3002" : "Turns off all bytecode patches on next launch while keeping the mod loaded.");
            this.chkAi = this.addOption(this.scrollEl, f3, this.draftPrefs.aiParallelEnabled, "OPT_AI", this.cjk ? "\u591a\u6838\u539f\u7248\u6218\u6597 AI \u5e76\u884c\u8c03\u5ea6\uff08\u542b\u5168\u90e8 12 \u9879\u5e76\u53d1\u4fdd\u62a4\uff09" : "Multi-core Vanilla Combat AI (+ 12 concurrency guards)", this.cjk ? "\u4e0d\u524a\u51cf AI \u601d\u8003\u9891\u7387\u3001\u4e0d\u6539\u53d8\u519b\u5b98\u6027\u683c\uff1b\u82e5\u4e0e AI Tweaks \u6df7\u88c5\u5efa\u8bae\u5f00\u542f\u4ec5\u73a9\u5bb6\u8f85\u52a9\u3002" : "Zero AI throttling and full officer personality fidelity; coexists safely with mods.");
            this.chkCombat = this.addOption(this.scrollEl, f3, this.draftPrefs.combatCoreEnabled, "OPT_COMBAT", this.cjk ? "\u6218\u6597\u6838\u5fc3\u65e0\u635f\u4f18\u5316\u7ec4\uff0815 \u9879\u9ed8\u8ba4\u8865\u4e01\uff09" : "Core Combat Optimizations (15 default-on patches)", this.cjk ? "\u6db5\u76d6\u78b0\u649e\u7f51\u683c\u3001\u6218\u4e89\u8ff7\u96fe\u7f13\u5b58\u3001\u76d1\u542c\u7b5b\u9009\u3001\u653b\u51fb\u8def\u5f84\u3001\u6e32\u67d3\u6d4b\u8ddd\u4e0e\u53bb\u88c5\u7bb1\u7b49\u3002" : "Includes collision grid, FoW cache, listener filter, attack AI fastpath, and boxing fixes.");
            this.chkCampaign = this.addOption(this.scrollEl, f3, this.draftPrefs.campaignCoreEnabled, "OPT_CAMPAIGN", this.cjk ? "\u5927\u5730\u56fe\u6838\u5fc3\u5206\u914d\u4f18\u5316\u7ec4\uff083 \u9879\u9ed8\u8ba4\u8865\u4e01\uff09" : "Core Campaign Allocation Optimizations (3 default-on patches)", this.cjk ? "\u51cf\u5c11\u5e02\u573a\u3001\u5b9e\u4f53\u811a\u672c\u7a7a\u96c6\u5408\u4e0e\u5185\u5b58\u89c4\u5219\u904d\u5386\u7684\u65e0\u7528\u5bf9\u8c61\u5206\u914d\u4e0e GC \u6296\u52a8\u3002" : "Eliminates wasted allocations in markets, empty entity scripts, and memory lookups.");
            this.chkDiag = this.addOption(this.scrollEl, f3, this.draftPrefs.diagnosticsEnabled, "OPT_DIAG", this.cjk ? "Mod \u6027\u80fd\u5256\u6790\u5668\uff08\u4ec5 0.98a-RC8\uff0c\u9ed8\u8ba4\u5173\u95ed\uff09" : "Mod Profiler (0.98a-RC8 only, default OFF)", this.cjk ? "\u542f\u7528 Mod \u8017\u65f6\u5256\u6790\u5668\uff1b0.98.5a \u4f1a\u5b89\u5168\u8df3\u8fc7\uff0c\u4ec5 0.98a-RC8 \u751f\u6548\u3002" : "Enables the Mod profiler; safely skipped on 0.98.5a, active on 0.98a-RC8 only.");
            this.root.addUIElement(this.scrollEl).inTL(10.0f, 44.0f);
            this.footerEl = this.root.createUIElement(f, 68.0f, false);
            if (!this.feedbackMsg.isEmpty()) {
                this.footerEl.addPara(this.feedbackMsg, this.feedbackColor, 2.0f);
            } else {
                object = this.cjk ? "\u63d0\u793a\uff1a\u5927\u5730\u56fe\u6309 Ctrl+Shift+F7 \u5f00\u5173\u6b64\u9762\u677f\uff0c\u6309 ESC \u5173\u95ed\uff1b\u7528\u6237\u914d\u7f6e\u4fdd\u5b58\u5728 saves/common\uff0c\u8986\u76d6\u66f4\u65b0 Mod \u4e0d\u4e22\u5931\u3002" : "Tip: Press Ctrl+Shift+F7 on the campaign map to toggle this panel, or ESC to close. Settings persist in saves/common.";
                this.footerEl.addPara((String)object, color3, 2.0f);
            }
            float f4 = 26.0f;
            float f5 = 10.0f;
            ButtonAPI buttonAPI = this.footerEl.addButton(this.cjk ? "\u4fdd\u5b58\u8bbe\u7f6e" : "Save Settings", (Object)TurboControlDialogPlugin.BTN_SAVE, color, color2, Alignment.MID, CutStyle.ALL, 130.0f, f4, 8.0f);
            ButtonAPI buttonAPI2 = this.footerEl.addButton(this.cjk ? "\u6062\u590d\u9ed8\u8ba4" : "Reset Defaults", (Object)TurboControlDialogPlugin.BTN_RESET, color, color2, Alignment.MID, CutStyle.ALL, 130.0f, f4, 0.0f);
            ButtonAPI buttonAPI3 = this.footerEl.addButton(this.cjk ? "\u5199\u5165\u8bca\u65ad\u65e5\u5fd7" : "Dump Diagnostics", (Object)TurboControlDialogPlugin.BTN_DUMP, color, color2, Alignment.MID, CutStyle.ALL, 145.0f, f4, 0.0f);
            ButtonAPI buttonAPI4 = this.footerEl.addButton(this.cjk ? "\u5173\u95ed (ESC)" : "Close (ESC)", (Object)TurboControlDialogPlugin.BTN_CLOSE, color, color2, Alignment.MID, CutStyle.ALL, 115.0f, f4, 0.0f);
            buttonAPI4.setShortcut(1, false);
            PositionAPI positionAPI = buttonAPI.getPosition();
            positionAPI.setYAlignOffset(0.0f);
            buttonAPI2.getPosition().rightOfMid((UIComponentAPI)buttonAPI, f5);
            buttonAPI3.getPosition().rightOfMid((UIComponentAPI)buttonAPI2, f5);
            buttonAPI4.getPosition().rightOfMid((UIComponentAPI)buttonAPI3, f5);
            this.root.addUIElement(this.footerEl).inBL(10.0f, 8.0f);
        }

        private ButtonAPI addOption(TooltipMakerAPI tooltipMakerAPI, float f, boolean bl, String string, String string2, String string3) {
            ButtonAPI buttonAPI = tooltipMakerAPI.addCheckbox(f, 22.0f, string2, (Object)string, ButtonAPI.UICheckboxSize.SMALL, 6.0f);
            buttonAPI.setChecked(bl);
            tooltipMakerAPI.addPara("    " + string3, Misc.getGrayColor(), 1.0f);
            return buttonAPI;
        }

        void handleButton(Object object) {
            if (!(object instanceof String)) {
                return;
            }
            String string = (String)object;
            switch (string) {
                case "TOGGLE_AI_LIVE": {
                    this.captureCheckboxes();
                    TurboStateBridge.Status status = TurboStateBridge.readStatus();
                    boolean bl = !status.aiPaused;
                    TurboStateBridge.setAiLivePaused(bl);
                    this.feedbackMsg = this.cjk ? (bl ? "\u5df2\u5b9e\u65f6\u6682\u505c\u591a\u6838 AI \u5e76\u884c\uff08\u5f53\u524d\u6218\u6597\u7acb\u5373\u56de\u9000\u4e3b\u7ebf\u7a0b\uff09\u3002" : "\u5df2\u5b9e\u65f6\u6062\u590d\u591a\u6838 AI \u5e76\u884c\u3002") : (bl ? "Multi-core AI live paused (running on owner thread)." : "Multi-core AI live resumed.");
                    this.feedbackColor = Misc.getHighlightColor();
                    this.rebuild();
                    break;
                }
                case "SAVE": {
                    this.captureCheckboxes();
                    boolean bl = TurboStateBridge.saveUserPrefs(this.draftPrefs);
                    if (bl) {
                        this.feedbackMsg = this.cjk ? "\u5df2\u4fdd\u5b58\u81f3 saves/common/combat_turbo_user.properties.data\uff0c\u91cd\u542f\u6e38\u620f\u540e\u751f\u6548\u3002" : "Saved to saves/common/combat_turbo_user.properties.data. Restart Starsector to apply.";
                        this.feedbackColor = Misc.getPositiveHighlightColor();
                    } else {
                        this.feedbackMsg = this.cjk ? "\u4fdd\u5b58\u5931\u8d25\uff1a\u65e0\u6cd5\u5199\u5165 saves/common\uff0c\u8bf7\u67e5\u770b starsector.log\u3002" : "Save failed: could not write saves/common. Check starsector.log.";
                        this.feedbackColor = Misc.getNegativeHighlightColor();
                    }
                    this.rebuild();
                    break;
                }
                case "RESET": {
                    this.draftPrefs = TurboStateBridge.resetUserPrefs();
                    this.feedbackMsg = this.cjk ? "\u5df2\u6e05\u9664\u7528\u6237\u8986\u76d6\u5e76\u6062\u590d\u9ed8\u8ba4\u914d\u7f6e\uff0c\u91cd\u542f\u6e38\u620f\u540e\u751f\u6548\u3002" : "User override cleared; defaults restored. Restart Starsector to apply.";
                    this.feedbackColor = Misc.getHighlightColor();
                    this.rebuild();
                    break;
                }
                case "DUMP": {
                    this.captureCheckboxes();
                    TurboStateBridge.dumpDiagnostics();
                    this.feedbackMsg = this.cjk ? "\u8bca\u65ad\u5feb\u7167\u5df2\u5199\u5165 combat-turbo.log \u4e0e starsector.log\u3002" : "Diagnostic snapshot written to combat-turbo.log and starsector.log.";
                    this.feedbackColor = Misc.getPositiveHighlightColor();
                    this.rebuild();
                    break;
                }
                case "CLOSE": {
                    if (this.callbacks == null) break;
                    this.callbacks.dismissDialog();
                    break;
                }
            }
        }

        void dismiss() {
            if (this.callbacks != null) {
                this.callbacks.dismissDialog();
            }
        }
    }

    private static final class PanelPlugin
    extends BaseCustomUIPanelPlugin {
        private final PanelDelegate delegate;

        PanelPlugin(PanelDelegate panelDelegate) {
            this.delegate = panelDelegate;
        }

        public void buttonPressed(Object object) {
            this.delegate.handleButton(object);
        }

        public void processInput(List<InputEventAPI> list) {
            if (list == null) {
                return;
            }
            for (InputEventAPI inputEventAPI : list) {
                boolean bl;
                if (inputEventAPI.isConsumed() || !inputEventAPI.isKeyDownEvent() || inputEventAPI.isRepeat()) continue;
                int n = inputEventAPI.getEventValue();
                boolean bl2 = bl = n == 65 && inputEventAPI.isCtrlDown() && inputEventAPI.isShiftDown();
                if (n != 1 && !bl) continue;
                inputEventAPI.consume();
                this.delegate.dismiss();
                return;
            }
        }
    }
}
