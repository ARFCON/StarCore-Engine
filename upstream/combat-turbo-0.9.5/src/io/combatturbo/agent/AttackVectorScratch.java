/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.util.Arrays;

public final class AttackVectorScratch {
    private static final ThreadLocal<State> LOCAL = ThreadLocal.withInitial(State::new);

    private AttackVectorScratch() {
    }

    public static Object[] acquire(Class<?> clazz) {
        State state = LOCAL.get();
        if (state.busy) {
            return null;
        }
        if (state.vectorType != clazz) {
            Arrays.fill(state.vectors, null);
            state.vectorType = clazz;
        }
        state.busy = true;
        return state.vectors;
    }

    public static void release(Object[] objectArray) {
        if (objectArray != null) {
            AttackVectorScratch.LOCAL.get().busy = false;
        }
    }

    private static final class State {
        final Object[] vectors = new Object[3];
        Class<?> vectorType;
        boolean busy;

        private State() {
        }
    }
}

