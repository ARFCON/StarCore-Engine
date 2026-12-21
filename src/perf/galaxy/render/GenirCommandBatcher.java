package perf.galaxy.render;

import com.genir.renderer.bridge.interfaces.GLCommand;
import java.util.ArrayDeque;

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

        private static Class<?> find(final String name) {
            try {
                return Class.forName(name, false, GenirCommandBatcher.class.getClassLoader());
            } catch (Throwable failure) {
                return null;
            }
        }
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
