package perf.galaxy.agent;

import java.lang.instrument.Instrumentation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

/** Java agent entry point. Inactive unless starsector.galaxy.kernel is not off. */
public final class GalaxyAgent {
    private static final String LOG_NAME = "galaxy-agent.log";

    private GalaxyAgent() {
    }

    public static void premain(String args, Instrumentation inst) {
        install(inst, args);
    }

    private static void install(Instrumentation inst, String args) {
        try {
            inst.addTransformer(new FpsDisplayTransformer(), false);
            inst.addTransformer(new MiscNormalizeAngleTransformer(), false);
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.compactStatMap", "true"))) {
                inst.addTransformer(new CompactStatMapClassTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.statMutation", "true"))) {
                inst.addTransformer(new StatMutationClassTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetMembership", "true"))) {
                inst.addTransformer(new FleetMembershipVersionTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetCounts", "true"))) {
                inst.addTransformer(new FleetCountsTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetStrength", "true"))) {
                inst.addTransformer(new FleetStrengthTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetHullMod", "true"))) {
                inst.addTransformer(new FleetHullModTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.objectRepositoryBatch", "true"))) {
                inst.addTransformer(new ObjectRepositoryBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.layeredRendererIndex", "true"))) {
                inst.addTransformer(new LayeredRendererTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.frameClock", "true"))) {
                inst.addTransformer(new FleetFrameClockTransformer(), false);
            }
            String mode = System.getProperty("starsector.galaxy.kernel", "off");
            if ("off".equalsIgnoreCase(mode)) {
                return;
            }
            boolean probe = Boolean.parseBoolean(System.getProperty("starsector.galaxy.probe", "false"));
            boolean index = Boolean.parseBoolean(System.getProperty("starsector.galaxy.index", "false"));
            boolean fastpath = Boolean.parseBoolean(System.getProperty("starsector.galaxy.fastpath", "false"));
            boolean schedule = Boolean.parseBoolean(System.getProperty("starsector.galaxy.schedule", "false"));
            if (!probe && !index && !fastpath && !schedule) {
                log("kernel mode=" + mode + " has no enabled feature; transformer not installed");
                return;
            }
            inst.addTransformer(new GalaxyTransformer(probe, index, fastpath, schedule), false);
            log("transformer installed mode=" + mode + " probe=" + probe + " index=" + index
                    + " fastpath=" + fastpath + " schedule=" + schedule + " args=" + args);
        } catch (Throwable failure) {
            log("install failed: " + failure);
        }
    }

    static void log(String message) {
        try {
            String dir = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
            Path path = Paths.get(dir, LOG_NAME);
            String line = LocalDateTime.now() + " " + message + System.lineSeparator();
            Files.writeString(path, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // Agent logging must never break the game.
        }
    }
}
