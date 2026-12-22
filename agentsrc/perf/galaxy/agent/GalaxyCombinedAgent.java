package perf.galaxy.agent;

import io.combatturbo.agent.CombatTurboPremain;
import java.lang.instrument.Instrumentation;

/** Production agent entry: runs upstream Combat Turbo transforms, then our optional transforms. */
public final class GalaxyCombinedAgent {
    private GalaxyCombinedAgent() {
    }

    public static void premain(String args, Instrumentation instrumentation) {
        try {
            CombatTurboPremain.premain(args, instrumentation);
            GalaxyAgent.log("combat-turbo entry " + combatTurboStatus());
        } catch (Throwable failure) {
            GalaxyAgent.log("combat-turbo agent failed: " + failure);
            GalaxyAgent.log("combat-turbo entry " + combatTurboStatus());
        }
        try {
            GalaxyAgent.premain(args, instrumentation);
        } catch (Throwable failure) {
            GalaxyAgent.log("galaxy agent failed: " + failure);
        }
        try {
            io.combatturbo.agent.GalaxyBvhGuard.install();
        } catch (Throwable failure) {
            GalaxyAgent.log("bvh ai guard failed: " + failure);
        }
    }

    static String combatTurboStatus() {
        return "active=" + System.getProperty("io.combatturbo.active", "false")
                + " enabled=" + System.getProperty("io.combatturbo.enabled", "false")
                + " loaded=" + System.getProperty("io.combatturbo.agent.loaded", "false")
                + " conflictDisabled=" + System.getProperty("io.combatturbo.conflictDisabled", "false")
                + " conflictCode=" + System.getProperty("io.combatturbo.conflictCode", "")
                + " conflictDetail=" + System.getProperty("io.combatturbo.conflictDetail", "")
                + " inactiveReason=" + System.getProperty("io.combatturbo.inactiveReason", "")
                + " version=" + System.getProperty("io.combatturbo.version", "");
    }
}
