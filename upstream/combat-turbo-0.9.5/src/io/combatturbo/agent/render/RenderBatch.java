/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.render.GlBridge;
import io.combatturbo.agent.render.ParticleHooks;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

public final class RenderBatch {
    static final int STRIDE = 20;
    static final int BYTES = 327680;
    static final boolean TELEMETRY = Boolean.getBoolean("combatturbo.render.telemetry");
    private static final long[] total = new long[13];
    private static final AtomicBoolean logged = new AtomicBoolean();
    private static volatile String fallback = "none";
    private static final ThreadLocal<State> LOCAL;
    private static volatile Thread owner;
    private static State primary;

    private RenderBatch() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static State state() {
        Thread thread = Thread.currentThread();
        if (owner == thread) {
            return primary;
        }
        State state = LOCAL.get();
        if (owner != null) return state;
        Class<RenderBatch> clazz = RenderBatch.class;
        synchronized (RenderBatch.class) {
            if (owner != null) return state;
            primary = state;
            owner = thread;
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return state;
        }
    }

    static void testDriver(Driver driver) {
        State state = new State(driver);
        LOCAL.set(state);
        if (owner == Thread.currentThread()) {
            primary = state;
        }
    }

    static void reason(String string) {
        fallback = string;
        if (logged.compareAndSet(false, true)) {
            Logger.getLogger("CombatTurbo").info("Render batch vanilla fallback: " + string);
        }
    }

    static void noteLegacyWorldCheck() {
        if (TELEMETRY) {
            RenderBatch.state().stats[11] = RenderBatch.state().stats[11] + 1L;
        }
    }

    static void noteOrphan() {
        if (TELEMETRY) {
            RenderBatch.state().stats[8] = RenderBatch.state().stats[8] + 1L;
        }
    }

    private static void invalidate(State state) {
        state.checked = false;
        state.admitted = false;
        state.context = null;
    }

    public static boolean beforeCarrier(Object object, Class<?> clazz) {
        if (ParticleHooks.patchedCarrier(object, clazz)) {
            return true;
        }
        RenderBatch.barrierBeforeOpaque();
        return false;
    }

    public static void afterCarrier(boolean bl) {
        if (!bl) {
            RenderBatch.barrierAfterOpaque();
        }
    }

    public static boolean inPass() {
        State state = RenderBatch.state();
        return state.pass == 1 && state.world && state.opaque == 0;
    }

