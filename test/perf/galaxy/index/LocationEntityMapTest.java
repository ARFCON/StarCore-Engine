package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.lang.reflect.Proxy;
import perf.galaxy.test.TestRunner;

public final class LocationEntityMapTest {
    private LocationEntityMapTest() { }

    public static void register(final TestRunner runner) {
        runner.run("location entity map: exact/folded lookup and cache invalidation", LocationEntityMapTest::lookupCache);
        runner.run("location entity map: conflicting folded key degrades", LocationEntityMapTest::degraded);
        runner.run("location entity map: many puts before first lookup remain visible", LocationEntityMapTest::bulkPut);
        runner.run("location entity map: clear resets cache and entries", LocationEntityMapTest::clearCache);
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

    private static SectorEntityToken entity(final String id) {
        return (SectorEntityToken) Proxy.newProxyInstance(SectorEntityToken.class.getClassLoader(),
                new Class<?>[]{SectorEntityToken.class}, (proxy, method, args) -> {
                    if ("getId".equals(method.getName())) return id;
                    if ("toString".equals(method.getName())) return "Entity(" + id + ")";
                    if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                    if ("equals".equals(method.getName())) return proxy == args[0];
                    return null;
                });
    }
}
