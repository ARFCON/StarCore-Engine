package perf.galaxy.campaign;

import com.fs.starfarer.campaign.fleet.CampaignFleetView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicIntegerArray;
import perf.galaxy.parallel.PerfRuntime;

/**
 * Main-thread callback-safe frame-phase batch for visual fleet-view updates.
 * CampaignFleet.advance enqueues its fleetView.advance while BaseLocation.advance is running;
 * BaseLocation.advance flushes the queue after all entity simulation, in parallel, before render.
 * Mod simulation callbacks (AI, hullmod effects, EveryFrameScript, market plugins) stay on main.
 */
public final class FleetViewBatch {
    private static final ThreadLocal<ArrayList<Job>> QUEUE = ThreadLocal.withInitial(() -> new ArrayList<Job>(16));
    private static final ThreadLocal<ArrayDeque<Job>> JOB_POOL = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private FleetViewBatch() {
    }

    private static final class Job {
        CampaignFleetView view;
        float dt;
        void reset(final CampaignFleetView view, final float dt) { this.view = view; this.dt = dt; }
        void clear() { this.view = null; }
    }

    public static void begin() {
        ArrayList<Job> queue = QUEUE.get();
        if (!queue.isEmpty()) releaseAll(queue);
        queue.clear();
        ACTIVE.set(Boolean.TRUE);
    }

    public static void enqueue(final CampaignFleetView view, final float dt) {
        if (view == null) return;
        ArrayList<Job> queue = QUEUE.get();
        if (!Boolean.TRUE.equals(ACTIVE.get()) || view.getClass() != CampaignFleetView.class) {
            view.advance(dt);
            return;
        }
        ArrayDeque<Job> pool = JOB_POOL.get();
        Job job = pool.pollLast();
        if (job == null) job = new Job();
        job.reset(view, dt);
        queue.add(job);
    }

    public static void flush() {
        ACTIVE.set(Boolean.FALSE);
        ArrayList<Job> queue = QUEUE.get();
        if (queue == null || queue.isEmpty()) return;
        try {
            if (queue.size() == 1 || PerfRuntime.workers() <= 1) {
                for (int i = 0; i < queue.size(); i++) {
                    Job job = queue.get(i);
                    job.view.advance(job.dt);
                }
                return;
            }
            final int count = queue.size();
            final AtomicIntegerArray finished = new AtomicIntegerArray(count);
            int workers = PerfRuntime.workers();
            int chunk = Math.max(1, Math.min(8, count / Math.max(1, workers * 2)));
            Throwable failure = PerfRuntime.forEachCatching("campaign-view", count, 1, chunk, index -> {
                Job job = queue.get(index);
                job.view.advance(job.dt);
                finished.set(index, 1);
            });
            if (failure != null) {
                for (int i = 0; i < count; i++) {
                    if (finished.get(i) != 0) continue;
                    try {
                        Job job = queue.get(i);
                        job.view.advance(job.dt);
                        finished.set(i, 1);
                    } catch (Throwable ignored) { }
                }
            }
        } finally {
            releaseAll(queue);
        }
    }

    private static void releaseAll(final ArrayList<Job> queue) {
        ArrayDeque<Job> pool = JOB_POOL.get();
        for (int i = 0; i < queue.size(); i++) {
            Job job = queue.get(i);
            job.clear();
            pool.addLast(job);
        }
        queue.clear();
    }
}
