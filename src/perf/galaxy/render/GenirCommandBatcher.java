package perf.galaxy.render;

import com.genir.renderer.bridge.interfaces.GLCommand;
import java.util.ArrayDeque;
import perf.galaxy.agent.GalaxyAgent;

/**
 * Coalesces consecutive GL11 immediate-mode Frame.add calls into one pooled
 * GenirBatchCommand. Any non-batchable command flushes the pending batch first,
 * and Frame swap flushes before submission, so GL command order is unchanged.
 */
public final class GenirCommandBatcher {
    private static final ArrayDeque<GenirBatchCommand> POOL = new ArrayDeque<GenirBatchCommand>();

    private GenirCommandBatcher() { }

    private static final class Kinds {
        static final Class<?> BEGIN = find("com.genir.renderer.bridge.commands.GL11$GlBegin");
        static final Class<?> END = find("com.genir.renderer.bridge.commands.GL11$GlEnd");
        static final Class<?> VERTEX = find("com.genir.renderer.bridge.commands.GL11$GlVertex3f");
        static final Class<?> TEX4 = find("com.genir.renderer.bridge.commands.GL11$GlTexCoord4f");
        static final Class<?> COLOR4 = find("com.genir.renderer.bridge.commands.GL11$GlColor4f");
        static final String MISSING;
        static final boolean READY;

        static {
            StringBuilder missing = new StringBuilder();
            appendMissing(missing, BEGIN, "com.genir.renderer.bridge.commands.GL11$GlBegin");
            appendMissing(missing, END, "com.genir.renderer.bridge.commands.GL11$GlEnd");
            appendMissing(missing, VERTEX, "com.genir.renderer.bridge.commands.GL11$GlVertex3f");
            appendMissing(missing, TEX4, "com.genir.renderer.bridge.commands.GL11$GlTexCoord4f");
            appendMissing(missing, COLOR4, "com.genir.renderer.bridge.commands.GL11$GlColor4f");
            MISSING = missing.toString();
            READY = MISSING.isEmpty();
            if (!READY) {
                GalaxyAgent.log("GENIR_BATCH kinds=UNRESOLVED missing=" + MISSING + " fallback=passthrough");
            }
        }

        private static Class<?> find(final String name) {
            try {
                return Class.forName(name, false, GenirCommandBatcher.class.getClassLoader());
            } catch (Throwable failure) {
                return null;
            }
        }

        private static void appendMissing(final StringBuilder out, final Class<?> type, final String name) {
            if (type == null) {
                if (out.length() > 0) out.append(',');
                out.append(name);
            }
        }
    }

    /** Startup audit for R10: records whether fr command classes are resolvable instead of silent fallback. */
    public static void auditStartup() {
        try {
            String missing = unresolvedCommandClasses();
            if (!missing.isEmpty()) {
                GalaxyAgent.log("GENIR_BATCH kinds=UNRESOLVED missing=" + missing + " fallback=passthrough");
                return;
            }
            boolean ready = Kinds.READY;
            GalaxyAgent.log("GENIR_BATCH kinds=" + (ready ? "READY" : "PARTIAL") + " classes=5");
        } catch (Throwable failure) {
            GalaxyAgent.log("GENIR_BATCH kinds=ERROR " + failure);
        }
    }

    private static String unresolvedCommandClasses() {
        String[] names = new String[] {
            "com.genir.renderer.bridge.commands.GL11$GlBegin",
            "com.genir.renderer.bridge.commands.GL11$GlEnd",
            "com.genir.renderer.bridge.commands.GL11$GlVertex3f",
            "com.genir.renderer.bridge.commands.GL11$GlTexCoord4f",
            "com.genir.renderer.bridge.commands.GL11$GlColor4f"
        };
        StringBuilder missing = new StringBuilder();
        for (String name : names) {
            try {
                Class.forName(name, false, GenirCommandBatcher.class.getClassLoader());
            } catch (Throwable failure) {
                if (missing.length() > 0) missing.append(',');
                missing.append(name);
            }
        }
        return missing.toString();
    }

    public static void append(final GenirRawSink frame, final GLCommand command) {
        if (command == null) {
            flush(frame);
            frame.rawAdd(null);
            return;
        }
        int kind = kindOf(command);
        if (kind == GenirBatchCommand.END) {
            batch(frame).add(kind, 0.0f, 0.0f, 0.0f, 0.0f);
            return;
        }
        flush(frame);
        frame.rawAdd(command);
    }

    public static void append(final GenirRawSink frame, final GLCommand command,
            final float a, final float b, final float c, final float d) {
        if (command == null) {
            flush(frame);
            frame.rawAdd(null, a, b, c, d);
            return;
        }
        int kind = kindOf(command);
        if (kind != 0 && kind != GenirBatchCommand.END) {
            batch(frame).add(kind, a, b, c, d);
            return;
        }
        flush(frame);
        frame.rawAdd(command, a, b, c, d);
    }

    public static void flush(final Object frame) {
        if (frame instanceof GenirRawSink) flushSink((GenirRawSink) frame);
    }

    private static void flushSink(final GenirRawSink sink) {
        Object current = sink.ssoptimizer$getBatch();
        if (!(current instanceof GenirBatchCommand)) return;
        GenirBatchCommand pending = (GenirBatchCommand) current;
        sink.ssoptimizer$setBatch(null);
        if (pending.isEmpty()) {
            recycle(pending);
            return;
        }
        sink.rawAdd(pending);
    }

    private static GenirBatchCommand batch(final GenirRawSink frame) {
        Object current = frame.ssoptimizer$getBatch();
        if (current instanceof GenirBatchCommand) return (GenirBatchCommand) current;
        GenirBatchCommand next;
        synchronized (POOL) { next = POOL.pollLast(); }
        if (next == null) next = new GenirBatchCommand();
        frame.ssoptimizer$setBatch(next);
        return next;
    }

    private static int kindOf(final GLCommand command) {
        Class<?> type = command.getClass();
        if (type == Kinds.BEGIN) return GenirBatchCommand.BEGIN;
        if (type == Kinds.END) return GenirBatchCommand.END;
        if (type == Kinds.VERTEX) return GenirBatchCommand.VERTEX;
        if (type == Kinds.TEX4) return GenirBatchCommand.TEX4;
        if (type == Kinds.COLOR4) return GenirBatchCommand.COLOR4;
        return 0;
    }

    static void recycle(final GenirBatchCommand command) {
        command.resetForPool();
        synchronized (POOL) { POOL.addLast(command); }
    }
}
