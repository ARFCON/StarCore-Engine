/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

public final class TessReplayEntry {
    public final int rBits;
    public final int gBits;
    public final int bBits;
    private final float[] inputXY;
    private final int[] primModes;
    private final int[] primCounts;
    private final double[] vertexData;

    TessReplayEntry(float f, float f2, float f3, float[] fArray, int[] nArray, int[] nArray2, double[] dArray) {
        this.rBits = TessReplayEntry.bits(f);
        this.gBits = TessReplayEntry.bits(f2);
        this.bBits = TessReplayEntry.bits(f3);
        this.inputXY = (float[])fArray.clone();
        this.primModes = nArray;
        this.primCounts = nArray2;
        this.vertexData = dArray;
    }

    static int bits(float f) {
        return Float.floatToRawIntBits(f);
    }

    public boolean matchesRgb(float f, float f2, float f3) {
        return this.rBits == TessReplayEntry.bits(f) && this.gBits == TessReplayEntry.bits(f2) && this.bBits == TessReplayEntry.bits(f3);
    }

    public boolean matchesInputLen(int n) {
        return n == this.inputXY.length / 2 - 1;
    }

    public boolean matchesPoint(int n, float f, float f2) {
        return TessReplayEntry.bits(f) == TessReplayEntry.bits(this.inputXY[n]) && TessReplayEntry.bits(f2) == TessReplayEntry.bits(this.inputXY[n + 1]);
    }

    public int primitiveSize() {
        return this.primModes.length;
    }

    public int mode(int n) {
        return this.primModes[n];
    }

    public int count(int n) {
        return this.primCounts[n];
    }

    public double value(int n) {
        return this.vertexData[n];
    }
}

