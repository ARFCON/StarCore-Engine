/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.TessReplayEntry;
import java.lang.reflect.Field;
import java.util.Arrays;

public final class TessCapture {
    public static final TessCapture HIT = new TessCapture(null);
    private static final int MAX_VERTICES = 65536;
    private final float[] xy;
    private int[] modes = new int[4];
    private int[] counts = new int[4];
    private double[] xyzrgb = new double[48];
    private int primitives;
    private int size;
    private boolean open;
    private boolean failed;

    public TessCapture(float[] fArray) {
        this.xy = fArray;
    }

    public void onBegin(int n) {
        if (this.failed || this.open || this.primitives == 65536) {
            this.failed = true;
            return;
        }
        if (this.primitives == this.modes.length) {
            this.modes = Arrays.copyOf(this.modes, this.primitives * 2);
            this.counts = Arrays.copyOf(this.counts, this.primitives * 2);
        }
        this.modes[this.primitives] = n;
        this.open = true;
    }

    public void onVertex(double[] dArray) {
        if (this.failed || !this.open || dArray == null || dArray.length < 6 || this.size == 393216) {
            this.failed = true;
            return;
        }
        if (this.size + 6 > this.xyzrgb.length) {
            this.xyzrgb = Arrays.copyOf(this.xyzrgb, this.xyzrgb.length * 2);
        }
        System.arraycopy(dArray, 0, this.xyzrgb, this.size, 6);
        this.size += 6;
        int n = this.primitives;
        this.counts[n] = this.counts[n] + 1;
    }

    public void onEnd() {
        if (this.failed || !this.open) {
            this.failed = true;
            return;
        }
        ++this.primitives;
        this.open = false;
    }

    public void onError() {
        this.failed = true;
    }

    public TessReplayEntry finish(float f, float f2, float f3) {
        if (this.failed || this.open || this.xy == null) {
            return null;
        }
        return new TessReplayEntry(f, f2, f3, this.xy, Arrays.copyOf(this.modes, this.primitives), Arrays.copyOf(this.counts, this.primitives), Arrays.copyOf(this.xyzrgb, this.size));
    }

    public static boolean carriersReady(Class<?> clazz, Class<?> clazz2) {
        try {
            return TessCapture.carrier(clazz, "io$ct$tessCache") && TessCapture.carrier(clazz2, "io$ct$capture") && clazz2.getDeclaredMethod("error", Integer.TYPE).getReturnType() == Void.TYPE;
        }
        catch (LinkageError | ReflectiveOperationException | SecurityException throwable) {
            return false;
        }
    }

    private static boolean carrier(Class<?> clazz, String string) throws NoSuchFieldException {
        Field field = clazz.getDeclaredField(string);
        return field.isSynthetic() && field.getType() == Object.class && field.getModifiers() == 4225;
    }
}

