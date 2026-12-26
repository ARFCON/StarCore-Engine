package perf.galaxy.index;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.util.container.repo.ObjectRepository;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import perf.galaxy.test.TestRunner;

public final class LocationEntityMapTest {
    private LocationEntityMapTest() { }

    public static void register(final TestRunner runner) {
        runner.run("location entity map: exact/folded lookup and cache invalidation", LocationEntityMapTest::lookupCache);
        runner.run("location entity map: conflicting folded key degrades", LocationEntityMapTest::degraded);
        runner.run("location entity map: many puts before first lookup remain visible", LocationEntityMapTest::bulkPut);
        runner.run("location entity map: clear resets cache and entries", LocationEntityMapTest::clearCache);
        runner.run("location entity map: concurrent put/lookup/remove stay consistent", LocationEntityMapTest::concurrentMap);
        runner.run("entity lookup: legacy/stillContained safe under concurrent mutation", LocationEntityMapTest::concurrentLookup);
        runner.run("entity lookup: buildIndex safe under concurrent BaseLocation mutation", LocationEntityMapTest::concurrentBuildIndex);
        runner.run("entity lookup: containsInLocation safe under concurrent BaseLocation mutation", LocationEntityMapTest::concurrentContains);
    }

    private static void lookupCache() {
        LocationEntityMap map = new LocationEntityMap(4);
        SectorEntityToken a = entity("Alpha");
        SectorEntityToken b = entity("Beta");
        map.put("Alpha", a);
        if (map.lookup("Alpha") != a) throw new AssertionError("exact");
        if (map.lookup("alpha") != a) throw new AssertionError("folded");
        map.put("Beta", b);
        if (map.lookup("beta") != b) throw new AssertionError("folded b");
        if (map.lookup("Alpha") != a) throw new AssertionError("cache invalidation");
        map.removeEntity(a);
        if (map.lookup("Alpha") != null || map.lookup("alpha") != null) throw new AssertionError("remove");
        if (map.lookup("Beta") != b) throw new AssertionError("remove unrelated");
    }

    private static void degraded() {
        LocationEntityMap map = new LocationEntityMap(4);
        SectorEntityToken a = entity("a");
        SectorEntityToken b = entity("b");
        map.put("Same", a);
        map.put("same", b);
        if (map.isHealthy()) throw new AssertionError("conflict not degraded");
    }

    private static void clearCache() {
        LocationEntityMap map = new LocationEntityMap(4);
        SectorEntityToken a = entity("Alpha");
        SectorEntityToken b = entity("Beta");
        map.put("Alpha", a);
        if (map.lookup("alpha") != a) throw new AssertionError("pre-clear lookup");
        map.clear();
        if (map.lookup("Alpha") != null || map.lookup("alpha") != null) throw new AssertionError("clear stale cache");
        map.put("Beta", b);
        if (map.lookup("beta") != b) throw new AssertionError("post-clear put");
    }

    private static void bulkPut() {
        LocationEntityMap map = new LocationEntityMap(128);
        for (int i = 0; i < 100; i++) map.put("id" + i, entity("id" + i));
        for (int i = 0; i < 100; i++) {
            SectorEntityToken hit = map.lookup("id" + i);
            if (hit == null || !("id" + i).equals(hit.getId())) throw new AssertionError("bulk miss " + i);
        }
    }

