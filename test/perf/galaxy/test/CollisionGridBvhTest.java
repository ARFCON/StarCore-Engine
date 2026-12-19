package perf.galaxy.test;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import perf.galaxy.combat.CollisionGridBvh;

public final class CollisionGridBvhTest {
    private CollisionGridBvhTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("collision: BVH query and removal", CollisionGridBvhTest::queryAndRemove);
        runner.run("collision: BVH duplicate/ghost entries", CollisionGridBvhTest::duplicates);
        runner.run("collision: BVH out-of-range query", CollisionGridBvhTest::outOfRange);
    }

    private static void queryAndRemove() {
        CollisionGridBvh bvh = new CollisionGridBvh(0, 0, 16, 16, 100f);
        Object a = new Object();
        Object b = new Object();
        bvh.addObject(a, 150f, 150f, 10f, 10f);
        bvh.addObject(b, 350f, 350f, 10f, 10f);
        Set<Object> near = toSet(bvh.getCheckIterator(150f, 150f, 10f, 10f));
        check(near.contains(a) && !near.contains(b), "query should return only nearby object");
        bvh.removeObject(a, 150f, 150f, 10f, 10f);
        check(!toSet(bvh.getCheckIterator(150f, 150f, 10f, 10f)).contains(a), "removed object must not be returned");
    }

    private static void duplicates() {
        CollisionGridBvh bvh = new CollisionGridBvh(0, 0, 16, 16, 100f);
        Object a = new Object();
        bvh.addObject(a, 150f, 150f, 10f, 10f);
        bvh.addObject(a, 160f, 150f, 10f, 10f);
        bvh.removeObject(a, 150f, 150f, 10f, 10f);
        check(toSet(bvh.getCheckIterator(150f, 150f, 30f, 30f)).contains(a), "remaining registration must survive partial removal");
    }

    private static void outOfRange() {
        CollisionGridBvh bvh = new CollisionGridBvh(0, 0, 4, 4, 100f);
        bvh.addObject(new Object(), 5000f, 5000f, 10f, 10f);
        check(!bvh.getCheckIterator(0f, 0f, 10f, 10f).hasNext(), "out-of-range query must be empty");
    }

    private static Set<Object> toSet(Iterator<Object> iterator) {
        Set<Object> result = new HashSet<Object>();
        while (iterator.hasNext()) {
            result.add(iterator.next());
        }
        return result;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
