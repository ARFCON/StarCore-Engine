package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.List;

/** Merges consecutive DRAW commands with equal BatchKey into RenderBatch entries. */
public final class BatchBuilder {
    private BatchBuilder() { }

    public static List<RenderBatch> build(List<RenderCommand> commands) {
        List<RenderBatch> batches = new ArrayList<>();
        if (commands == null || commands.isEmpty()) {
            return batches;
        }
        BatchKey currentKey = null;
        List<Mesh> currentMeshes = new ArrayList<>();
        for (RenderCommand command : commands) {
            if (command == null) {
                continue;
            }
            if (!command.isDraw()) {
                flush(batches, currentKey, currentMeshes);
                currentKey = null;
                continue;
            }
            if (currentKey == null) {
                currentKey = command.key();
            } else if (!currentKey.equals(command.key())) {
                flush(batches, currentKey, currentMeshes);
                currentKey = command.key();
            }
            currentMeshes.add(command.mesh());
        }
        flush(batches, currentKey, currentMeshes);
        return batches;
    }

    private static void flush(List<RenderBatch> batches, BatchKey key, List<Mesh> meshes) {
        if (key != null && !meshes.isEmpty()) {
            batches.add(new RenderBatch(key, meshes));
        }
        meshes.clear();
    }
}
