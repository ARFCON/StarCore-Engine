package perf.galaxy.api;

import java.util.List;

/** Frozen campaign batch policy. Stage and phase names use the host's upper-case enum names. */
public record BatchPolicy(List<String> denyStages, List<String> denyPhases, List<String> mainThreadClasses,
                          Boolean mergeMarketPhases) {
    public static final BatchPolicy EMPTY = new BatchPolicy(List.of(), List.of(), List.of(), null);

    public BatchPolicy {
        denyStages = copy(denyStages);
        denyPhases = copy(denyPhases);
        mainThreadClasses = copy(mainThreadClasses);
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
