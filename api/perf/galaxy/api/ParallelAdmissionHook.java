package perf.galaxy.api;

/** Called on the main thread only when a parallel task is about to be admitted. */
@FunctionalInterface
public interface ParallelAdmissionHook {
    Verdict admit(String phase, Object item, String className);
}
