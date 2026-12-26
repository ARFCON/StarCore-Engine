package perf.galaxy.render.fabric;

/** Render backend boundary; the OpenGL passthrough and future Vulkan backend implement this. */
public interface RenderBackend {
    String name();
    void clear(int mask, float r, float g, float b, float a);
    void submit(RenderBatch batch);
    void flush();
    default void close() { }

    RenderBackend NOOP = new RenderBackend() {
        @Override public String name() { return "noop"; }
        @Override public void clear(int mask, float r, float g, float b, float a) { }
        @Override public void submit(RenderBatch batch) { }
        @Override public void flush() { }
    };
}
