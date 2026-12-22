package perf.galaxy.api;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Stable identifiers for host optimisation features. Unknown ids are ignored with a warning. */
public final class FeatureIds {
    public static final String CAMPAIGN_PARALLEL = "campaign.parallel";
    public static final String CAMPAIGN_MARKET_PARALLEL = "campaign.market.parallel";
    public static final String COMBAT_AI_PARALLEL = "combat.ai.parallel";
    public static final String RENDER_GENIR_BATCH = "render.genir-batch";
    public static final String RENDER_FRAME_PROBE = "render.frame-probe";
    public static final String AGENT_INSTRUMENT = "agent.instrument";
    public static final String CONVERTER_MARKET = "converter.market";
    public static final String CONVERTER_COLLISION_GRID = "converter.collision-grid";
    public static final String PROBE_MANAGER = "probe.manager";

    private static final Set<String> KNOWN;
    private static final Set<String> RETIRED = Collections.emptySet();

    static {
        Set<String> ids = new LinkedHashSet<String>();
        Collections.addAll(ids, CAMPAIGN_PARALLEL, CAMPAIGN_MARKET_PARALLEL, COMBAT_AI_PARALLEL,
                RENDER_GENIR_BATCH, RENDER_FRAME_PROBE, AGENT_INSTRUMENT, CONVERTER_MARKET,
                CONVERTER_COLLISION_GRID, PROBE_MANAGER);
        KNOWN = Collections.unmodifiableSet(ids);
    }

    private FeatureIds() {
    }

    public static boolean isKnown(String id) {
        return id != null && KNOWN.contains(id);
    }

    public static boolean isRetired(String id) {
        return id != null && RETIRED.contains(id);
    }

    /** Unmodifiable view of every feature id known to API 1.0. */
    public static Set<String> all() {
        return KNOWN;
    }
}
