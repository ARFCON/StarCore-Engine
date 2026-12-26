package perf.galaxy.parallel;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Arrays;

/** Frame-time / 1%-low / GC probes for both campaign and battle states. */
public final class FrameProbe {
    private static final int SLOTS = 8192;
    private static final long INTERVAL = 5_000_000_000L;
    private static final Window CAMPAIGN = new Window();
    private static final Window COMBAT = new Window();
    private static final Window OTHER = new Window();
    private static volatile long lastLogNanos = System.nanoTime();
    private static volatile int lastLow1Fps;
    private static volatile String activeScene = "campaign";
    private static long lastRenderNanos;
    private static String lastRenderState;
    private static long lastGcCount;
    private static long lastGcTime;
    private static long lastRenderCommands;

    private FrameProbe() { }

    private static final class Window {
        final long[] samples = new long[SLOTS];
        int count;
        int next;
    }

    /** Called at the start of the real per-frame render path; delta between calls is the frame time. */
    public static void onRender(final long now, final Object state) {
        String name = state == null ? "null" : state.getClass().getName();
        activeScene = sceneOf(name);
        if (!name.equals(lastRenderState)) { lastRenderState = name; lastRenderNanos = now; return; }
        long previous = lastRenderNanos; lastRenderNanos = now;
        long delta = now - previous;
        if (delta > 0) frame(delta, state);
    }

    public static void frame(final long nanos, final Object state) {
        if (nanos <= 0) return;
        if (state != null) activeScene = sceneOf(state.getClass().getName());
        Window window = windowFor(state);
        synchronized (window) {
            window.samples[window.next] = nanos;
            window.next = (window.next + 1) % SLOTS;
            if (window.count < SLOTS) window.count++;
        }
        long now = System.nanoTime();
        if (now - lastLogNanos < INTERVAL) return;
        synchronized (FrameProbe.class) {
            if (now - lastLogNanos < INTERVAL) return;
            lastLogNanos = now;
            writeFrame("campaign", CAMPAIGN);
            writeFrame("combat", COMBAT);
            writeFrame("other", OTHER);
            writeGc();
            writeRender();
        }
    }

    private static Window windowFor(final Object state) {
        if (state == null) return OTHER;
        String name = state.getClass().getName();
        if (name.contains("Campaign")) return CAMPAIGN;
        if (name.contains("Combat") || name.contains("Battle")) return COMBAT;
        return OTHER;
    }

    /** Latest 1%-low FPS for the active scene, clamped for the compact HUD label. */
    public static int low1Fps() {
        int value = lastLow1Fps;
        return value < 0 ? 0 : Math.min(999, value);
    }

    private static String sceneOf(final String className) {
        if (className == null) return "other";
        if (className.contains("Campaign")) return "campaign";
        if (className.contains("Combat") || className.contains("Battle")) return "combat";
        return "other";
    }

    private static void writeFrame(final String scene, final Window window) {
        long[] copy;
        int count;
        synchronized (window) {
            count = window.count;
            if (count == 0) return;
            copy = Arrays.copyOf(window.samples, count);
            window.count = 0; window.next = 0;
        }
        Arrays.sort(copy);
        long sum = 0;
        for (long value : copy) sum += value;
        double avgMs = sum / (double) count / 1_000_000.0;
        double avgFps = 1_000_000_000.0 / (sum / (double) count);
        int worst = Math.max(1, (int) Math.ceil(count * 0.01));
        long worstSum = 0;
        for (int i = count - worst; i < count; i++) worstSum += copy[i];
        double low1Fps = 1_000_000_000.0 / (worstSum / (double) worst);
        if (scene.equals(activeScene)) { lastLow1Fps = (int) Math.max(0, Math.min(999, Math.round(low1Fps))); }
        String line = Instant.now() + " scene=" + scene + " frames=" + count
                + " avgFps=" + round(avgFps) + " low1Fps=" + round(low1Fps)
                + " avgMs=" + round(avgMs) + " p50Ms=" + round(copy[count / 2] / 1e6)
                + " p95Ms=" + round(copy[Math.min(count - 1, (int) (count * 0.95))] / 1e6)
                + " p99Ms=" + round(copy[Math.min(count - 1, (int) (count * 0.99))] / 1e6)
                + System.lineSeparator();
        append("frame-probes.log", line);
    }

    private static void writeGc() {
        long gcCount = 0;
        long gcTime = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (bean.getCollectionCount() > 0) gcCount += bean.getCollectionCount();
            if (bean.getCollectionTime() > 0) gcTime += bean.getCollectionTime();
        }
        long deltaCount = gcCount - lastGcCount;
        long deltaTime = gcTime - lastGcTime;
        lastGcCount = gcCount; lastGcTime = gcTime;
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        String line = Instant.now() + " gcCountDelta=" + deltaCount + " gcTimeDeltaMs=" + deltaTime
                + " heapUsedMB=" + round(heap.getUsed() / 1048576.0)
                + " heapCommittedMB=" + round(heap.getCommitted() / 1048576.0)
                + " threads=" + threads.getThreadCount() + System.lineSeparator();
        append("gc-probes.log", line);
    }

    private static void writeRender() {
        long commands = RenderProbe.drainCommands();
        long delta = commands - lastRenderCommands;
        lastRenderCommands = commands;
        String line = Instant.now() + " renderCommandsDelta=" + delta
                + " renderCommandsTotal=" + commands + System.lineSeparator();
        append("render-probes.log", line);
    }

    private static double round(final double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static void append(final String name, final String text) {
        try {
            Path dir = Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."));
            Files.write(dir.resolve(name), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) { }
    }
}
