package perf.galaxy.parallel;

import java.util.Locale;

/** CPU topology descriptor supplied by the launcher or derived from the runtime. */
public final class CpuTopology {
    private final int logical;
    private final int physical;
    private final int performance;
    private final int efficiency;
    private final boolean amd;

    private CpuTopology(int logical, int physical, int performance, int efficiency, boolean amd) {
        this.logical = logical;
        this.physical = physical;
        this.performance = performance;
        this.efficiency = efficiency;
        this.amd = amd;
    }

    /** Parses logical=12,physical=6,p=6,e=0,amd=true; missing fields fall back safely. */
    public static CpuTopology parse(String value) {
        int logical = 0;
        int physical = 0;
        int performance = 0;
        int efficiency = 0;
        boolean amd = false;
        if (value != null) {
            for (String token : value.split("[;,]")) {
                String[] parts = token.trim().split("=", 2);
                if (parts.length != 2) {
                    continue;
                }
                String key = parts[0].trim().toLowerCase(Locale.ROOT);
                String tokenValue = parts[1].trim();
                try {
                    if ("logical".equals(key)) logical = Integer.parseInt(tokenValue);
                    else if ("physical".equals(key)) physical = Integer.parseInt(tokenValue);
                    else if ("p".equals(key) || "performance".equals(key)) performance = Integer.parseInt(tokenValue);
                    else if ("e".equals(key) || "efficiency".equals(key)) efficiency = Integer.parseInt(tokenValue);
                    else if ("amd".equals(key)) amd = Boolean.parseBoolean(tokenValue);
                } catch (NumberFormatException ignored) {
                    // Ignore malformed fields; clamp below keeps the policy safe.
                }
            }
        }
        int available = Math.max(1, Runtime.getRuntime().availableProcessors());
        if (logical <= 0) {
            logical = available;
        }
        if (physical <= 0) {
            physical = logical;
        }
        if (performance <= 0) {
            performance = Math.min(physical, logical);
        }
        if (performance > physical) {
            performance = physical;
        }
        if (efficiency < 0) {
            efficiency = 0;
        }
        if (efficiency > physical) {
            efficiency = physical;
        }
        return new CpuTopology(logical, physical, performance, efficiency, amd);
    }

    public static CpuTopology detect() {
        return parse(System.getProperty("starsector.galaxy.topology"));
    }

    public int logical() { return logical; }
    public int physical() { return physical; }
    public int performance() { return performance; }
    public int efficiency() { return efficiency; }
    public boolean isAmd() { return amd; }
    public boolean hasSmt() { return logical > physical; }

    public String describe() {
        return "logical=" + logical + ",physical=" + physical + ",p=" + performance + ",e=" + efficiency + ",amd=" + amd;
    }
}
