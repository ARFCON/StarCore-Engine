package perf.galaxy.api;

/** Called on the main thread only when a render command class is about to be batched. */
@FunctionalInterface
public interface RenderCommandHook {
    Verdict admit(String className);
}
