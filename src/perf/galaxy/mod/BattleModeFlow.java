package perf.galaxy.mod;

import perf.galaxy.render.BattleRenderGuidance;

/** Testable battle-entry flow: temp save policy, mode application and in-game notices (no Swing/dialogs). */
public final class BattleModeFlow {
    public interface Runtime {
        boolean promptEnabled();

        String saveTempSlot();

        String selectedMode();

        String applyMode(String mode, boolean explicitChoice);

        void log(String message);

        void notifyInGame(String message, java.awt.Color color);
    }

    public static final class Outcome {
        public final BattleModeContext.Kind kind;
        public final String selectedMode;
        public final String applied;
        public final String notice;
        public final String tempSaveResult;
        public final boolean promptEnabled;

        Outcome(final BattleModeContext.Kind kind, final String selectedMode, final String applied,
                final String notice, final String tempSaveResult, final boolean promptEnabled) {
            this.kind = kind;
            this.selectedMode = selectedMode;
            this.applied = applied;
            this.notice = notice;
            this.tempSaveResult = tempSaveResult;
            this.promptEnabled = promptEnabled;
        }
    }

    private BattleModeFlow() {
    }

    public static Outcome run(final Runtime runtime, final BattleModeContext.Kind kind) {
        String tempSaveResult = handleTempSave(runtime, kind);
        String mode = runtime.selectedMode();
        String applied = applyBattleMode(runtime, mode);
        runtime.log("battle render mode=" + mode);
        runtime.log("battle render mode applied=" + applied);
        String notice = buildNotice(kind, mode, applied);
        runtime.notifyInGame(notice, BattleRenderGuidance.resultColor(applied));
        return new Outcome(kind, mode, applied, notice, tempSaveResult, runtime.promptEnabled());
    }

    private static String handleTempSave(final Runtime runtime, final BattleModeContext.Kind kind) {
        if (!BattleModeContext.shouldSaveTemp(kind)) {
            runtime.log("temp save skipped: context=" + kind.id());
            return "skipped";
        }
        String result;
        try {
            result = runtime.saveTempSlot();
        } catch (Throwable failure) {
            result = "error:" + failure;
        }
        if (result == null || result.trim().isEmpty()) result = "error:unknown";
        runtime.log("temp save result: " + result);
        if (result.startsWith("error:")) {
            runtime.notifyInGame("星核临时存档保存失败：" + result.substring("error:".length())
                    + "；本次战斗仍可进行（保存失败只提示、不阻断），请手动保存。",
                    BattleRenderGuidance.WARN_COLOR);
        }
        return result;
    }

    private static String applyBattleMode(final Runtime runtime, final String mode) {
        try {
            String applied = runtime.applyMode(mode, false);
            return applied == null ? "unavailable:empty result" : applied;
        } catch (Throwable failure) {
            return "unavailable:" + failure;
        }
    }

    private static String buildNotice(final BattleModeContext.Kind kind, final String mode, final String applied) {
        String result = BattleRenderGuidance.resultNotice(mode, applied);
        if (kind == BattleModeContext.Kind.NORMAL_ENCOUNTER) return result;
        return "非存档战斗（" + kind.label() + "）：跳过临时存档 save_StarCoreBattleTemp；" + result;
    }
}
