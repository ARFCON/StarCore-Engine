package perf.galaxy.campaign;

import com.fs.starfarer.campaign.fleet.CampaignFleetView;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.test.TestRunner;

public final class FleetViewBatchRegressionTest {
    private FleetViewBatchRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("fleet view batch: enqueue outside begin runs directly", FleetViewBatchRegressionTest::outsideBegin);
        runner.run("fleet view batch: begin enqueues and next begin releases queue", FleetViewBatchRegressionTest::queueLifecycle);
    }

    private static class CountingView extends CampaignFleetView {
        int advances;
        CountingView() { super(null); }
        @Override public void advance(final float dt) { advances++; }
    }

    private static void outsideBegin() {
        CountingView view = new CountingView();
        FleetViewBatch.enqueue(view, 0.25f);
        if (view.advances != 1) throw new AssertionError("outside begin advances=" + view.advances);
    }

    @SuppressWarnings("unchecked")
    private static void queueLifecycle() {
        try {
            Field field = FleetViewBatch.class.getDeclaredField("QUEUE");
            field.setAccessible(true);
            ThreadLocal<ArrayList<Object>> queue = (ThreadLocal<ArrayList<Object>>) field.get(null);
            CampaignFleetView view = new CampaignFleetView(null);
            FleetViewBatch.begin();
            FleetViewBatch.enqueue(view, 0.5f);
            if (queue.get().size() != 1) throw new AssertionError("enqueue size=" + queue.get().size());
            FleetViewBatch.begin();
            if (!queue.get().isEmpty()) throw new AssertionError("begin did not reset queue");
            FleetViewBatch.flush();
        } catch (ReflectiveOperationException failure) { throw new RuntimeException(failure); }
    }
}
