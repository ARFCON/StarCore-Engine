package perf.galaxy.test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import perf.galaxy.agent.FleetMembershipVersionPatcher;

public final class FleetMembershipVersionPatcherTest {
    private FleetMembershipVersionPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fleet: FleetData membership version injected", FleetMembershipVersionPatcherTest::patch);
    }

    private static void patch() {
        try (InputStream input = FleetMembershipVersionPatcherTest.class.getClassLoader()
                .getResourceAsStream("com/fs/starfarer/campaign/fleet/FleetData.class")) {
            check(input != null, "FleetData.class not on test classpath");
            byte[] after = FleetMembershipVersionPatcher.patch(input.readAllBytes());
            check(after != null, "FleetData not patched");
            String out = new String(after, StandardCharsets.ISO_8859_1);
            check(out.contains("perf/galaxy/fleet/FleetMembershipVersionBridge"), "bridge missing");
            check(out.contains("ssoptimizer$getMembershipVersion"), "version getter missing");
            check(out.contains("ssoptimizer$membershipVersion"), "version field missing");
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
