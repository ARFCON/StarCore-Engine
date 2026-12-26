package perf.galaxy.assets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable result of validating one cache kind. */
public final class CacheValidationReport {
    private final String kind;
    private final List<String> validKeys;
    private final List<String> invalidKeys;
    private final List<String> missingMetaKeys;
    private final List<String> orphanDataKeys;
    private final int debrisCount;
    private final long totalBytes;

    CacheValidationReport(String kind, List<String> valid, List<String> invalid, List<String> missingMeta,
            List<String> orphanData, int debris, long bytes) {
        this.kind = kind;
        this.validKeys = Collections.unmodifiableList(new ArrayList<>(valid));
        this.invalidKeys = Collections.unmodifiableList(new ArrayList<>(invalid));
        this.missingMetaKeys = Collections.unmodifiableList(new ArrayList<>(missingMeta));
        this.orphanDataKeys = Collections.unmodifiableList(new ArrayList<>(orphanData));
        this.debrisCount = debris;
        this.totalBytes = bytes;
    }

    public String kind() { return kind; }
    public int validCount() { return validKeys.size(); }
    public int invalidCount() { return invalidKeys.size(); }
    public List<String> validKeys() { return validKeys; }
    public List<String> invalidKeys() { return invalidKeys; }
    public List<String> missingMetaKeys() { return missingMetaKeys; }
    public List<String> orphanDataKeys() { return orphanDataKeys; }
    public int debrisCount() { return debrisCount; }
    public long totalBytes() { return totalBytes; }

    public boolean allValid() {
        return invalidKeys.isEmpty() && missingMetaKeys.isEmpty() && orphanDataKeys.isEmpty();
    }
}
