package perf.galaxy.compat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import perf.galaxy.agent.GalaxyAgent;
import perf.galaxy.agent.GenirBatchTransformer;
import perf.galaxy.test.TestRunner;

/** W6 B7 offline coverage for T7 real render deny path, premain yield bytes and Kinds logs. */
public final class CompatRenderIntegrationTest {
    private static final String FRAME_CLASS = "com.genir.renderer.bridge.context.Frame";
    private static final String FRAME_RES = "com/genir/renderer/bridge/context/Frame.class";
    private static final String EXECUTOR_RES = "com/genir/renderer/bridge/context/Executor.class";
    private static final String VERTEX_RES = "com/genir/renderer/bridge/context/VertexInterceptor.class";

    private CompatRenderIntegrationTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T7 render denyBatchClasses real Frame append flushes and rawAdds", CompatRenderIntegrationTest::denyBatchRealExecution);
        runner.run("compat T7 render yield premain skips transformer keeps bytes and suppresses probe", CompatRenderIntegrationTest::premainYield);
        runner.run("compat T7 Genir Kinds unresolved logs fallback", CompatRenderIntegrationTest::kindsUnresolvedLog);
    }

    private static final class FrameLoader extends ClassLoader {
        private final byte[] bytes;

        FrameLoader(final byte[] bytes) {
            super(CompatRenderIntegrationTest.class.getClassLoader());
            this.bytes = bytes;
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            if (FRAME_CLASS.equals(name)) {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> loaded = findLoadedClass(name);
                    if (loaded == null) loaded = defineClass(name, bytes, 0, bytes.length);
                    if (resolve) resolveClass(loaded);
                    return loaded;
                }
            }
            return super.loadClass(name, resolve);
        }
    }

    private static void denyBatchRealExecution() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"render\":{\"denyBatchClasses\":[\"com.genir.renderer.bridge.commands.GL11$GlVertex3f\"]}";
            CompatTestSupport.writeMod(mods, "render.deny", "render.deny", CompatTestSupport.declaration("render.deny", extra));
            CompatTestSupport.writeEnabled(mods, "render.deny");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            byte[] original = resource(FRAME_RES);
            if (original == null) throw new AssertionError("missing Frame class on test classpath");
            byte[] patched = GenirBatchTransformer.patchFrame(original);
            if (patched == null) throw new AssertionError("patchFrame returned null");
            ClassLoader loader = new FrameLoader(patched);
            Class<?> frameClass = loader.loadClass(FRAME_CLASS);
            Class<?> glCommand = Class.forName("com.genir.renderer.bridge.interfaces.GLCommand");
            Class<?> gl11 = Class.forName("com.genir.renderer.bridge.commands.GL11");
            Object begin = glField(gl11, "glBeginCommand");
            Object vertex = glField(gl11, "glVertex3fCommand");
            Method addOne = frameClass.getMethod("add", glCommand);
            Method addArgs = frameClass.getMethod("add", glCommand, float.class, float.class, float.class, float.class);
            Object frameOne = frameClass.getConstructor().newInstance();
            addArgs.invoke(frameOne, begin, 4.0f, 0f, 0f, 0f);
            CompatTestSupport.check(commandsSize(frameClass, frameOne) == 0 && getBatch(frameClass, frameOne) != null,
                    "batchable begin stays pending in batch");
            addOne.invoke(frameOne, vertex);
            Object[] one = commands(frameClass, frameOne);
            CompatTestSupport.check(commandsSize(frameClass, frameOne) == 2, "denied command flushes batch then appends raw: " + commandsSize(frameClass, frameOne));
            CompatTestSupport.check(isBatch(one[0]) && one[1] == vertex, "flush order is batch then rawAdd vertex");
            CompatTestSupport.check(getBatch(frameClass, frameOne) == null, "pending batch cleared after flush");
            Object frameArgs = frameClass.getConstructor().newInstance();
            addArgs.invoke(frameArgs, begin, 4.0f, 0f, 0f, 0f);
            addArgs.invoke(frameArgs, vertex, 1f, 2f, 3f, 0f);
            Object[] args = commands(frameClass, frameArgs);
            CompatTestSupport.check(commandsSize(frameClass, frameArgs) == 2 && isBatch(args[0]) && args[1] == vertex,
                    "args overload also degrades to flush plus rawAdd");
            CompatTestSupport.check(getBatch(frameClass, frameArgs) == null, "args overload clears pending batch");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static final class RecordingInstrumentation implements InvocationHandler {
        final List<String> added = new ArrayList<String>();

        @Override
        public Object invoke(final Object proxy, final Method method, final Object[] args) {
            if ("addTransformer".equals(method.getName()) && args != null && args.length > 0
                    && args[0] instanceof ClassFileTransformer) {
                added.add(args[0].getClass().getSimpleName());
                return null;
            }
            Class<?> type = method.getReturnType();
            if (type == boolean.class) return Boolean.FALSE;
            if (type == int.class) return Integer.valueOf(0);
            if (type == long.class) return Long.valueOf(0L);
            return null;
        }
    }

    private static void premainYield() {
        Path mods = CompatTestSupport.newModsDir();
        String[] keys = new String[] {"starsector.galaxy.modsDir", "starsector.galaxy.compat",
                "com.fs.starfarer.settings.paths.logs", "starsector.galaxy.diagnostics.hotspotProbe",
                "starsector.galaxy.hotspotProbe", "starsector.galaxy.kernel", "starsector.galaxy.probe"};
        String[] old = new String[keys.length];
        for (int i = 0; i < keys.length; i++) old[i] = System.getProperty(keys[i]);
        try {
            CompatTestSupport.writeMod(mods, "render.yield", "render.yield", CompatTestSupport.declaration("render.yield",
                    "\"yields\":[\"render.genir-batch\",\"render.frame-probe\"]"));
            CompatTestSupport.writeEnabled(mods, "render.yield");
            Path logsOne = mods.getParent().resolve("premain-one");
            Files.createDirectories(logsOne);
            System.setProperty("starsector.galaxy.modsDir", mods.toAbsolutePath().toString());
            System.setProperty("starsector.galaxy.compat", "default");
            System.setProperty("com.fs.starfarer.settings.paths.logs", logsOne.toAbsolutePath().toString());
            System.setProperty("starsector.galaxy.diagnostics.hotspotProbe", "true");
            System.clearProperty("starsector.galaxy.hotspotProbe");
            System.setProperty("starsector.galaxy.kernel", "off");
            System.clearProperty("starsector.galaxy.probe");
            byte[] frameBefore = resource(FRAME_RES);
            byte[] execBefore = resource(EXECUTOR_RES);
            byte[] vertexBefore = resource(VERTEX_RES);
            if (frameBefore == null || execBefore == null || vertexBefore == null) throw new AssertionError("render bridge classes missing");
            RecordingInstrumentation rec = new RecordingInstrumentation();
            Instrumentation inst = (Instrumentation) Proxy.newProxyInstance(CompatRenderIntegrationTest.class.getClassLoader(),
                    new Class<?>[]{Instrumentation.class}, rec);
            GalaxyAgent.premain(null, inst);
            CompatTestSupport.check(!rec.added.contains("GenirBatchTransformer"), "yielded GenirBatchTransformer not registered");
            CompatTestSupport.check(!rec.added.contains("FrameProbeTransformer") && !rec.added.contains("RenderProbeTransformer"), "yielded render probes not registered");
            CompatTestSupport.check(!rec.added.contains("ContrailRenderTransformer") && !rec.added.contains("ContrailScratchTransformer"), "yielded render-probe transformers not registered");
            CompatTestSupport.check(Arrays.equals(frameBefore, resource(FRAME_RES)), "Frame bytes unchanged");
            CompatTestSupport.check(Arrays.equals(execBefore, resource(EXECUTOR_RES)), "Executor bytes unchanged");
            CompatTestSupport.check(Arrays.equals(vertexBefore, resource(VERTEX_RES)), "VertexInterceptor bytes unchanged");
            String logOne = logText(logsOne);
            CompatTestSupport.check(logOne.contains("COMPAT_TRANSFORMER_SKIPPED id=GenirBatchTransformer reason=YIELDED_TO_MOD:render.yield"), "genir skip logged");
            CompatTestSupport.check(logOne.contains("COMPAT_TRANSFORMER_SKIPPED id=FrameProbeTransformer reason=YIELDED_TO_MOD:render.yield"), "frame probe skip logged");
            CompatTestSupport.check(logOne.contains("COMPAT_TRANSFORMER_SKIPPED id=RenderProbeTransformer reason=YIELDED_TO_MOD:render.yield"), "render probe skip logged");
            CompatTestSupport.check(logOne.contains("COMPAT_FEATURE render.frame-probe=YIELDED_TO_MOD:render.yield"), "frame-probe effective state");
            CompatTestSupport.check(logOne.contains("diagnostics.hotspotProbe=true"), "explicit diagnostics probe was on yet yielded");
            CompatTestSupport.check(!logOne.contains("genir batch frame patch"), "skipped genir transformer never patched");
            CompatTestSupport.writeMod(mods, "probe.yield", "probe.yield", CompatTestSupport.declaration("probe.yield",
                    "\"yields\":[\"render.frame-probe\"]"));
            CompatTestSupport.writeEnabled(mods, "render.yield", "probe.yield");
            Path logsTwo = mods.getParent().resolve("premain-two");
            Files.createDirectories(logsTwo);
            System.setProperty("com.fs.starfarer.settings.paths.logs", logsTwo.toAbsolutePath().toString());
            System.clearProperty("starsector.galaxy.diagnostics.hotspotProbe");
            RecordingInstrumentation recTwo = new RecordingInstrumentation();
            Instrumentation instTwo = (Instrumentation) Proxy.newProxyInstance(CompatRenderIntegrationTest.class.getClassLoader(),
                    new Class<?>[]{Instrumentation.class}, recTwo);
            GalaxyAgent.premain(null, instTwo);
            CompatTestSupport.check(!recTwo.added.contains("FrameProbeTransformer") && !recTwo.added.contains("RenderProbeTransformer"),
                    "render.frame-probe yield does not auto-enable probes");
            CompatTestSupport.check(!recTwo.added.contains("GenirBatchTransformer"), "genir yield still skips transformer");
            String logTwo = logText(logsTwo);
            CompatTestSupport.check(logTwo.contains("diagnostics.hotspotProbe=false"), "default diagnostics probe remains off");
            CompatTestSupport.check(logTwo.contains("COMPAT_FEATURE render.frame-probe=YIELDED_TO_MOD:probe.yield"), "frame-probe yield reported without enabling");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            for (int i = 0; i < keys.length; i++) {
                if (old[i] == null) System.clearProperty(keys[i]);
                else System.setProperty(keys[i], old[i]);
            }
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void kindsUnresolvedLog() {
        Path mods = CompatTestSupport.newModsDir();
        Path work = null;
        try {
            work = Files.createTempDirectory("galaxy-kinds-probe-");
            Path src = work.resolve("src");
            Path stubs = work.resolve("stubs");
            Files.createDirectories(src.resolve("com/genir/renderer/bridge/interfaces"));
            Files.createDirectories(stubs);
            Path source = src.resolve("com/genir/renderer/bridge/interfaces/GLCommand.java");
            Files.write(source, "package com.genir.renderer.bridge.interfaces; public interface GLCommand {}\n".getBytes(StandardCharsets.UTF_8));
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) throw new AssertionError("system JavaCompiler unavailable");
            int rc = compiler.run(null, null, null, "-proc:none", "-d", stubs.toString(), source.toString());
            CompatTestSupport.check(rc == 0, "stub GLCommand compile failed");
            Path classesDir = Paths.get(perf.galaxy.render.GenirCommandBatcher.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
            Path testClassesDir = Paths.get(KindsUnresolvedProbeMain.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
            Path logDir = work.resolve("logs");
            Files.createDirectories(logDir);
            Path java = Paths.get(System.getProperty("java.home"), "bin", "java.exe");
            String cp = testClassesDir + File.pathSeparator + classesDir + File.pathSeparator + stubs;
            List<String> command = new ArrayList<String>();
            command.add(Files.isRegularFile(java) ? java.toString() : "java");
            command.add("-Dcom.fs.starfarer.settings.paths.logs=" + logDir.toAbsolutePath());
            command.add("-cp");
            command.add(cp);
            command.add("perf.galaxy.compat.KindsUnresolvedProbeMain");
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            String output;
            try (InputStream input = process.getInputStream()) {
                output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            int exit = process.waitFor();
            if (exit != 0) throw new AssertionError("kinds probe exit=" + exit + " output=" + output);
            CompatTestSupport.check(output.contains("KINDS_PROBE_DONE"), "kinds probe marker: " + output);
            String log = logText(logDir);
            CompatTestSupport.check(log.contains("GENIR_BATCH kinds=UNRESOLVED missing=") && log.contains("fallback=passthrough"), "Kinds failure logged: " + log);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatTestSupport.cleanup(mods);
            CompatTestSupport.deleteTree(work);
        }
    }

    private static Object glField(final Class<?> gl11, final String name) throws Exception {
        Field field = gl11.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static boolean isBatch(final Object value) {
        return value != null && "perf.galaxy.render.GenirBatchCommand".equals(value.getClass().getName());
    }

    private static int commandsSize(final Class<?> frameClass, final Object frame) throws Exception {
        Field field = frameClass.getDeclaredField("commandsSize");
        field.setAccessible(true);
        return field.getInt(frame);
    }

    private static Object[] commands(final Class<?> frameClass, final Object frame) throws Exception {
        Field field = frameClass.getDeclaredField("commands");
        field.setAccessible(true);
        return (Object[]) field.get(frame);
    }

    private static Object getBatch(final Class<?> frameClass, final Object frame) throws Exception {
        return frameClass.getMethod("ssoptimizer$getBatch").invoke(frame);
    }

    private static String logText(final Path logDir) throws Exception {
        Path file = logDir.resolve("galaxy-agent.log");
        if (!Files.isRegularFile(file)) throw new AssertionError("galaxy-agent.log missing in " + logDir);
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static byte[] resource(final String name) throws Exception {
        try (InputStream input = ClassLoader.getSystemResourceAsStream(name)) {
            if (input == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }
}
