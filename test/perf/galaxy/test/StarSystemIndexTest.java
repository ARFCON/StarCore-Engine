package perf.galaxy.test;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.index.StarSystemIndex;

public final class StarSystemIndexTest {
    private StarSystemIndexTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("star system index: basic lookup", StarSystemIndexTest::basicLookup);
        runner.run("star system index: optional id precedence", StarSystemIndexTest::optionalIdPrecedence);
        runner.run("star system index: duplicate first wins", StarSystemIndexTest::duplicateFirstWins);
        runner.run("star system index: invalidation", StarSystemIndexTest::invalidation);
    }

    private static void basicLookup() {
        StarSystemIndex.invalidate();
        FakeSystem first = new FakeSystem("Alpha", "One");
        FakeSystem second = new FakeSystem(null, "Beta");
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        systems.add(first.api());
        systems.add(second.api());
        check(StarSystemIndex.getStarSystem(systems, "alpha") == first.api(), "lowercase optional id");
        check(StarSystemIndex.getStarSystem(systems, "ALPHA") == first.api(), "uppercase optional id");
        check(StarSystemIndex.getStarSystem(systems, "beta") == second.api(), "base name fallback");
        check(StarSystemIndex.getStarSystem(systems, "missing") == null, "miss returns null");
        check(StarSystemIndex.getStarSystem(systems, null) == null, "null id returns null");
    }

    private static void optionalIdPrecedence() {
        StarSystemIndex.invalidate();
        FakeSystem system = new FakeSystem("Unique", "BaseName");
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        systems.add(system.api());
        check(StarSystemIndex.getStarSystem(systems, "unique") == system.api(), "optional id resolves");
        check(StarSystemIndex.getStarSystem(systems, "basename") == null, "base name ignored when id exists");
    }

    private static void duplicateFirstWins() {
        StarSystemIndex.invalidate();
        FakeSystem first = new FakeSystem(null, "Same");
        FakeSystem second = new FakeSystem(null, "SAME");
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        systems.add(first.api());
        systems.add(second.api());
        check(StarSystemIndex.getStarSystem(systems, "same") == first.api(), "first duplicate wins");
    }

    private static void invalidation() {
        StarSystemIndex.invalidate();
        FakeSystem system = new FakeSystem("Old", "OldBase");
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        systems.add(system.api());
        check(StarSystemIndex.getStarSystem(systems, "old") == system.api(), "initial key resolves");
        system.id = "New";
        StarSystemIndex.invalidate();
        check(StarSystemIndex.getStarSystem(systems, "old") == null, "old key invalidated");
        check(StarSystemIndex.getStarSystem(systems, "new") == system.api(), "new key resolves");
        FakeSystem added = new FakeSystem("Added", "Added");
        systems.add(added.api());
        check(StarSystemIndex.getStarSystem(systems, "added") == added.api(), "size change rebuilds cache");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class FakeSystem {
        private String id;
        private final String baseName;
        private StarSystemAPI api;

        FakeSystem(String id, String baseName) {
            this.id = id;
            this.baseName = baseName;
        }

        StarSystemAPI api() {
            if (api == null) {
                api = (StarSystemAPI) Proxy.newProxyInstance(
                        StarSystemAPI.class.getClassLoader(),
                        new Class<?>[]{StarSystemAPI.class},
                        (proxy, method, args) -> {
                            if ("getOptionalUniqueId".equals(method.getName())) {
                                return id;
                            }
                            if ("getBaseName".equals(method.getName())) {
                                return baseName;
                            }
                            if ("toString".equals(method.getName())) {
                                return "FakeSystem(" + id + "/" + baseName + ")";
                            }
                            if ("hashCode".equals(method.getName())) {
                                return System.identityHashCode(proxy);
                            }
                            if ("equals".equals(method.getName())) {
                                return proxy == args[0];
                            }
                            return null;
                        });
            }
            return api;
        }
    }
}
