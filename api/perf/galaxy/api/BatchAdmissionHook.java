package perf.galaxy.api;

import java.util.List;

/** Called on the main thread only when a campaign batch is about to be admitted. */
@FunctionalInterface
public interface BatchAdmissionHook {
    Verdict admit(String stage, String phase, List<?> items);
}
