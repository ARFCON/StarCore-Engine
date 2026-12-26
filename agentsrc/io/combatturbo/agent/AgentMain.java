/*
 * Local override of upstream CT 0.9.5 AgentMain: only patches() adds Fast Rendering-aware
 * clean tesselator disable via FastRenderingCompat; all other startup logic is unchanged.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.AiIncomingThreatNoCopyPatch;
import io.combatturbo.agent.AiThreatEvalFastloopPatch;
import io.combatturbo.agent.AttackAIFastpathPatch;
import io.combatturbo.agent.CflhNameVerifierProbe;
import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CombatEngineFogCachePatch;
import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.CombatTurboPremain;
import io.combatturbo.agent.Config;
import io.combatturbo.agent.DamageColorCachePatch;
import io.combatturbo.agent.DemoTimingPatch;
import io.combatturbo.agent.EntitiesANoBoxingPatch;
import io.combatturbo.agent.FighterAiReturningRaceGuardPatch;
import io.combatturbo.agent.FighterAiTargetWingFastpathPatch;
import io.combatturbo.agent.FighterMissileSquadCachePatch;
import io.combatturbo.agent.FleetManagerDeployedIndexPatch;
import io.combatturbo.agent.FogOfWarRevealPatch;
import io.combatturbo.agent.ListenerRangeFastpathPatch;
import io.combatturbo.agent.ObjectRepositoryGetListCachePatch;
import io.combatturbo.agent.PatchEngine;
import io.combatturbo.agent.ShipAdvanceCommandsFastpathPatch;
import io.combatturbo.agent.ShipAdvanceEmptyModulesGuardPatch;
import io.combatturbo.agent.TaskManagerReadonlyViewPatch;
import io.combatturbo.agent.ThreatShipSnapshotPatch;
import io.combatturbo.agent.TurboRuntime;
import io.combatturbo.agent.Wave3Tess;
import io.combatturbo.agent.ai.CombatWorkerPool;
import io.combatturbo.agent.ai.ParallelAiLoopPatch;
import io.combatturbo.agent.ai.ParallelAiRuntime;
import io.combatturbo.agent.ai.Wave4Ai;
import io.combatturbo.agent.campaign.Wave4Campaign;
import io.combatturbo.agent.render.Wave5Render;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public final class AgentMain {
    public static void premain(String string, Instrumentation instrumentation) {
        try {
            if (!CombatTurboPremain.guardPremain(string, instrumentation)) {
                return;
            }
        }
        catch (Throwable throwable) {
            CombatTurboPremain.reportGuardFailure(string, throwable);
            return;
        }
        AgentMain.runPremain(string, instrumentation);
    }

    static void resetForTests() {
        CombatTurboPremain.resetForTests();
        TurboRuntime.resetForTests();
        Wave4Ai.resetForTests();
    }

    static void runPremain(String string, Instrumentation instrumentation) {
        try {
            Path path = Paths.get(AgentMain.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent().getParent();
            boolean bl = string != null && !string.isBlank();
            Path path2 = bl ? Path.of(string, new String[0]).toAbsolutePath() : path.resolve("config/combat_turbo.properties");
            Config config = bl ? Config.load(path2) : Config.load(path2, Config.resolveUserOverridePath(path));
            String string2 = System.getProperty("combatturbo.log.path", config.get("log.path", "logs/combat-turbo.log")).trim();
            TurboRuntime.configure(string2.isEmpty() ? null : path.resolve(string2), config.get("log.level", "INFO"), config.bool("telemetry.enabled", false));
            boolean bl2 = config.enabled(new ParallelAiLoopPatch());
            TurboRuntime.log(Level.INFO, "Wave 4 Dual-Lane scheduler " + (bl2 ? "requested; worker execution requires runtime admission and active guards" : "not requested; owner-only execution"));
            boolean bl3 = CflhNameVerifierProbe.isStrict(instrumentation);
            System.setProperty("io.combatturbo.cflhStrictDotted", Boolean.toString(bl3));
            TurboRuntime.logAlways("CflhNameVerifierProbe: strict=" + bl3 + " java=" + Runtime.version().feature() + " vendor=" + System.getProperty("java.vendor", "unknown"));
            if (bl3) {
                TurboRuntime.log(Level.WARNING, "JVM enforces strict ClassFileLoadHook name verification (Java " + Runtime.version().feature() + "): Combat Turbo will reject its own edits that introduce or retain dotted member names in transformed classes (skip/fall back under strict CFLH to prevent ClassFormatError). This does not control external transformers or game classes. Use Java 17 / 21 / 23 / 24 for all 35 patches.");
            }
            PatchEngine patchEngine = new PatchEngine(config, AgentMain.patches(bl2), bl3);
            System.setProperty("io.combatturbo.enabled", Boolean.toString(config.bool("enabled", true)));
            System.setProperty("io.combatturbo.telemetry", Boolean.toString(config.bool("telemetry.enabled", false)));
            System.setProperty("io.combatturbo.ai.requested", Boolean.toString(bl2));
            System.setProperty("io.combatturbo.ai.workers", Integer.toString(CombatWorkerPool.configuredWorkers()));
            System.setProperty("io.combatturbo.ai.paused", Boolean.toString(ParallelAiRuntime.isLivePaused()));
            System.setProperty("io.combatturbo.ai.trippedCount", Integer.toString(ParallelAiRuntime.trippedCount()));
            System.setProperty("io.combatturbo.ai.lastTrip", "");
            CombatTurboPremain.logStartupSummary(path);
            instrumentation.addTransformer(patchEngine, true);
            System.clearProperty("io.combatturbo.inactiveReason");
            String string3 = AgentMain.class.getPackage().getImplementationVersion();
            if (string3 != null && !string3.isBlank()) {
                System.setProperty("io.combatturbo.version", string3);
            }
            System.setProperty("io.combatturbo.active", "true");
        }
        catch (Throwable throwable) {
            System.setProperty("io.combatturbo.inactiveReason", throwable.toString());
            System.err.println("[combat-turbo] Agent inactive, original code retained: " + String.valueOf(throwable));
            try {
                TurboRuntime.log(Level.SEVERE, "Agent inactive, original code retained: " + String.valueOf(throwable));
            }
            catch (Throwable throwable2) {
                // empty catch block
            }
        }
    }

    static List<CombatPatch> patches(boolean bl) {
        ArrayList<CombatPatch> arrayList = new ArrayList<CombatPatch>(List.of(new DemoTimingPatch(), new CollisionGridPatch(), new ListenerRangeFastpathPatch(), new ShipAdvanceEmptyModulesGuardPatch(), new ShipAdvanceCommandsFastpathPatch(), new AiIncomingThreatNoCopyPatch(), new AiThreatEvalFastloopPatch(), new FleetManagerDeployedIndexPatch(bl), new AttackAIFastpathPatch(), new ObjectRepositoryGetListCachePatch(bl), new FogOfWarRevealPatch(), new CombatEngineFogCachePatch(), new DamageColorCachePatch(), new EntitiesANoBoxingPatch(), new TaskManagerReadonlyViewPatch(), new FighterAiTargetWingFastpathPatch(), new FighterAiReturningRaceGuardPatch(), new ThreatShipSnapshotPatch(), new FighterMissileSquadCachePatch()));
        FastRenderingCompat.appendWave3TessPatches(arrayList, FastRenderingCompat.active());
        arrayList.addAll(Wave4Ai.patches());
        arrayList.addAll(Wave4Campaign.patches());
        arrayList.addAll(Wave5Render.patches());
        return List.copyOf(arrayList);
    }
}

