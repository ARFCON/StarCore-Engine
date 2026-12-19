package perf.galaxy.test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import perf.galaxy.index.StatIndex;

public final class StatIndexTest {
    private StatIndexTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("stat index: parse and configuration safety", StatIndexTest::config);
        runner.run("stat index: mask bits and token lifecycle", StatIndexTest::masksAndTokens);
        runner.run("stat index: reindex reflection and watched keys", StatIndexTest::reindex);
        runner.run("stat index: live order, count and immutability", StatIndexTest::liveSnapshot);
        runner.run("stat index: counters, diagnostics and errors", StatIndexTest::counters);
        runner.run("stat index: weak cleanup and compaction", StatIndexTest::weakCompaction);
    }

    private static void config() {
        Set<String> keys = StatIndex.parseKeys(" alpha , beta,,alpha ");
        check(keys.equals(new HashSet<String>(Arrays.asList("alpha", "beta"))), "parseKeys trimming/dedup");
        final StatIndex index = new StatIndex(true, " alpha, beta ");
        check(index.isEnabled(), "enabled flag");
        check(index.watchedKeys().equals(new HashSet<String>(Arrays.asList("alpha", "beta"))), "watched keys");
        boolean threw = false;
        try {
            index.watchedKeys().add("gamma");
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        check(threw, "watched keys unmodifiable");
        FakeStat stat = new FakeStat();
        index.touch(null, "alpha", StatIndex.TABLE_FLAT);
        index.touch(stat, null, StatIndex.TABLE_FLAT);
        index.touch(stat, "alpha", 0);
        index.touch(stat, "unwatched", StatIndex.TABLE_FLAT);
        check(index.live("alpha").isEmpty() && index.liveCount("alpha") == 0, "no-op invalid inputs");
        check(index.live("unwatched").isEmpty(), "unwatched key ignored");
        final StatIndex disabled = new StatIndex(false, "alpha");
        disabled.touch(stat, "alpha", StatIndex.TABLE_FLAT);
        disabled.untouch(stat, "alpha", StatIndex.TABLE_ALL);
        disabled.untouchAll(stat);
        disabled.reindex(stat);
        check(disabled.live("alpha").isEmpty() && disabled.liveCount("alpha") == 0, "disabled index no-op");
        check(disabled.slotCount("alpha") == 0 && disabled.slotCount(null) == 0, "disabled slot count");
        check(index.startupLine().contains("enabled=true") && new StatIndex(true, "").startupLine().contains("WARN"), "startup warnings");
        check(disabled.startupLine().contains("gated-off"), "disabled startup line");
    }

    private static void masksAndTokens() {
        final StatIndex index = new StatIndex(true, "k");
        FakeStat stat = new FakeStat();
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1 && index.live("k").get(0) == stat, "touch flat");
        check(index.slotCount("k") == 1, "one slot");
        index.touch(stat, "k", StatIndex.TABLE_PERCENT);
        check(index.liveCount("k") == 1 && index.slotCount("k") == 1, "mask extension no new slot");
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1, "idempotent touch");
        index.untouch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1, "percent table still holds key");
        index.untouch(stat, "k", StatIndex.TABLE_PERCENT);
        check(index.liveCount("k") == 0 && index.live("k").isEmpty(), "all tables dropped");
        check(index.slotCount("k") == 1, "mask zero keeps slot for revival");
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1 && index.slotCount("k") == 1, "revival reuses slot/token");
        index.untouchAll(stat);
        check(index.liveCount("k") == 0, "untouchAll removes entry");
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1 && index.live("k").size() == 1, "no duplicate after untouchAll/touch");
        check(index.slotCount("k") == 2, "new slot after untouchAll");
        index.untouch(stat, "k", StatIndex.TABLE_MULT);
        check(index.liveCount("k") == 1, "untouch unrelated table is no-op");
        index.touch(stat, "k", StatIndex.TABLE_FLAT | StatIndex.TABLE_MULT);
        check(index.liveCount("k") == 1, "combined mask still single live");
        index.untouch(stat, "k", StatIndex.TABLE_FLAT);
        check(index.liveCount("k") == 1, "mult bit keeps live");
        index.untouch(stat, "k", StatIndex.TABLE_MULT);
        check(index.liveCount("k") == 0, "mult bit cleared");
    }

    private static void reindex() {
        final StatIndex index = new StatIndex(true, "k1,k2,k3");
        FakeStat stat = new FakeStat();
        stat.flat.put("k1", "flat");
        stat.percent.put("k2", "percent");
        stat.flat.put("ignored", "flat");
        index.reindex(stat);
        check(index.liveCount("k1") == 1 && index.live("k1").get(0) == stat, "reindex flat");
        check(index.liveCount("k2") == 1 && index.live("k2").get(0) == stat, "reindex percent");
        check(index.live("k3").isEmpty() && index.live("ignored").isEmpty(), "reindex absent/unwatched");
        stat.flat.remove("k1");
        stat.mult.put("k1", "mult");
        stat.percent.put("k3", "percent");
        index.reindex(stat);
        check(index.liveCount("k1") == 1 && index.liveCount("k3") == 1, "reindex updates masks");
        index.untouch(stat, "k1", StatIndex.TABLE_FLAT);
        check(index.liveCount("k1") == 1, "stale flat bit untouch is safe");
        index.untouch(stat, "k1", StatIndex.TABLE_MULT);
        check(index.live("k1").isEmpty(), "mult removal unregisters");
        stat.percent.remove("k2");
        index.reindex(stat);
        check(index.live("k2").isEmpty() && index.liveCount("k3") == 1, "reindex removes cleared key");
        index.untouchAll(stat);
        check(index.liveCount("k3") == 0, "untouchAll clears all keys");
    }

    private static void liveSnapshot() {
        final StatIndex index = new StatIndex(true, "k");
        FakeStat first = new FakeStat();
        FakeStat second = new FakeStat();
        index.touch(first, "k", StatIndex.TABLE_FLAT);
        index.touch(second, "k", StatIndex.TABLE_FLAT);
        List<Object> live = index.live("k");
        check(live.size() == 2 && live.get(0) == first && live.get(1) == second, "registration order");
        boolean threw = false;
        try {
            live.add(new Object());
        } catch (UnsupportedOperationException expected) {
            threw = true;
        }
        check(threw, "live snapshot unmodifiable");
        check(index.liveCount("k") == 2, "liveCount");
        check(index.live(null).isEmpty() && index.liveCount(null) == 0, "null key safe");
    }

    private static void counters() {
        final StatIndex index = new StatIndex(true, "k,k2");
        FakeStat stat = new FakeStat();
        stat.flat.put("k", "flat");
        stat.percent.put("k2", "percent");
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        index.touch(stat, "k", StatIndex.TABLE_FLAT);
        index.touch(stat, "k", StatIndex.TABLE_PERCENT);
        index.untouch(stat, "k", StatIndex.TABLE_FLAT);
        index.live("k");
        index.liveCount("k");
        index.untouchAll(stat);
        index.reindex(stat);
        long[] c = index.takeCounters();
        check(c.length == 9, "counter array length");
        check(c[0] == 3 && c[1] == 2, "touch and hit counters: " + Arrays.toString(c));
        check(c[2] == 1 && c[3] == 1 && c[4] == 1, "untouch/untouchAll/reindex counters: " + Arrays.toString(c));
        check(c[5] == 1 && c[6] == 1 && c[7] == 0 && c[8] == 0, "live/compact/err counters: " + Arrays.toString(c));
        long[] cleared = index.takeCounters();
        for (long value : cleared) {
            check(value == 0, "takeCounters clears");
        }
        check(index.takeCountersLine().startsWith("index.touch=0") && index.countersLine().startsWith("[statindex] touch="), "counter lines");
        index.reindex(new Object());
        long[] afterErr = index.takeCounters();
        check(afterErr[8] == 1, "reindex on unsupported object counts err: " + Arrays.toString(afterErr));
        check(index.startupLine().contains("reflect=FAILED"), "startup reflects resolve failure: " + index.startupLine());
        final StatIndex ok = new StatIndex(true, "k");
        FakeStat good = new FakeStat();
        ok.touch(good, "k", StatIndex.TABLE_FLAT);
        check(ok.startupLine().contains("equals=pending"), "equals probe pending before reindex");
        ok.reindex(good);
        check(ok.startupLine().contains("equals=identity-ok"), "equals probe identity after reindex");
    }

    private static void weakCompaction() {
        final StatIndex index = new StatIndex(true, "wk");
        List<WeakReference<Object>> refs = touchEphemeral(index, 10);
        check(index.liveCount("wk") == 10, "ten live stats");
        for (WeakReference<Object> ref : refs) {
            awaitCleared(ref);
        }
        boolean allCleared = true;
        for (WeakReference<Object> ref : refs) {
            allCleared &= ref.get() == null;
        }
        check(allCleared, "ephemeral stats must be collectable");
        check(index.live("wk").isEmpty(), "dead slots filtered from live");
        check(index.slotCount("wk") == 0, "stale compaction removes empty list");
        long[] c = index.takeCounters();
        check(c[5] >= 1 && c[7] >= 1 && c[8] == 0, "live+compact counters, no err: " + Arrays.toString(c));
    }

    private static List<WeakReference<Object>> touchEphemeral(StatIndex index, int count) {
        List<WeakReference<Object>> refs = new ArrayList<WeakReference<Object>>(count);
        for (int i = 0; i < count; i++) {
            FakeStat stat = new FakeStat();
            index.touch(stat, "wk", StatIndex.TABLE_FLAT);
            refs.add(new WeakReference<Object>(stat));
        }
        return refs;
    }

    private static void awaitCleared(WeakReference<?> ref) {
        for (int attempt = 0; attempt < 300 && ref.get() != null; attempt++) {
            System.gc();
            try {
                Thread.sleep(10L);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                break;
            }
            byte[][] pressure = new byte[8][];
            for (int i = 0; i < pressure.length; i++) {
                pressure[i] = new byte[64 * 1024];
            }
        }
    }

    public static final class FakeStat {
        public final Map<String, String> flat = new HashMap<String, String>();
        public final Map<String, String> percent = new HashMap<String, String>();
        public final Map<String, String> mult = new HashMap<String, String>();

        public Map<String, String> getFlatMods() {
            return flat;
        }

        public Map<String, String> getPercentMods() {
            return percent;
        }

        public Map<String, String> getMultMods() {
            return mult;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
