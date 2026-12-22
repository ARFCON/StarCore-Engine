/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.ai;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.FighterAiReturningRaceGuardPatch;
import io.combatturbo.agent.FighterAiTargetWingFastpathPatch;
import io.combatturbo.agent.FighterMissileSquadCachePatch;
import io.combatturbo.agent.ThreatShipSnapshotPatch;
import io.combatturbo.agent.TurboRuntime;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.agent.ai.BehaviorCommitPatch;
import io.combatturbo.agent.ai.CombatWorkerPool;
import io.combatturbo.agent.ai.DualLaneGate;
import io.combatturbo.agent.ai.ParallelAiLoopPatch;
import io.combatturbo.agent.ai.SharedStatePatches;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;

public final class Wave4Ai {
    private static final List<FrameContract> REVIEWED = List.of(object -> DualLaneGate.exact(object, "com.fs.starfarer.combat.CombatEngine"));
    private static final List<String> REQUIRED = TurboRuntime.WAVE4_REQUIRED_IDS;
    private static final ClassValue<Boolean> COLLECTION_CARRIERS = new ClassValue<Boolean>(){

        @Override
        protected Boolean computeValue(Class<?> clazz) {
            try {
                for (String string : List.of("com/fs/starfarer/api/util/TimeoutTrackerMap", "com/fs/starfarer/util/DynamicStats", BehaviorCommitPatch.target())) {
                    Class.forName(string.replace('/', '.'), false, clazz.getClassLoader());
                }
                return true;
            }
            catch (ClassNotFoundException | LinkageError throwable) {
                return false;
            }
        }
    };
    private static final AtomicReference<String> LAST_ADMISSION_LOG = new AtomicReference();
    public static final String ADMISSION_STATUS = "RC8/RC10 exact engine shape + 16 applied prerequisites, followed by per-actor/wing admission; not a proof of serial ordering";

    private Wave4Ai() {
    }

    public static List<CombatPatch> patches() {
        ArrayList<CombatPatch> arrayList = new ArrayList<CombatPatch>(SharedStatePatches.patches());
        arrayList.add(new ParallelAiLoopPatch());
        return List.copyOf(arrayList);
    }

    public static List<CombatPatch> fighterPatches() {
        return List.of(new FighterAiTargetWingFastpathPatch(), new FighterAiReturningRaceGuardPatch(), new ThreatShipSnapshotPatch(), new FighterMissileSquadCachePatch());
    }

    public static int reviewedContractCount() {
        return REVIEWED.size();
    }

    public static void resetForTests() {
        LAST_ADMISSION_LOG.set(null);
    }

    private static Admission admission(Object object) {
        Object object2;
        int n = 0;
        StringBuilder stringBuilder = new StringBuilder();
        for (String string : REQUIRED) {
            TurboRuntime.Entry entry = TurboRuntime.entry(string);
            if (entry != null && entry.state() == TurboRuntime.State.APPLIED) {
                ++n;
                continue;
            }
            stringBuilder.append(stringBuilder.length() == 0 ? "" : ",").append(string);
        }
        if (object == null) {
            object2 = "no_engine";
        } else if (REVIEWED.isEmpty()) {
            object2 = "no_exact_contract";
        } else if (object.getClass().getClassLoader() != ClassLoader.getSystemClassLoader()) {
            object2 = "system_loader_unavailable";
        } else if (VersionProfile.detect(object.getClass().getClassLoader()) == VersionProfile.UNKNOWN) {
            object2 = "unknown_version_profile";
        } else if (!COLLECTION_CARRIERS.get(object.getClass()).booleanValue()) {
            object2 = "collection_carriers_unavailable";
        } else if (n < REQUIRED.size()) {
            object2 = "missing_required:" + String.valueOf(stringBuilder);
        } else {
            boolean bl = false;
            for (FrameContract frameContract : REVIEWED) {
                if (!frameContract.accepts(object)) continue;
                bl = true;
                break;
            }
            object2 = bl ? null : "no_exact_contract";
        }
        return new Admission(object2 == null, n, (String)object2);
    }

    public static boolean certified(Object object) {
        boolean bl = false;
        int n = 0;
        Object object2 = "certification_error";
        try {
            Admission admission = Wave4Ai.admission(object);
            bl = admission.certified();
            n = admission.requiredOk();
            object2 = admission.reason();
        }
        catch (Throwable throwable) {
            object2 = "certification_error:" + throwable.getClass().getSimpleName();
            try {
                n = TurboRuntime.wave4RequiredOk();
            }
            catch (Throwable throwable2) {
                // empty catch block
            }
        }
        boolean bl2 = Boolean.parseBoolean(System.getProperty("io.combatturbo.ai.requested", "false"));
        String string = "Wave 4 Dual-Lane scheduler: requested=" + bl2 + " certified=" + bl + " workers=" + CombatWorkerPool.configuredWorkers() + " required_ok=" + n + "/" + REQUIRED.size() + (String)(bl ? "" : " reason=" + (String)object2);
        if (!string.equals(LAST_ADMISSION_LOG.getAndSet(string))) {
            TurboRuntime.log(Level.INFO, string);
        }
        return bl;
    }

    static interface FrameContract {
        public boolean accepts(Object var1);
    }

    private record Admission(boolean certified, int requiredOk, String reason) {
    }
}

