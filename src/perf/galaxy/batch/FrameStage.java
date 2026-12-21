package perf.galaxy.batch;

/**
 * Frame-level commit points in vanilla {@code CampaignEngine.advance} order.
 * Phases registered on one stage are independent and share a single worker barrier;
 * stages stay in declaration order (PEOPLE -> ECONOMY -> FACTION -> DUE -> CURRENT).
 */
public enum FrameStage {
    PEOPLE("frame-people"),
    ECONOMY("frame-economy"),
    FACTION("frame-faction"),
    DUE_LOCATIONS("frame-due-locations"),
    CURRENT_LOCATION("frame-current-location");

    private final String metricName;

    FrameStage(final String metricName) {
        this.metricName = metricName;
    }

    /** Label passed to PerfRuntime when a stage carries more than one phase. */
    public String metricName() {
        return metricName;
    }
}
