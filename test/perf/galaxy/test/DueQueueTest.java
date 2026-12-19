package perf.galaxy.test;

import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;
import perf.galaxy.schedule.DueQueue;

public final class DueQueueTest {
    private static final int RANDOM_IDS = 500;
    private static final int RANDOM_OPERATIONS = 50000;

    private DueQueueTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("due queue: empty", DueQueueTest::emptyQueue);
        runner.run("due queue: tick then id order", DueQueueTest::ordersByTickThenId);
        runner.run("due queue: reschedule replaces", DueQueueTest::rescheduleReplaces);
        runner.run("due queue: cancel and clear", DueQueueTest::cancelAndClear);
        runner.run("due queue: pollInto bounds", DueQueueTest::pollIntoBounds);
        runner.run("due queue: invalid arguments", DueQueueTest::rejectsInvalidArguments);
        runner.run("due queue: grows past initial capacity", DueQueueTest::growsPastInitialCapacity);
        runner.run("due queue: randomized differential", DueQueueTest::randomizedDifferential);
    }

    private static void emptyQueue() {
        DueQueue queue = new DueQueue();
        check(queue.isEmpty(), "new queue must be empty");
        check(queue.size() == 0, "new queue size must be zero");
        check(queue.poll(100L) == -1, "empty poll must return -1");
        check(!queue.isScheduled(0), "id 0 must not be scheduled");
        check(!queue.cancel(0), "cancel on empty queue must be false");
        assertThrows(IllegalStateException.class, queue::peekTick);
        assertThrows(IllegalStateException.class, queue::peekId);
        assertThrows(IllegalStateException.class, () -> queue.scheduledTick(0));
    }

    private static void ordersByTickThenId() {
        DueQueue queue = new DueQueue();
        queue.schedule(10, 5L);
        queue.schedule(2, 5L);
        queue.schedule(7, 3L);
        queue.schedule(1, 3L);
        check(queue.size() == 4, "size after four schedules");
        check(queue.peekTick() == 3L, "next tick");
        check(queue.peekId() == 1, "smallest id at next tick");
        check(queue.poll(2L) == -1, "nothing due before tick 3");
        check(queue.poll(3L) == 1, "first id at tick 3");
        check(queue.poll(3L) == 7, "second id at tick 3");
        check(queue.poll(3L) == -1, "tick 3 drained");
        check(queue.poll(5L) == 2, "first id at tick 5");
        check(queue.poll(5L) == 10, "second id at tick 5");
        check(queue.isEmpty(), "queue drained");
    }

    private static void rescheduleReplaces() {
        DueQueue queue = new DueQueue();
        queue.schedule(4, 10L);
        check(queue.scheduledTick(4) == 10L, "initial tick");
        queue.schedule(4, 5L);
        check(queue.size() == 1, "reschedule must not duplicate");
        check(queue.scheduledTick(4) == 5L, "updated tick");
        queue.schedule(2, 5L);
        queue.schedule(3, 7L);
        queue.schedule(3, 4L);
        check(queue.peekTick() == 4L, "earlier reschedule moves to front");
        check(queue.poll(4L) == 3, "rescheduled id is due at tick 4");
        check(queue.poll(5L) == 2, "id 2 due at tick 5");
        check(queue.poll(5L) == 4, "id 4 due at tick 5");
        check(queue.isEmpty(), "no duplicate remains");
    }

    private static void cancelAndClear() {
        DueQueue queue = new DueQueue();
        queue.schedule(0, 1L);
        queue.schedule(1, 2L);
        queue.schedule(2, 3L);
        check(queue.cancel(1), "first cancel succeeds");
        check(!queue.cancel(1), "second cancel fails");
        check(!queue.isScheduled(1), "cancelled id is absent");
        check(queue.size() == 2, "size after cancel");
        queue.clear();
        check(queue.isEmpty(), "clear empties queue");
        check(queue.poll(9L) == -1, "cleared queue has no due ids");
        check(!queue.isScheduled(0), "clear resets scheduled id");
        queue.schedule(2, 3L);
        check(queue.poll(3L) == 2, "queue remains usable after clear");
    }

    private static void pollIntoBounds() {
        DueQueue queue = new DueQueue();
        for (int id = 0; id < 5; id++) {
            queue.schedule(id, 1L);
        }
        int[] small = new int[2];
        check(queue.pollInto(1L, small, 10) == 2, "buffer length limits pollInto");
        check(small[0] == 0 && small[1] == 1, "pollInto preserves order");
        check(queue.pollInto(1L, small, 0) == 0, "zero max is a no-op");
        check(queue.pollInto(1L, small, -1) == 0, "negative max is a no-op");
        check(queue.pollInto(1L, null, 2) == 0, "null output is a no-op");
        check(queue.size() == 3, "no ids lost after bounded polls");
        int[] large = new int[10];
        check(queue.pollInto(1L, large, 10) == 3, "remaining ids drained");
        check(large[0] == 2 && large[1] == 3 && large[2] == 4, "remaining order");
    }

    private static void rejectsInvalidArguments() {
        DueQueue queue = new DueQueue();
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(-1, 0L));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(0, -1L));
        assertThrows(IllegalArgumentException.class, () -> queue.schedule(0, (long) Integer.MAX_VALUE + 1L));
        assertThrows(IllegalArgumentException.class, () -> queue.isScheduled(-1));
        assertThrows(IllegalArgumentException.class, () -> queue.cancel(-1));
        check(queue.isEmpty(), "invalid operations must not schedule anything");
    }

    private static void growsPastInitialCapacity() {
        DueQueue queue = new DueQueue();
        int count = 20000;
        for (int id = 0; id < count; id++) {
            queue.schedule(id, count - id);
        }
        check(queue.size() == count, "size after growth");
        for (int id = count - 1; id >= 0; id--) {
            check(queue.poll(count) == id, "order after growth at id " + id);
        }
        check(queue.isEmpty(), "queue empty after draining grown storage");
    }

    private static void randomizedDifferential() {
        DueQueue queue = new DueQueue();
        long[] expected = new long[RANDOM_IDS];
        Arrays.fill(expected, -1L);
        TreeSet<Long> reference = new TreeSet<Long>();
        Random random = new Random(0x5EEDL);
        for (int step = 0; step < RANDOM_OPERATIONS; step++) {
            int kind = random.nextInt(10);
            if (kind < 6) {
                scheduleRandom(queue, reference, expected, random);
            } else if (kind < 8) {
                cancelRandom(queue, reference, expected, random);
            } else {
                pollRandom(queue, reference, expected, random);
            }
            check(queue.size() == reference.size(), "size mismatch at step " + step);
        }
        drainAndVerify(queue, reference);
        check(queue.isEmpty(), "queue empty after differential drain");
    }

    private static void scheduleRandom(DueQueue queue, TreeSet<Long> reference, long[] expected, Random random) {
        int id = random.nextInt(RANDOM_IDS);
        long tick = random.nextInt(500);
        if (expected[id] >= 0L) {
            reference.remove(pack(expected[id], id));
        }
        queue.schedule(id, tick);
        reference.add(pack(tick, id));
        expected[id] = tick;
    }

    private static void cancelRandom(DueQueue queue, TreeSet<Long> reference, long[] expected, Random random) {
        int id = random.nextInt(RANDOM_IDS);
        long previous = expected[id];
        check(queue.cancel(id) == (previous >= 0L), "cancel result mismatch for id " + id);
        if (previous >= 0L) {
            reference.remove(pack(previous, id));
        }
        expected[id] = -1L;
    }

    private static void pollRandom(DueQueue queue, TreeSet<Long> reference, long[] expected, Random random) {
        long now = random.nextInt(600);
        int expectedId = -1;
        if (!reference.isEmpty() && (reference.first() >>> 32) <= now) {
            long key = reference.pollFirst();
            expectedId = (int) key;
            expected[expectedId] = -1L;
        }
        check(queue.poll(now) == expectedId, "poll mismatch at now=" + now);
    }

    private static void drainAndVerify(DueQueue queue, TreeSet<Long> reference) {
        while (!reference.isEmpty()) {
            long key = reference.pollFirst();
            int expectedId = (int) key;
            check(queue.poll(Integer.MAX_VALUE) == expectedId, "drain order mismatch for id " + expectedId);
        }
        check(queue.poll(Integer.MAX_VALUE) == -1, "extra id in queue after reference drained");
    }

    private static long pack(long tick, int id) {
        return (tick << 32) | (id & 0xffffffffL);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertThrows(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) {
                return;
            }
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + thrown, thrown);
        }
        throw new AssertionError("expected " + type.getSimpleName());
    }
}
