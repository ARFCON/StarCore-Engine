package perf.galaxy.assets;

import perf.galaxy.test.TestRunner;

/** Offline unit tests for the W5 self-developed asset/VRAM/cache foundation. */
public final class AssetsTest {
    private AssetsTest() {
    }

    public static void register(final TestRunner runner) {
        AssetCacheStoreTest.register(runner);
        TextureResidencyTest.register(runner);
        LaunchIndexTest.register(runner);
        ScriptCacheTest.register(runner);
        NormalMapCacheTest.register(runner);
        FontBridgeTest.register(runner);
    }
}
