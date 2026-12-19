/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * mixin/combat/CombatEngineFastMembershipMixin.java.
 */
package perf.galaxy.combat;

import java.util.ArrayList;
import java.util.List;
import perf.galaxy.index.FastContainsArrayList;

/** Pure-Java side of CombatEngine fast membership lists and executeRemoves batching. */
public final class CombatEngineMembershipSupport {
    private CombatEngineMembershipSupport() {
    }

    @SuppressWarnings("unchecked")
    public static List<Object> toFastList(final List<?> list) {
        if (list instanceof FastContainsArrayList<?>) {
            return (List<Object>) list;
        }
        if (list == null || list.isEmpty()) {
            return new FastContainsArrayList<Object>();
        }
        return new FastContainsArrayList<Object>(list);
    }

    public static void executeRemoves(final CombatEngineMembershipHost host) {
        while (true) {
            final List<Object> pending = host.ssoptimizer$getObjectsToRemove();
            if (pending.isEmpty()) {
                return;
            }
            final List<Object> copy = new ArrayList<Object>(pending);
            pending.clear();
            final BatchScope scope = beginBatch(copy.size(),
                    host.ssoptimizer$getObjects(), host.ssoptimizer$getRenderer());
            try {
                for (int i = 0, n = copy.size(); i < n; i++) {
                    host.ssoptimizer$removeObjectFromEngine(copy.get(i));
                }
            } finally {
                endBatch(scope);
            }
        }
    }

    private static BatchScope beginBatch(final int size, final Object repository, final Object renderer) {
        if (size < 2) {
            return null;
        }
        final BatchRemovable repo = repository instanceof BatchRemovable ? (BatchRemovable) repository : null;
        final BatchRemovable view = renderer instanceof BatchRemovable ? (BatchRemovable) renderer : null;
        if (repo == null && view == null) {
            return null;
        }
        if (repo != null) {
            repo.ssoptimizer$beginBatchRemove();
        }
        if (view != null) {
            try {
                view.ssoptimizer$beginBatchRemove();
            } catch (final Throwable failure) {
                if (repo != null) {
                    repo.ssoptimizer$endBatchRemove();
                }
                throw failure;
            }
        }
        return new BatchScope(repo, view);
    }

    private static void endBatch(final BatchScope scope) {
        if (scope == null) {
            return;
        }
        try {
            if (scope.renderer != null) {
                scope.renderer.ssoptimizer$endBatchRemove();
            }
        } finally {
            if (scope.repository != null) {
                scope.repository.ssoptimizer$endBatchRemove();
            }
        }
    }

    private static final class BatchScope {
        private final BatchRemovable repository;
        private final BatchRemovable renderer;

        private BatchScope(final BatchRemovable repository, final BatchRemovable renderer) {
            this.repository = repository;
            this.renderer = renderer;
        }
    }
}
