package perf.galaxy.mod;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import java.awt.Color;
import perf.galaxy.render.BattleRenderGuidance;
import perf.galaxy.render.ModeDialogSurface;

/** Adapts the UI-neutral RenderModePanel surface to a Starsector InteractionDialogAPI. */
final class GameModeDialogSurface implements ModeDialogSurface {
    private final InteractionDialogAPI dialog;
    private final TextPanelAPI text;
    private final OptionPanelAPI options;

    GameModeDialogSurface(final InteractionDialogAPI dialog) {
        this.dialog = dialog;
        this.text = dialog.getTextPanel();
        this.options = dialog.getOptionPanel();
    }

    @Override
    public void clearText() {
        text.clear();
        options.clearOptions();
        dialog.setPromptText(BattleRenderGuidance.TITLE);
    }

    @Override
    public void setLargeFont() {
        text.setFontOrbitronUnnecessarilyLarge();
    }

    @Override
    public void setOrbitronFont() {
        text.setFontOrbitron();
    }

    @Override
    public void setVictorFont() {
        text.setFontVictor();
    }

    @Override
    public void addPara(final String value, final Color color) {
        text.addPara(value, color);
    }

    @Override
    public void highlight(final Color color, final String... tokens) {
        text.highlightInLastPara(color, tokens);
    }

    @Override
    public void addOption(final String label, final Object id, final Color color) {
        options.addOption(label, id);
        dialog.setOptionColor(id, color);
    }

    @Override
    public void setEscapeOption(final String label, final Object id) {
        dialog.setOptionOnEscape(label, id);
    }
}
