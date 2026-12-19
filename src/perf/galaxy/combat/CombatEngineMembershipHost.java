/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * mixin/combat/CombatEngineFastMembershipMixin.java.
 */
package perf.galaxy.combat;

import java.util.List;

/** Bridge implemented by patched CombatEngine for pure-Java membership batching. */
public interface CombatEngineMembershipHost {
    List<Object> ssoptimizer$getObjectsToRemove();

    Object ssoptimizer$getObjects();

    Object ssoptimizer$getRenderer();

    void ssoptimizer$removeObjectFromEngine(Object object);
}