    public static void enterPass() {
        State state = RenderBatch.state();
        if (state.pass != 0) {
            RenderBatch.flush();
            int n = (state.pass - 1) * 3;
            if (state.nesting == null || state.nesting.length < n + 3) {
                state.nesting = state.nesting == null ? new int[12] : Arrays.copyOf(state.nesting, Math.max(n + 3, state.nesting.length * 2));
            }
            state.nesting[n] = state.opaque;
            state.nesting[n + 1] = state.layerDepth;
            state.nesting[n + 2] = state.scope;
            ++state.pass;
            RenderBatch.invalidate(state);
            return;
        }
        state.pass = 1;
        state.entryLayer = state.layerDepth;
        state.entryOpaque = state.opaque;
        RenderBatch.invalidate(state);
        try {
            if (TELEMETRY && state.opaque == 0) {
                state.stats[10] = state.stats[10] + 1L;
            }
            state.world = state.opaque == 0 && state.driver.worldPass();
        }
        catch (LinkageError | RuntimeException throwable) {
            state.world = false;
            RenderBatch.reason("world pass unavailable");
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void exitPass() {
        State state = RenderBatch.state();
        if (state.pass == 0) {
            return;
        }
        try {
            RenderBatch.flush();
        }
        catch (Throwable throwable) {
            RenderBatch.invalidate(state);
            if (--state.pass == 0) {
                state.world = false;
                state.opaque = state.entryOpaque;
                state.layerDepth = state.entryLayer;
                state.scope = 0;
                if (TELEMETRY) {
                    long[] lArray = total;
                    synchronized (total) {
                        for (int i = 0; i < total.length; ++i) {
                            int n = i;
                            total[n] = total[n] + state.stats[i];
                            state.stats[i] = 0L;
                        }
                        // ** MonitorExit[var5_6] (shouldn't be in output)
                    }
                }
            } else {
                int n = (state.pass - 1) * 3;
                state.opaque = state.nesting[n];
                state.layerDepth = state.nesting[n + 1];
                state.scope = state.nesting[n + 2];
            }
            {
                throw throwable;
            }
        }
        RenderBatch.invalidate(state);
        if (--state.pass == 0) {
            state.world = false;
            state.opaque = state.entryOpaque;
            state.layerDepth = state.entryLayer;
            state.scope = 0;
            if (TELEMETRY) {
                long[] lArray = total;
                synchronized (total) {
                    for (int i = 0; i < total.length; ++i) {
                        int n = i;
                        total[n] = total[n] + state.stats[i];
                        state.stats[i] = 0L;
                    }
                    // ** MonitorExit[var1_1] (shouldn't be in output)
                }
            }
        } else {
            int n = (state.pass - 1) * 3;
            state.opaque = state.nesting[n];
            state.layerDepth = state.nesting[n + 1];
            state.scope = state.nesting[n + 2];
        }
    }

    private static void admit(State state) {
        if (state.checked || !RenderBatch.inPass()) {
            return;
        }
        state.checked = true;
        try {
            String string;
            if (Boolean.getBoolean("combatturbo.render.forceNoVBO")) {
                RenderBatch.reason("forceNoVBO");
                return;
            }
            Object object = state.driver.context();
            if (object == null) {
                RenderBatch.reason("no GL context");
                return;
            }
            state.context = object;
            if (TELEMETRY) {
                state.stats[7] = state.stats[7] + 1L;
                if (state.legacyCheck) {
                    state.stats[12] = state.stats[12] + 1L;
                }
            }
            if ((string = state.driver.admit(object)) != null) {
                if (TELEMETRY) {
                    state.stats[5] = state.stats[5] + 1L;
                }
                RenderBatch.reason(string);
                return;
            }
            if (state.data == null) {
                state.data = ByteBuffer.allocateDirect(327680).order(ByteOrder.nativeOrder());
            }
            state.admitted = true;
        }
        catch (Exception | LinkageError throwable) {
            RenderBatch.reason(throwable.getClass().getSimpleName());
        }
        catch (Throwable throwable) {
            throw RenderBatch.unchecked(throwable);
        }
    }

    public static void enterScope() {
        State state = RenderBatch.state();
        RenderBatch.flush();
        ++state.scope;
        if (!RenderBatch.inPass()) {
            if (TELEMETRY && state.pass != 0) {
                state.stats[4] = state.stats[4] + 1L;
            }
            return;
        }
        RenderBatch.admit(state);
    }

    public static void exitScope() {
        State state = RenderBatch.state();
        try {
            RenderBatch.flush();
        }
        finally {
            if (state.scope > 0) {
                --state.scope;
            }
        }
    }

    public static boolean active() {
        State state = RenderBatch.state();
        return state.admitted && state.opaque == 0 && state.pass == 1 && state.scope > 0;
    }

    public static void barrierBeforeOpaque() {
        State state = RenderBatch.state();
        RenderBatch.flush();
        RenderBatch.invalidate(state);
        ++state.opaque;
    }

    public static void barrierAfterOpaque() {
        State state = RenderBatch.state();
        if (state.opaque > 0) {
            --state.opaque;
        }
        RenderBatch.invalidate(state);
    }

    public static void beforeLayer() {
        RenderBatch.barrierBeforeOpaque();
        ++RenderBatch.state().layerDepth;
    }

    public static void afterLayer() {
        State state = RenderBatch.state();
        if (state.layerDepth > 0) {
            --state.layerDepth;
        }
        RenderBatch.barrierAfterOpaque();
    }

    public static boolean sprite(int n, int n2, int n3, boolean bl) {
        return RenderBatch.reserve(1, 1, n, n2, n3, bl);
    }

    public static boolean flame(int n) {
        return RenderBatch.reserve(2, n, 0, 0, 0, false);
    }

    public static boolean particle(int n, int n2, int n3) {
        return RenderBatch.reserve(3, 1, n, n2, n3, false);
    }

    private static boolean reserve(int n, int n2, int n3, int n4, int n5, boolean bl) {
        State state = RenderBatch.state();
        if (!RenderBatch.active() || n2 <= 0 || n2 > 4096) {
            return false;
        }
        if (state.reserved != 0) {
            throw new IllegalStateException("unfinished render primitive");
        }
        if (state.used != 0 && (state.kind != n || state.texture != n3 || state.src != n4 || state.dst != n5 || state.clamp != bl || state.used + 4 * n2 * 20 > state.data.capacity())) {
            RenderBatch.flush();
        }
        if (!RenderBatch.active()) {
            return false;
        }
        state.kind = n;
        state.texture = n3;
        state.src = n4;
        state.dst = n5;
        state.clamp = bl;
        state.reserved = state.used + 4 * n2 * 20;
        return true;
    }

    public static void vertex(float f, float f2, float f3, float f4, int n) {
        ByteBuffer byteBuffer = RenderBatch.state().data;
        byteBuffer.putFloat(f).putFloat(f2).putFloat(f3).putFloat(f4).put((byte)(n >>> 24)).put((byte)(n >>> 16)).put((byte)(n >>> 8)).put((byte)n);
    }

    public static void post(float f, float f2, int n) {
        State state = RenderBatch.state();
        if (state.reserved != state.data.position() || state.reserved == 0) {
            throw new IllegalStateException("incomplete quad");
        }
        state.lastU = f;
        state.lastV = f2;
        state.lastColor = n;
        state.used = state.reserved;
        state.reserved = 0;
        if (TELEMETRY) {
            long[] lArray = state.stats;
            int n2 = state.kind == 3 ? 9 : state.kind - 1;
            lArray[n2] = lArray[n2] + 1L;
        }
    }

    public static void flush() {
        State state = RenderBatch.state();
        if (state.reserved != 0) {
            state.data.position(state.used);
            state.reserved = 0;
        }
        if (state.used == 0) {
            return;
        }
        try {
            if (state.driver.context() != state.context) {
                RenderBatch.invalidate(state);
                RenderBatch.reason("context changed before draw");
                return;
            }
            state.data.limit(state.used).position(0);
            state.driver.draw(state, state.data);
            if (TELEMETRY) {
                state.stats[2] = state.stats[2] + 1L;
                state.stats[3] = state.stats[3] + (long)state.used;
                state.stats[6] = state.stats[6] + (long)(state.used / 80);
            }
        }
        catch (Throwable throwable) {
            RenderBatch.invalidate(state);
            throw RenderBatch.unchecked(throwable);
        }
        finally {
            state.data.clear();
            state.used = 0;
        }
    }

    static RuntimeException unchecked(Throwable throwable) {
        RuntimeException runtimeException;
        if (throwable instanceof Error) {
            Error error = (Error)throwable;
            throw error;
        }
        if (throwable instanceof RuntimeException) {
            RuntimeException runtimeException2 = (RuntimeException)throwable;
            runtimeException = runtimeException2;
        } else {
            runtimeException = new IllegalStateException(throwable);
        }
        return runtimeException;
    }

    static {
        if (TELEMETRY) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                long[] lArray = total;
                synchronized (total) {
                    long l = total[2];
                    System.err.printf("[CombatTurbo/render] spritesBatched=%d flamesBatched=%d flushes=%d vboBytesUploaded=%d bypassedOpaque=%d bypassedMismatch=%d avgBatchLen=%.2f fallbackReason=%s admitCalls=%d vboOrphans=%d particlesBatched=%d passWorldChecks=%d legacyWorldChecks=%d legacyAdmitCalls=%d%n", total[0], total[1], l, total[3], total[4], total[5], l == 0L ? 0.0 : (double)total[6] / (double)l, fallback, total[7], total[8], total[9], total[10], total[11], total[12]);
                    // ** MonitorExit[var0] (shouldn't be in output)
                    return;
                }
            }, "combat-turbo-render-summary"));
        }
        LOCAL = ThreadLocal.withInitial(() -> new State(new GlBridge()));
    }

    static final class State {
        Driver driver;
        Object context;
        ByteBuffer data;
        int pass;
        int scope;
        int opaque;
        int used;
        int reserved;
        int kind;
        int texture;
        int src;
        int dst;
        int entryOpaque;
        int layerDepth;
        int entryLayer;
        int[] nesting;
        float lastU;
        float lastV;
        int lastColor;
        boolean clamp;
        boolean admitted;
        boolean checked;
        boolean world;
        boolean legacyCheck;
        final long[] stats = TELEMETRY ? new long[13] : null;

        State(Driver driver) {
            this.driver = driver;
        }
    }

    static interface Driver {
        public Object context() throws Throwable;

        default public boolean worldPass() {
            return true;
        }

        public String admit(Object var1) throws Throwable;

        public void draw(State var1, ByteBuffer var2) throws Throwable;
    }
}

