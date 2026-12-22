/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.ai;

public final class WaveContext {
    public static final int NONE = 0;
    public static final int WAVE1 = 1;
    public static final int WAVE2 = 2;
    private static final ThreadLocal<Integer> CURRENT = new ThreadLocal();

    private WaveContext() {
    }

    public static void enter(int n) {
        CURRENT.set(n);
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static int current() {
        Integer n = CURRENT.get();
        return n == null ? 0 : n;
    }

    public static boolean isWave1() {
        return WaveContext.current() == 1;
    }

    public static boolean isWave2() {
        return WaveContext.current() == 2;
    }
}

