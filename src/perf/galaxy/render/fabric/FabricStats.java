package perf.galaxy.render.fabric;

/** Counters shared by raw pass-through, observer mode and conservative batching. */
public final class FabricStats {
    int calls;
    int rawCalls;
    int rawVertexCalls;
    int rawFlushes;
    int rawPrimitives;
    int capturedDraws;
    int flushedBatches;
    int fallbackCount;
    int droppedDraws;
    int observerPendingDraws;

    void reset() {
        calls = 0;
        rawCalls = 0;
        rawVertexCalls = 0;
        rawFlushes = 0;
        rawPrimitives = 0;
        capturedDraws = 0;
        flushedBatches = 0;
        fallbackCount = 0;
        droppedDraws = 0;
        observerPendingDraws = 0;
    }

    void call() { calls++; }
    void rawCall() { rawCalls++; }
    void rawVertexCall() { rawVertexCalls++; }
    void rawFlush() { rawFlushes++; }
    void rawPrimitive() { rawPrimitives++; }
    void capturedDraw() { capturedDraws++; }
    void flushedBatch() { flushedBatches++; }
    void fallback() { fallbackCount++; }
    void dropped() { droppedDraws++; }

    void observerDraw() {
        capturedDraws++;
        observerPendingDraws++;
    }

    void observerBarrier() {
        if (observerPendingDraws > 0) {
            flushedBatches++;
            observerPendingDraws = 0;
        }
    }

    void clearObserverPending() { observerPendingDraws = 0; }

    public int calls() { return calls; }
    public int rawCalls() { return rawCalls; }
    public int rawVertexCalls() { return rawVertexCalls; }
    public int rawFlushes() { return rawFlushes; }
    public int rawPrimitives() { return rawPrimitives; }
    public int capturedDraws() { return capturedDraws; }
    public int flushedBatches() { return flushedBatches; }
    public int fallbackCount() { return fallbackCount; }
    public int droppedDraws() { return droppedDraws; }

    public String summary() {
        return "calls=" + calls
            + " rawCalls=" + rawCalls
            + " rawVertexCalls=" + rawVertexCalls
            + " rawFlushes=" + rawFlushes
            + " rawPrimitives=" + rawPrimitives
            + " capturedDraws=" + capturedDraws
            + " flushedBatches=" + flushedBatches
            + " fallbackCount=" + fallbackCount
            + " droppedDraws=" + droppedDraws;
    }
}
