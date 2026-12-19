package perf.galaxy.test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import perf.galaxy.agent.StatMutationPatcher;

public final class StatMutationPatcherTest {
    private StatMutationPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("stat: MutableStat generation bridge injected", StatMutationPatcherTest::patch);
    }

    private static void patch() {
        try (InputStream input = StatMutationPatcherTest.class.getClassLoader()
                .getResourceAsStream("com/fs/starfarer/api/combat/MutableStat.class")) {
            check(input != null, "MutableStat.class not on test classpath");
            byte[] after = StatMutationPatcher.patch(input.readAllBytes());
            check(after != null, "MutableStat not patched");
            String out = new String(after, StandardCharsets.ISO_8859_1);
            check(out.contains("perf/galaxy/stat/StatMutationBridge"), "bridge interface missing");
            check(out.contains("ssoptimizer$getMutationGeneration"), "generation method missing");
            check(out.contains("perf/galaxy/stat/StatMutationSupport"), "write helper missing");
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
