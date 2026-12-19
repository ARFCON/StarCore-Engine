package perf.galaxy.test;

import perf.galaxy.combat.CombatNaNGuard;

public final class CombatNaNGuardTest {
    private CombatNaNGuardTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("collision: NaN and Inf impulse clamped", CombatNaNGuardTest::badImpulses);
        runner.run("collision: finite impulse passes", CombatNaNGuardTest::finiteImpulse);
    }

    private static void badImpulses() {
        check(CombatNaNGuard.shouldClampImpulse(Float.NaN, null, null), "NaN must be clamped");
        check(CombatNaNGuard.shouldClampImpulse(Float.POSITIVE_INFINITY, null, null), "+Inf must be clamped");
        check(CombatNaNGuard.shouldClampImpulse(Float.NEGATIVE_INFINITY, null, null), "-Inf must be clamped");
    }

    private static void finiteImpulse() {
        check(!CombatNaNGuard.shouldClampImpulse(0f, null, null), "zero is finite");
        check(!CombatNaNGuard.shouldClampImpulse(-12.5f, null, null), "negative finite passes");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
