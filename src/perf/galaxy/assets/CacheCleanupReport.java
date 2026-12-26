package perf.galaxy.assets;

/** Immutable result of one cache cleanup pass. */
public final class CacheCleanupReport {
    private final int removedCorrupt;
    private final int removedOrphans;
    private final int removedTemp;
    private final int removedPrevious;

    CacheCleanupReport(int corrupt, int orphans, int temp, int previous) {
        this.removedCorrupt = corrupt;
        this.removedOrphans = orphans;
        this.removedTemp = temp;
        this.removedPrevious = previous;
    }

    public int removedCorrupt() { return removedCorrupt; }
    public int removedOrphans() { return removedOrphans; }
    public int removedTemp() { return removedTemp; }
    public int removedPrevious() { return removedPrevious; }
    public int totalRemoved() { return removedCorrupt + removedOrphans + removedTemp + removedPrevious; }
}