    private static void concurrentMap() {
        final int threads = 8;
        final int perThread = 150;
        final LocationEntityMap map = new LocationEntityMap(threads * perThread);
        final List<List<SectorEntityToken>> created = new ArrayList<List<SectorEntityToken>>();
        for (int t = 0; t < threads; t++) created.add(Collections.synchronizedList(new ArrayList<SectorEntityToken>()));
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<Future<?>>();
        for (int t = 0; t < threads; t++) {
            final int thread = t;
            futures.add(pool.submit(() -> {
                await(start);
                for (int i = 0; i < perThread; i++) {
                    String key = "T" + thread + "-" + i;
                    SectorEntityToken e = entity(key);
                    map.put(key, e);
                    created.get(thread).add(e);
                    if (map.lookup(key) != e) throw new AssertionError("lookup after put " + key);
                    if (map.get(key) != e) throw new AssertionError("get after put " + key);
                    if (!map.containsKey(key)) throw new AssertionError("containsKey " + key);
                    if (!map.containsEntity(e)) throw new AssertionError("containsEntity " + key);
                }
            }));
        }
        start.countDown();
        awaitFutures(futures);
        check(map.isHealthy(), "unique concurrent puts must keep map healthy");
        check(map.size() == threads * perThread, "all entries present: " + map.size());
        for (int t = 0; t < threads; t++) {
            for (int i = 0; i < perThread; i++) {
                String key = "T" + t + "-" + i;
                SectorEntityToken e = map.lookup(key);
                if (e == null || !key.equals(e.getId())) throw new AssertionError("missing " + key);
            }
        }
        CountDownLatch removeStart = new CountDownLatch(1);
        List<Future<?>> removals = new ArrayList<Future<?>>();
        for (int t = 0; t < threads; t++) {
            final int thread = t;
            removals.add(pool.submit(() -> {
                await(removeStart);
                List<SectorEntityToken> own = created.get(thread);
                for (int i = 0; i < own.size(); i++) {
                    SectorEntityToken e = own.get(i);
                    String key = "T" + thread + "-" + i;
                    boolean removed = (i % 2 == 0) ? map.removeEntity(e) : (map.remove(key) == e);
                    if (!removed) throw new AssertionError("remove failed " + key);
                    if (map.lookup(key) != null) throw new AssertionError("stale lookup " + key);
                    if (map.containsKey(key)) throw new AssertionError("stale containsKey " + key);
                    if (map.containsEntity(e)) throw new AssertionError("stale containsEntity " + key);
                }
            }));
        }
        removeStart.countDown();
        awaitFutures(removals);
        pool.shutdownNow();
        check(map.isEmpty() && map.size() == 0, "all entries removed");
        check(map.lookup("T0-0") == null, "lookup after removals");
    }

