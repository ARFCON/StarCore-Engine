/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.mod;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.awt.Color;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import perf.galaxy.render.BattleRenderGuidance;
import perf.galaxy.render.BattleRenderMode;
import perf.galaxy.render.RenderBackendState;
import perf.galaxy.render.ZinkProbe;

/** Per-battle render mode flow: in-game selector, Vulkan B guidance and temp-save policy by battle context. */
public final class BattleModePromptPlugin extends BaseCampaignPlugin {
    public static final String ID = "galaxy_battle_mode_prompt";
    public static final String MODE_PROPERTY = "starsector.galaxy.battle.renderMode";
    public static final String PROMPT_PROPERTY = "starsector.galaxy.battleModePrompt";
    private static final String TEMP_SAVE_DIR = "save_StarCoreBattleTemp";
    private boolean scriptAttached;
    private boolean startupApplied;
    private boolean afterBattlePrompt;
    private final PendingModeChoice pendingModeChoice = new PendingModeChoice();

    public BattleModePromptPlugin() {
        try {
            attachSession();
        } catch (Throwable failure) {
            log("attach session failed: " + failure);
        }
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean isTransient() {
        return true;
    }

    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(final SectorEntityToken target) {
        attachSession();
        try {
            BattleModeContext.Kind kind = BattleModeContext.observe(target);
            BattleModeFlow.Outcome outcome = BattleModeFlow.run(new GameRuntime(), kind);
            if (outcome.promptEnabled && kind == BattleModeContext.Kind.NORMAL_ENCOUNTER) {
                afterBattlePrompt = true;
            }
        } catch (Throwable failure) {
            log("battle mode flow failed; applying saved preset: " + failure);
            fallbackApplySavedPreset();
        }
        return super.pickBattleCreationPlugin(target);
    }

    private void fallbackApplySavedPreset() {
        try {
            String mode = BattleRenderMode.selectedMode();
            String applied = BattleRenderMode.applyPreset(mode, false);
            log("battle render mode=" + mode);
            log("battle render mode applied=" + applied);
            notifyInGame(BattleRenderGuidance.resultNotice(mode, applied), BattleRenderGuidance.resultColor(applied));
        } catch (Throwable failure) {
            log("battle render mode fallback failed: " + failure);
        }
    }

    boolean promptEnabled() {
        return Boolean.parseBoolean(System.getProperty(PROMPT_PROPERTY, "true"));
    }

    void attachSession() {
        if (scriptAttached) return;
        try {
            if (Global.getSector() == null) return;
            Global.getSector().addTransientScript(new BattleModePromptScript(this));
            scriptAttached = true;
            log("in-game render mode prompt attached");
        } catch (Throwable failure) {
            log("attach transient script failed: " + failure);
        }
    }

    void onCampaignReady() {
        if (startupApplied) return;
        startupApplied = true;
        try {
            String mode = BattleRenderMode.selectedMode();
            String applied = BattleRenderMode.applyPreset(mode, false);
            log("startup render mode=" + mode);
            log("startup render mode applied=" + applied);
            String notice = BattleRenderGuidance.resultNotice(mode, applied);
            notifyInGame(notice, BattleRenderGuidance.resultColor(applied));
            if (!notice.contains("Vulkan B 启动步骤")) {
                notifyInGame(BattleRenderGuidance.RECOMMENDATION + "｜" + BattleRenderGuidance.VULKAN_STEPS,
                        BattleRenderGuidance.RECOMMEND_COLOR);
            }
        } catch (Throwable failure) {
            log("startup render mode failed: " + failure);
        }
    }

    boolean consumeAfterBattlePrompt() {
        boolean consume = afterBattlePrompt;
        afterBattlePrompt = false;
        return consume;
    }

    /** Must run on the game main thread: precomputes GL-derived dialog status before Swing EDT display. */
    boolean showModeDialog() {
        try {
            if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) return false;
            if (DesktopModeDialog.isShowing()) return false;
            String selected = BattleRenderMode.selectedMode();
            BattleRenderGuidance.Status status = BattleRenderGuidance.status(selected,
                    RenderBackendState.read(), ZinkProbe.isZinkActive());
            boolean shown = DesktopModeDialog.show(this, selected, status);
            if (shown) log("desktop render mode dialog shown (always-on-top)");
            return shown;
        } catch (Throwable failure) {
            log("render mode dialog failed: " + failure);
            return false;
        }
    }

