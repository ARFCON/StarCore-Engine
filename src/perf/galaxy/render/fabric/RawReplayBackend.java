package perf.galaxy.render.fabric;

/** RenderBackend that replays captured meshes through a RawGlSink (LWJGL in production). */
public final class RawReplayBackend implements RenderBackend {
    private final RawGlSink sink;

    public RawReplayBackend(RawGlSink sink) {
        if (sink == null) {
            throw new IllegalArgumentException("raw sink required");
        }
        this.sink = sink;
    }

    @Override
    public String name() {
        return "raw-replay";
    }

    @Override
    public void clear(int mask, float r, float g, float b, float a) {
        sink.rawClearColor(r, g, b, a);
        sink.rawClear(mask);
    }

    @Override
    public void submit(RenderBatch batch) {
        if (batch == null) {
            return;
        }
        for (Mesh mesh : batch.meshes()) {
            replay(mesh);
        }
    }

    private void replay(Mesh mesh) {
        if (mesh.vertexCount() == 0) {
            return;
        }
        sink.rawBegin(GlConstants.GL_TRIANGLES);
        for (int i = 0; i < mesh.vertexCount(); i++) {
            Vertex vertex = mesh.vertex(i);
            sink.rawColor4f(vertex.r, vertex.g, vertex.b, vertex.a);
            sink.rawTexCoord2f(vertex.u, vertex.v);
            sink.rawVertex3f(vertex.x, vertex.y, vertex.z);
        }
        sink.rawEnd();
    }

    @Override
    public void flush() {
        sink.rawFlush();
    }
}
