package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One contiguous batch of draw meshes sharing a BatchKey. */
public final class RenderBatch {
    private final BatchKey key;
    private final List<Mesh> meshes;
    private final int triangleCount;
    private final int vertexCount;
    private final boolean instanced;
    private final int instanceCount;

    public RenderBatch(BatchKey key, List<Mesh> meshes) {
        if (key == null || meshes == null || meshes.isEmpty()) {
            throw new IllegalArgumentException("batch requires key and meshes");
        }
        this.key = key;
        this.meshes = Collections.unmodifiableList(new ArrayList<>(meshes));
        int tris = 0;
        int verts = 0;
        for (Mesh mesh : this.meshes) {
            tris += mesh.triangleCount();
            verts += mesh.vertexCount();
        }
        this.triangleCount = tris;
        this.vertexCount = verts;
        boolean same = this.meshes.size() > 1;
        if (same) {
            Mesh first = this.meshes.get(0);
            for (int i = 1; i < this.meshes.size(); i++) {
                if (!first.sameGeometry(this.meshes.get(i))) {
                    same = false;
                    break;
                }
            }
        }
        this.instanced = same;
        this.instanceCount = same ? this.meshes.size() : 1;
    }

    public BatchKey key() { return key; }
    public List<Mesh> meshes() { return meshes; }
    public int drawCount() { return meshes.size(); }
    public int triangleCount() { return triangleCount; }
    public int vertexCount() { return vertexCount; }
    public boolean instanced() { return instanced; }
    public int instanceCount() { return instanceCount; }
}
