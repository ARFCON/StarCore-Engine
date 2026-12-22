/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.fs.starfarer.api.EveryFrameScript
 *  com.fs.starfarer.api.Global
 *  com.fs.starfarer.api.campaign.CampaignUIAPI
 *  com.fs.starfarer.api.campaign.InteractionDialogPlugin
 *  org.lwjgl.input.Keyboard
 */
package io.combatturbo.mod;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import io.combatturbo.mod.TurboControlDialogPlugin;
import org.lwjgl.input.Keyboard;

final class TurboCampaignHotkeyScript
implements EveryFrameScript {
    private boolean wasDown = false;

    TurboCampaignHotkeyScript() {
    }

    public boolean isDone() {
        return false;
    }

    public boolean runWhilePaused() {
        return true;
    }

    public void advance(float f) {
        boolean bl;
        if (!Keyboard.isCreated()) {
            this.wasDown = false;
            return;
        }
        boolean bl2 = Keyboard.isKeyDown((int)29) || Keyboard.isKeyDown((int)157);
        boolean bl3 = Keyboard.isKeyDown((int)42) || Keyboard.isKeyDown((int)54);
        boolean bl4 = Keyboard.isKeyDown((int)65);
        boolean bl5 = bl = bl2 && bl3 && bl4;
        if (bl && !this.wasDown) {
            try {
                CampaignUIAPI campaignUIAPI;
                if (!(Global.getSector() == null || (campaignUIAPI = Global.getSector().getCampaignUI()) == null || TurboControlDialogPlugin.isOpen() || campaignUIAPI.isShowingDialog() || campaignUIAPI.isShowingMenu() || campaignUIAPI.getCurrentInteractionDialog() != null)) {
                    campaignUIAPI.showInteractionDialog((InteractionDialogPlugin)new TurboControlDialogPlugin(), null);
                }
            }
            catch (LinkageError | RuntimeException throwable) {
                // empty catch block
            }
        }
        this.wasDown = bl;
    }
}

