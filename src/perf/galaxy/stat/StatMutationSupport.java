package perf.galaxy.stat;

/** Bridge helper called from patched MutableStat.needsRecompute writes. */
public final class StatMutationSupport {
    private StatMutationSupport() {
    }

    public static void afterNeedsRecomputeWrite(final Object stat, final boolean value) {
        if (value && stat instanceof StatMutationBridge) {
            ((StatMutationBridge) stat).ssoptimizer$markMutatedFromExternal();
        }
    }
}
