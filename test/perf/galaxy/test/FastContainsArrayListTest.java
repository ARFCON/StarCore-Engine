package perf.galaxy.test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import perf.galaxy.index.FastContainsArrayList;

public final class FastContainsArrayListTest {
    private static final String[] POOL = { "a", "b", "c", "d", "e", "f", "g", null };

    private FastContainsArrayListTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fast contains list: basic add contains duplicates null", FastContainsArrayListTest::basic);
        runner.run("fast contains list: mutations and parity with ArrayList", FastContainsArrayListTest::mutations);
        runner.run("fast contains list: subList and iterator mutations", FastContainsArrayListTest::subLists);
        runner.run("fast contains list: clone and serialization", FastContainsArrayListTest::cloneAndSerialize);
        runner.run("fast contains list: differential fuzz", FastContainsArrayListTest::fuzz);
    }

    private static void basic() {
        FastContainsArrayList<String> list = new FastContainsArrayList<String>();
        check(!list.contains("a") && !list.contains(null), "empty list");
        check(list.add("a") && list.add("b") && list.add("a"), "add");
        check(list.contains("a") && list.contains("b") && !list.contains("c"), "contains");
        check(list.remove("a"), "remove one duplicate");
        check(list.contains("a") && list.contains("b"), "duplicate remains");
        check(list.remove("a") && !list.contains("a"), "remove last duplicate");
        check(list.add(null) && list.add(null) && list.contains(null), "null add/contains");
        check(list.remove(null) && list.contains(null), "null duplicate remains");
        check(list.remove(null) && !list.contains(null), "null removed");
        FastContainsArrayList<String> copy = new FastContainsArrayList<String>(Arrays.asList("x", null, "x"));
        check(copy.contains("x") && copy.contains(null) && copy.size() == 3, "collection constructor");
        check(copy.equals(Arrays.asList("x", null, "x")), "equals with ArrayList");
        check(copy.hashCode() == Arrays.asList("x", null, "x").hashCode(), "hashCode parity");
    }

    private static void mutations() {
        ArrayList<String> ref = new ArrayList<String>();
        FastContainsArrayList<String> fast = new FastContainsArrayList<String>();
        ref.addAll(Arrays.asList("a", "b", "c", "a"));
        fast.addAll(Arrays.asList("a", "b", "c", "a"));
        checkParity(ref, fast);
        ref.add(1, "d");
        fast.add(1, "d");
        checkParity(ref, fast);
        ref.set(0, "z");
        fast.set(0, "z");
        checkParity(ref, fast);
        check("a".equals(ref.remove(4)) && "a".equals(fast.remove(4)), "remove index");
        checkParity(ref, fast);
        ref.remove("a");
        fast.remove("a");
        checkParity(ref, fast);
        check(!fast.remove("missing"), "remove missing");
        ref.addAll(1, Arrays.asList("q", "r"));
        fast.addAll(1, Arrays.asList("q", "r"));
        checkParity(ref, fast);
        ref.removeAll(Collections.singleton("b"));
        fast.removeAll(Collections.singleton("b"));
        checkParity(ref, fast);
        ref.retainAll(Arrays.asList("z", "q", "r", "d"));
        fast.retainAll(Arrays.asList("z", "q", "r", "d"));
        checkParity(ref, fast);
        ref.removeIf(value -> value.compareTo("q") > 0);
        fast.removeIf(value -> value.compareTo("q") > 0);
        checkParity(ref, fast);
        ref.replaceAll(value -> value + "!");
        fast.replaceAll(value -> value + "!");
        checkParity(ref, fast);
        ref.clear();
        fast.clear();
        checkParity(ref, fast);
    }

    private static void subLists() {
        FastContainsArrayList<String> fast = new FastContainsArrayList<String>(Arrays.asList("a", "b", "c", "d"));
        List<String> view = fast.subList(1, 3);
        view.set(0, "x");
        check(fast.contains("x") && fast.contains("c") && !fast.contains("b"), "subList set");
        view.add("y");
        check(fast.contains("y") && fast.contains("x") && fast.contains("c"), "subList add");
        view.remove("c");
        check(fast.contains("x") && fast.contains("y") && !fast.contains("c"), "subList remove");
        view.clear();
        check(fast.equals(Arrays.asList("a", "d")), "subList clear list content");
        check(fast.contains("a") && fast.contains("d") && !fast.contains("x") && !fast.contains("y"), "subList clear counts");
        java.util.Iterator<String> it = fast.iterator();
        it.next();
        it.remove();
        check(!fast.contains("a") && fast.contains("d") && fast.size() == 1, "iterator remove");
        java.util.ListIterator<String> lit = fast.listIterator();
        lit.next();
        lit.set("e");
        lit.add("f");
        check(fast.equals(Arrays.asList("e", "f")), "listIterator set/add content");
        check(fast.contains("e") && fast.contains("f") && !fast.contains("d"), "listIterator set/add counts");
        lit = fast.listIterator();
        lit.next();
        lit.remove();
        check(fast.equals(Collections.singletonList("f")) && fast.contains("f") && !fast.contains("e"), "listIterator remove");
        FastContainsArrayList<String> range = new FastContainsArrayList<String>(Arrays.asList("1", "2", "3", "4"));
        range.subList(1, 3).clear();
        check(range.equals(Arrays.asList("1", "4")) && !range.contains("2") && range.contains("4"), "removeRange");
    }

    private static void cloneAndSerialize() {
        FastContainsArrayList<String> fast = new FastContainsArrayList<String>(Arrays.asList("a", "b", "a", null));
        FastContainsArrayList<String> clone = fast.clone();
        check(clone.equals(fast) && clone.hashCode() == fast.hashCode(), "clone equality");
        check(clone.contains("a") && clone.contains(null), "clone counts");
        clone.remove("a");
        check(fast.contains("a") && fast.size() == 4 && clone.size() == 3, "clone independence");
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(fast);
            }
            FastContainsArrayList<String> restored;
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                restored = castList(in.readObject());
            }
            check(restored.equals(fast) && restored.hashCode() == fast.hashCode(), "serialization equality");
            check(restored.contains("a") && restored.contains(null) && !restored.contains("z"), "serialization counts");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static FastContainsArrayList<String> castList(Object value) {
        return (FastContainsArrayList<String>) value;
    }

    private static void fuzz() {
        Random random = new Random(20261219L);
        ArrayList<String> ref = new ArrayList<String>();
        FastContainsArrayList<String> fast = new FastContainsArrayList<String>();
        for (int step = 0; step < 900; step++) {
            String value = POOL[random.nextInt(POOL.length)];
            switch (random.nextInt(10)) {
                case 0:
                    check(ref.add(value) == fast.add(value), "fuzz add");
                    break;
                case 1:
                    int at = random.nextInt(ref.size() + 1);
                    ref.add(at, value);
                    fast.add(at, value);
                    break;
                case 2:
                    if (!ref.isEmpty()) {
                        int idx = random.nextInt(ref.size());
                        check(equal(ref.set(idx, value), fast.set(idx, value)), "fuzz set");
                    }
                    break;
                case 3:
                    if (!ref.isEmpty()) {
                        int idx = random.nextInt(ref.size());
                        check(equal(ref.remove(idx), fast.remove(idx)), "fuzz remove index");
                    }
                    break;
                case 4:
                    check(ref.remove(value) == fast.remove(value), "fuzz remove object");
                    break;
                case 5:
                    List<String> add = Arrays.asList(POOL[random.nextInt(POOL.length)], POOL[random.nextInt(POOL.length)]);
                    check(ref.addAll(add) == fast.addAll(add), "fuzz addAll");
                    break;
                case 6:
                    List<String> keep = Arrays.asList("a", "c", "e");
                    check(ref.removeAll(keep) == fast.removeAll(keep), "fuzz removeAll");
                    break;
                case 7:
                    check(ref.retainAll(Arrays.asList("a", "b", "c", "d", null)) == fast.retainAll(Arrays.asList("a", "b", "c", "d", null)), "fuzz retainAll");
                    break;
                case 8:
                    check(ref.removeIf(item -> item == null || "g".equals(item)) == fast.removeIf(item -> item == null || "g".equals(item)), "fuzz removeIf");
                    break;
                default:
                    if (ref.size() > 1) {
                        int idx = random.nextInt(ref.size());
                        String replacement = POOL[random.nextInt(POOL.length)];
                        check(equal(ref.set(idx, replacement), fast.set(idx, replacement)), "fuzz replace");
                    }
                    break;
            }
            checkParity(ref, fast);
        }
    }

    private static void checkParity(ArrayList<String> ref, FastContainsArrayList<String> fast) {
        check(ref.equals(fast) && fast.equals(ref), "list equality");
        check(ref.hashCode() == fast.hashCode(), "hashCode parity");
        check(ref.size() == fast.size(), "size parity");
        for (String probe : POOL) {
            check(ref.contains(probe) == fast.contains(probe), "contains parity for " + probe);
        }
        check(!fast.contains("missing") && fast.contains("a") == ref.contains("a"), "missing parity");
    }

    private static boolean equal(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
