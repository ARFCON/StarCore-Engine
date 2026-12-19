package perf.galaxy.fleet;

/**
 * Small frame/version freshness state machine shared by the fleet strength cache.
 * Mirrors SSOptimizer CampaignFleetStrengthCacheMixin TTL semantics: a cached value
 * is fresh while frame >= recorded frame, (frame - recordedFrame) < ttl and the
 * membership version is unchanged; battle-active or unversioned fleets never cache.
 */
public final class FleetTtlCache {
    public static final long STRENGTH_CACHE_TTL_FRAMES = 12L;
    private long lastFrame = -1L;
    private int lastVersion;
    private boolean hasValue;

    public boolean isFresh(final long frame, final int version, final boolean cacheable) {
        return cacheable
                && hasValue
                && lastFrame >= 0L
                && frame >= lastFrame
                && (frame - lastFrame) < STRENGTH_CACHE_TTL_FRAMES
                && lastVersion == version;
    }

    public void record(final long frame, final int version) {
        this.lastFrame = frame;
        this.lastVersion = version;
        this.hasValue = true;
    }

    public void invalidate() {
        this.lastFrame = -1L;
        this.hasValue = false;
    }

    public boolean hasValue() {
        return hasValue;
    }

    public long lastFrame() {
        return lastFrame;
    }

    public int lastVersion() {
        return lastVersion;
    }
}
