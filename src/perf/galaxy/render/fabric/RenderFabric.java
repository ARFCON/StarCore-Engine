package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.List;
import perf.galaxy.render.FrPresence;

/**
 * Render Fabric coordinator. OFF and OBSERVER modes forward every recognized call to the
 * configured RawGlSink; OBSERVER additionally keeps shadow state and counters. BATCH mode is
 * conservative: immediate primitives are buffered and replayed later, while every state/matrix/
 * texture/clear call flushes pending draws first and then executes through RawGlSink.
 */
public final class RenderFabric {
    private static final RenderFabric INSTANCE = new RenderFabric();

    private final ShadowState state = new ShadowState();
    private final CommandGraph graph = new CommandGraph();
    private final ImmediateCapture capture = new ImmediateCapture();
    final FabricStats stats = new FabricStats();
    private final FabricGlState glState = new FabricGlState(this);
    private RawGlSink rawSink = RawGlSink.NONE;
    private RenderBackend backend = RenderBackend.NOOP;
    private RenderPipeline pipeline;
    private FabricMode mode = FabricMode.OFF;
    private boolean rawMode;
    private boolean observerPrimitiveSupported;
    private boolean observerPrimitiveActive;
    private String disabledReason = "disabled";
    private int maxPendingDraws = 256;

    private RenderFabric() { }

    public static RenderFabric get() {
        return INSTANCE;
    }

    public void reset() {
        if (pipeline != null) {
            pipeline.close();
            pipeline = null;
        }
        state.reset();
        graph.clear();
        capture.abort();
        backend = RenderBackend.NOOP;
        rawSink = RawGlSink.NONE;
        mode = FabricMode.OFF;
        rawMode = false;
        observerPrimitiveSupported = false;
        observerPrimitiveActive = false;
        disabledReason = "disabled";
        maxPendingDraws = 256;
        stats.reset();
    }

    public void setBackend(RenderBackend value) {
        backend = value == null ? RenderBackend.NOOP : value;
    }

    public void setRawSink(RawGlSink value) {
        rawSink = value == null ? RawGlSink.NONE : value;
    }

    public RawGlSink rawSink() { return rawSink; }
    RawGlSink rawGl() { return rawSink; }
    public void setPipeline(RenderPipeline value) { pipeline = value; }
    public RenderPipeline pipeline() { return pipeline; }
    public ShadowState state() { return state; }
    public CommandGraph graph() { return graph; }
    public RenderBackend backend() { return backend; }
    public FabricMode mode() { return mode; }
    public boolean isEnabled() { return mode != FabricMode.OFF; }
    public boolean isObserverMode() { return mode == FabricMode.OBSERVER; }
    public boolean isBatchMode() { return mode == FabricMode.BATCH; }
    public String disabledReason() { return disabledReason; }
    public int maxPendingDraws() { return maxPendingDraws; }
    public void setMaxPendingDraws(int value) { maxPendingDraws = Math.max(1, value); }
    public int calls() { return stats.calls(); }
    public int rawCalls() { return stats.rawCalls(); }
    public int rawVertexCalls() { return stats.rawVertexCalls(); }
    public int fallbackCount() { return stats.fallbackCount(); }
    public int rawFlushCount() { return stats.rawFlushes(); }
    public int flushedBatches() { return stats.flushedBatches(); }
    public int capturedDraws() { return stats.capturedDraws(); }
    public int rawPrimitiveCount() { return stats.rawPrimitives(); }
    public int droppedDraws() { return stats.droppedDraws(); }

    public String statsLine() {
        String suffix = disabledReason.isEmpty() ? "" : " disabledReason=" + disabledReason;
        return "mode=" + mode + " " + stats.summary() + suffix;
    }

    /** Enables safe observer mode: every recognized call executes raw, only counters/shadow update. */
    public void enableObserver() {
        if (!requireRawSink()) {
            return;
        }
        prepareMode(FabricMode.OBSERVER);
    }

    /** Enables conservative batching; defaults backend to RawReplayBackend(rawSink). */
    public void enableBatching() {
        if (!requireRawSink()) {
            return;
        }
        prepareMode(FabricMode.BATCH);
        if (backend == RenderBackend.NOOP) {
            backend = new RawReplayBackend(rawSink);
        }
    }

    /** Backward-compatible alias for enableBatching(). */
    public void enable() {
        enableBatching();
    }

    public void disable(String reason) {
        if (mode != FabricMode.OFF) {
            stats.fallback();
        }
        mode = FabricMode.OFF;
        rawMode = false;
        observerPrimitiveSupported = false;
        observerPrimitiveActive = false;
        disabledReason = reason == null ? "" : reason;
        stats.clearObserverPending();
        capture.abort();
        graph.clear();
    }

    private boolean requireRawSink() {
        if (FrPresence.isPresent() && !Boolean.getBoolean("starsector.galaxy.renderFabric.forceWithFr")) {
            deny("fr-present");
            return false;
        }
        if (rawSink == null || rawSink == RawGlSink.NONE) {
            deny("raw-sink-missing");
            return false;
        }
        return true;
    }

