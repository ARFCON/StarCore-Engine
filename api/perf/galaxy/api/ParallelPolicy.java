package perf.galaxy.api;

import java.util.List;

/**
 * Frozen parallel-execution policy. Static deny/mainThreadOnly rules are enforced before any hook.
 * Class names are exact binary names or a package prefix ending in {@code .*}; regexes are not accepted.
 */
public record ParallelPolicy(List<String> allowClasses, List<String> denyClasses, List<String> mainThreadOnly,
                             ListenerPolicy listenerPolicy, int maxLanes) {
    public static final ParallelPolicy EMPTY = new ParallelPolicy(List.of(), List.of(), List.of(),
            ListenerPolicy.DEFAULT, 0);

    public ParallelPolicy {
        allowClasses = copy(allowClasses);
        denyClasses = copy(denyClasses);
        mainThreadOnly = copy(mainThreadOnly);
        listenerPolicy = listenerPolicy == null ? ListenerPolicy.DEFAULT : listenerPolicy;
        if (maxLanes < 0) maxLanes = 0;
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
