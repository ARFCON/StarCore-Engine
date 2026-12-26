package perf.galaxy.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

/**
 * Decides whether FleetMember.writeReplace may erase the live crew composition while serializing.
 * Vanilla clears crewComposition for members attached to an AI-mode fleet. Battle.genCombined shares
 * the player fleet members with an AI-mode combined fleet, so a temp save during encounter preparation
 * used to erase the live player crew and make the ship non-deployable. Player-controlled members keep
 * their live crew; non-player AI behavior is unchanged.
 */
public final class FleetSaveCrewSupport {
    private FleetSaveCrewSupport() {
    }

    /** Returns true when writeReplace should keep vanilla AI-mode crew clearing. */
    public static boolean shouldClearCrewOnSave(final FleetMemberAPI member) {
        try {
            if (member == null) {
                return false;
            }
            final FleetDataAPI data = member.getFleetData();
            final CampaignFleetAPI fleet = data == null ? null : data.getFleet();
            if (fleet == null || !fleet.isAIMode()) {
                return false;
            }
            final PersonAPI commander = member.getFleetCommanderForStats();
            if (commander != null && commander.isPlayer()) {
                return false;
            }
            final FleetDataAPI statsData = member.getFleetDataForStats();
            if (statsData != null) {
                final CampaignFleetAPI statsFleet = statsData.getFleet();
                if (statsFleet != null && statsFleet.isPlayerFleet()) {
                    return false;
                }
            }
            return true;
        } catch (final Throwable ignored) {
            // Fail open to vanilla clearing; a save must never fail because of this guard.
            return true;
        }
    }
}

