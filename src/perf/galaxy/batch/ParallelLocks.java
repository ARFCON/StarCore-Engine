package perf.galaxy.batch;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reentrant per-owner locks used to partition campaign parallel work by dependency owner
 * (location, market, fleet). Same-key work serializes; different keys run in parallel.
 */
public final class ParallelLocks {
    private static final Object UNOWNED = new Object();
    private static final Map<Object, ReentrantLock> LOCKS =
            Collections.synchronizedMap(new WeakHashMap<Object, ReentrantLock>());

    private ParallelLocks() { }

    public static ReentrantLock lockFor(final Object owner) {
        Object key = owner == null ? UNOWNED : owner;
        synchronized (LOCKS) {
            ReentrantLock lock = LOCKS.get(key);
            if (lock == null) {
                lock = new ReentrantLock();
                LOCKS.put(key, lock);
            }
            return lock;
        }
    }

    public static void run(final Object owner, final Runnable action) {
        if (action == null) return;
        ReentrantLock lock = lockFor(owner);
        lock.lock();
        try {
            action.run();
        } finally {
            lock.unlock();
        }
    }
}
