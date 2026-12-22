package perf.galaxy.compat;

import perf.galaxy.api.BatchAdmissionHook;
import perf.galaxy.api.ParallelAdmissionHook;
import perf.galaxy.api.PatchHook;
import perf.galaxy.api.RenderCommandHook;

/** Single-assignment hook slots owned by one adapter contribution. Never invoked on worker threads. */
final class CompatHookSlot {
    static final int PARALLEL = 0;
    static final int BATCH = 1;
    static final int RENDER = 2;
    static final int PATCH = 3;

    private ParallelAdmissionHook parallel;
    private BatchAdmissionHook batch;
    private RenderCommandHook render;
    private PatchHook patch;

    synchronized boolean register(int kind, Object hook) {
        if (hook == null) return false;
        switch (kind) {
            case PARALLEL:
                if (!(hook instanceof ParallelAdmissionHook) || parallel != null) return false;
                parallel = (ParallelAdmissionHook) hook;
                return true;
            case BATCH:
                if (!(hook instanceof BatchAdmissionHook) || batch != null) return false;
                batch = (BatchAdmissionHook) hook;
                return true;
            case RENDER:
                if (!(hook instanceof RenderCommandHook) || render != null) return false;
                render = (RenderCommandHook) hook;
                return true;
            case PATCH:
                if (!(hook instanceof PatchHook) || patch != null) return false;
                patch = (PatchHook) hook;
                return true;
            default:
                return false;
        }
    }

    ParallelAdmissionHook parallel() { return parallel; }
    BatchAdmissionHook batch() { return batch; }
    RenderCommandHook render() { return render; }
    PatchHook patch() { return patch; }
}
