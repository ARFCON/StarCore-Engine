package perf.galaxy.convert;

import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.Verdict;
import perf.galaxy.compat.CompatRuntime;

/**
 * Converter-side policy adapter. Reads only the frozen compat snapshot; adapters and compat JSON
 * never touch the target jar. A skipped target leaves its original class bytes untouched.
 */
public final class ConverterCompat {
    public record Skip(String patchId, String modId, String reason, String markerLine) {
        public boolean yielded() {
            return markerLine != null;
        }
    }

    private ConverterCompat() {
    }

    /**
     * Decision for one converter target. {@code patchId} is the target's id from TARGETS
     * (for example collision-bvh); {@code className} is its internal class name.
     */
    public static Skip skipFor(String className, String patchId) {
        if (className == null || patchId == null) return null;
        try {
            String simple = className.substring(className.lastIndexOf('/') + 1);
            String[] aliases = {patchId, className, simple};
            for (String alias : aliases) {
                if (CompatRuntime.isPatchDisabled(alias)) {
                    String owner = CompatRuntime.patchDisabledBy(alias);
                    if (owner == null) owner = CompatRuntime.patchDisabledBy(patchId);
                    return skip(patchId, className, owner == null ? "unknown" : owner, "DISABLED_BY_PATCH_POLICY");
                }
            }
            for (String alias : aliases) {
                String owner = CompatRuntime.patchYielder(alias);
                if (owner != null) return skip(patchId, className, owner, "YIELDED_BY_PATCH_POLICY");
            }
            String feature = featureFor(className);
            if (feature != null && !CompatRuntime.isFeatureEnabled(feature)) {
                String owner = CompatRuntime.yieldedBy(feature);
                if (owner != null) return skip(patchId, className, owner, "YIELDED_BY_FEATURE:" + feature);
                return new Skip(patchId, null, "FEATURE_DISABLED:" + feature, null);
            }
            if (CompatRuntime.allowPatch(patchId, className) == Verdict.DENY) {
                return new Skip(patchId, null, "PATCH_HOOK_DENY", null);
            }
            return null;
        } catch (Throwable failure) {
            return null;
        }
    }

    static String featureFor(String className) {
        if (className == null) return null;
        switch (className) {
            case "com/fs/starfarer/campaign/econ/CommodityOnMarket":
            case "com/fs/starfarer/campaign/econ/Economy":
            case "com/fs/starfarer/campaign/econ/Market":
                return FeatureIds.CONVERTER_MARKET;
            case "com/fs/starfarer/combat/E/G":
                return FeatureIds.CONVERTER_COLLISION_GRID;
            default:
                return null;
        }
    }

    private static Skip skip(String patchId, String className, String modId, String reason) {
        String marker = "yielded." + patchId + "=" + modId;
        return new Skip(patchId, modId, reason, marker);
    }

    /** Human-readable diagnostic line; check and patch both print this exact prefix. */
    public static String outputLine(String targetName, Skip skip) {
        if (skip.markerLine() != null) {
            return "YIELDED_TO_MOD " + targetName + " patch=" + skip.patchId() + " by=" + skip.modId()
                    + " reason=" + skip.reason();
        }
        return "SKIPPED_BY_COMPAT " + targetName + " patch=" + skip.patchId() + " reason=" + skip.reason();
    }
}
