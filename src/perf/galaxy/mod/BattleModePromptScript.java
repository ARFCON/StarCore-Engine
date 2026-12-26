package perf.galaxy.mod;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import perf.galaxy.campaign.MainThreadScript;

/** Drives the in-game mode chooser once campaign UI is idle: initial load and after each normal encounter. */
final class BattleModePromptScript implements EveryFrameScript, MainThreadScript {
    private final BattleModePromptPlugin plugin;
    private boolean startupApplied;
    private boolean pendingDialog = true;

    BattleModePromptScript(final BattleModePromptPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(final float amount) {
        try {
            if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) return;
            plugin.applyPendingModeSelection();
            CampaignUIAPI ui = Global.getSector().getCampaignUI();
            if (ui == null || ui.isShowingDialog() || ui.isShowingMenu() || ui.getCurrentCoreTab() != null) return;
            if (!startupApplied) {
                startupApplied = true;
                plugin.onCampaignReady();
            }
            if (!plugin.promptEnabled()) return;
            if (plugin.consumeAfterBattlePrompt()) pendingDialog = true;
            if (!pendingDialog) return;
            if (plugin.showModeDialog()) pendingDialog = false;
        } catch (Throwable failure) {
            BattleModePromptPlugin.log("render mode prompt script failed: " + failure);
        }
    }
}
