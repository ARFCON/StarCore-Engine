/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

public final class FogOfWarHelper {
    private FogOfWarHelper() {
    }

    public static void revealGrid(boolean[][] blArray, int n, int n2, float f, float f2, float f3) {
        float f4 = (float)Math.ceil(f3 / 500.0f) * 500.0f;
        float f5 = f - f4;
        float f6 = f2 - f4;
        float f7 = f + f4;
        float f8 = f2 + f4;
        for (float f9 = f5; f9 <= f7; f9 += 500.0f) {
            int n3 = n + (int)(f9 / 500.0f);
            if (n3 < 0) continue;
            float f10 = f9 - f;
            float f11 = f10 * f10;
            for (float f12 = f6; f12 <= f8; f12 += 500.0f) {
                float f13;
                float f14;
                float f15;
                boolean[] blArray2;
                int n4 = n2 + (int)(f12 / 500.0f);
                if (n3 >= blArray.length || n4 < 0 || n4 >= blArray[0].length || (blArray2 = blArray[n3])[n4] || (f15 = (float)Math.sqrt(f14 = f11 + (f13 = f12 - f2) * f13)) > f3) continue;
                blArray2[n4] = true;
            }
        }
    }
}

