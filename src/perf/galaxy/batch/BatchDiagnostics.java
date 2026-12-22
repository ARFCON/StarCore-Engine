package perf.galaxy.batch;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.Toolkit;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Records aggressive-parallel failures without letting them crash the main thread. */
public final class BatchDiagnostics {
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger COUNT = new AtomicInteger();
    private static final long COOLDOWN_NANOS = 60_000_000_000L;
    private static final long[] TRIPPED_UNTIL = new long[BatchPhase.values().length];

    private BatchDiagnostics() { }

    /** True while the phase has auto-fallen back to the vanilla main-thread path. */
    public static boolean isTripped(final BatchPhase phase) {
        return phase != null && System.nanoTime() < TRIPPED_UNTIL[phase.ordinal()];
    }

    /** Trips one phase for a cool-down; aggressive parallelism stays available after it expires. */
    public static void trip(final String source, final BatchPhase phase, final Throwable failure) {
        if (phase == null) return;
        long now = System.nanoTime();
        int ordinal = phase.ordinal();
        if (now < TRIPPED_UNTIL[ordinal]) return;
        TRIPPED_UNTIL[ordinal] = now + COOLDOWN_NANOS;
        record(source, phase, failure);
        appendLine(Instant.now() + " FALLBACK phase=" + phase.name() + " source=" + source
                + " cooldownMs=" + (COOLDOWN_NANOS / 1_000_000L));
        alertUser(phase, failure);
    }

    public static void record(final String source, final BatchPhase phase, final Throwable failure) {
        if (failure == null) return;
        String key = source + "|" + (phase == null ? "?" : phase.name()) + "|" + failure.getClass().getName() + "|" + topFrame(failure);
        if (COUNT.get() >= 100 || !SEEN.add(key)) return;
        COUNT.incrementAndGet();
        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer);
        writer.println(Instant.now() + " " + source + " phase=" + phase + " " + failure);
        failure.printStackTrace(writer);
        writer.flush();
        appendLine(buffer.toString());
    }

    private static void alertUser(final BatchPhase phase, final Throwable failure) {
        try {
            if (Boolean.getBoolean("java.awt.headless")) return;
            final String message = "激进并行阶段 " + phase.name() + " 已自动回退到主线程 60 秒。\n\n"
                    + "原因: " + (failure == null ? "未知" : failure.getClass().getSimpleName()
                    + (failure.getMessage() == null ? "" : ": " + failure.getMessage()))
                    + "\n\n功能已保留，60 秒后自动重试。\n详情见 starsector-core/aggressive-errors.log";
            SwingUtilities.invokeLater(new Runnable() {
                @Override public void run() {
                    try {
                        JOptionPane pane = new JOptionPane(message, JOptionPane.ERROR_MESSAGE, JOptionPane.DEFAULT_OPTION);
                        JDialog dialog = pane.createDialog("Galaxy Kernel 激进并行已回退");
                        dialog.setAlwaysOnTop(true);
                        dialog.setVisible(true);
                    } catch (Throwable ignored) { }
                }
            });
            try { Toolkit.getDefaultToolkit().beep(); } catch (Throwable ignored) { }
        } catch (Throwable ignored) { }
    }

    private static void appendLine(final String text) {
        try {
            Path dir = Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."));
            Files.write(dir.resolve("aggressive-errors.log"), text.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) { }
    }

    private static String topFrame(final Throwable failure) {
        StackTraceElement[] trace = failure.getStackTrace();
        return trace == null || trace.length == 0 ? "?" : String.valueOf(trace[0]);
    }
}