    private static void concurrentLookup() {
        BaseLocation location;
        try {
            location = allocateLocation();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
        final SectorEntityToken stable = entity("Stable", location);
        location.addObject(stable);
        final LocationEntityMap degradedMap = new LocationEntityMap(8);
        degradedMap.put("Stable", stable);
        degradedMap.put("Dup", entity("Dup1", location));
        degradedMap.put("dup", entity("Dup2", location));
        check(!degradedMap.isHealthy(), "map should be degraded to exercise legacy path");
        final AtomicBoolean stop = new AtomicBoolean();
        final int slots = 32;
        final SectorEntityToken[] dynamic = new SectorEntityToken[slots];
        for (int i = 0; i < slots; i++) dynamic[i] = entity("Dyn" + i, location);
        final boolean[] present = new boolean[slots];
        Thread writer = new Thread(() -> {
            int round = 0;
            while (!stop.get() || round < 64) {
                int slot = round & (slots - 1);
                if (present[slot]) {
                    location.removeObject(dynamic[slot]);
                    present[slot] = false;
                } else {
                    location.addObject(dynamic[slot]);
                    present[slot] = true;
                }
                round++;
                if ((round & 7) == 0) Thread.yield();
            }
        }, "location-mutator");
        writer.start();
        try {
            for (int i = 0; i < 4000; i++) {
                SectorEntityToken byMap = EntityLookup.getEntityById(location, degradedMap, "Stable");
                if (byMap != stable) throw new AssertionError("stillContained candidate lost at " + i);
                SectorEntityToken byScan = EntityLookup.getEntityById(location, null, "STABLE");
                if (byScan != stable) throw new AssertionError("legacy scan lost stable at " + i);
                if (EntityLookup.getEntityById(location, degradedMap, "Missing-" + i) != null) {
                    throw new AssertionError("missing id resolved at " + i);
                }
            }
        } finally {
            stop.set(true);
            join(writer);
        }
        check(!writer.isAlive(), "mutator thread finished");
        location.removeObject(stable);
        check(EntityLookup.getEntityById(location, degradedMap, "Stable") == null,
                "stale map candidate must fail stillContained after removal");
        check(EntityLookup.getEntityById(location, null, "Stable") == null, "removed stable not found by scan");
    }

    private static void concurrentBuildIndex() {
        BaseLocation location;
        try {
            location = allocateLocation();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
        final SectorEntityToken stable = entity("Stable", location);
        location.addObject(stable);
        final int slots = 32;
        final SectorEntityToken[] dynamic = new SectorEntityToken[slots];
        for (int i = 0; i < slots; i++) dynamic[i] = entity("Dyn" + i, location);
        final boolean[] present = new boolean[slots];
        final AtomicBoolean stop = new AtomicBoolean();
        Thread writer = new Thread(() -> {
            int round = 0;
            while (!stop.get() || round < 64) {
                int slot = round & (slots - 1);
                if (present[slot]) {
                    location.removeObject(dynamic[slot]);
                    present[slot] = false;
                } else {
                    location.addObject(dynamic[slot]);
                    present[slot] = true;
                }
                round++;
                if ((round & 7) == 0) Thread.yield();
            }
        }, "base-location-mutator");
        writer.start();
        try {
            for (int i = 0; i < 1000; i++) {
                LocationEntityMap index = EntityLookup.buildIndex(location);
                if (index.lookup("Stable") != stable) throw new AssertionError("buildIndex lost stable at " + i);
                if (index.lookup("stable") != stable) throw new AssertionError("buildIndex folded stable at " + i);
                if (EntityLookup.getEntityById(location, null, "Stable") != stable) {
                    throw new AssertionError("legacy BaseLocation scan lost stable at " + i);
                }
            }
        } finally {
            stop.set(true);
            join(writer);
        }
        check(!writer.isAlive(), "BaseLocation mutator thread finished");
        LocationEntityMap finalIndex = EntityLookup.buildIndex(location);
        check(finalIndex.lookup("Stable") == stable, "final index has stable");
    }

    private static void concurrentContains() {
        final BaseLocation location;
        try {
            location = allocateLocation();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
        final SectorEntityToken stable = entity("Stable", location);
        location.addObject(stable);
        final int slots = 32;
        final SectorEntityToken[] dynamic = new SectorEntityToken[slots];
        for (int i = 0; i < slots; i++) dynamic[i] = entity("Dyn" + i, location);
        final boolean[] present = new boolean[slots];
        final AtomicBoolean stop = new AtomicBoolean();
        Thread writer = new Thread(() -> {
            int round = 0;
            while (!stop.get() || round < 64) {
                int slot = round & (slots - 1);
                if (present[slot]) {
                    location.removeObject(dynamic[slot]);
                    present[slot] = false;
                } else {
                    location.addObject(dynamic[slot]);
                    present[slot] = true;
                }
                round++;
                if ((round & 7) == 0) Thread.yield();
            }
        }, "contains-mutator");
        writer.start();
        try {
            for (int i = 0; i < 3000; i++) {
                if (!EntityLookup.containsInLocation(location, stable)) {
                    throw new AssertionError("containsInLocation lost stable at " + i);
                }
                if (EntityLookup.containsInLocation(location, null)) {
                    throw new AssertionError("containsInLocation(null) must be false");
                }
            }
        } finally {
            stop.set(true);
            join(writer);
        }
        check(!writer.isAlive(), "contains mutator thread finished");
        check(EntityLookup.containsInLocation(location, stable), "stable contained after writer stops");
        location.removeObject(stable);
        check(!EntityLookup.containsInLocation(location, stable), "removed stable not contained");
    }

    private static BaseLocation allocateLocation() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        BaseLocation location = (BaseLocation) allocate.invoke(unsafe, BaseLocation.class);
        Field objectsField = BaseLocation.class.getDeclaredField("objects");
        objectsField.setAccessible(true);
        objectsField.set(location, new ObjectRepository());
        return location;
    }

    private static SectorEntityToken entity(final String id) {
        return entity(id, null);
    }

    private static SectorEntityToken entity(final String id, final LocationAPI containing) {
        return (SectorEntityToken) Proxy.newProxyInstance(SectorEntityToken.class.getClassLoader(),
                new Class<?>[]{SectorEntityToken.class}, (proxy, method, args) -> {
                    if ("getId".equals(method.getName())) return id;
                    if ("getContainingLocation".equals(method.getName())) return containing;
                    if ("toString".equals(method.getName())) return "Entity(" + id + ")";
                    if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    return null;
                });
    }

    private static void await(final CountDownLatch latch) {
        try { latch.await(); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
    }

    private static void join(final Thread thread) {
        try { thread.join(5000L); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
    }

    private static void awaitFutures(final List<Future<?>> futures) {
        for (Future<?> future : futures) {
            try {
                future.get(20, TimeUnit.SECONDS);
            } catch (ExecutionException failure) {
                Throwable cause = failure.getCause();
                if (cause instanceof AssertionError) throw (AssertionError) cause;
                throw new AssertionError(cause);
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
