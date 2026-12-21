package perf.galaxy.agent;

import io.combatturbo.agent.AgentMain;
import java.lang.instrument.Instrumentation;

/** Production agent entry: runs upstream Combat Turbo transforms, then our optional transforms. */
public final class GalaxyCombinedAgent {
    private GalaxyCombinedAgent() {
    }

    public static void premain(String args, Instrumentation instrumentation) {
        try {
            AgentMain.premain(args, instrumentation);
        } catch (Throwable failure) {
            GalaxyAgent.log("combat-turbo agent failed: " + failure);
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
}
