package perf.galaxy.combat;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import perf.galaxy.test.TestRunner;

/** Concurrent add/remove regression for the campaign asteroid-field LayeredRendererIndex crash. */
public final class LayeredRendererConcurrencyTest {
    private static final int THREADS = 8;
    private static final int PER_THREAD = 300;

    enum Layer { FRONT, BACK }

    private LayeredRendererConcurrencyTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("layered renderer index: concurrent add keeps every item", LayeredRendererConcurrencyTest::concurrentAdd);
        runner.run("layered renderer index: concurrent remove empties every layer", LayeredRendererConcurrencyTest::concurrentRemove);
    }

    private static void concurrentAdd() {
        final LayeredRendererIndex<Layer, String> index = new LayeredRendererIndex<Layer, String>(Layer.class);
        final Map<Layer, List<String>> layers = newLayers();
        runConcurrently(thread -> () -> {
            for (int i = 0; i < PER_THREAD; i++) {
                index.add("r-" + thread + "-" + i, EnumSet.of(Layer.FRONT), layers);
            }
        });
        check(layers.get(Layer.FRONT).size() == THREADS * PER_THREAD,
                "front size=" + layers.get(Layer.FRONT).size());
        check(index.indexedItemCount() == THREADS * PER_THREAD,
                "indexed=" + index.indexedItemCount());
    }

    private static void concurrentRemove() {
        final LayeredRendererIndex<Layer, String> index = new LayeredRendererIndex<Layer, String>(Layer.class);
        final Map<Layer, List<String>> layers = newLayers();
        for (int t = 0; t < THREADS; t++) {
            for (int i = 0; i < PER_THREAD; i++) {
                index.add("r-" + t + "-" + i, EnumSet.of(Layer.FRONT, Layer.BACK), layers);
            }
        }
        check(layers.get(Layer.FRONT).size() == THREADS * PER_THREAD, "prefill front");
        runConcurrently(thread -> () -> {
            for (int i = 0; i < PER_THREAD; i++) {
                index.remove("r-" + thread + "-" + i, layers);
            }
        });
        check(layers.get(Layer.FRONT).isEmpty(), "front empty size=" + layers.get(Layer.FRONT).size());
        check(layers.get(Layer.BACK).isEmpty(), "back empty size=" + layers.get(Layer.BACK).size());
        check(index.indexedItemCount() == 0, "indexed=" + index.indexedItemCount());
    }

    private interface Body {
        void run();
    }

    private interface BodyFactory {
        Body create(int thread);
    }

    private static void runConcurrently(final BodyFactory factory) {
        final ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        final CountDownLatch start = new CountDownLatch(1);
        final List<Future<?>> futures = new ArrayList<Future<?>>();
        try {
            for (int t = 0; t < THREADS; t++) {
                final Body body = factory.create(t);
                futures.add(pool.submit(() -> {
                    try {
                        start.await();
                        body.run();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new AssertionError(interrupted);
                    }
                    return null;
                }));
            }
            start.countDown();
            for (final Future<?> future : futures) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (Exception failure) {
                    throw new AssertionError("concurrent worker failed", failure);
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static Map<Layer, List<String>> newLayers() {
        final Map<Layer, List<String>> layers = new EnumMap<Layer, List<String>>(Layer.class);
        layers.put(Layer.FRONT, new ArrayList<String>());
        layers.put(Layer.BACK, new ArrayList<String>());
        return layers;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
