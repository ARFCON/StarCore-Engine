package perf.galaxy.api;

/** Called on the main thread only before a converter patch or agent transformer is applied. */
@FunctionalInterface
public interface PatchHook {
    Verdict allow(String patchId, String className);
}
