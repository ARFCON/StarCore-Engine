package perf.galaxy.render.fabric;

import java.util.Arrays;

/** Minimal column-major 4x4 matrix for the shadow state machine. */
public final class Matrix4 {
    private final float[] m;

    private Matrix4(float[] values) {
        this.m = values;
    }

    public static Matrix4 identity() {
        return new Matrix4(new float[] {
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f
        });
    }

    public static Matrix4 translate(float x, float y, float z) {
        float[] v = identity().m;
        v[12] = x;
        v[13] = y;
        v[14] = z;
        return new Matrix4(v);
    }

    public static Matrix4 scale(float x, float y, float z) {
        float[] v = identity().m;
        v[0] = x;
        v[5] = y;
        v[10] = z;
        return new Matrix4(v);
    }

    public static Matrix4 rotate(float degrees, float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-6f) {
            return identity();
        }
        float ax = x / len;
        float ay = y / len;
        float az = z / len;
        double rad = Math.toRadians(degrees);
        float c = (float) Math.cos(rad);
        float s = (float) Math.sin(rad);
        float t = 1f - c;
        float[] v = identity().m;
        v[0] = t * ax * ax + c;
        v[1] = t * ax * ay + s * az;
        v[2] = t * ax * az - s * ay;
        v[4] = t * ax * ay - s * az;
        v[5] = t * ay * ay + c;
        v[6] = t * ay * az + s * ax;
        v[8] = t * ax * az + s * ay;
        v[9] = t * ay * az - s * ax;
        v[10] = t * az * az + c;
        return new Matrix4(v);
    }

    public static Matrix4 ortho(double left, double right, double bottom, double top, double near, double far) {
        float[] v = identity().m;
        v[0] = (float) (2d / (right - left));
        v[5] = (float) (2d / (top - bottom));
        v[10] = (float) (-2d / (far - near));
        v[12] = (float) (-(right + left) / (right - left));
        v[13] = (float) (-(top + bottom) / (top - bottom));
        v[14] = (float) (-(far + near) / (far - near));
        return new Matrix4(v);
    }

    public Matrix4 multiply(Matrix4 other) {
        float[] r = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += m[k * 4 + row] * other.m[col * 4 + k];
                }
                r[col * 4 + row] = sum;
            }
        }
        return new Matrix4(r);
    }

    public float[] transform(float x, float y, float z) {
        float tx = m[0] * x + m[4] * y + m[8] * z + m[12];
        float ty = m[1] * x + m[5] * y + m[9] * z + m[13];
        float tz = m[2] * x + m[6] * y + m[10] * z + m[14];
        float tw = m[3] * x + m[7] * y + m[11] * z + m[15];
        return new float[] { tx, ty, tz, tw };
    }

    public float[] values() {
        return m.clone();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Matrix4 && Arrays.equals(m, ((Matrix4) obj).m);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(m);
    }
}
