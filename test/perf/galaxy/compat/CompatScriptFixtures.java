package perf.galaxy.compat;

import com.fs.starfarer.api.EveryFrameScript;
import java.util.concurrent.atomic.AtomicInteger;

/** Named EveryFrameScript fixtures for per-item ParallelPolicy tests. */
public final class CompatScriptFixtures {
    private CompatScriptFixtures() {
    }

    public abstract static class Recorder implements EveryFrameScript {
        public final AtomicInteger advances = new AtomicInteger();
        public volatile Thread lastAdvanceThread;

        @Override
        public boolean isDone() {
            return false;
        }

        @Override
        public boolean runWhilePaused() {
            return true;
        }

        @Override
        public void advance(final float amount) {
            lastAdvanceThread = Thread.currentThread();
            advances.incrementAndGet();
        }
    }

    public static final class AllowScript extends Recorder {
    }

    public static final class DenyScript extends Recorder {
    }

    public static final class MainScript extends Recorder {
    }

    public static final class OtherScript extends Recorder {
    }
}
