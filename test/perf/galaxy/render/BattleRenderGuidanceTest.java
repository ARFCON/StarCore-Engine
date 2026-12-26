package perf.galaxy.render;

import java.awt.Color;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import perf.galaxy.test.TestRunner;

public final class BattleRenderGuidanceTest {
    private BattleRenderGuidanceTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("render-guidance-vulkan-recommendation-and-steps", BattleRenderGuidanceTest::guidanceText);
        runner.run("render-guidance-status-and-fallback-notices", BattleRenderGuidanceTest::guidanceStatus);
        runner.run("render-panel-large-gold-vulkan-option-first", BattleRenderGuidanceTest::panelLayout);
        runner.run("render-panel-status-variants", BattleRenderGuidanceTest::panelStatuses);
        runner.run("render-preset-preserves-fallback-and-selected-mode", BattleRenderGuidanceTest::presetFallback);
        runner.run("zink-probe-reads-gl-via-context-classloader", BattleRenderGuidanceTest::probeTccl);
        runner.run("zink-probe-uses-render-thread-gl-snapshot", BattleRenderGuidanceTest::probeRenderThreadSnapshot);
    }

    private static void guidanceText() {
        assertContains(BattleRenderGuidance.RECOMMENDATION, "推荐方案");
        assertContains(BattleRenderGuidance.RECOMMENDATION, "Vulkan B");
        assertContains(BattleRenderGuidance.VULKAN_OPTION, "推荐方案");
        assertContains(BattleRenderGuidance.VULKAN_OPTION, "Vulkan B");
        assertContains(BattleRenderGuidance.VULKAN_STEPS, "选择 Vulkan B");
        assertContains(BattleRenderGuidance.VULKAN_STEPS, "关闭游戏");
        assertContains(BattleRenderGuidance.VULKAN_STEPS, "星核启动器");
        assertContains(BattleRenderGuidance.VULKAN_STEPS, "save_StarCoreBattleTemp");
        assertContains(BattleRenderGuidance.VULKAN_STEPS, "再进战斗");
        assertContains(BattleRenderGuidance.TEMP_SAVE_NOTE, "save_StarCoreBattleTemp");
        assertContains(BattleRenderGuidance.TEMP_SAVE_NOTE, "模拟战");
        assertContains(BattleRenderGuidance.TEMP_SAVE_NOTE, "战役任务");
        assertContains(BattleRenderGuidance.ENCOUNTER_TIMING_NOTE, "战斗结束");
        assertContains(BattleRenderGuidance.ENCOUNTER_TIMING_NOTE, "确认或更改");
    }

    private static void guidanceStatus() {
        RenderBackendState.Entry restart = entry("vulkan", "vulkan", "restart-required", "restart-to-zink");
        BattleRenderGuidance.Status pending = BattleRenderGuidance.status("vulkan", restart, false);
        assertTrue(pending.restartRequired);
        assertContains(pending.headline, "待重启");
        assertContains(pending.headline, "星核启动器");
        assertContains(pending.detail, "save_StarCoreBattleTemp");
        String restartNotice = BattleRenderGuidance.resultNotice("vulkan", "restart-required:vulkan");
        assertContains(restartNotice, "需重启生效");
        assertContains(restartNotice, "关闭游戏");
        assertContains(restartNotice, "save_StarCoreBattleTemp");
        assertEquals(BattleRenderGuidance.RECOMMEND_COLOR, BattleRenderGuidance.resultColor("restart-required:vulkan"));
        RenderBackendState.Entry fallback = entry("vulkan", "gl", "fallback", "zink-exit-1");
        BattleRenderGuidance.Status failed = BattleRenderGuidance.status("vulkan", fallback, false);
        assertTrue(failed.fallback);
        assertContains(failed.headline, "已回退 GL");
        assertContains(failed.headline, "异常退出（1）");
        String fallbackNotice = BattleRenderGuidance.resultNotice("vulkan", "fallback:zink-exit-1");
        assertContains(fallbackNotice, "已自动回退");
        assertContains(fallbackNotice, "异常退出");
        assertEquals(BattleRenderGuidance.WARN_COLOR, BattleRenderGuidance.resultColor("fallback:zink-exit-1"));
        BattleRenderGuidance.Status active = BattleRenderGuidance.status("vulkan", fallback, true);
        assertTrue(active.active);
        assertContains(active.headline, "已生效");
        assertContains(BattleRenderGuidance.resultNotice("a", "a"), "方式 A");
        assertContains(BattleRenderGuidance.resultNotice("vanilla", "vanilla"), "原版 OpenGL");
        assertContains(BattleRenderGuidance.resultNotice("vulkan", "fallback:zink-stage-failed"), "暂存 Mesa Zink 驱动失败");
        assertContains(BattleRenderGuidance.resultNotice("vulkan", "fallback:zink-agent-jar-missing"), "agent JAR");
        assertContains(BattleRenderGuidance.resultNotice("vulkan", "unavailable:boom"), "不可用");
    }

    private static void panelLayout() {
        FakeSurface surface = new FakeSurface();
        RenderModePanel.render(surface, "vulkan",
                entry("vulkan", "vulkan", "restart-required", "restart-to-zink"), false);
        assertEquals("clear", surface.events.get(0));
        int large = surface.events.indexOf("font:large");
        int recPara = surface.events.indexOf("para:" + BattleRenderGuidance.RECOMMENDATION);
        assertTrue(large >= 0 && recPara > large);
        assertTrue(surface.highlights.stream().anyMatch(h -> h.contains("推荐方案") && h.contains("Vulkan B")));
        assertEquals(BattleRenderGuidance.VULKAN_OPTION, surface.options.get(0));
        assertEquals("mode:vulkan", surface.optionIds.get(0));
        assertEquals(BattleRenderGuidance.RECOMMEND_COLOR, surface.optionColors.get(0));
        assertTrue(surface.optionIds.contains("mode:a"));
        assertTrue(surface.optionIds.contains("mode:vanilla"));
        assertTrue(surface.optionIds.contains("close"));
        assertEquals("close", surface.escapeId);
        String body = String.join("|", surface.paras);
        assertContains(body, "待重启");
        assertContains(body, "星核启动器");
        assertContains(body, "save_StarCoreBattleTemp");
        assertContains(body, "普通战役遭遇");
        assertContains(body, "模拟战");
        assertEquals("vulkan", RenderModePanel.modeForOption("mode:vulkan"));
        assertEquals("a", RenderModePanel.modeForOption("mode:a"));
        assertEquals("vanilla", RenderModePanel.modeForOption("mode:vanilla"));
        assertTrue(RenderModePanel.modeForOption("close") == null);
        assertTrue(RenderModePanel.isCloseOption("close"));
    }

    private static void panelStatuses() {
        FakeSurface fallback = new FakeSurface();
        RenderModePanel.render(fallback, "vulkan", entry("vulkan", "gl", "fallback", "zink-stage-failed"), false);
        String failedBody = String.join("|", fallback.paras);
        assertContains(failedBody, "已回退 GL");
        assertContains(failedBody, "暂存 Mesa Zink 驱动失败");
        FakeSurface active = new FakeSurface();
        RenderModePanel.render(active, "vulkan", entry("vulkan", "gl", "fallback", "zink-stage-failed"), true);
        assertContains(String.join("|", active.paras), "已生效");
        FakeSurface vanilla = new FakeSurface();
        RenderModePanel.render(vanilla, "vanilla", entry("vanilla", "gl", "applied", "vanilla"), false);
        assertContains(String.join("|", vanilla.paras), "原版 OpenGL 已生效");
    }

    private static void presetFallback() {
        Path temp = null;
        String oldState = System.getProperty(RenderBackendState.PATH_PROPERTY);
        String oldMode = System.getProperty(BattleRenderMode.MODE_PROPERTY);
        String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        try {
            temp = Files.createTempDirectory("gk-render-preset");
            Path stateFile = temp.resolve("render-backend");
            Files.write(stateFile, Arrays.asList("mode=vulkan", "backend=gl", "status=fallback",
                    "reason=zink-stage-failed", "updated=2026-12-26T08:31:17Z"), StandardCharsets.UTF_8);
            System.setProperty(RenderBackendState.PATH_PROPERTY, stateFile.toString());
            System.setProperty("com.fs.starfarer.settings.paths.logs", temp.resolve("logs").toString());
            System.clearProperty(BattleRenderMode.MODE_PROPERTY);
            assertEquals("vulkan", BattleRenderMode.selectedMode());
            String preserved = BattleRenderMode.applyPreset("vulkan", false);
            assertEquals("fallback:zink-stage-failed", preserved);
            String after = new String(Files.readAllBytes(stateFile), StandardCharsets.UTF_8);
            assertContains(after, "status=fallback");
            assertContains(after, "reason=zink-stage-failed");
            assertContains(after, "mode=vulkan");
            System.setProperty(BattleRenderMode.MODE_PROPERTY, "a");
            assertEquals("a", BattleRenderMode.selectedMode());
            System.clearProperty(BattleRenderMode.MODE_PROPERTY);
            Files.write(stateFile, Arrays.asList("mode=vanilla", "backend=gl"), StandardCharsets.UTF_8);
            assertEquals("vanilla", BattleRenderMode.selectedMode());
            Files.write(stateFile, Arrays.asList("backend=vulkan", "status=restart-required"), StandardCharsets.UTF_8);
            assertEquals("vulkan", BattleRenderMode.selectedMode());
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            restore(RenderBackendState.PATH_PROPERTY, oldState);
            restore(BattleRenderMode.MODE_PROPERTY, oldMode);
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            deleteQuietly(temp);
        }
    }

    private static void probeTccl() {
        Path temp = null;
        ClassLoader oldTccl = Thread.currentThread().getContextClassLoader();
        try {
            temp = Files.createTempDirectory("gk-zink-probe");
            Path src = temp.resolve("src/org/lwjgl/opengl/GL11.java");
            Files.createDirectories(src.getParent());
            Files.write(src, Arrays.asList("package org.lwjgl.opengl;",
                    "public final class GL11 {",
                    "    public static String glGetString(int name) {",
                    "        if (name == 0x1F00) return \"Mesa\";",
                    "        if (name == 0x1F01) return \"zink (Mesa)\";",
                    "        if (name == 0x1F02) return \"4.6\";",
                    "        return null;",
                    "    }",
                    "}"), StandardCharsets.UTF_8);
            Path classes = temp.resolve("classes");
            Files.createDirectories(classes);
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) throw new AssertionError("JDK compiler required for ZinkProbe loader test");
            int code = compiler.run(null, null, null, "-d", classes.toString(), src.toString());
            if (code != 0) throw new AssertionError("fake GL11 compile failed: " + code);
            try (URLClassLoader child = new URLClassLoader(new URL[] { classes.toUri().toURL() }, null)) {
                Thread.currentThread().setContextClassLoader(child);
                ZinkProbe.resetSources();
                ZinkProbe.Result result = ZinkProbe.probe();
                assertTrue(result.glInfoAvailable);
                assertTrue(result.zinkActive);
                assertEquals("Mesa", result.vendor);
                assertContains(result.renderer, "zink");
                assertEquals("gl", result.source);
            }
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            Thread.currentThread().setContextClassLoader(oldTccl);
            ZinkProbe.resetSources();
            deleteQuietly(temp);
        }
    }

    private static void probeRenderThreadSnapshot() {
        try {
            ZinkProbe.resetSources();
            ZinkProbe.setRenderThreadGl("Mesa", "zink (Mesa)", "4.6");
            ZinkProbe.Result snapshot = ZinkProbe.probe();
            assertTrue(snapshot.glInfoAvailable);
            assertTrue(snapshot.zinkActive);
            assertEquals("Mesa", snapshot.vendor);
            assertContains(snapshot.renderer, "zink");
            assertEquals("gl", snapshot.source);
            ZinkProbe.setSources(name -> {
                if (name == ZinkProbe.GL_VENDOR) return "Other";
                if (name == ZinkProbe.GL_RENDERER) return "Normal GL";
                if (name == ZinkProbe.GL_VERSION) return "4.6";
                return null;
            }, name -> null);
            ZinkProbe.Result currentThread = ZinkProbe.probe();
            assertTrue(currentThread.glInfoAvailable);
            assertTrue(!currentThread.zinkActive);
            assertEquals("renderer-not-zink", currentThread.reason);
        } finally {
            ZinkProbe.resetSources();
        }
    }

    private static RenderBackendState.Entry entry(final String mode, final String backend,
                                                  final String status, final String reason) {
        RenderBackendState.Entry e = new RenderBackendState.Entry();
        e.mode = mode;
        e.backend = backend;
        e.status = status;
        e.reason = reason;
        return e;
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static void deleteQuietly(final Path dir) {
        if (dir == null) return;
        try {
            List<Path> paths = new ArrayList<Path>();
            try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
                stream.forEach(paths::add);
            }
            java.util.Collections.sort(paths, java.util.Comparator.reverseOrder());
            for (Path path : paths) Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // Best-effort temp cleanup.
        }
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

    private static final class FakeSurface implements ModeDialogSurface {
        final List<String> events = new ArrayList<String>();
        final List<String> paras = new ArrayList<String>();
        final List<String> highlights = new ArrayList<String>();
        final List<String> options = new ArrayList<String>();
        final List<String> optionIds = new ArrayList<String>();
        final List<Color> optionColors = new ArrayList<Color>();
        Object escapeId;

        @Override
        public void clearText() {
            events.add("clear");
        }

        @Override
        public void setLargeFont() {
            events.add("font:large");
        }

        @Override
        public void setOrbitronFont() {
            events.add("font:orbitron");
        }

        @Override
        public void setVictorFont() {
            events.add("font:victor");
        }

        @Override
        public void addPara(final String text, final Color color) {
            paras.add(text);
            events.add("para:" + text);
        }

        @Override
        public void highlight(final Color color, final String... tokens) {
            highlights.add(String.join("|", tokens));
            events.add("highlight");
        }

        @Override
        public void addOption(final String text, final Object id, final Color color) {
            options.add(text);
            optionIds.add(String.valueOf(id));
            optionColors.add(color);
            events.add("option:" + text);
        }

        @Override
        public void setEscapeOption(final String text, final Object id) {
            escapeId = id;
        }
    }
}