    private void deny(String reason) {
        mode = FabricMode.OFF;
        rawMode = false;
        observerPrimitiveSupported = false;
        observerPrimitiveActive = false;
        disabledReason = reason;
    }

    private void prepareMode(FabricMode next) {
        capture.abort();
        graph.clear();
        deny("");
        stats.clearObserverPending();
        mode = next;
    }

    public void begin(int glMode) {
        stats.call();
        if (mode == FabricMode.OFF) {
            rawBegin(glMode);
            return;
        }
        if (mode == FabricMode.OBSERVER) {
            rawBegin(glMode);
            observerPrimitiveSupported = ImmediateCapture.isSupportedMode(glMode);
            observerPrimitiveActive = true;
            return;
        }
        beginBatch(glMode);
    }

    private void beginBatch(int glMode) {
        if (rawMode) {
            rawBegin(glMode);
            return;
        }
        if (capture.isActive()) {
            capture.abort();
            stats.dropped();
        }
        if (ImmediateCapture.isSupportedMode(glMode)
                && capture.begin(glMode, state.getCurrentColor(), state.getCurrentTexCoord())) {
            return;
        }
        flushBatchBarrier();
        rawMode = true;
        rawBegin(glMode);
    }

    private void rawBegin(int glMode) {
        rawSink.rawBegin(glMode);
        stats.rawCall();
        stats.rawPrimitive();
    }

    public void end() {
        stats.call();
        if (mode == FabricMode.OFF) {
            rawSink.rawEnd();
            stats.rawCall();
            return;
        }
        if (mode == FabricMode.OBSERVER) {
            rawSink.rawEnd();
            stats.rawCall();
            if (observerPrimitiveSupported) {
                stats.observerDraw();
            }
            observerPrimitiveSupported = false;
            observerPrimitiveActive = false;
            return;
        }
        endBatch();
    }

    private void endBatch() {
        if (rawMode) {
            rawSink.rawEnd();
            stats.rawCall();
            rawMode = false;
            return;
        }
        if (!capture.isActive()) {
            return;
        }
        Mesh mesh = capture.end();
        if (mesh == null) {
            return;
        }
        ClipRect unbounded = ClipRect.unbounded();
        graph.add(RenderCommand.draw(mesh, BatchKey.from(state, unbounded), unbounded));
        stats.capturedDraw();
        if (graph.size() >= maxPendingDraws) {
            flushPendingInternal();
        }
    }

    public void vertex2f(float x, float y) {
        stats.call();
        if (mode != FabricMode.BATCH || rawMode || !capture.isActive()) {
            rawSink.rawVertex2f(x, y);
            stats.rawCall();
            stats.rawVertexCall();
        } else {
            capture.vertex2f(x, y);
        }
    }

    public void vertex3f(float x, float y, float z) {
        stats.call();
        if (mode != FabricMode.BATCH || rawMode || !capture.isActive()) {
            rawSink.rawVertex3f(x, y, z);
            stats.rawCall();
            stats.rawVertexCall();
        } else {
            capture.vertex3f(x, y, z);
        }
    }

    public void texCoord2f(float s, float t) {
        stats.call();
        texCoord(false, s, t, 0f, 0f);
    }

    public void texCoord4f(float s, float t, float p, float q) {
        stats.call();
        texCoord(true, s, t, p, q);
    }

    private void texCoord(boolean four, float s, float t, float p, float q) {
        if (mode == FabricMode.OFF) {
            rawTexCoord(four, s, t, p, q);
            stats.rawCall();
            return;
        }
        state.texCoord2f(s, t);
        if (mode == FabricMode.OBSERVER) {
            rawTexCoord(four, s, t, p, q);
            stats.rawCall();
            if (!observerPrimitiveActive) {
                afterObserverState();
            }
            return;
        }
        if (rawMode) {
            rawTexCoord(four, s, t, p, q);
            stats.rawCall();
        } else if (capture.isActive()) {
            if (four) {
                capture.texCoord4f(s, t, p, q);
            } else {
                capture.texCoord2f(s, t);
            }
        } else {
            beforeStateCall();
            rawTexCoord(four, s, t, p, q);
            stats.rawCall();
        }
    }

    private void rawTexCoord(boolean four, float s, float t, float p, float q) {
        if (four) {
            rawSink.rawTexCoord4f(s, t, p, q);
        } else {
            rawSink.rawTexCoord2f(s, t);
        }
    }

    public void color3f(float r, float g, float b) {
        stats.call();
        color(false, r, g, b, 0f);
    }

    public void color4f(float r, float g, float b, float a) {
        stats.call();
        color(true, r, g, b, a);
    }

