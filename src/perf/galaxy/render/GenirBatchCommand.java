package perf.galaxy.render;

import com.genir.renderer.bridge.context.Context;
import com.genir.renderer.bridge.context.DrawManager;
import com.genir.renderer.bridge.context.VertexInterceptor;
import com.genir.renderer.bridge.interfaces.GLCommand;
import java.util.Arrays;

/**
 * Pooled fused command for consecutive immediate-mode GL11 commands. Event order and
 * per-event calls into VertexInterceptor/DrawManager match the original singleton
 * command classes one-to-one, so replay is semantically identical.
 */
final class GenirBatchCommand implements GLCommand {
    static final int BEGIN = 1;
    static final int END = 2;
    static final int VERTEX = 3;
    static final int TEX4 = 4;
    static final int COLOR4 = 5;
    private static final int INITIAL_EVENTS = 32;
    private static final int MAX_RETAINED_EVENTS = 4096;

    private byte[] types = new byte[INITIAL_EVENTS];
    private float[] args = new float[INITIAL_EVENTS * 4];
    private int size;

    boolean isEmpty() { return size == 0; }

    void add(final int type, final float a, final float b, final float c, final float d) {
        if (size == types.length) grow();
        types[size] = (byte) type;
        int base = size << 2;
        args[base] = a;
        args[base + 1] = b;
        args[base + 2] = c;
        args[base + 3] = d;
        size++;
    }

    private void grow() {
        int next = types.length << 1;
        types = Arrays.copyOf(types, next);
        args = Arrays.copyOf(args, next << 2);
    }

    @Override
    public void run(final Context context, final float[] frameArgs, final int offset) {
        VertexInterceptor vertices = context.vertexInterceptor;
        DrawManager draw = context.drawManager;
        int count = size;
        for (int i = 0; i < count; i++) {
            int base = i << 2;
            replay(vertices, draw, types[i], args[base], args[base + 1], args[base + 2], args[base + 3]);
        }
        GenirCommandBatcher.recycle(this);
    }

    private static void replay(final VertexInterceptor vertices, final DrawManager draw,
            final byte type, final float a, final float b, final float c, final float d) {
        switch (type) {
            case BEGIN:
                vertices.glBegin(Float.floatToRawIntBits(a));
                return;
            case END:
                vertices.glEnd();
                return;
            case VERTEX:
                vertices.glVertex3f(a, b, c);
                return;
            case TEX4:
                vertices.glTexCoord4f(a, b, c, d);
                return;
            case COLOR4:
                draw.glColor4f(a, b, c, d);
                vertices.glColor4f(a, b, c, d);
                return;
            default:
                return;
        }
    }

    void resetForPool() {
        size = 0;
        if (types.length > MAX_RETAINED_EVENTS) {
            types = new byte[INITIAL_EVENTS];
            args = new float[INITIAL_EVENTS * 4];
        }
    }

    @Override
    public String toString() {
        return "GenirBatchCommand[events=" + size + "]";
    }
}
