package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignEngine;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * When the campaign is running (not paused), BaseLocation.advanceEvenIfPaused's per-entity
 * light/indicator loop is duplicated immediately by BaseLocation.advance; entity scripts are
 * not run there while unpaused. This wrapper preserves adds/removes and location scripts and
 * skips only the duplicate entity loop; paused calls delegate to the original method.
 */
public final class BaseLocationFastAdvance {
    private static final String RAW_NAME = "ssoptimizer$advanceEvenIfPausedRaw";
    private static volatile Method rawMethod;
    private static final ThreadLocal<ArrayDeque<ArrayList<EveryFrameScript>>> SNAP_POOL =
            ThreadLocal.withInitial(ArrayDeque::new);

    private BaseLocationFastAdvance() {
    }

    public static void run(final BaseLocation location, final float dt, final Object data) {
        if (location == null) return;
        if (CampaignEngine.getInstance().isPaused()) { invokeRaw(location, dt, data); return; }
        try {
            location.executeAdds();
            location.executeRemoves();
            List<EveryFrameScript> scripts = location.getScripts();
            if (scripts == null || location.getObjects() == null) return;
            ArrayDeque<ArrayList<EveryFrameScript>> pool = SNAP_POOL.get();
            ArrayList<EveryFrameScript> snapshot = pool.pollLast();
            if (snapshot == null) snapshot = new ArrayList<EveryFrameScript>(scripts.size());
            else snapshot.clear();
            snapshot.addAll(scripts);
            try {
                for (EveryFrameScript script : snapshot) {
                    if (script == null) continue;
                    if (script.isDone()) { scripts.remove(script); continue; }
                    if (!script.runWhilePaused() && CampaignEngine.getInstance().isPaused()) continue;
                    script.advance(dt);
                    if (script.isDone()) scripts.remove(script);
                }
            } finally {
                snapshot.clear();
                pool.addLast(snapshot);
            }
        } catch (Throwable failure) {
            invokeRaw(location, dt, data);
        }
    }

    private static void invokeRaw(final BaseLocation location, final float dt, final Object data) {
        try {
            Method method = rawMethod;
            if (method == null || method.getDeclaringClass() != location.getClass()) {
                for (Method candidate : location.getClass().getMethods()) {
                    if (RAW_NAME.equals(candidate.getName()) && candidate.getParameterTypes().length == 2
                            && candidate.getParameterTypes()[0] == float.class) {
                        method = candidate; break;
                    }
                }
                rawMethod = method;
            }
            if (method != null) method.invoke(location, dt, data);
        } catch (Throwable failure) {
            GalaxyAgentLog.log("BaseLocation raw advance failed: " + failure);
        }
    }

    private static final class GalaxyAgentLog {
        static void log(String message) {
            try { java.nio.file.Files.write(java.nio.file.Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."), "galaxy-agent.log"),
                    (java.time.Instant.now().toString() + " " + message + System.lineSeparator()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND); } catch (Exception ignored) { }
        }
    }
}
