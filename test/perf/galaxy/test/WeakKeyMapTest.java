package perf.galaxy.test;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.index.WeakKeyMap;

public final class WeakKeyMapTest {
    private WeakKeyMapTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("weak key map: basic put get remove clear", WeakKeyMapTest::basic);
        runner.run("weak key map: null key rejected", WeakKeyMapTest::nullKey);
        runner.run("weak key map: equality key lookup", WeakKeyMapTest::equalityKeys);
        runner.run("weak key map: forEach and size", WeakKeyMapTest::forEachAndSize);
        runner.run("weak key map: growth and resize", WeakKeyMapTest::growth);
        runner.run("weak key map: GC expunges stale keys", WeakKeyMapTest::weakCleanup);
    }

    private static void basic() {
        WeakKeyMap<Object, String> map = new WeakKeyMap<Object, String>();
        check(map.isEmpty() && map.size() == 0, "empty map");
        Object a = new Object();
        Object b = new Object();
        check(map.put(a, "one") == null, "first put returns null");
        check(map.put(a, "two").equals("one"), "overwrite returns old value");
        check("two".equals(map.get(a)) && map.size() == 1, "overwrite value");
        check(map.put(b, "bee") == null && map.size() == 2, "second key");
        check("bee".equals(map.remove(b)) && map.remove(b) == null, "remove once");
        check(map.get(b) == null && map.size() == 1, "removed key gone");
        map.clear();
        check(map.isEmpty() && map.get(a) == null, "clear");
    }

    private static void nullKey() {
        WeakKeyMap<Object, String> map = new WeakKeyMap<Object, String>();
        boolean threw = false;
        try {
            map.get(null);
        } catch (NullPointerException expected) {
            threw = true;
        }
        check(threw, "get(null) must throw NPE");
        threw = false;
        try {
            map.put(null, "x");
        } catch (NullPointerException expected) {
            threw = true;
        }
        check(threw, "put(null) must throw NPE");
        threw = false;
        try {
            map.remove(null);
        } catch (NullPointerException expected) {
            threw = true;
        }
        check(threw, "remove(null) must throw NPE");
    }

    private static void equalityKeys() {
        WeakKeyMap<Key, Integer> map = new WeakKeyMap<Key, Integer>();
        Key first = new Key("id", 7);
        Key second = new Key("id", 7);
        Key other = new Key("id", 8);
        map.put(first, 11);
        check(Integer.valueOf(11).equals(map.get(second)), "equal key finds value");
        check(map.get(other) == null, "different key misses");
        check(Integer.valueOf(11).equals(map.put(second, 12)), "equal key overwrite returns old");
        check(map.size() == 1, "equal keys share one entry");
        check(Integer.valueOf(12).equals(map.remove(second)) && map.isEmpty(), "equal key remove");
    }

    private static void forEachAndSize() {
        WeakKeyMap<Object, String> map = new WeakKeyMap<Object, String>();
        Object a = new Object();
        Object b = new Object();
        map.put(a, "a");
        map.put(b, "b");
        final Map<Object, String> seen = new HashMap<Object, String>();
        map.forEach(seen::put);
        check(seen.size() == 2 && "a".equals(seen.get(a)) && "b".equals(seen.get(b)), "forEach entries");
        Object c = new Object();
        map.put(c, "c");
        check(map.size() == 3, "size grows");
        map.remove(b);
        check(map.size() == 2 && map.get(b) == null, "size shrinks after remove");
        map.forEach((key, value) -> check(key != b, "removed key not visited"));
    }

    private static void growth() {
        WeakKeyMap<Object, Integer> map = new WeakKeyMap<Object, Integer>();
        Object[] keep = new Object[200];
        for (int i = 0; i < keep.length; i++) {
            keep[i] = new Object();
            map.put(keep[i], Integer.valueOf(i));
        }
        check(map.size() == 200, "size after growth");
        for (int i = 0; i < keep.length; i++) {
            check(Integer.valueOf(i).equals(map.get(keep[i])), "lookup after growth " + i);
        }
        for (int i = 0; i < keep.length; i += 2) {
            check(Integer.valueOf(i).equals(map.remove(keep[i])), "remove after growth " + i);
        }
        check(map.size() == 100, "size after removals");
    }

    private static void weakCleanup() {
        WeakKeyMap<Object, String> map = new WeakKeyMap<Object, String>();
        WeakReference<Object> ref = putEphemeral(map);
        check(map.size() == 1, "entry present before GC");
        awaitCleared(ref);
        check(ref.get() == null, "test key must be collectable");
        check(map.size() == 0 && map.isEmpty(), "size expunges collected key");
        check(map.get(new Object()) == null, "get after expunge");
    }

    private static WeakReference<Object> putEphemeral(WeakKeyMap<Object, String> map) {
        Object key = new Object();
        map.put(key, "value");
        return new WeakReference<Object>(key);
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

    private static final class Key {
        private final String name;
        private final int id;

        Key(String name, int id) {
            this.name = name;
            this.id = id;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key)) {
                return false;
            }
            Key key = (Key) other;
            return id == key.id && name.equals(key.name);
        }

        @Override
        public int hashCode() {
            return 31 * name.hashCode() + id;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
