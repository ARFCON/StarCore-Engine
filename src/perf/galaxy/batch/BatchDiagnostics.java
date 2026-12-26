package perf.galaxy.batch;

import java.awt.Toolkit;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Records aggressive-parallel failures without letting them crash the main thread. */
public final class BatchDiagnostics {
    private static final String LOG_NAME = "aggressive-errors.log";
    private static final String HISTORY_NAME = "aggressive-errors.history.log";
    private static final String RUN_PREFIX = "# RUN ";
    private static final long STARTED_EPOCH_MS = System.currentTimeMillis();
    private static final String RUN_ID = buildRunId();
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger COUNT = new AtomicInteger();
    private static final boolean[] TRIPPED = new boolean[BatchPhase.values().length];
    private static final Object LOCK = new Object();
    private static String startedDir;

    private BatchDiagnostics() { }

    public static String runId() {
        return RUN_ID;
    }

    public static long runStartedEpochMillis() {
        return STARTED_EPOCH_MS;
    }

    /** Path of the current-run log (property changes in tests are honored). */
    public static Path logFile() {
        return Paths.get(logDir(), LOG_NAME);
    }

    /** Path of the archived history log. */
    public static Path historyFile() {
        return Paths.get(logDir(), HISTORY_NAME);
    }

    /**
     * Starts one game run: archives the previous aggressive-errors.log into
     * aggressive-errors.history.log (append, never discard history), then opens a fresh
     * aggressive-errors.log whose first line is "# RUN <runId> <epochMillis>".
     */
    public static void beginRun() {
        String dir = logDir();
        synchronized (LOCK) {
            if (dir.equals(startedDir)) return;
            prepare(dir);
            startedDir = dir;
        }
    }

    /** True while the phase has auto-fallen back to the vanilla main-thread path this run. */
    public static boolean isTripped(final BatchPhase phase) {
        if (phase == null) return false;
        synchronized (LOCK) {
            return TRIPPED[phase.ordinal()];
        }
    }

    /** Trips one phase for the rest of this run; a fresh game launch resets automatically. */
    public static void trip(final String source, final BatchPhase phase, final Throwable failure) {
        if (phase == null) return;
        synchronized (LOCK) {
            int ordinal = phase.ordinal();
            if (TRIPPED[ordinal]) return;
            TRIPPED[ordinal] = true;
        }
        ensureStarted();
        record(source, phase, failure);
        appendLine(Instant.now() + " FALLBACK phase=" + phase.name() + " source=" + safe(source)
                + " scope=session run=" + RUN_ID);
        alertUser(phase, failure);
    }

    public static void record(final String source, final BatchPhase phase, final Throwable failure) {
        if (failure == null) return;
        ensureStarted();
        String key = safe(source) + "|" + (phase == null ? "?" : phase.name()) + "|"
                + failure.getClass().getName() + "|" + topFrame(failure);
        synchronized (LOCK) {
            if (COUNT.get() >= 100 || !SEEN.add(key)) return;
            COUNT.incrementAndGet();
        }
        StringWriter buffer = new StringWriter();
        PrintWriter writer = new PrintWriter(buffer);
        writer.println(Instant.now() + " " + safe(source) + " phase=" + phase
                + " run=" + RUN_ID + " " + failure);
        failure.printStackTrace(writer);
        writer.flush();
        appendLine(buffer.toString());
    }

    /** Clears in-memory session fallback state; intended for tests only. */
    public static void resetForTests() {
        synchronized (LOCK) {
            Arrays.fill(TRIPPED, false);
            SEEN.clear();
            COUNT.set(0);
        }
    }

    private static void ensureStarted() {
        String dir = logDir();
        synchronized (LOCK) {
            if (dir.equals(startedDir)) return;
        }
        beginRun();
    }

    private static void prepare(final String dirText) {
        try {
            Path dir = Paths.get(dirText);
            Files.createDirectories(dir);
            Path current = dir.resolve(LOG_NAME);
            Path history = dir.resolve(HISTORY_NAME);
            archive(current, history);
            String header = RUN_PREFIX + RUN_ID + " " + STARTED_EPOCH_MS + System.lineSeparator();
            Files.writeString(current, header, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) { }
    }

    private static void archive(final Path current, final Path history) {
        try {
            if (!Files.isRegularFile(current) || Files.size(current) <= 0L) return;
            byte[] previous = Files.readAllBytes(current);
            if (!Files.exists(history)) {
                Files.move(current, history);
                return;
            }
            appendHistory(history, previous);
            Files.deleteIfExists(current);
        } catch (Throwable ignored) { }
    }

    private static void appendHistory(final Path history, final byte[] previous) throws IOException {
        if (Files.size(history) > 0L && !endsWithNewline(history)) {
            Files.write(history, new byte[] { '\n' }, StandardOpenOption.APPEND);
        }
        Files.write(history, previous, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (previous.length > 0 && previous[previous.length - 1] != '\n') {
            Files.write(history, new byte[] { '\n' }, StandardOpenOption.APPEND);
        }
    }

    private static boolean endsWithNewline(final Path file) throws IOException {
        byte[] all = Files.readAllBytes(file);
        return all.length > 0 && all[all.length - 1] == '\n';
    }

    private static void alertUser(final BatchPhase phase, final Throwable failure) {
        try {
            if (Boolean.getBoolean("java.awt.headless")) return;
            final String message = "激进并行阶段 " + phase.name() + " 已自动回退到主线程（本次运行保持回退，下次启动自动重试）。\n\n"
                    + "原因: " + (failure == null ? "未知" : failure.getClass().getSimpleName()
                    + (failure.getMessage() == null ? "" : ": " + failure.getMessage()))
                    + "\n\n功能已保留，详情见 starsector-core/aggressive-errors.log";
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
        ensureStarted();
        try {
            Files.write(Paths.get(logDir(), LOG_NAME), text.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) { }
    }

    private static String topFrame(final Throwable failure) {
        StackTraceElement[] trace = failure.getStackTrace();
        return trace == null || trace.length == 0 ? "?" : String.valueOf(trace[0]);
    }

    private static String safe(final String text) {
        return text == null ? "?" : text;
    }

    private static String logDir() {
        return System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
    }

    private static String buildRunId() {
        long pid = 0L;
        try { pid = ProcessHandle.current().pid(); } catch (Throwable ignored) { }
        return "r" + STARTED_EPOCH_MS + "-" + pid;
    }
}
