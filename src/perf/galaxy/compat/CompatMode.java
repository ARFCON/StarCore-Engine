package perf.galaxy.compat;

/**
 * Compatibility modes selected by -Dstarsector.galaxy.compat=off|default|safe|strict.
 * OFF: no compat files are read and no adapter code is loaded.
 * DEFAULT: standard validation; declaration warnings skip only the offending rule; an adapter fault
 *          is isolated and its own surface falls back conservatively; three faults disable that adapter.
 * SAFE: JSON declarations and yields still apply, but adapter jars are never loaded (no third-party code).
 * STRICT: like DEFAULT, except any declaration warning/error disables that whole mod declaration.
 */
public enum CompatMode {
    OFF("off"),
    DEFAULT("default"),
    SAFE("safe"),
    STRICT("strict");

    public final String key;

    CompatMode(String key) {
        this.key = key;
    }

    public static CompatMode parse(String value) {
        if (value == null) return DEFAULT;
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        for (CompatMode mode : values()) {
            if (mode.key.equals(normalized)) return mode;
        }
        return DEFAULT;
    }
}
