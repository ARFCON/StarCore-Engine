/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * common/combat/BatchRemovable.java.
 */
package perf.galaxy.combat;

/** Reentrant batch-removal scope implemented by patched containers. */
public interface BatchRemovable {
    void ssoptimizer$beginBatchRemove();

    void ssoptimizer$endBatchRemove();
}
