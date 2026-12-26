package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Offline test backend that records events without touching native GL. */
public final class RecordingBackend implements RenderBackend {
    private final List<RenderBatch> batches = new ArrayList<>();
    private final List<String> events = new ArrayList<>();

    @Override
    public String name() {
        return "recording";
    }

    @Override
    public void clear(int mask, float r, float g, float b, float a) {
        events.add("clear:" + mask);
    }

    @Override
    public void submit(RenderBatch batch) {
        batches.add(batch);
        events.add("batch:" + batch.drawCount() + ":" + batch.key().textureId());
    }

    @Override
    public void flush() {
        events.add("flush");
    }

    public List<RenderBatch> batches() {
        return Collections.unmodifiableList(new ArrayList<>(batches));
    }

    public List<String> events() {
        return Collections.unmodifiableList(new ArrayList<>(events));
    }
}
