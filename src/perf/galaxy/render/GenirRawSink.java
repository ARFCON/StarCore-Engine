package perf.galaxy.render;

import com.genir.renderer.bridge.interfaces.GLCommand;

/** Bridge injected into Genir Frame: raw appends plus the per-frame pending batch slot. */
public interface GenirRawSink {
    void rawAdd(GLCommand command);

    void rawAdd(GLCommand command, float a, float b, float c, float d);

    Object ssoptimizer$getBatch();

    void ssoptimizer$setBatch(Object batch);
}
