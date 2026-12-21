package perf.galaxy.render;

import com.genir.renderer.bridge.interfaces.GLCommand;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.test.TestRunner;

public final class GenirCommandBatcherRegressionTest {
    private GenirCommandBatcherRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("genir batcher: immediate commands batch and flush in order", GenirCommandBatcherRegressionTest::batchAndFlush);
        runner.run("genir batcher: non-batchable command flushes pending batch first", GenirCommandBatcherRegressionTest::flushBeforeOther);
    }

    private static final class FakeFrame implements GenirRawSink {
        final List<Object> raw = new ArrayList<Object>();
        Object batch;
        @Override public void rawAdd(final GLCommand command) { raw.add(command); }
        @Override public void rawAdd(final GLCommand command, final float a, final float b, final float c, final float d) { raw.add(command); }
        @Override public Object ssoptimizer$getBatch() { return batch; }
        @Override public void ssoptimizer$setBatch(final Object batch) { this.batch = batch; }
    }

    private static void batchAndFlush() {
        try {
            FakeFrame frame = new FakeFrame();
            Object begin = gl("glBeginCommand");
            Object end = gl("glEndCommand");
            Object vertex = gl("glVertex3fCommand");
            Object tex = gl("glTexCoord4fCommand");
            Object color = gl("glColor4fCommand");
            GenirCommandBatcher.append(frame, (GLCommand) begin, 4.0f, 0f, 0f, 0f);
            GenirCommandBatcher.append(frame, (GLCommand) vertex, 1f, 2f, 3f, 0f);
            GenirCommandBatcher.append(frame, (GLCommand) tex, 0f, 0f, 0f, 0f);
            GenirCommandBatcher.append(frame, (GLCommand) color, 1f, 1f, 1f, 1f);
            GenirCommandBatcher.append(frame, (GLCommand) end);
            if (!frame.raw.isEmpty()) throw new AssertionError("raw before flush");
            GenirCommandBatcher.flush(frame);
            if (frame.raw.size() != 1 || !(frame.raw.get(0) instanceof GenirBatchCommand)) throw new AssertionError("batch not flushed");
            if (frame.batch != null) throw new AssertionError("batch slot not cleared");
        } catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static void flushBeforeOther() {
        try {
            FakeFrame frame = new FakeFrame();
            Object begin = gl("glBeginCommand");
            Object push = gl("glPushMatrixCommand");
            GenirCommandBatcher.append(frame, (GLCommand) begin, 4.0f, 0f, 0f, 0f);
            GenirCommandBatcher.append(frame, (GLCommand) push);
            if (frame.raw.size() != 2 || !(frame.raw.get(0) instanceof GenirBatchCommand) || frame.raw.get(1) != push) throw new AssertionError("flush order");
            GenirCommandBatcher.append(frame, null);
            if (frame.raw.size() != 3 || frame.raw.get(2) != null) throw new AssertionError("null pass-through");
        } catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static Object gl(final String name) throws Exception {
        Class<?> type = Class.forName("com.genir.renderer.bridge.commands.GL11");
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }
}
