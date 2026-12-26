package perf.galaxy.batch;

/**
 * Logical pre-advance phases of a campaign frame. Metric names match the existing
 * ParallelMetrics phase labels so per-phase occupancy stays comparable across the rewrite.
 */
public enum BatchPhase {
    PEOPLE("aggressive-people"),
    COMMODITY("commodity-market"),
    MARKET("aggressive-market"),
    FACTION("aggressive-faction"),
    FLEET("aggressive-fleet"),
    ENTITY("aggressive-entity"),
    SCRIPT("aggressive-script");

    private final String metricName;

    BatchPhase(final String metricName) {
        this.metricName = metricName;
    }

    public String metricName() {
        return metricName;
    }
}
