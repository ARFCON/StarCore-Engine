/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.render.RenderBatch;
import java.awt.Color;

public final class FlameHooks {
    private static final ThreadLocal<Strip> SCRATCH = ThreadLocal.withInitial(Strip::new);

    private FlameHooks() {
    }

    public static void flushBeforeTransform() {
        RenderBatch.flush();
    }

    public static void textureBarrier(Object object) {
        if (!RenderBatch.active()) {
            return;
        }
        if (object == null || object.getClass().getClassLoader() != FlameHooks.class.getClassLoader() || !object.getClass().getName().equals("com.fs.graphics.Object")) {
            RenderBatch.state().admitted = false;
        }
    }

    public static Strip prepare(Color color) {
        if (!RenderBatch.active()) {
            return null;
        }
        if (color == null || color.getClass() != Color.class) {
            RenderBatch.flush();
            RenderBatch.state().admitted = false;
            return null;
        }
        Strip strip = SCRATCH.get();
        strip.reset();
        return strip;
    }

    public static void glRotatef(float f, float f2, float f3, float f4, Strip strip) {
        if (f2 != 0.0f || f3 != 0.0f || f4 != 1.0f) {
            strip.valid = false;
            return;
        }
        strip.rotate(f);
    }

    public static void glTranslatef(float f, float f2, float f3, Strip strip) {
        if (f3 != 0.0f) {
            strip.valid = false;
            return;
        }
        strip.translate(f, f2);
    }

    public static void glScalef(float f, float f2, float f3, Strip strip) {
        if (f3 != 1.0f) {
            strip.valid = false;
            return;
        }
        strip.scale(f, f2);
    }

    public static void color(Color color, int n, Strip strip) {
        strip.rgba = FlameHooks.pack(color, n);
    }

    static int pack(Color color, int n) {
        return color.getRed() << 24 | color.getGreen() << 16 | color.getBlue() << 8 | n & 0xFF;
    }

    public static void glTexCoord2f(float f, float f2, Strip strip) {
        strip.u = f;
        strip.v = f2;
    }

    public static void glVertex2f(float f, float f2, Strip strip) {
        strip.vertex(f, f2);
    }

    public static boolean commit(Strip strip) {
        if (!strip.valid || strip.n != 4 && strip.n != 6 || !RenderBatch.flame(strip.n / 2 - 1)) {
            RenderBatch.flush();
            return false;
        }
        for (int i = 0; i < strip.n - 2; i += 2) {
            strip.emit(i);
            strip.emit(i + 1);
            strip.emit(i + 3);
            strip.emit(i + 2);
        }
        RenderBatch.post(strip.u, strip.v, strip.rgba);
        return true;
    }

    public static final class Strip {
        final float[] xyuv = new float[24];
        final int[] colors = new int[6];
        float a;
        float b;
        float c;
        float d;
        float tx;
        float ty;
        float u;
        float v;
        int rgba;
        int n;
        boolean valid;

        void reset() {
            this.d = 1.0f;
            this.a = 1.0f;
            this.v = 0.0f;
            this.u = 0.0f;
            this.ty = 0.0f;
            this.tx = 0.0f;
            this.c = 0.0f;
            this.b = 0.0f;
            this.n = 0;
            this.rgba = 0;
            this.valid = true;
        }

        void rotate(float f) {
            double d = Math.toRadians(f);
            float f2 = (float)Math.sin(d);
            float f3 = (float)Math.cos(d);
            float f4 = this.a * f3 + this.b * f2;
            float f5 = this.b * f3 - this.a * f2;
            float f6 = this.c * f3 + this.d * f2;
            float f7 = this.d * f3 - this.c * f2;
            this.a = f4;
            this.b = f5;
            this.c = f6;
            this.d = f7;
        }

        void translate(float f, float f2) {
            this.tx += this.a * f + this.b * f2;
            this.ty += this.c * f + this.d * f2;
        }

        void scale(float f, float f2) {
            this.a *= f;
            this.c *= f;
            this.b *= f2;
            this.d *= f2;
        }

        void vertex(float f, float f2) {
            if (this.n == 6) {
                this.valid = false;
                return;
            }
            float f3 = this.a * f + this.b * f2 + this.tx;
            float f4 = this.c * f + this.d * f2 + this.ty;
            this.valid &= Float.isFinite(f3) && Float.isFinite(f4) && Float.isFinite(this.u) && Float.isFinite(this.v);
            int n = this.n * 4;
            this.xyuv[n] = f3;
            this.xyuv[n + 1] = f4;
            this.xyuv[n + 2] = this.u;
            this.xyuv[n + 3] = this.v;
            this.colors[this.n++] = this.rgba;
        }

        void emit(int n) {
            int n2 = n * 4;
            RenderBatch.vertex(this.xyuv[n2], this.xyuv[n2 + 1], this.xyuv[n2 + 2], this.xyuv[n2 + 3], this.colors[n]);
        }
    }
}

