package perf.galaxy.render.fabric;

import java.util.Arrays;

/** Immutable triangle list in window-space coordinates. */
public final class Mesh {
    private final Vertex[] vertices;

    public Mesh(Vertex[] triangles) {
        if (triangles == null || triangles.length % 3 != 0) {
            throw new IllegalArgumentException("triangle list length must be a multiple of 3");
        }
        this.vertices = triangles.clone();
    }

    public int vertexCount() {
        return vertices.length;
    }

    public int triangleCount() {
        return vertices.length / 3;
    }

    public Vertex vertex(int index) {
        return vertices[index];
    }

    public Vertex[] vertices() {
        return vertices.clone();
    }

    public float[] bounds() {
        if (vertices.length == 0) {
            return new float[] { 0f, 0f, 0f, 0f };
        }
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (Vertex v : vertices) {
            minX = Math.min(minX, v.x);
            minY = Math.min(minY, v.y);
            maxX = Math.max(maxX, v.x);
            maxY = Math.max(maxY, v.y);
        }
        return new float[] { minX, minY, maxX, maxY };
    }

    public boolean sameGeometry(Mesh other) {
        if (other == null || vertices.length != other.vertices.length) {
            return false;
        }
        for (int i = 0; i < vertices.length; i++) {
            if (!vertices[i].sameAs(other.vertices[i])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Mesh && sameGeometry((Mesh) obj);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(vertices);
    }
}
