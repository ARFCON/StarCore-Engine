package perf.galaxy.render.fabric;

/** Immutable vertex in window-space coordinates with texture coordinates and rgba. */
public final class Vertex {
    public final float x;
    public final float y;
    public final float z;
    public final float u;
    public final float v;
    public final float r;
    public final float g;
    public final float b;
    public final float a;

    public Vertex(float x, float y, float u, float v, float r, float g, float b, float a) {
        this(x, y, 0f, u, v, r, g, b, a);
    }

    public Vertex(float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.u = u;
        this.v = v;
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
    }

    public static Vertex at(float x, float y) {
        return new Vertex(x, y, 0f, 0f, 0f, 1f, 1f, 1f, 1f);
    }

    public Vertex lerp(Vertex other, float t) {
        return new Vertex(
            x + (other.x - x) * t,
            y + (other.y - y) * t,
            z + (other.z - z) * t,
            u + (other.u - u) * t,
            v + (other.v - v) * t,
            r + (other.r - r) * t,
            g + (other.g - g) * t,
            b + (other.b - b) * t,
            a + (other.a - a) * t
        );
    }

    public boolean sameAs(Vertex other) {
        return Float.compare(x, other.x) == 0
            && Float.compare(y, other.y) == 0
            && Float.compare(z, other.z) == 0
            && Float.compare(u, other.u) == 0
            && Float.compare(v, other.v) == 0
            && Float.compare(r, other.r) == 0
            && Float.compare(g, other.g) == 0
            && Float.compare(b, other.b) == 0
            && Float.compare(a, other.a) == 0;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Vertex && sameAs((Vertex) obj);
    }

    @Override
    public int hashCode() {
        int result = Float.floatToIntBits(x);
        result = 31 * result + Float.floatToIntBits(y);
        result = 31 * result + Float.floatToIntBits(z);
        result = 31 * result + Float.floatToIntBits(u);
        result = 31 * result + Float.floatToIntBits(v);
        result = 31 * result + Float.floatToIntBits(r);
        result = 31 * result + Float.floatToIntBits(g);
        result = 31 * result + Float.floatToIntBits(b);
        result = 31 * result + Float.floatToIntBits(a);
        return result;
    }
}
