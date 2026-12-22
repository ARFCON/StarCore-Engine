/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

public final class FloatPairAccum {
    private final float[] xs;
    private final float[] ys;
    private int count;

    public FloatPairAccum(int n) {
        this.xs = new float[n];
        this.ys = new float[n];
    }

    public void add(float f, float f2) {
        this.xs[this.count] = f;
        this.ys[this.count] = f2;
        ++this.count;
    }

    public float[] fit() {
        float[] fArray;
        float f;
        int n;
        if (this.count == 0) {
            return new float[2];
        }
        float f2 = 0.0f;
        float f3 = 0.0f;
        for (n = 0; n < this.count; ++n) {
            f2 += this.xs[n];
        }
        f2 /= (float)this.count;
        for (n = 0; n < this.count; ++n) {
            f3 += this.ys[n];
        }
        f3 /= (float)this.count;
        float f4 = 0.0f;
        float f5 = 0.0f;
        for (int i = 0; i < this.count; ++i) {
            f = this.xs[i];
            float f6 = this.ys[i];
            f4 += (f - f2) * (f6 - f3);
            f5 += (f - f2) * (f - f2);
        }
        float f7 = 0.0f;
        if (f5 > 0.0f) {
            f7 = f4 / f5;
        }
        f = f3 - f7 * f2;
        if (Float.isFinite(f7) && Float.isFinite(f)) {
            float[] fArray2 = new float[2];
            fArray2[0] = f7;
            fArray = fArray2;
            fArray2[1] = f;
        } else {
            fArray = null;
        }
        return fArray;
    }
}

