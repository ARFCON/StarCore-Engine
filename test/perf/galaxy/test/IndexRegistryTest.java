package perf.galaxy.test;

import java.util.List;
import perf.galaxy.index.IndexRegistry;

public final class IndexRegistryTest {
    private IndexRegistryTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("index: registry default entries", IndexRegistryTest::defaults);
        runner.run("index: registry immutable snapshot", IndexRegistryTest::snapshot);
        runner.run("index: duplicate id rejected", IndexRegistryTest::duplicate);
    }

    private static void defaults() {
        check(IndexRegistry.size() >= 8, "expected default indexes");
        check(IndexRegistry.get("entity-id") != null, "entity-id index missing");
        check(IndexRegistry.get("stat-key") != null, "stat-key index missing");
        check("infrastructure".equals(IndexRegistry.get("fast-contains").getStatus()), "fast-contains status");
    }

    private static void snapshot() {
        List<IndexRegistry.Entry> snapshot = IndexRegistry.snapshot();
        try {
            snapshot.add(snapshot.get(0));
            throw new AssertionError("snapshot must be immutable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }

    private static void duplicate() {
        try {
            IndexRegistry.register("entity-id", "Duplicate", "duplicate", "x");
            throw new AssertionError("duplicate id must be rejected");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
