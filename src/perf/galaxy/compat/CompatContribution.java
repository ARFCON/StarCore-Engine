package perf.galaxy.compat;

import java.util.List;
import java.util.Map;

import perf.galaxy.api.BatchPolicy;
import perf.galaxy.api.ParallelPolicy;
import perf.galaxy.api.PatchPolicy;
import perf.galaxy.api.RenderPolicy;

/** One frozen policy source: either a JSON declaration or a loaded adapter (both may share an id). */
final class CompatContribution {
    final String ownerId;
    final boolean adapter;
    final List<String> yields;
    final ParallelPolicy parallel;
    final BatchPolicy batch;
    final RenderPolicy render;
    final PatchPolicy patch;
    final Map<String, String> patchYields;
    final CompatHookSlot hooks;
    /** Non-null only for loaded adapter contributions; used for lifecycle callbacks. */
    perf.galaxy.api.GalaxyCompatAdapter adapterInstance;
    perf.galaxy.api.GalaxyHost host;

    CompatContribution(String ownerId, boolean adapter, List<String> yields, ParallelPolicy parallel,
                       BatchPolicy batch, RenderPolicy render, PatchPolicy patch, Map<String, String> patchYields) {
        this.ownerId = ownerId;
        this.adapter = adapter;
        this.yields = List.copyOf(yields);
        this.parallel = parallel;
        this.batch = batch;
        this.render = render;
        this.patch = patch;
        this.patchYields = Map.copyOf(patchYields);
        this.hooks = adapter ? new CompatHookSlot() : null;
    }
}
