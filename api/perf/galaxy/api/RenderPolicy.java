package perf.galaxy.api;

import java.util.List;

/** Frozen render policy. allowBatchClasses is advisory in v1 and never widens the built-in whitelist. */
public record RenderPolicy(List<String> yieldFeatures, List<String> denyBatchClasses, List<String> allowBatchClasses) {
    public static final RenderPolicy EMPTY = new RenderPolicy(List.of(), List.of(), List.of());

    public RenderPolicy {
        yieldFeatures = copy(yieldFeatures);
        denyBatchClasses = copy(denyBatchClasses);
        allowBatchClasses = copy(allowBatchClasses);
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