    private void color(boolean four, float r, float g, float b, float a) {
        if (mode == FabricMode.OFF) {
            rawColor(four, r, g, b, a);
            stats.rawCall();
            return;
        }
        if (four) {
            state.color4f(r, g, b, a);
        } else {
            state.color3f(r, g, b);
        }
        if (mode == FabricMode.OBSERVER) {
            rawColor(four, r, g, b, a);
            stats.rawCall();
            if (!observerPrimitiveActive) {
                afterObserverState();
            }
            return;
        }
        if (rawMode) {
            rawColor(four, r, g, b, a);
            stats.rawCall();
        } else if (capture.isActive()) {
            if (four) {
                capture.color4f(r, g, b, a);
            } else {
                capture.color3f(r, g, b);
            }
        } else {
            beforeStateCall();
            rawColor(four, r, g, b, a);
            stats.rawCall();
        }
    }

    private void rawColor(boolean four, float r, float g, float b, float a) {
        if (four) {
            rawSink.rawColor4f(r, g, b, a);
        } else {
            rawSink.rawColor3f(r, g, b);
        }
    }

    public void enableCapability(int capability) { glState.enable(capability); }
    public void disableCapability(int capability) { glState.disable(capability); }
    public void blendFunc(int source, int destination) { glState.blendFunc(source, destination); }
    public void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        glState.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }
    public void depthMask(boolean flag) { glState.depthMask(flag); }
    public void colorMask(boolean r, boolean g, boolean b, boolean a) { glState.colorMask(r, g, b, a); }
    public void scissor(int x, int y, int width, int height) { glState.scissor(x, y, width, height); }
    public void viewport(int x, int y, int width, int height) { glState.viewport(x, y, width, height); }
    public void clearColor(float r, float g, float b, float a) { glState.clearColor(r, g, b, a); }
    public void clear(int mask) { glState.clear(mask); }
    public void matrixMode(int mode) { glState.matrixMode(mode); }
    public void loadIdentity() { glState.loadIdentity(); }
    public void pushMatrix() { glState.pushMatrix(); }
    public void popMatrix() { glState.popMatrix(); }
    public void translatef(float x, float y, float z) { glState.translatef(x, y, z); }
    public void rotatef(float angle, float x, float y, float z) { glState.rotatef(angle, x, y, z); }
    public void scalef(float x, float y, float z) { glState.scalef(x, y, z); }
    public void ortho(double left, double right, double bottom, double top, double near, double far) {
        glState.ortho(left, right, bottom, top, near, far);
    }
    public void bindTexture(int target, int texture) { glState.bindTexture(target, texture); }
    public int genTextures() { return glState.genTextures(); }
    public void deleteTextures(int texture) { glState.deleteTextures(texture); }
    public void texParameteri(int target, int name, int value) { glState.texParameteri(target, name, value); }
    public void texEnvi(int target, int name, int value) { glState.texEnvi(target, name, value); }

    public void flushForRaw() {
        stats.call();
        if (mode == FabricMode.OFF) {
            rawSink.rawFlush();
            stats.rawFlush();
            return;
        }
        if (mode == FabricMode.OBSERVER) {
            stats.observerBarrier();
            rawSink.rawFlush();
            stats.rawFlush();
            return;
        }
        flushBatchBarrier();
    }

    private void flushBatchBarrier() {
        if (capture.isActive()) {
            capture.abort();
            stats.dropped();
        }
        flushPendingInternal();
        rawSink.rawFlush();
        stats.rawFlush();
    }

    public void flush() {
        stats.call();
        if (mode == FabricMode.OFF) {
            return;
        }
        if (mode == FabricMode.OBSERVER) {
            stats.observerBarrier();
            return;
        }
        if (capture.isActive()) {
            capture.abort();
            stats.dropped();
        }
        flushPendingInternal();
    }

    void beforeStateCall() {
        if (capture.isActive()) {
            capture.abort();
            stats.dropped();
        }
        flushPendingInternal();
    }

    void afterObserverState() {
        stats.observerBarrier();
    }

    private void flushPendingInternal() {
        List<RenderCommand> commands = graph.commands();
        graph.clear();
        if (commands.isEmpty()) {
            return;
        }
        try {
            submitCommands(commands);
        } catch (Throwable failure) {
            failClosed(failure);
        }
    }

    private void submitCommands(List<RenderCommand> commands) {
        List<RenderCommand> segment = new ArrayList<>();
        for (RenderCommand command : commands) {
            if (command.isDraw()) {
                segment.add(command);
                continue;
            }
            flushSegment(segment);
            if (command.isClear()) {
                float[] color = command.clearColor();
                backend.clear(command.clearMask(), color[0], color[1], color[2], color[3]);
            }
        }
        flushSegment(segment);
        backend.flush();
    }

    private void flushSegment(List<RenderCommand> segment) {
        if (segment.isEmpty()) {
            return;
        }
        List<RenderBatch> batches = BatchBuilder.build(segment);
        for (RenderBatch batch : batches) {
            backend.submit(batch);
            stats.flushedBatch();
        }
        segment.clear();
    }

    private void failClosed(Throwable failure) {
        mode = FabricMode.OFF;
        rawMode = false;
        observerPrimitiveSupported = false;
        observerPrimitiveActive = false;
        stats.fallback();
        String message = failure.getMessage();
        disabledReason = "backend:" + failure.getClass().getSimpleName() + (message == null ? "" : ":" + message);
        capture.abort();
        graph.clear();
        stats.clearObserverPending();
    }
}