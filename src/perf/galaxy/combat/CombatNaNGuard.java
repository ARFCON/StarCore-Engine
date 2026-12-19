package perf.galaxy.combat;

/** Minimal NaN/Inf clamp helper for collision impulse (adapted from SSOptimizer MIT). */
public final class CombatNaNGuard {
    private CombatNaNGuard() {
    }

    public static boolean shouldClampImpulse(final float impulse, final Object a, final Object b) {
        return Float.isNaN(impulse) || Float.isInfinite(impulse);
    }
}
