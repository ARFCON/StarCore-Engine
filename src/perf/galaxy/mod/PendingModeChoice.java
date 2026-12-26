package perf.galaxy.mod;

import java.util.concurrent.atomic.AtomicReference;

/** Thread-safe one-slot transfer from Swing/other threads to the main-thread campaign script. */
final class PendingModeChoice {
    private final AtomicReference<String> pending = new AtomicReference<String>();

    void offer(final String mode) {
        pending.set(mode);
    }

    String poll() {
        return pending.getAndSet(null);
    }
}
