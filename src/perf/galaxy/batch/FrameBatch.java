package perf.galaxy.batch;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;

import perf.galaxy.api.Verdict;
import perf.galaxy.compat.CompatRuntime;

/**
 * Frame-level unified batch facade. The main thread registers pre-advance work per commit point
 * ({@link FrameStage}) with {@link #add}, executes every phase queued on that stage in one
 * PerfRuntime barrier with {@link #commit}, and the vanilla skip gates consume completed items
 * through {@link #skipPreAdvanced}. Unfinished items of a failed phase stay out of the gate and
 * run again on the main-thread path (or immediately via {@link #addWithMainRetry}).
 *
 * <p>Call {@link #begin()} once at the start of {@code CampaignEngine.advance}; stage order
 * regressions also start a new frame defensively. Registration must happen on the main thread.
 */
public final class FrameBatch {
    private static final ThreadLocal<FrameState> CURRENT = new ThreadLocal<FrameState>();
    private static final Set<String> COMPAT_SKIPPED_LOGGED = ConcurrentHashMap.newKeySet();

    private FrameBatch() {
    }

    /** True unless {@code -Dstarsector.galaxy.frameBatch=false}; when off FrameBatch is a hard no-op. */
    public static boolean enabled() {
        String raw = System.getProperty("starsector.galaxy.frameBatch");
        return raw == null || Boolean.parseBoolean(raw.trim());
    }

    /** Starts a new frame, dropping pending work, outcomes and skip gates of the previous one. */
    public static void begin() {
        FrameState state = CURRENT.get();
        if (!enabled()) {
            if (state != null) state.reset();
            return;
        }
        if (state == null) CURRENT.set(new FrameState());
        else state.reset();
    }

    /** Registers phase work for a commit point; an empty list only clears the phase gate. */
    public static void add(final FrameStage stage, final BatchPhase phase, final List<?> items, final IntConsumer action) {
        addWork(stage, phase, items, action, false);
    }

    /** Like {@link #add}, but unfinished items after a worker failure run serially on main immediately. */
    public static void addWithMainRetry(final FrameStage stage, final BatchPhase phase, final List<?> items, final IntConsumer action) {
        addWork(stage, phase, items, action, true);
    }

    private static void addWork(final FrameStage stage, final BatchPhase phase, final List<?> items, final IntConsumer action, final boolean mainRetry) {
        if (phase == null) {
            throw new IllegalArgumentException("phase required");
        }
        if (!enabled()) {
            return;
        }
        FrameState state = stateFor(stage);
        state.clearGate(phase);
        if (deniedByCompat(stage, phase, items)) {
            return;
        }
        if (items == null || items.isEmpty()) {
            return;
        }
        if (action == null) {
            throw new IllegalArgumentException("batch action required for " + phase);
        }
        BatchWork work = state.workFor(phase);
        work.reset(items, action, mainRetry);
        state.addWork(stage, work);
    }

    /** Layered compat gate: static BatchPolicy, campaign feature yields and main-thread hooks. */
    private static boolean deniedByCompat(FrameStage stage, BatchPhase phase, List<?> items) {
        try {
            List<?> view = items == null ? List.of() : items;
            if (CompatRuntime.admitBatch(stage.name(), phase.name(), view) != Verdict.DENY) return false;
            String key = stage.name() + ":" + phase.name();
            if (COMPAT_SKIPPED_LOGGED.add(key)) {
                String campaign = CompatRuntime.yieldedBy("campaign.parallel");
                String market = CompatRuntime.yieldedBy("campaign.market.parallel");
                String phaseName = phase.name();
                String reason;
                if (campaign != null) {
                    reason = "YIELDED_TO_MOD:" + campaign;
                } else if (market != null && ("MARKET".equals(phaseName) || "COMMODITY".equals(phaseName))) {
                    reason = "YIELDED_TO_MOD:" + market;
                } else {
                    reason = "BATCH_POLICY_DENY";
                }
                CompatRuntime.log("COMPAT_BATCH_SKIPPED stage=" + stage.name() + " phase=" + phaseName
                        + " reason=" + reason);
            }
            return true;
        } catch (Throwable failure) {
            // Compatibility failure must never break campaign advance; fall through to the normal path.
            return false;
        }
    }

    /** Executes all pending work of the stage in one barrier, publishes gates and returns the outcome. */
    public static StageOutcome commit(final FrameStage stage) {
        if (stage == null) {
            throw new IllegalArgumentException("stage required");
        }
        if (!enabled()) {
            return StageOutcome.empty(stage);
        }
        FrameState state = stateFor(stage);
        List<BatchWork> works = state.takePending(stage);
        if (works.isEmpty()) {
            return StageOutcome.empty(stage);
        }
        boolean previous = state.executing;
        state.executing = true;
        try {
            StageOutcome outcome = BatchExecutor.execute(stage, works, state, previous);
            state.recordOutcome(stage, outcome);
            BatchMetrics.maybeLog();
            return outcome;
        } finally {
            state.executing = previous;
        }
    }

    public static void commitPeople() {
        commit(FrameStage.PEOPLE);
    }

    public static void commitEconomy() {
        commit(FrameStage.ECONOMY);
    }

    public static void commitFaction() {
        commit(FrameStage.FACTION);
    }

    public static void commitDueLocations() {
        commit(FrameStage.DUE_LOCATIONS);
    }

    public static void commitCurrentLocation() {
        commit(FrameStage.CURRENT_LOCATION);
    }

    /** Last committed outcome of the stage in the current frame, or null. */
    public static StageOutcome outcome(final FrameStage stage) {
        FrameState state = CURRENT.get();
        return state == null ? null : state.outcome(stage);
    }

    /** Consumes one completed item from the phase gate; false before commit or while executing. */
    public static boolean skipPreAdvanced(final BatchPhase phase, final Object item) {
        if (phase == null || item == null) {
            return false;
        }
        FrameState state = CURRENT.get();
        if (state == null || state.executing) {
            return false;
        }
        return state.skip(phase, item);
    }

    /** Clears one phase gate (mirrors the old PRE.remove() at the start of a pre-advance call). */
    public static void clearGate(final BatchPhase phase) {
        if (phase == null) {
            return;
        }
        FrameState state = CURRENT.get();
        if (state != null) {
            state.clearGate(phase);
        }
    }

    private static FrameState state() {
        FrameState state = CURRENT.get();
        if (state == null) {
            state = new FrameState();
            CURRENT.set(state);
        }
        return state;
    }

    private static FrameState stateFor(final FrameStage stage) {
        if (stage == null) {
            throw new IllegalArgumentException("stage required");
        }
        FrameState state = state();
        if (state.lastStage() >= 0 && stage.ordinal() < state.lastStage()) {
            state.reset();
        }
        state.touch(stage);
        return state;
    }
}