    /** Queues a UI mode choice off the GL thread; the main-thread prompt script applies it. */
    void queueModeSelection(final String selectedMode) {
        pendingModeChoice.offer(selectedMode);
    }

    /** Drains a queued choice on the game main thread (GL context available). */
    void applyPendingModeSelection() {
        String pending = pendingModeChoice.poll();
        if (pending != null) onModeSelected(pending);
    }

    /** Applies a mode on the game main thread; UI callbacks must use queueModeSelection instead. */
    void onModeSelected(final String selectedMode) {
        try {
            String mode = selectedMode == null ? "" : selectedMode.trim().toLowerCase();
            System.setProperty(MODE_PROPERTY, mode);
            String applied = applyRenderMode(mode, true);
            log("battle render mode=" + mode);
            log("battle render mode applied=" + applied);
            notifyInGame(BattleRenderGuidance.resultNotice(mode, applied), BattleRenderGuidance.resultColor(applied));
        } catch (Throwable failure) {
            log("battle mode selection failed: " + failure);
        }
    }

    void notifyInGame(final String message, final Color color) {
        try {
            if (Global.getSector() != null) {
                CampaignUIAPI ui = Global.getSector().getCampaignUI();
                if (ui != null) ui.addMessage(message, color);
            }
        } catch (Throwable failure) {
            log("in-game notice failed: " + failure);
        }
        log("ui notice: " + message);
    }

    private static String applyRenderMode(final String mode, final boolean explicitChoice) {
        try {
            return BattleRenderMode.applyPreset(mode, explicitChoice);
        } catch (Throwable failure) {
            Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
            return "unavailable:" + cause;
        }
    }

    private final class GameRuntime implements BattleModeFlow.Runtime {
        @Override
        public boolean promptEnabled() {
            return BattleModePromptPlugin.this.promptEnabled();
        }

        @Override
        public String saveTempSlot() {
            return BattleModePromptPlugin.saveTempSlot();
        }

        @Override
        public String selectedMode() {
            return BattleRenderMode.selectedMode();
        }

        @Override
        public String applyMode(final String mode, final boolean explicitChoice) {
            return BattleRenderMode.applyPreset(mode, explicitChoice);
        }

        @Override
        public void log(final String message) {
            BattleModePromptPlugin.log(message);
        }

        @Override
        public void notifyInGame(final String message, final Color color) {
            BattleModePromptPlugin.this.notifyInGame(message, color);
        }
    }

    private static String saveTempSlot() {
        try {
            Object engine = Class.forName("com.fs.starfarer.campaign.CampaignEngine").getMethod("getInstance").invoke(null);
            if (engine == null) return "temp save skipped: no campaign engine";
            Method getSaveDir = engine.getClass().getMethod("getSaveDirName");
            Method setSaveDir = engine.getClass().getMethod("setSaveDirName", String.class);
            Method getUi = engine.getClass().getMethod("getCampaignUI");
            Object ui = getUi.invoke(engine);
            if (ui == null) return "temp save skipped: no campaign UI";
            Object original = getSaveDir.invoke(engine);
            setSaveDir.invoke(engine, TEMP_SAVE_DIR);
            try {
                Class<?> cgm = Class.forName("com.fs.starfarer.campaign.save.CampaignGameManager");
                Class<?> uiType = Class.forName("com.fs.starfarer.campaign.CampaignEngine$o");
                Method save = cgm.getMethod("o00000", uiType);
                Object result = save.invoke(null, ui);
                if (result != null) return "error:" + String.valueOf(result);
                return "temp save ok: " + TEMP_SAVE_DIR;
            } finally {
                setSaveDir.invoke(engine, original);
            }
        } catch (Throwable failure) {
            Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
            return "error:" + cause;
        }
    }

    static void log(final String message) {
        try {
            String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
            Path dir = Paths.get(logs);
            if (!Files.isDirectory(dir)) {
                Files.createDirectories(dir);
            }
            Files.write(dir.resolve("galaxy-battle-mode.log"), (java.time.Instant.now() + " " + message + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            return;
        } catch (Throwable ignored) {
            // Logging must never break battle start; fall back to the game logger when NIO is unavailable.
        }
        try {
            Global.getLogger(BattleModePromptPlugin.class).info(message);
        } catch (Throwable ignored) {
            // Best-effort diagnostics only.
        }
    }
}
