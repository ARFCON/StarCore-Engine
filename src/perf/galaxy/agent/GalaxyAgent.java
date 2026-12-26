package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.config.GalaxySettings;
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
        BatchDiagnostics.beginRun();
        preloadZinkIfRequested();
        // Compatibility policy must be frozen before any transformer registration decision.
        try {
            CompatRuntime.setLogSink(GalaxyAgent::log);
            CompatRuntime.initFromSystem();
        } catch (Throwable failure) {
            log("COMPAT_INIT_ERROR " + failure);
        }
        configureModConfig(args);
        install(inst, args);
    }

    /** Registers a transformer only when the frozen compatibility snapshot allows it. */
    private static boolean add(Instrumentation inst, ClassFileTransformer transformer, boolean canRetransform) {
        String id = transformer.getClass().getSimpleName();
        try {
            CompatTransformerPolicy.Decision decision = CompatTransformerPolicy.decide(id);
            if (!decision.register()) {
                log("COMPAT_TRANSFORMER_SKIPPED id=" + id + " reason=" + decision.reason());
                return false;
            }
        } catch (Throwable failure) {
            log("COMPAT_TRANSFORMER_CHECK_ERROR id=" + id + " " + failure);
        }
        inst.addTransformer(transformer, canRetransform);
        return true;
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

    /** Loads Mesa Zink into the process before LWJGL2 initializes its OpenGL natives (B-mode launcher only). */
    private static void preloadZinkIfRequested() {
        if (!"vulkan".equalsIgnoreCase(System.getProperty("starsector.galaxy.renderBackend", ""))) return;
        try {
            Path base = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
            Path gallium = base.resolve("libgallium_wgl.dll");
            Path opengl = base.resolve("opengl32.dll");
            if (!Files.isRegularFile(gallium) || !Files.isRegularFile(opengl)) {
                Path core = base.resolve("starsector-core");
                if (Files.isRegularFile(core.resolve("libgallium_wgl.dll")) && Files.isRegularFile(core.resolve("opengl32.dll"))) {
                    base = core;
                    gallium = base.resolve("libgallium_wgl.dll");
                    opengl = base.resolve("opengl32.dll");
                } else {
                    log("ZINK_PRELOAD skipped missing-dll dir=" + base);
                    return;
                }
            }
            System.load(gallium.toAbsolutePath().toString());
            System.load(opengl.toAbsolutePath().toString());
            log("ZINK_PRELOAD ok=libgallium_wgl.dll,opengl32.dll dir=" + base);
        } catch (Throwable failure) {
            log("ZINK_PRELOAD failed " + failure);
        }
    }
    private static void install(Instrumentation inst, String args) {
        try {
            boolean genirBatch = GalaxySettings.getBoolean("genirBatch", true);
            boolean frameBatch = GalaxySettings.getBoolean("frameBatch", true);
            boolean aggressiveCampaign = GalaxySettings.getBoolean("aggressiveCampaignParallel", true);
            boolean aggressiveManager = GalaxySettings.getBoolean("aggressiveManagerParallel", true);
            boolean aggressiveMarket = GalaxySettings.getBoolean("aggressiveMarketParallel", true);
            boolean aggressiveEntity = GalaxySettings.getBoolean("aggressiveEntityParallel", true);
            boolean aggressiveScript = GalaxySettings.getBoolean("aggressiveScriptParallel", true);
            boolean hotspotDiagnostics = FeatureSwitches.diagnosticsHotspot();
            boolean anyAggressive = aggressiveCampaign || aggressiveManager || aggressiveMarket || aggressiveEntity || aggressiveScript;
            if (anyAggressive) add(inst, new ParallelGuardTransformer(), false);
            add(inst, new FpsDisplayTransformer(), false);
            boolean frPresent = false;
            try { frPresent = perf.galaxy.render.FrPresence.isPresent(); } catch (Throwable ignored) { }
            boolean vulkanLaunch = "vulkan".equalsIgnoreCase(System.getProperty("starsector.galaxy.renderBackend", ""));
            boolean renderFabricEnabled = Boolean.parseBoolean(System.getProperty("starsector.galaxy.renderFabric.enabled",
                    (frPresent || vulkanLaunch) ? "false" : "true"));
            if (renderFabricEnabled) {
                try {
                    perf.galaxy.render.fabric.RenderFabric fabric = perf.galaxy.render.fabric.RenderFabric.get();
                    fabric.reset();
                    fabric.setRawSink(perf.galaxy.render.fabric.LwjglRawGlSink.INSTANCE);
                    String fabricMode = System.getProperty("starsector.galaxy.renderFabric.mode", "observer");
                    if ("batch".equalsIgnoreCase(fabricMode)) {
                        try {
                            fabric.setMaxPendingDraws(Integer.parseInt(System.getProperty("starsector.galaxy.renderFabric.maxPendingDraws", "256")));
                        } catch (Throwable ignored) { }
                        fabric.enableBatching();
                    } else {
                        fabric.enableObserver();
                    }
                    if (fabric.isEnabled()) {
                        boolean fabricRegistered = add(inst, new perf.galaxy.render.fabric.GlCallSiteTransformer(), false);
                        log("RENDER_FABRIC switch=true mode=" + fabric.mode() + " transformer=" + (fabricRegistered ? "REGISTERED" : "SKIPPED"));
                    } else {
                        log("RENDER_FABRIC disabled reason=" + fabric.disabledReason());
                    }
                } catch (Throwable failure) {
                    log("RENDER_FABRIC failed " + failure);
                }
            } else {
                log("RENDER_FABRIC switch=false frPresent=" + frPresent + " renderBackend=" + (vulkanLaunch ? "vulkan" : "gl"));
            }
            boolean zinkLaunch = vulkanLaunch || "zink".equalsIgnoreCase(System.getenv("GALLIUM_DRIVER"));
            if (zinkLaunch) {
                try { Class.forName("perf.galaxy.render.OpaqueSwapGuard", false, GalaxyAgent.class.getClassLoader()); } catch (Throwable ignored) { }
                boolean opaqueEnabled = GalaxySettings.getBoolean("opaquePresent", true);
                try {
                    perf.galaxy.render.OpaqueSwapGuard.setEnabled(opaqueEnabled);
                } catch (Throwable failure) {
                    log("OPAQUE_PRESENT configure failed " + failure);
                }
                boolean opaqueRegistered = add(inst, new OpaquePresentTransformer(), false);
                log("OPAQUE_PRESENT switch=" + opaqueEnabled + " glcapture=" + (opaqueRegistered ? "REGISTERED" : "SKIPPED"));
            } else {
                log("OPAQUE_PRESENT switch=false");
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.mociRenderGuard", "true"))) {
                boolean mociGuardRegistered = add(inst, new MociRenderGuardTransformer(), false);
                log("MOCI_RENDER_GUARD switch=true transformer=" + (mociGuardRegistered ? "REGISTERED" : "SKIPPED"));
            } else {
                log("MOCI_RENDER_GUARD switch=false");
            }
            add(inst, new MiscNormalizeAngleTransformer(), false);
            if (FeatureSwitches.memoryAdvanceFastPath()) {
                add(inst, new MemoryAdvanceTransformer(hotspotDiagnostics), false);
            }
            boolean contrailAlphaSkip = FeatureSwitches.contrailAlphaSkip();
            if (contrailAlphaSkip || hotspotDiagnostics) {
                add(inst, new ContrailRenderTransformer(contrailAlphaSkip, hotspotDiagnostics), false);
            }
            if (FeatureSwitches.contrailScratch()) {
                add(inst, new ContrailScratchTransformer(), false);
            }
            boolean marketSkipGate = FeatureSwitches.marketSkipGate();
            if (marketSkipGate || hotspotDiagnostics) {
                add(inst, new MarketAdvanceProbeTransformer(marketSkipGate, hotspotDiagnostics), false);
            }
            if (hotspotDiagnostics) {
                add(inst, new FrameProbeTransformer(), false);
                add(inst, new RenderProbeTransformer(), false);
            }
            if (genirBatch) {
                boolean registered = add(inst, new GenirBatchTransformer(), false);
                log("GENIR_BATCH switch=true transformer=" + (registered ? "REGISTERED" : "SKIPPED")
                        + " frVersion=" + GenirBatchTransformer.frVersionLabel());
                if (registered) {
                    try {
                        perf.galaxy.render.GenirCommandBatcher.auditStartup();
                    } catch (Throwable failure) {
                        log("GENIR_BATCH kinds=ERROR " + failure);
                    }
                }
            } else {
                log("GENIR_BATCH switch=false");
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.musicSpecGuard", "true"))) {
                add(inst, new MusicSpecGuardTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.soundStoreGuard", "true"))) {
                add(inst, new SoundStoreGuardTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.compactStatMap", "true"))) {
                add(inst, new CompactStatMapClassTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.statMutation", "true"))) {
                add(inst, new StatMutationClassTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetMembership", "true"))) {
                add(inst, new FleetMembershipVersionTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetCounts", "true"))) {
                add(inst, new FleetCountsTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetStrength", "true"))) {
                add(inst, new FleetStrengthTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetHullMod", "true"))) {
                add(inst, new FleetHullModTransformer(), false);
            }
            // Upstream repo-getlist-cache (required by Wave4Ai.certified) verifies the original
            // ObjectRepository.getList bytecode before adding its cache. Our batch transformer adds
            // instructions to getList, so when Wave4 is requested we let upstream own getList.
            boolean wave4Requested = Boolean.getBoolean("io.combatturbo.ai.requested");
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.baseLocationFastAdvance", "true"))) {
                add(inst, new BaseLocationEvenIfPausedTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.factionRelationCache", "true"))) {
                add(inst, new FactionRelationTransformer(), false);
                add(inst, new FactionLookupTransformer(), false);
                add(inst, new StarSystemIdTransformer(), false);
                add(inst, new MiscUcFirstTransformer(), false);
                add(inst, new MiscLcFirstTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.objectRepositoryListenerCache", "true"))) {
                add(inst, new ObjectRepositoryListenerTransformer(), false);
            }
            if (!wave4Requested && Boolean.parseBoolean(System.getProperty("starsector.galaxy.objectRepositoryBatch", "true"))) {
                add(inst, new ObjectRepositoryBatchTransformer(), false);
            } else if (wave4Requested) {
                log("objectRepositoryBatch skipped: upstream repo-getlist-cache required by wave4");
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.layeredRendererIndex", "true"))) {
                add(inst, new LayeredRendererTransformer(), false);
            }
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.frameClock", "true"))) {
                add(inst, new FleetFrameClockTransformer(), false);
            }
            String mode = System.getProperty("starsector.galaxy.kernel", "off");
            boolean kernelActive = !"off".equalsIgnoreCase(mode);
            boolean probe = Boolean.parseBoolean(System.getProperty("starsector.galaxy.probe", "false"));
            boolean index = Boolean.parseBoolean(System.getProperty("starsector.galaxy.index", "false"));
            boolean fastpath = Boolean.parseBoolean(System.getProperty("starsector.galaxy.fastpath", "false"));
            boolean schedule = Boolean.parseBoolean(System.getProperty("starsector.galaxy.schedule", "false"));
            boolean hasKernelFeature = probe || index || fastpath || schedule;
            if (kernelActive && hasKernelFeature) {
                add(inst, new GalaxyTransformer(probe, index, fastpath, schedule), false);
            } else if (kernelActive) {
                log("kernel mode=" + mode + " has no enabled feature; transformer not installed");
            }
            if (frameBatch) {
                add(inst, new FrameBatchTransformer(), false);
            }
            if (aggressiveManager) {
                add(inst, new PeopleBatchTransformer(), false);
            }
            if (hotspotDiagnostics) {
                if (add(inst, new ManagerProbeTransformer(), true)) {
                    retransformManagerProbes(inst);
                }
            }
            if (aggressiveManager) {
                add(inst, new FactionBatchTransformer(), false);
            }
            if (aggressiveScript) {
                add(inst, new ScriptBatchTransformer(), false);
            }
            // These campaign-phase transforms are independent of the converter kernel flags and
            // must be registered even when starsector.galaxy.kernel is off (normal launcher default).
            if (Boolean.parseBoolean(System.getProperty("starsector.galaxy.fleetViewBatch", "true"))) {
                add(inst, new FleetViewBatchTransformer(), false);
            }
            if (aggressiveCampaign) {
                add(inst, new AggressiveFleetBatchTransformer(), false);
            }
            if (aggressiveEntity) {
                add(inst, new EntityLoopSkipTransformer(), false);
            }
            log("transformer installed mode=" + mode + " probe=" + probe + " index=" + index
                    + " fastpath=" + fastpath + " schedule=" + schedule + " args=" + args);
            java.util.Map<String, Boolean> hostFlags = new java.util.LinkedHashMap<String, Boolean>();
            hostFlags.put(FeatureIds.RENDER_GENIR_BATCH, genirBatch);
            hostFlags.put(FeatureIds.RENDER_FRAME_PROBE, hotspotDiagnostics);
            hostFlags.put(FeatureIds.CAMPAIGN_PARALLEL, frameBatch && aggressiveCampaign);
            hostFlags.put(FeatureIds.CAMPAIGN_MARKET_PARALLEL, frameBatch && aggressiveCampaign && aggressiveMarket);
            hostFlags.put(FeatureIds.PROBE_MANAGER, hotspotDiagnostics);
            hostFlags.put(FeatureIds.AGENT_INSTRUMENT, true);
            for (String line : CompatRuntime.effectiveFeatureLines(hostFlags)) log(line);
            log("HOST_SWITCH genirBatch=" + genirBatch + " frameBatch=" + frameBatch
                    + " aggressiveCampaignParallel=" + aggressiveCampaign
                    + " aggressiveManagerParallel=" + aggressiveManager
                    + " aggressiveMarketParallel=" + aggressiveMarket
                    + " aggressiveEntityParallel=" + aggressiveEntity
                    + " aggressiveScriptParallel=" + aggressiveScript
                    + " hotspotProbeLegacy=" + System.getProperty("starsector.galaxy.hotspotProbe")
                    + " diagnostics.hotspotProbe=" + hotspotDiagnostics
                    + " feature.memoryAdvanceFastPath=" + FeatureSwitches.memoryAdvanceFastPath()
                    + " feature.contrailAlphaSkip=" + FeatureSwitches.contrailAlphaSkip()
                    + " feature.contrailScratch=" + FeatureSwitches.contrailScratch()
                    + " feature.marketSkipGate=" + FeatureSwitches.marketSkipGate());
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

    public static void log(String message) {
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
