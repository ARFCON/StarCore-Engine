package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Ordered frame command graph; order is preserved for batching and clear barriers. */
public final class CommandGraph {
    private final List<RenderCommand> commands = new ArrayList<>();

    public void add(RenderCommand command) {
        if (command != null) {
            commands.add(command);
        }
    }

    public List<RenderCommand> commands() {
        return Collections.unmodifiableList(new ArrayList<>(commands));
    }

    public void clear() {
        commands.clear();
    }

    public int size() {
        return commands.size();
    }

    public int drawCount() {
        int count = 0;
        for (RenderCommand command : commands) {
            if (command.isDraw()) {
                count++;
            }
        }
        return count;
    }

    public int triangleCount() {
        int count = 0;
        for (RenderCommand command : commands) {
            if (command.isDraw()) {
                count += command.mesh().triangleCount();
            }
        }
        return count;
    }
}
