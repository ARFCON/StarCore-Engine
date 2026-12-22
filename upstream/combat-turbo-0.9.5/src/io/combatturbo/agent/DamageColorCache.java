/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.awt.Color;
import java.util.concurrent.atomic.AtomicReferenceArray;

public final class DamageColorCache {
    private static final AtomicReferenceArray<Color> DAMAGE = new AtomicReferenceArray(1024);
    private static final AtomicReferenceArray<Color> CONTRAIL = new AtomicReferenceArray(1024);

    private DamageColorCache() {
    }

    public static Color cachedColor(int n, int n2, int n3, int n4) {
        if (n != 255 || !DamageColorCache.valid(n, n2, n3, n4)) {
            return new Color(n, n2, n3, n4);
        }
        return DamageColorCache.find(DAMAGE, n4 << 2 | (n2 & 1) << 1 | n3 & 1, n, n2, n3, n4);
    }

    public static Color cachedRgba(int n, int n2, int n3, int n4) {
        if (!DamageColorCache.valid(n, n2, n3, n4)) {
            return new Color(n, n2, n3, n4);
        }
        int n5 = DamageColorCache.packed(n, n2, n3, n4);
        n5 ^= n5 >>> 16;
        n5 *= 2146121005;
        n5 ^= n5 >>> 15;
        int n6 = n5 & CONTRAIL.length() - 2;
        int n7 = DamageColorCache.packed(n, n2, n3, n4);
        Color color = CONTRAIL.getAcquire(n6);
        if (color != null && color.getRGB() == n7) {
            return color;
        }
        Color color2 = CONTRAIL.getAcquire(n6 + 1);
        if (color2 != null && color2.getRGB() == n7) {
            return color2;
        }
        Color color3 = new Color(n, n2, n3, n4);
        int n8 = color == null ? n6 : (color2 == null ? n6 + 1 : n6 + (n5 >>> 10 & 1));
        CONTRAIL.setRelease(n8, color3);
        return color3;
    }

    private static boolean valid(int n, int n2, int n3, int n4) {
        return ((n | n2 | n3 | n4) & 0xFFFFFF00) == 0;
    }

    private static int packed(int n, int n2, int n3, int n4) {
        return n4 << 24 | n << 16 | n2 << 8 | n3;
    }

    private static Color find(AtomicReferenceArray<Color> atomicReferenceArray, int n, int n2, int n3, int n4, int n5) {
        Color color = atomicReferenceArray.getAcquire(n);
        if (color != null && color.getRGB() == DamageColorCache.packed(n2, n3, n4, n5)) {
            return color;
        }
        color = new Color(n2, n3, n4, n5);
        atomicReferenceArray.setRelease(n, color);
        return color;
    }
}

