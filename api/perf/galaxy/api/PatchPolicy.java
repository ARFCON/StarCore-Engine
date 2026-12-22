package perf.galaxy.api;

import java.util.List;

/**
 * Patch opt-out declarations. disablePatches disables a converter patch or agent transformer by id;
 * yieldPatches names a converter patch or feature that the declaring mod takes over;
 * disableTransforms names agent transformers; verifiedBy documents the mod that verified the claim.
 */
public record PatchPolicy(List<String> disablePatches, List<String> yieldPatches, List<String> disableTransforms,
                          String verifiedBy) {
    public static final PatchPolicy EMPTY = new PatchPolicy(List.of(), List.of(), List.of(), "");

    public PatchPolicy {
        disablePatches = copy(disablePatches);
        yieldPatches = copy(yieldPatches);
        disableTransforms = copy(disableTransforms);
        verifiedBy = verifiedBy == null ? "" : verifiedBy;
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}
