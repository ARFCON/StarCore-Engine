package perf.galaxy.render;

import java.util.concurrent.atomic.AtomicBoolean;
import perf.galaxy.agent.GalaxyAgent;

/** One-shot, exception-safe reporting used by MociRenderGuardTransformer. */
public final class MociRenderGuard {
    private static final AtomicBoolean REPORTED = new AtomicBoolean(false);

    private MociRenderGuard() {
    }

    public static void onFailure(final Throwable failure) {
        try {
            if (!REPORTED.compareAndSet(false, true)) return;
            String detail = failure == null ? "unknown" : failure.toString();
            GalaxyAgent.log("MOCI_RENDER_GUARD disabled=true (SparkRenderer OpenGL failure contained; game continues) reason=" + detail);
        } catch (Throwable ignored) {
            // Never let the guard itself escape a render call.
        }
    }
}
