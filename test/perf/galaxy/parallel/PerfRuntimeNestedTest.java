package perf.galaxy.parallel;

import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.test.TestRunner;

public final class PerfRuntimeNestedTest {
    private PerfRuntimeNestedTest() { }

    public static void register(final TestRunner runner) {
        runner.run("perf runtime: nested forEachCatching inside worker does not clobber outer", PerfRuntimeNestedTest::nestedCatching);
        runner.run("perf runtime: first failure stops later items", PerfRuntimeNestedTest::firstFailure);
    }

    private static void nestedCatching() {
        AtomicInteger outer = new AtomicInteger();
        AtomicInteger inner = new AtomicInteger();
        Throwable failure = PerfRuntime.forEachCatching("test-outer", 4000, 1, 1, index -> {
            outer.incrementAndGet();
            if ((index & 511) == 0) {
                Throwable nested = PerfRuntime.forEachCatching("test-inner", 8, 1, 1, value -> inner.incrementAndGet());
                if (nested != null) throw new RuntimeException(nested);
            }
        });
        if (failure != null) throw new AssertionError("outer failure " + failure);
        if (outer.get() != 4000) throw new AssertionError("outer count " + outer.get());
        if (inner.get() != 64) throw new AssertionError("inner count " + inner.get());
    }

    private static void firstFailure() {
        AtomicInteger seen = new AtomicInteger();
        Throwable failure = PerfRuntime.forEachCatching("test-fail", 4000, 1, 1, index -> {
            seen.incrementAndGet();
            if (index == 100) throw new IllegalStateException("boom");
        });
        if (!(failure instanceof IllegalStateException)) throw new AssertionError("failure missing");
        if (seen.get() >= 4000) throw new AssertionError("did not stop");
    }
}
