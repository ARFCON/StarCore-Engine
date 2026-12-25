package perf.galaxy.render;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import perf.galaxy.agent.MociRenderGuardTransformer;
import perf.galaxy.test.TestRunner;

public final class MociRenderGuardRegressionTest {
    private static final String CLASS_NAME = "perf.galaxy.render.Moci_MeleeHitEffects$SparkRenderer";
    private static final String RESOURCE = "perf/galaxy/render/Moci_MeleeHitEffects$SparkRenderer.class";

    private MociRenderGuardRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("moci render guard: throwable contained and renderer disabled", MociRenderGuardRegressionTest::containsFailure);
        runner.run("moci render guard: patch is idempotent", MociRenderGuardRegressionTest::idempotent);
    }

    private static void containsFailure() {
        try {
            byte[] original = resource();
            byte[] patched = MociRenderGuardTransformer.patch(original);
            if (patched == null) throw new AssertionError("patch returned null");
            String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
            System.setProperty("com.fs.starfarer.settings.paths.logs", System.getProperty("java.io.tmpdir"));
            try {
                Class<?> type = new Definer().define(CLASS_NAME, patched);
                Object instance = type.getDeclaredConstructor().newInstance();
                Method render = type.getMethod("render", Object.class, Object.class);
                try {
                    render.invoke(instance, new Object[] {null, null});
                } catch (InvocationTargetException failure) {
                    throw new AssertionError("render throwable escaped: " + failure.getCause());
                }
                render.invoke(instance, new Object[] {null, null});
                int calls = type.getField("calls").getInt(null);
                if (calls != 1) throw new AssertionError("calls=" + calls);
                Method cleanup = type.getMethod("cleanup");
                try {
                    cleanup.invoke(instance);
                } catch (InvocationTargetException failure) {
                    throw new AssertionError("cleanup throwable escaped: " + failure.getCause());
                }
                int cleanups = type.getField("cleanups").getInt(null);
                if (cleanups != 1) throw new AssertionError("cleanups=" + cleanups);
            } finally {
                if (oldLogs == null) System.clearProperty("com.fs.starfarer.settings.paths.logs");
                else System.setProperty("com.fs.starfarer.settings.paths.logs", oldLogs);
            }
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void idempotent() {
        try {
            byte[] patched = MociRenderGuardTransformer.patch(resource());
            if (patched == null) throw new AssertionError("first patch returned null");
            if (MociRenderGuardTransformer.patch(patched) != null) throw new AssertionError("second patch not null");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static byte[] resource() throws Exception {
        InputStream in = MociRenderGuardRegressionTest.class.getClassLoader().getResourceAsStream(RESOURCE);
        if (in == null) throw new AssertionError("missing fixture " + RESOURCE);
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = stream.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }

    private static final class Definer extends ClassLoader {
        Definer() { super(MociRenderGuardRegressionTest.class.getClassLoader()); }

        Class<?> define(final String name, final byte[] bytes) {
            return defineClass(name, bytes, 0, bytes.length);
        }
    }
}
