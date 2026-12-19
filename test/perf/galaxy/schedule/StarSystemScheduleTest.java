package perf.galaxy.schedule;

import perf.galaxy.test.TestRunner;

public final class StarSystemScheduleTest {
    private StarSystemScheduleTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("star schedule: 60-slot start index", StarSystemScheduleTest::startIndexes);
    }

    private static void startIndexes() {
        check(StarSystemSchedule.startIndex(0L) == 59, "frame 0 should start at slot 59");
        check(StarSystemSchedule.startIndex(1L) == 0, "frame 1 should start at slot 0");
        check(StarSystemSchedule.startIndex(59L) == 58, "frame 59 should start at slot 58");
        check(StarSystemSchedule.startIndex(60L) == 59, "frame 60 should wrap");
        checkNegativeFrame();
    }

    private static void checkNegativeFrame() {
        check(StarSystemSchedule.startIndex(-1L) == 58, "negative frame should wrap");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
