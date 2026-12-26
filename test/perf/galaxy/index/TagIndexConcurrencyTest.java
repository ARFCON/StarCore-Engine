package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.lang.reflect.Proxy;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;
import perf.galaxy.test.TestRunner;

/** Regression guard for TagIndex.scan concurrency during parallel fleet/entity advance. */
public final class TagIndexConcurrencyTest {
    private TagIndexConcurrencyTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("tag index: transient concurrent modification is retried", TagIndexConcurrencyTest::retry);
        runner.run("tag index: exhausted retries return empty snapshot", TagIndexConcurrencyTest::exhausted);
    }

    private static void retry() {
        final SectorEntityToken token = token("wanted");
        final int[] attempts = {0};
        final Supplier<List<SectorEntityToken>> source = () -> {
            attempts[0]++;
            if (attempts[0] == 1) return new ThrowingList();
            return new ArrayList<SectorEntityToken>(Arrays.asList(null, token));
        };
        final List<SectorEntityToken> result = TagIndex.scanWithRetry(source, "wanted");
        check(attempts[0] == 2, "expected one retry, attempts=" + attempts[0]);
        check(result.size() == 1 && result.get(0) == token, "retry should return matching entity");
    }

    private static void exhausted() {
        final int[] attempts = {0};
        final Supplier<List<SectorEntityToken>> source = () -> {
            attempts[0]++;
            return new ThrowingList();
        };
        final List<SectorEntityToken> result = TagIndex.scanWithRetry(source, "wanted");
        check(result.isEmpty(), "exhausted retries must not throw or return partial data");
        check(attempts[0] == TagIndex.SCAN_ATTEMPTS, "expected bounded attempts=" + attempts[0]);
        check(TagIndex.scanWithRetry(() -> null, "wanted").isEmpty(), "null source returns empty");
    }

    private static final class ThrowingList extends AbstractList<SectorEntityToken> {
        @Override
        public SectorEntityToken get(final int index) {
            throw new ConcurrentModificationException("simulated live list mutation");
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public Iterator<SectorEntityToken> iterator() {
            throw new ConcurrentModificationException("simulated live list mutation");
        }
    }

    private static SectorEntityToken token(final String tag) {
        return (SectorEntityToken) Proxy.newProxyInstance(
                TagIndexConcurrencyTest.class.getClassLoader(),
                new Class<?>[] { SectorEntityToken.class },
                (proxy, method, args) -> {
                    if ("hasTag".equals(method.getName()) && args != null && args.length == 1) {
                        return Boolean.valueOf(tag.equals(args[0]));
                    }
                    if ("toString".equals(method.getName())) return "proxy:" + tag;
                    return null;
                });
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
