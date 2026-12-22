package perf.galaxy.api;

/** Reference to another mod. Version bounds are optional and compared by the host. */
public record ModRef(String id, String minVersion, String maxVersion) {
    public ModRef {
        if (id == null || id.isEmpty()) throw new IllegalArgumentException("mod id is required");
    }

    public ModRef(String id) {
        this(id, null, null);
    }
}
