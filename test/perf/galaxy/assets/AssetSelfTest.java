package perf.galaxy.assets;

import perf.galaxy.test.TestRunner;

/** Standalone entry point for running the assets tests without the full TestMain. */
public final class AssetSelfTest {
    private AssetSelfTest() {
    }

    public static void main(final String[] args) {
        TestRunner runner = new TestRunner();
        AssetsTest.register(runner);
        if (runner.finish() != 0) {
            System.exit(1);
        }
    }
}
