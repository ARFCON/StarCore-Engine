/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.fs.starfarer.api.BaseModPlugin
 *  com.fs.starfarer.api.EveryFrameScript
 *  com.fs.starfarer.api.Global
 */
package io.combatturbo.mod;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import io.combatturbo.mod.TurboCampaignHotkeyScript;
import java.util.Locale;
import java.util.logging.Logger;

public final class TurboModPlugin
extends BaseModPlugin {
    public void onApplicationLoad() {
        Logger logger = Logger.getLogger("starsector_combat_turbo");
        try {
            if (!Boolean.getBoolean("io.combatturbo.active")) {
                String string = System.getProperty("io.combatturbo.inactiveReason", "not loaded by launcher");
                String string2 = string.toLowerCase(Locale.ROOT);
                String string3 = string.startsWith("CONFLICT_") || string2.startsWith("duplicate") ? "Combat Turbo disabled by a startup conflict: " + string + ". No patches were applied. Remove or fix the conflicting agent/launcher (StarCore/Galaxy Kernel, SSOptimizer or a duplicate Combat Turbo agent), then restart Starsector." : "Combat Turbo agent inactive: " + string + ". From the installed mod folder run install.bat --dry-run or ./install.sh --dry-run, then --install and restart. Continuing without patches.";
                logger.warning(string3);
                try {
                    Global.getLogger(TurboModPlugin.class).warn((Object)string3);
                }
                catch (LinkageError | RuntimeException throwable) {
                    // empty catch block
                }
                return;
            }
            String string = System.getProperty("io.combatturbo.version", "");
            String string4 = System.getProperty("io.combatturbo.snapshot", "{}");
            String string5 = "Combat Turbo" + (String)(string.isEmpty() ? "" : " " + string) + ": Patch states at application load: " + string4;
            logger.info(string5);
            try {
                Global.getLogger(TurboModPlugin.class).info((Object)string5);
            }
            catch (LinkageError | RuntimeException throwable) {
                // empty catch block
            }
            String string6 = System.getProperty("io.combatturbo.patchSummary", "Patch summary: applied=0 disabled=0 skipped_structural=0 failed_verify=0 required_ok=0/16");
            logger.info(string6);
            try {
                Global.getLogger(TurboModPlugin.class).info((Object)string6);
            }
            catch (LinkageError | RuntimeException throwable) {}
        }
        catch (LinkageError | RuntimeException throwable) {
            String string = "Agent status unavailable; continuing: " + String.valueOf(throwable);
            logger.warning(string);
            try {
                Global.getLogger(TurboModPlugin.class).warn((Object)string);
            }
            catch (LinkageError | RuntimeException throwable2) {
                // empty catch block
            }
        }
    }

    public void onGameLoad(boolean bl) {
        try {
            if (Global.getSector() != null && !Global.getSector().hasTransientScript(TurboCampaignHotkeyScript.class)) {
                Global.getSector().addTransientScript((EveryFrameScript)new TurboCampaignHotkeyScript());
            }
        }
        catch (LinkageError | RuntimeException throwable) {
            try {
                Global.getLogger(TurboModPlugin.class).warn((Object)("Combat Turbo hotkey listener unavailable: " + String.valueOf(throwable)));
            }
            catch (LinkageError | RuntimeException throwable2) {
                // empty catch block
            }
        }
    }
}

