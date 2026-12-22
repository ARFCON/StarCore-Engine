/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.ai;

import io.combatturbo.agent.ai.ParallelAiRuntime;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

public final class CombatWorkerPool
implements AutoCloseable {
    private static final ThreadLocal<Boolean> WORKER = new ThreadLocal();
    private static final ThreadLocal<Boolean> TASK = new ThreadLocal();
    private final Object lock = new Object();
    private final Thread[] team;
    private final AtomicInteger cursor = new AtomicInteger();
    private volatile boolean stopping;
    private volatile boolean broken;
    private boolean running;
    private int epoch;
    private int limit;
    private int outstanding;
    private int grain;
    private IntConsumer body;
    private volatile Throwable failure;

    public static boolean isWorkerThread() {
        return WORKER.get() == Boolean.TRUE;
    }

    public static boolean inParallelTask() {
        return TASK.get() == Boolean.TRUE;
    }

    public static int configuredWorkers() {
        int n = Math.min(6, Math.max(2, Runtime.getRuntime().availableProcessors() - 2));
        return Math.min(32, Math.max(1, Integer.getInteger("combatturbo.ai.workers", n)));
    }

    public CombatWorkerPool(int n) {
        if (n < 1 || n > 32) {
            throw new IllegalArgumentException("workers");
        }
        this.team = new Thread[n];
        try {
            for (int i = 0; i < n; ++i) {
                this.team[i] = new Thread(null, this::worker, "combat-turbo-ai-" + i, 0L, false);
                this.team[i].setDaemon(true);
                this.team[i].setContextClassLoader(null);
                this.team[i].start();
            }
        }
        catch (Error | RuntimeException throwable) {
            this.close();
            throw throwable;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void worker() {
        WORKER.set(Boolean.TRUE);
        int n = 0;
        while (true) {
            Object object = this.lock;
            synchronized (object) {
                while (!this.stopping && this.epoch == n) {
                    try {
                        this.lock.wait();
                    }
                    catch (InterruptedException interruptedException) {}
                }
                if (this.stopping) {
                    return;
                }
                n = this.epoch;
            }
            this.help();
            object = this.lock;
            synchronized (object) {
                if (--this.outstanding == 0) {
                    this.lock.notifyAll();
                }
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void help() {
        Boolean bl = TASK.get();
        TASK.set(Boolean.TRUE);
        try {
            int n;
            while (this.failure == null && (n = this.cursor.getAndAdd(this.grain)) < this.limit) {
                int n2 = Math.min(this.limit, n + this.grain);
                while (n < n2) {
                    this.body.accept(n);
                    ++n;
                }
            }
        }
        catch (Throwable throwable) {
            this.failure = throwable;
        }
        finally {
            if (bl == null) {
                TASK.remove();
            } else {
                TASK.set(bl);
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public boolean run(int n, IntConsumer intConsumer) {
        if (n < 0 || n > 0x7FFFEFFF || intConsumer == null) {
            throw new IllegalArgumentException();
        }
        Object object = this.lock;
        synchronized (object) {
            if (this.stopping || this.broken || this.running) {
                return false;
            }
            if (n == 0) {
                return true;
            }
            this.running = true;
            this.limit = n;
            this.grain = Math.max(1, Math.min(16, n / (this.team.length * 8)));
            this.cursor.set(0);
            this.body = intConsumer;
            this.outstanding = this.team.length;
            ++this.epoch;
            this.lock.notifyAll();
        }
        this.help();
        boolean bl = false;
        Object object2 = this.lock;
        synchronized (object2) {
            while (this.outstanding != 0) {
                try {
                    this.lock.wait();
                }
                catch (InterruptedException interruptedException) {
                    bl = true;
                }
            }
            if (this.failure != null) {
                this.broken = true;
                ParallelAiRuntime.logFailure(this.failure);
                this.failure = null;
            }
            this.body = null;
            this.running = false;
            this.lock.notifyAll();
        }
        if (bl) {
            Thread.currentThread().interrupt();
        }
        return !this.broken;
    }

    public boolean tripped() {
        return this.broken;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void close() {
        boolean bl = false;
        Thread[] threadArray = this.lock;
        synchronized (this.lock) {
            while (this.running) {
                try {
                    this.lock.wait();
                }
                catch (InterruptedException interruptedException) {
                    bl = true;
                }
            }
            this.stopping = true;
            this.lock.notifyAll();
            // ** MonitorExit[var2_2] (shouldn't be in output)
            block8: for (Thread thread : this.team) {
                if (thread == null || thread == Thread.currentThread()) continue;
                while (true) {
                    try {
                        thread.join();
                        continue block8;
                    }
                    catch (InterruptedException interruptedException) {
                        bl = true;
                        continue;
                    }
                    break;
                }
            }
            if (bl) {
                Thread.currentThread().interrupt();
            }
            return;
        }
    }
}

