package perf.galaxy.render;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.lwjgl.util.vector.Vector2f;
import perf.galaxy.agent.ContrailScratchTransformer;
import perf.galaxy.parallel.ContrailScratch;
import perf.galaxy.test.TestRunner;

public final class ContrailScratchRegressionTest {
    private ContrailScratchRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("contrail scratch: transformer patch idempotent", ContrailScratchRegressionTest::transformerPatch);
        runner.run("contrail scratch: zero and copy ring values", ContrailScratchRegressionTest::ringValues);
    }

    private static void transformerPatch() {
        try {
            byte[] original = gameClass("com.fs.starfarer.campaign.fleet.ContrailEngineV2");
            if (original == null) throw new AssertionError("missing ContrailEngineV2");
            byte[] once = ContrailScratchTransformer.patch(original);
            if (once == null) throw new AssertionError("patch returned null");
            byte[] twice = ContrailScratchTransformer.patch(once);
            if (twice != null) throw new AssertionError("patch not idempotent");
        } catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static void ringValues() {
        Vector2f zero = ContrailScratch.zero();
        if (zero.x != 0.0f || zero.y != 0.0f) throw new AssertionError("zero");
        Vector2f source = new Vector2f(3.5f, -2.25f);
        Vector2f copy = ContrailScratch.copy(source);
        if (copy.x != 3.5f || copy.y != -2.25f) throw new AssertionError("copy");
        if (copy == zero) throw new AssertionError("ring slot reused too early");
    }

    private static byte[] gameClass(final String name) throws Exception {
        InputStream in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class");
        if (in == null) return null;
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }
}
