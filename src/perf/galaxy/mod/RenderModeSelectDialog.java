/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.mod;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import java.util.Collections;
import java.util.Map;
import perf.galaxy.render.BattleRenderMode;
import perf.galaxy.render.RenderBackendState;
import perf.galaxy.render.RenderModePanel;
import perf.galaxy.render.ZinkProbe;

/** Native in-game render mode chooser (no desktop dialogs). */
final class RenderModeSelectDialog implements InteractionDialogPlugin {
    interface ModeSelectionHandler {
        void onModeSelected(String mode);
    }

    private final ModeSelectionHandler handler;
    private InteractionDialogAPI dialog;

    RenderModeSelectDialog(final ModeSelectionHandler handler) {
        this.handler = handler;
    }

    @Override
    public void init(final InteractionDialogAPI interactionDialog) {
        this.dialog = interactionDialog;
        GameModeDialogSurface surface = new GameModeDialogSurface(interactionDialog);
        RenderModePanel.render(surface, BattleRenderMode.selectedMode(),
                RenderBackendState.read(), ZinkProbe.isZinkActive());
    }

    @Override
    public void optionSelected(final String text, final Object optionData) {
        try {
            String mode = RenderModePanel.modeForOption(optionData);
            if (mode != null) {
                if (dialog != null) dialog.dismiss();
                handler.onModeSelected(mode);
            } else if (RenderModePanel.isCloseOption(optionData)) {
                if (dialog != null) dialog.dismiss();
            }
        } catch (Throwable failure) {
            BattleModePromptPlugin.log("render mode dialog option failed: " + failure);
        }
    }

    @Override
    public void optionMousedOver(final String text, final Object optionData) {
    }

    @Override
    public void advance(final float amount) {
    }

    @Override
    public void backFromEngagement(final EngagementResultAPI result) {
    }

    @Override
    public Object getContext() {
        return null;
    }

    @Override
    public Map<String, MemoryAPI> getMemoryMap() {
        return Collections.emptyMap();
    }
}
