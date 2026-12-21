package perf.galaxy.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import perf.galaxy.combat.CollisionGridBvhBuild;

public final class CollisionGridBvhBuildTest {
    private CollisionGridBvhBuildTest() { }

    public static void register(final TestRunner runner) {
        runner.run("collision build: intersect no hit is empty", CollisionGridBvhBuildTest::noHit);
        runner.run("collision build: intersect returns clamped rectangle", CollisionGridBvhBuildTest::positiveIntersect);
        runner.run("collision build: single cutter subtract matches expected and isolates input", CollisionGridBvhBuildTest::singleCutter);
        runner.run("collision build: multi cutter subtract leaves no overlap", CollisionGridBvhBuildTest::multiCutter);
    }

    private static void noHit() {
        List<int[]> a = new ArrayList<int[]>();
        a.add(new int[]{0, 0, 10, 10});
        List<int[]> b = new ArrayList<int[]>();
        b.add(new int[]{20, 20, 30, 30});
        List<int[]> hit = CollisionGridBvhBuild.intersectRects(a, b);
        if (!hit.isEmpty()) throw new AssertionError("expected empty intersection");
    }

    private static void positiveIntersect() {
        List<int[]> a = new ArrayList<int[]>();
        a.add(new int[]{0, 0, 10, 10});
        List<int[]> b = new ArrayList<int[]>();
        b.add(new int[]{5, 5, 15, 15});
        List<int[]> hit = CollisionGridBvhBuild.intersectRects(a, b);
        if (hit.size() != 1) throw new AssertionError("size " + hit.size());
        check(hit.get(0), 5, 5, 10, 10);
    }

    private static void singleCutter() {
        int[] original = new int[]{0, 0, 10, 10};
        List<int[]> a = new ArrayList<int[]>(); a.add(original);
        List<int[]> b = new ArrayList<int[]>(); b.add(new int[]{2, 2, 4, 4});
        List<int[]> result = CollisionGridBvhBuild.subtractRects(a, b);
        if (result.size() != 4) throw new AssertionError("size " + result.size());
        check(result.get(0), 0, 0, 1, 10);
        check(result.get(1), 5, 0, 10, 10);
        check(result.get(2), 2, 0, 4, 1);
        check(result.get(3), 2, 5, 4, 10);
        if (result.get(0) == original) throw new AssertionError("output shares input array");
        if (!Arrays.equals(original, new int[]{0, 0, 10, 10})) throw new AssertionError("input mutated");
    }

    private static void multiCutter() {
        List<int[]> a = new ArrayList<int[]>();
        a.add(new int[]{0, 0, 10, 10});
        List<int[]> b = new ArrayList<int[]>();
        b.add(new int[]{2, 2, 4, 4});
        b.add(new int[]{6, 6, 8, 8});
        List<int[]> result = CollisionGridBvhBuild.subtractRects(a, b);
        if (result.size() != 7) throw new AssertionError("size " + result.size());
        for (int[] rect : result) {
            for (int[] cutter : b) {
                if (CollisionGridBvhBuild.rectsIntersect(rect, cutter)) throw new AssertionError("overlap remains");
            }
        }
    }

    private static void check(final int[] rect, final int a, final int b, final int c, final int d) {
        if (rect[0] != a || rect[1] != b || rect[2] != c || rect[3] != d) {
            throw new AssertionError(Arrays.toString(rect));
        }
    }
}
