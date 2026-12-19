package perf.galaxy.test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import perf.galaxy.agent.FleetFrameClockTransformer;

public final class FleetFrameClockTransformerTest {
    private FleetFrameClockTransformerTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fleet: CampaignEngine frame clock injected", FleetFrameClockTransformerTest::patch);
    }

    private static void patch() {
        try (InputStream input = FleetFrameClockTransformerTest.class.getClassLoader()
                .getResourceAsStream("com/fs/starfarer/campaign/CampaignEngine.class")) {
            check(input != null, "CampaignEngine.class not on test classpath");
            byte[] after = FleetFrameClockTransformer.patch(input.readAllBytes());
            check(after != null, "CampaignEngine.advance not patched");
            check(new String(after, StandardCharsets.ISO_8859_1).contains("perf/galaxy/fleet/CampaignFrameClock"), "frame clock call missing");
        } catch (java.io.IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
