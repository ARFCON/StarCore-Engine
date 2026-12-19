package perf.galaxy.test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import perf.galaxy.agent.MiscNormalizeAnglePatcher;

public final class MiscNormalizeAnglePatcherTest {
    private MiscNormalizeAnglePatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("math: Misc.normalizeAngle patch injects FastMath", MiscNormalizeAnglePatcherTest::patch);
    }

    private static void patch() {
        try (InputStream input = MiscNormalizeAnglePatcherTest.class.getClassLoader()
                .getResourceAsStream("com/fs/starfarer/api/util/Misc.class")) {
            check(input != null, "Misc.class not on test classpath");
            byte[] before = input.readAllBytes();
            byte[] after = MiscNormalizeAnglePatcher.patch(before);
            check(after != null, "Misc.normalizeAngle not patched");
            check(new String(after, StandardCharsets.ISO_8859_1).contains("perf/galaxy/math/FastMath"), "FastMath call missing");
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
