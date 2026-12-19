package perf.galaxy.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI.EncounterOption;
import com.fs.starfarer.api.util.TimeoutTrackerMap;
import com.fs.starfarer.campaign.fleet.CampaignFleet;

/**
 * Bridge added to TacticalModule by FleetStrengthTransformer so the pickEncounterOption cache
 * helper can reach the private fleet field, protected ship filters and option cache without
 * reflection. ssoptimizer$pickEncounterOptionVanilla is the renamed original method.
 */
public interface TacticalModuleEncounterBridge {
    CampaignFleet ssoptimizer$getTacticalFleet();

    boolean ssoptimizer$allNonPlayerShipsAreCiv();

    boolean ssoptimizer$allNonPlayerShipsAreMothballed();

    TimeoutTrackerMap<String, EncounterOption> ssoptimizer$getEncounterOptionCache();

    EncounterOption ssoptimizer$pickEncounterOptionVanilla(FleetEncounterContextPlugin context,
                                                           CampaignFleetAPI other, boolean pureCheck);
}
