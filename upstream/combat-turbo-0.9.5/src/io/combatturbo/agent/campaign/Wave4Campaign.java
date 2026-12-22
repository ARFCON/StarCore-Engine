/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.campaign.EntityScriptsEmptyGuardPatch;
import io.combatturbo.agent.campaign.FleetBroadphasePatch;
import io.combatturbo.agent.campaign.MarketFastpathPatch;
import io.combatturbo.agent.campaign.MemoryEmptyGuardPatch;
import io.combatturbo.agent.campaign.ModProfilerPatch;
import io.combatturbo.agent.campaign.PatternCachePatch;
import io.combatturbo.agent.campaign.ReachCachePatch;
import java.util.List;

public final class Wave4Campaign {
    private Wave4Campaign() {
    }

    public static List<CombatPatch> patches() {
        return List.of(new ReachCachePatch(), new MarketFastpathPatch(), new FleetBroadphasePatch(), new ModProfilerPatch(), new EntityScriptsEmptyGuardPatch(), new PatternCachePatch(), new MemoryEmptyGuardPatch());
    }
}

