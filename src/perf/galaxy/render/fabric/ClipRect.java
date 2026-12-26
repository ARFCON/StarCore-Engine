package perf.galaxy.render.fabric;

/** Axis-aligned clip rectangle in window coordinates. */
public final class ClipRect {
    private static final float LIMIT = 1_000_000f;
    public final float x;
    public final float y;
    public final float width;
    public final float height;

    public ClipRect(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(0f, width);
        this.height = Math.max(0f, height);
    }

    public static ClipRect unbounded() {
        return new ClipRect(-LIMIT, -LIMIT, 2f * LIMIT, 2f * LIMIT);
    }

    public boolean isEmpty() {
        return width <= 0f || height <= 0f;
    }

    public float maxX() {
        return x + width;
    }

    public float maxY() {
        return y + height;
    }

    public boolean contains(float px, float py) {
        return px >= x && px <= maxX() && py >= y && py <= maxY();
    }

    public boolean intersects(float minX, float minY, float maxX, float maxY) {
        return maxX >= x && minX <= maxX() && maxY >= y && minY <= maxY();
    }

    public ClipRect intersection(ClipRect other) {
        float nx = Math.max(x, other.x);
        float ny = Math.max(y, other.y);
        float rx = Math.min(maxX(), other.maxX());
        float ry = Math.min(maxY(), other.maxY());
        return new ClipRect(nx, ny, rx - nx, ry - ny);
    }
}
