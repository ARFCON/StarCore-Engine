package perf.galaxy.agent;

/**
 * 0.63 feature/diagnostic switch split. Behaviour optimizations keep their own keys
 * ({@code starsector.galaxy.feature.*}, default true) and pure diagnostic probes are opt-in
 * ({@code starsector.galaxy.diagnostics.hotspotProbe}, default false).
 *
 * <p>Legacy compatibility: if a new key is absent, {@code starsector.galaxy.hotspotProbe}
 * still controls memory fastpath / contrail alpha skip / contrail scratch (false opts out)
 * and enables/disables the pure diagnostic probes (true opts in). The market skip gate is
 * intentionally not disabled by legacy {@code hotspotProbe=false}: that old coupling let
 * aggressive market pre-advance run without its gate and advance the same Market twice.
 */
public final class FeatureSwitches {
    public static final String LEGACY_HOTSPOT_PROBE = "starsector.galaxy.hotspotProbe";
    public static final String FEATURE_PREFIX = "starsector.galaxy.feature.";
    public static final String DIAGNOSTICS_PREFIX = "starsector.galaxy.diagnostics.";
    public static final String FEATURE_MEMORY_ADVANCE_FAST_PATH = FEATURE_PREFIX + "memoryAdvanceFastPath";
    public static final String FEATURE_CONTRAIL_ALPHA_SKIP = FEATURE_PREFIX + "contrailAlphaSkip";
    public static final String FEATURE_CONTRAIL_SCRATCH = FEATURE_PREFIX + "contrailScratch";
    public static final String FEATURE_MARKET_SKIP_GATE = FEATURE_PREFIX + "marketSkipGate";
    public static final String DIAGNOSTICS_HOTSPOT_PROBE = DIAGNOSTICS_PREFIX + "hotspotProbe";

    private FeatureSwitches() {
    }

    public static boolean memoryAdvanceFastPath() {
        return behavior(FEATURE_MEMORY_ADVANCE_FAST_PATH);
    }

    public static boolean contrailAlphaSkip() {
        return behavior(FEATURE_CONTRAIL_ALPHA_SKIP);
    }

    public static boolean contrailScratch() {
        return behavior(FEATURE_CONTRAIL_SCRATCH);
    }

    public static boolean marketSkipGate() {
        Boolean explicit = explicit(FEATURE_MARKET_SKIP_GATE);
        if (explicit != null) return explicit;
        // Decoupled from hotspotProbe: an explicit feature key is the only way to remove the
        // gate, so aggressive market pre-advance cannot silently lose its skip guard.
        return true;
    }

    public static boolean diagnosticsHotspot() {
        Boolean explicit = explicit(DIAGNOSTICS_HOTSPOT_PROBE);
        if (explicit != null) return explicit;
        Boolean legacy = legacy();
        return legacy != null && legacy;
    }

    private static boolean behavior(final String key) {
        Boolean explicit = explicit(key);
        if (explicit != null) return explicit;
        Boolean legacy = legacy();
        return legacy == null || legacy;
    }

    private static Boolean explicit(final String key) {
        String raw = System.getProperty(key);
        return raw == null ? null : Boolean.valueOf(parse(raw));
    }

    private static Boolean legacy() {
        String raw = System.getProperty(LEGACY_HOTSPOT_PROBE);
        return raw == null ? null : Boolean.valueOf(parse(raw));
    }

    private static boolean parse(final String raw) {
        String value = raw.trim();
        if ("true".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value)) return false;
        return false;
    }
}
