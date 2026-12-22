package perf.galaxy.campaign;

import perf.galaxy.batch.FrameBatch;
import perf.galaxy.test.TestRunner;

/** W4 R1: frameBatch=false disables all aggressive campaign batch entry points. */
public final class W4FrameBatchCampaignTest {
    private W4FrameBatchCampaignTest() { }

    public static void register(final TestRunner runner) {
        runner.run("w4 campaign: frameBatch=false disables aggressive batch enabled gates", W4FrameBatchCampaignTest::frameBatchOff);
    }

    private static void frameBatchOff() {
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAggressive = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        try {
            System.setProperty("starsector.galaxy.frameBatch", "false");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            check(!FrameBatch.enabled(), "frameBatch switch should be off");
            check(!AggressiveFleetBatch.enabled(), "aggressive fleet batch disabled with frameBatch=false");
            check(!AggressivePeopleBatch.enabled(), "aggressive people batch disabled with frameBatch=false");
            check(!AggressiveFactionBatch.enabled(), "aggressive faction batch disabled with frameBatch=false");
            check(!AggressiveMarketBatch.enabled(), "aggressive market batch disabled with frameBatch=false");
            check(!AggressiveEntityBatch.enabled(), "aggressive entity batch disabled with frameBatch=false");
        } finally {
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAggressive);
        }
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
