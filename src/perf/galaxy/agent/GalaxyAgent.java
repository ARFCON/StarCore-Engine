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
        configureModConfig(args);
        install(inst, args);
    }

    private static void configureModConfig(String args) {
        try {
            if (args == null || args.trim().isEmpty()) return;
            Path configDir = Paths.get(args.trim()).toAbsolutePath().normalize().getParent();
            if (configDir == null) return;
            Path config = configDir.resolve("galaxy-kernel.properties");
            if (Files.isRegularFile(config)) System.setProperty("starsector.galaxy.modConfig", config.toString());
        } catch (Throwable ignored) { }
    }

    private static void install(Instrumentation inst, String args) {
        try {
            inst.addTransformer(new FpsDisplayTransformer(), false);
            inst.addTransformer(new MiscNormalizeAngleTransformer(), false);
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.hotspotProbe", "true"))) {
                inst.addTransformer(new MemoryAdvanceTransformer(), false);
                inst.addTransformer(new ContrailRenderTransformer(), false);
                inst.addTransformer(new ContrailScratchTransformer(), false);
                inst.addTransformer(new MarketAdvanceProbeTransformer(), false);
                inst.addTransformer(new FrameProbeTransformer(), false);
                inst.addTransformer(new RenderProbeTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.genirBatch", "true"))) {
                inst.addTransformer(new GenirBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.musicSpecGuard", "true"))) {
                inst.addTransformer(new MusicSpecGuardTransformer(), false);
            }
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
            // Upstream repo-getlist-cache (required by Wave4Ai.certified) verifies the original
            // ObjectRepository.getList bytecode before adding its cache. Our batch transformer adds
            // instructions to getList, so when Wave4 is requested we let upstream own getList.
            boolean wave4Requested = Boolean.getBoolean("io.combatturbo.ai.requested");
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.baseLocationFastAdvance", "true"))) {
                inst.addTransformer(new BaseLocationEvenIfPausedTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.factionRelationCache", "true"))) {
                inst.addTransformer(new FactionRelationTransformer(), false);
                inst.addTransformer(new FactionLookupTransformer(), false);
                inst.addTransformer(new StarSystemIdTransformer(), false);
                inst.addTransformer(new MiscUcFirstTransformer(), false);
                inst.addTransformer(new MiscLcFirstTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.objectRepositoryListenerCache", "true"))) {
                inst.addTransformer(new ObjectRepositoryListenerTransformer(), false);
            }
            if (!wave4Requested && Boolean.parseBoolean(System.getProperty("starsector.galaxy.objectRepositoryBatch", "true"))) {
                inst.addTransformer(new ObjectRepositoryBatchTransformer(), false);
            } else if (wave4Requested) {
                log("objectRepositoryBatch skipped: upstream repo-getlist-cache required by wave4");
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.layeredRendererIndex", "true"))) {
                inst.addTransformer(new LayeredRendererTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.frameClock", "true"))) {
                inst.addTransformer(new FleetFrameClockTransformer(), false);
            }
            String mode = System.getProperty("starsector.galaxy.kernel", "off");
            boolean kernelActive = !"off".equalsIgnoreCase(mode);
            boolean probe = Boolean.parseBoolean(System.getProperty("starsector.galaxy.probe", "false"));
            boolean index = Boolean.parseBoolean(System.getProperty("starsector.galaxy.index", "false"));
            boolean fastpath = Boolean.parseBoolean(System.getProperty("starsector.galaxy.fastpath", "false"));
            boolean schedule = Boolean.parseBoolean(System.getProperty("starsector.galaxy.schedule", "false"));
            boolean hasKernelFeature = probe || index || fastpath || schedule;
            if (kernelActive && hasKernelFeature) {
                inst.addTransformer(new GalaxyTransformer(probe, index, fastpath, schedule), false);
            } else if (kernelActive) {
                log("kernel mode=" + mode + " has no enabled feature; transformer not installed");
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.frameBatch", "true"))) {
                inst.addTransformer(new FrameBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.aggressiveManagerParallel", "true"))) {
                inst.addTransformer(new PeopleBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.hotspotProbe", "true"))) {
                inst.addTransformer(new ManagerProbeTransformer(), true);
                retransformManagerProbes(inst);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.aggressiveManagerParallel", "true"))) {
                inst.addTransformer(new FactionBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.aggressiveScriptParallel", "false"))) {
                inst.addTransformer(new ScriptBatchTransformer(), false);
            }
            // These campaign-phase transforms are independent of the converter kernel flags and
            // must be registered even when starsector.galaxy.kernel is off (normal launcher default).
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetViewBatch", "true"))) {
                inst.addTransformer(new FleetViewBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.aggressiveCampaignParallel", "true"))) {
                inst.addTransformer(new AggressiveFleetBatchTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.aggressiveEntityParallel", "true"))) {
                inst.addTransformer(new EntityLoopSkipTransformer(), false);
            }
            log("transformer installed mode=" + mode + " probe=" + probe + " index=" + index
                    + " fastpath=" + fastpath + " schedule=" + schedule + " args=" + args);
        } catch (Throwable failure) {
            log("install failed: " + failure);
        }
    }

    private static void retransformManagerProbes(final Instrumentation inst) {
        try {
            if (inst == null || !inst.isRetransformClassesSupported()) return;
            java.util.List<Class<?>> targets = new java.util.ArrayList<Class<?>>();
            for (Class<?> loaded : inst.getAllLoadedClasses()) {
                String name = loaded.getName();
                if (("com.fs.starfarer.campaign.econ.Economy".equals(name)
                        || "com.fs.starfarer.rpg.ImportantPeople".equals(name)
                        || "com.fs.starfarer.campaign.Faction".equals(name)) && inst.isModifiableClass(loaded)) {
                    targets.add(loaded);
                }
            }
            if (!targets.isEmpty()) {
                inst.retransformClasses(targets.toArray(new Class<?>[0]));
                log("manager probe retransformed targets=" + targets.size());
            }
        } catch (Throwable failure) { log("manager probe retransform failed: " + failure); }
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
