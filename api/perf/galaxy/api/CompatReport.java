package perf.galaxy.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable diagnostic report exposed through {@link GalaxyHost.Compat#report()}. */
public final class CompatReport {
    private final String mode;
    private final List<String> registered;
    private final List<String> active;
    private final List<String> disabled;
    private final List<String> failed;
    private final List<String> conflicts;
    private final List<String> yields;
    private final Map<String, String> features;

    public CompatReport(String mode, List<String> registered, List<String> active, List<String> disabled,
                        List<String> failed, List<String> conflicts, List<String> yields,
                        Map<String, String> features) {
        this.mode = mode == null ? "default" : mode;
        this.registered = copy(registered);
        this.active = copy(active);
        this.disabled = copy(disabled);
        this.failed = copy(failed);
        this.conflicts = copy(conflicts);
        this.yields = copy(yields);
        this.features = features == null ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<String, String>(features));
    }

    public static CompatReport empty(String mode) {
        return new CompatReport(mode, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : Collections.unmodifiableList(new ArrayList<String>(values));
    }

    public String mode() { return mode; }
    public List<String> registered() { return registered; }
    public List<String> active() { return active; }
    public List<String> disabled() { return disabled; }
    public List<String> failed() { return failed; }
    public List<String> conflicts() { return conflicts; }
    public List<String> yields() { return yields; }
    public Map<String, String> features() { return features; }

    public List<String> toLines() {
        List<String> lines = new ArrayList<String>();
        lines.add("mode=" + mode);
        lines.add("registered=" + String.join(",", registered));
        lines.add("active=" + String.join(",", active));
        lines.add("disabled=" + String.join(",", disabled));
        lines.add("failed=" + String.join(",", failed));
        lines.add("conflicts=" + String.join(";", conflicts));
        lines.add("yields=" + String.join(";", yields));
        for (Map.Entry<String, String> entry : features.entrySet()) {
            lines.add("feature." + entry.getKey() + "=" + entry.getValue());
        }
        return lines;
    }
}
