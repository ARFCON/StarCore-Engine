package perf.galaxy.mod;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.campaign.MainThreadScript;
import perf.galaxy.render.BattleRenderGuidance;
import perf.galaxy.test.TestRunner;

public final class BattleModeFlowTest {
    private BattleModeFlowTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("battle-context-normal-mission-simulation", BattleModeFlowTest::contextClassification);
        runner.run("battle-flow-normal-encounter-saves-temp", BattleModeFlowTest::normalEncounter);
        runner.run("battle-flow-temp-save-failure-does-not-block", BattleModeFlowTest::saveFailure);
        runner.run("battle-flow-mission-skips-temp-save", BattleModeFlowTest::missionSkipsSave);
        runner.run("battle-flow-simulation-skips-temp-save", BattleModeFlowTest::simulationSkipsSave);
        runner.run("battle-flow-fallback-and-restart-notices", BattleModeFlowTest::fallbackAndRestart);
        runner.run("battle-flow-apply-exception-notice", BattleModeFlowTest::applyFailure);
        runner.run("battle-prompt-plugin-has-no-swing", BattleModeFlowTest::noSwing);
        runner.run("battle-prompt-script-main-thread-marker", BattleModeFlowTest::mainThreadMarker);
        runner.run("battle-mode-choice-queue-transfer", BattleModeFlowTest::queuedChoiceTransfer);
        runner.run("desktop-dialog-no-gl-probe-or-inline-apply", BattleModeFlowTest::desktopDialogThreading);
    }

    private static void mainThreadMarker() {
        assertTrue(MainThreadScript.class.isAssignableFrom(BattleModePromptScript.class));
    }

    private static void queuedChoiceTransfer() {
        PendingModeChoice pending = new PendingModeChoice();
        assertEquals(null, pending.poll());
        pending.offer("vulkan");
        pending.offer("a");
        assertEquals("a", pending.poll());
        assertEquals(null, pending.poll());
    }

    private static void desktopDialogThreading() {
        String dialog = classText(DesktopModeDialog.class);
        assertTrue(!dialog.contains("ZinkProbe"));
        assertTrue(!dialog.contains("BattleRenderMode"));
        assertTrue(!dialog.contains("onModeSelected"));
        assertTrue(dialog.contains("queueModeSelection"));
        String plugin = classText(BattleModePromptPlugin.class);
        assertTrue(plugin.contains("applyPendingModeSelection"));
        assertTrue(plugin.contains("queueModeSelection"));
        String script = classText(BattleModePromptScript.class);
        assertTrue(script.contains("applyPendingModeSelection"));
    }

    private static void contextClassification() {
        BattleModeContext.Signals normal = new BattleModeContext.Signals(true, false, false, false, true, true);
        assertEquals(BattleModeContext.Kind.NORMAL_ENCOUNTER, BattleModeContext.classify(normal));
        assertTrue(BattleModeContext.shouldSaveTemp(BattleModeContext.Kind.NORMAL_ENCOUNTER));
        BattleModeContext.Signals mission = new BattleModeContext.Signals(true, false, false, false, false, true);
        assertEquals(BattleModeContext.Kind.CAMPAIGN_MISSION, BattleModeContext.classify(mission));
        assertTrue(!BattleModeContext.shouldSaveTemp(BattleModeContext.Kind.CAMPAIGN_MISSION));
        BattleModeContext.Signals nonFleet = new BattleModeContext.Signals(true, false, false, false, true, false);
        assertEquals(BattleModeContext.Kind.CAMPAIGN_MISSION, BattleModeContext.classify(nonFleet));
        BattleModeContext.Signals missionFlag = new BattleModeContext.Signals(true, false, false, true, true, true);
        assertEquals(BattleModeContext.Kind.CAMPAIGN_MISSION, BattleModeContext.classify(missionFlag));
        BattleModeContext.Signals noCampaign = new BattleModeContext.Signals(false, false, false, false, true, true);
        assertEquals(BattleModeContext.Kind.CAMPAIGN_MISSION, BattleModeContext.classify(noCampaign));
        BattleModeContext.Signals simSession = new BattleModeContext.Signals(true, true, false, false, true, true);
        assertEquals(BattleModeContext.Kind.SIMULATION, BattleModeContext.classify(simSession));
        BattleModeContext.Signals simFlag = new BattleModeContext.Signals(true, false, true, false, true, true);
        assertEquals(BattleModeContext.Kind.SIMULATION, BattleModeContext.classify(simFlag));
        assertTrue(!BattleModeContext.shouldSaveTemp(BattleModeContext.Kind.SIMULATION));
        assertEquals(BattleModeContext.Kind.CAMPAIGN_MISSION, BattleModeContext.classify(null));
        assertEquals("normal-encounter", BattleModeContext.Kind.NORMAL_ENCOUNTER.id());
        assertContains(BattleModeContext.Kind.CAMPAIGN_MISSION.label(), "战役任务");
        assertContains(BattleModeContext.Kind.SIMULATION.label(), "模拟");
    }

    private static void normalEncounter() {
        FakeRuntime runtime = new FakeRuntime("a", "a");
        BattleModeFlow.Outcome outcome = BattleModeFlow.run(runtime, BattleModeContext.Kind.NORMAL_ENCOUNTER);
        assertEquals(1, runtime.saveCalls);
        assertEquals(1, runtime.applyCalls);
        assertEquals("a", runtime.lastMode);
        assertTrue(!runtime.lastExplicit);
        assertEquals("a", outcome.applied);
        assertEquals(BattleModeContext.Kind.NORMAL_ENCOUNTER, outcome.kind);
        assertTrue(outcome.promptEnabled);
        assertContains(outcome.notice, "方式 A 已应用");
        assertTrue(runtime.notices.size() == 1);
        assertEquals(BattleRenderGuidance.ACTIVE_COLOR, runtime.noticeColors.get(0));
        assertTrue(runtime.logs.stream().anyMatch(l -> l.contains("temp save ok: save_StarCoreBattleTemp")));
        assertTrue(runtime.logs.stream().anyMatch(l -> l.contains("battle render mode=a")));
        assertTrue(runtime.logs.stream().noneMatch(l -> l.contains("temp save skipped")));
    }

    private static void saveFailure() {
        FakeRuntime runtime = new FakeRuntime("vulkan", "restart-required:vulkan");
        runtime.saveResult = "error:disk full";
        BattleModeFlow.Outcome outcome = BattleModeFlow.run(runtime, BattleModeContext.Kind.NORMAL_ENCOUNTER);
        assertEquals(1, runtime.saveCalls);
        assertEquals(1, runtime.applyCalls);
        assertEquals("vulkan", outcome.selectedMode);
        assertEquals("restart-required:vulkan", outcome.applied);
        String allNotices = String.join("|", runtime.notices);
        assertContains(allNotices, "星核临时存档保存失败");
        assertContains(allNotices, "disk full");
        assertContains(allNotices, "本次战斗仍可进行");
        assertContains(allNotices, "手动保存");
        assertContains(allNotices, "需重启生效");
        assertTrue(runtime.noticeColors.contains(BattleRenderGuidance.WARN_COLOR));
        assertTrue(runtime.noticeColors.contains(BattleRenderGuidance.RECOMMEND_COLOR));
        FakeRuntime throwsSave = new FakeRuntime("a", "a");
        throwsSave.saveThrows = true;
        BattleModeFlow.Outcome throwOutcome = BattleModeFlow.run(throwsSave, BattleModeContext.Kind.NORMAL_ENCOUNTER);
        assertTrue(throwOutcome.tempSaveResult.startsWith("error:"));
        assertEquals(1, throwsSave.applyCalls);
        assertContains(String.join("|", throwsSave.notices), "星核临时存档保存失败");
    }

    private static void missionSkipsSave() {
        FakeRuntime runtime = new FakeRuntime("a", "a");
        BattleModeFlow.Outcome outcome = BattleModeFlow.run(runtime, BattleModeContext.Kind.CAMPAIGN_MISSION);
        assertEquals(0, runtime.saveCalls);
        assertEquals(1, runtime.applyCalls);
        assertEquals("a", runtime.lastMode);
        assertTrue(!runtime.lastExplicit);
        assertEquals("skipped", outcome.tempSaveResult);
        assertTrue(runtime.logs.stream().anyMatch(l -> l.equals("temp save skipped: context=campaign-mission-or-direct")));
        assertContains(outcome.notice, "非存档战斗");
        assertContains(outcome.notice, "跳过临时存档 save_StarCoreBattleTemp");
        assertContains(outcome.notice, "战役任务/直接战斗");
        assertContains(outcome.notice, "方式 A 已应用");
        assertTrue(runtime.notices.size() == 1);
        assertEquals(BattleRenderGuidance.ACTIVE_COLOR, runtime.noticeColors.get(0));
    }

    private static void simulationSkipsSave() {
        FakeRuntime runtime = new FakeRuntime("vulkan", "fallback:zink-stage-failed");
        BattleModeFlow.Outcome outcome = BattleModeFlow.run(runtime, BattleModeContext.Kind.SIMULATION);
        assertEquals(0, runtime.saveCalls);
        assertEquals(1, runtime.applyCalls);
        assertEquals("skipped", outcome.tempSaveResult);
        assertTrue(runtime.logs.stream().anyMatch(l -> l.equals("temp save skipped: context=simulation")));
        assertContains(outcome.notice, "非存档战斗");
        assertContains(outcome.notice, "模拟战斗");
        assertContains(outcome.notice, "跳过临时存档 save_StarCoreBattleTemp");
        assertContains(outcome.notice, "已自动回退");
        assertContains(outcome.notice, "暂存 Mesa Zink 驱动失败");
        assertEquals(BattleRenderGuidance.WARN_COLOR, runtime.noticeColors.get(0));
    }

    private static void fallbackAndRestart() {
        FakeRuntime restart = new FakeRuntime("vulkan", "restart-required:vulkan");
        BattleModeFlow.Outcome restartOutcome = BattleModeFlow.run(restart, BattleModeContext.Kind.NORMAL_ENCOUNTER);
        assertContains(restartOutcome.notice, "Vulkan B 已选定，需重启生效");
        assertContains(restartOutcome.notice, "关闭游戏");
        assertContains(restartOutcome.notice, "星核启动器");
        assertContains(restartOutcome.notice, "save_StarCoreBattleTemp");
        assertEquals(BattleRenderGuidance.RECOMMEND_COLOR, restart.noticeColors.get(0));
        FakeRuntime vanilla = new FakeRuntime("vanilla", "vanilla");
        BattleModeFlow.Outcome vanillaOutcome = BattleModeFlow.run(vanilla, BattleModeContext.Kind.NORMAL_ENCOUNTER);
        assertContains(vanillaOutcome.notice, "原版 OpenGL 已应用");
        FakeRuntime zink = new FakeRuntime("vulkan", "vulkan");
        BattleModeFlow.Outcome zinkOutcome = BattleModeFlow.run(zink, BattleModeContext.Kind.CAMPAIGN_MISSION);
        assertContains(zinkOutcome.notice, "Vulkan B 已生效");
        assertContains(zinkOutcome.notice, "跳过临时存档");
        assertEquals(BattleRenderGuidance.ACTIVE_COLOR, zink.noticeColors.get(0));
    }

    private static void applyFailure() {
        FakeRuntime runtime = new FakeRuntime("a", "a");
        runtime.applyError = new IllegalStateException("boom");
        BattleModeFlow.Outcome outcome = BattleModeFlow.run(runtime, BattleModeContext.Kind.SIMULATION);
        assertTrue(outcome.applied.startsWith("unavailable:"));
        assertContains(outcome.notice, "不可用");
        assertContains(outcome.notice, "跳过临时存档");
        assertEquals(BattleRenderGuidance.WARN_COLOR, runtime.noticeColors.get(0));
        assertEquals(0, runtime.saveCalls);
    }

    private static void noSwing() {
        String plugin = classText(BattleModePromptPlugin.class);
        String dialog = classText(RenderModeSelectDialog.class);
        String surface = classText(GameModeDialogSurface.class);
        assertNoSwing(plugin);
        assertNoSwing(dialog);
        assertNoSwing(surface);
    }

    private static String classText(final Class<?> type) {
        String resource = type.getSimpleName() + ".class";
        try (InputStream in = type.getResourceAsStream(resource)) {
            if (in == null) throw new AssertionError("missing class resource " + resource);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) >= 0) out.write(buffer, 0, read);
            return new String(out.toByteArray(), StandardCharsets.ISO_8859_1);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    private static void assertNoSwing(final String classBytes) {
        assertTrue(!classBytes.contains("javax/swing"));
        assertTrue(!classBytes.contains("JOptionPane"));
        assertTrue(!classBytes.contains("JDialog"));
    }

    private static void assertContains(final String value, final String expected) {
        if (value == null || !value.contains(expected)) {
            throw new AssertionError("expected [" + expected + "] in [" + value + "]");
        }
    }

    private static void assertTrue(final boolean value) {
        if (!value) throw new AssertionError("expected true");
    }

    private static void assertEquals(final Object expected, final Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected [" + expected + "] got [" + actual + "]");
        }
    }

    private static final class FakeRuntime implements BattleModeFlow.Runtime {
        final List<String> logs = new ArrayList<String>();
        final List<String> notices = new ArrayList<String>();
        final List<Color> noticeColors = new ArrayList<Color>();
        final String selected;
        final String applied;
        String saveResult = "temp save ok: save_StarCoreBattleTemp";
        boolean saveThrows;
        RuntimeException applyError;
        int saveCalls;
        int applyCalls;
        String lastMode;
        boolean lastExplicit;

        FakeRuntime(final String selected, final String applied) {
            this.selected = selected;
            this.applied = applied;
        }

        @Override
        public boolean promptEnabled() {
            return true;
        }

        @Override
        public String saveTempSlot() {
            saveCalls++;
            if (saveThrows) throw new IllegalStateException("save exploded");
            return saveResult;
        }

        @Override
        public String selectedMode() {
            return selected;
        }

        @Override
        public String applyMode(final String mode, final boolean explicitChoice) {
            applyCalls++;
            lastMode = mode;
            lastExplicit = explicitChoice;
            if (applyError != null) throw applyError;
            return applied;
        }

        @Override
        public void log(final String message) {
            logs.add(message);
        }

        @Override
        public void notifyInGame(final String message, final Color color) {
            notices.add(message);
            noticeColors.add(color);
        }
    }
}
