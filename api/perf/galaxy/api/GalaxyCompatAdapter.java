package perf.galaxy.api;

import java.util.List;

/**
 * Optional service interface. Implementations live in a mod-owned adapter jar listed in
 * galaxy-compat.json and registered through META-INF/services/perf.galaxy.api.GalaxyCompatAdapter.
 * The host isolates every call; throwing three times disables the adapter conservatively.
 */
public interface GalaxyCompatAdapter {
    String id();

    String version();

    String apiVersion();

    default List<String> yields() {
        return List.of();
    }

    default List<ModRef> requires() {
        return List.of();
    }

    default List<Conflict> conflicts() {
        return List.of();
    }

    default ParallelPolicy parallelPolicy() {
        return ParallelPolicy.EMPTY;
    }

    default BatchPolicy batchPolicy() {
        return BatchPolicy.EMPTY;
    }

    default RenderPolicy renderPolicy() {
        return RenderPolicy.EMPTY;
    }

    default PatchPolicy patchPolicy() {
        return PatchPolicy.EMPTY;
    }

    default void onRegister(GalaxyHost host) {
    }

    default void onGameSessionStart(GalaxyHost host) {
    }

    default void onUnregister(GalaxyHost host) {
    }
}
