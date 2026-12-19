package perf.galaxy.test;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.FleetHullModTransformer;
import perf.galaxy.agent.FleetStrengthTransformer;
import perf.galaxy.fleet.CampaignHookClassifier;
import perf.galaxy.fleet.HullVariantCampaignModsBridge;

public final class FleetCallSiteTransformerTest {
    private static final String HULL_VARIANT = "com/fs/starfarer/loading/specs/HullVariantSpec";
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String TACTICAL = "com/fs/starfarer/campaign/ai/TacticalModule";
    private static final String DMOD = "com/fs/starfarer/api/impl/campaign/DModManager";
    private static final String HULL_SUPPORT = "perf/galaxy/fleet/HullVariantModsCacheSupport";
    private static final String FLEET_SUPPORT = "perf/galaxy/fleet/FleetHullModSupport";
    private static final String DMOD_SUPPORT = "perf/galaxy/fleet/DModManagerCacheSupport";
    private static final String ENCOUNTER_SUPPORT = "perf/galaxy/fleet/TacticalModuleStrengthCacheSupport";
    private static final String PICK_DESC = "(Lcom/fs/starfarer/api/campaign/FleetEncounterContextPlugin;"
            + "Lcom/fs/starfarer/api/campaign/CampaignFleetAPI;Z)"
            + "Lcom/fs/starfarer/api/campaign/ai/CampaignFleetAIAPI$EncounterOption;";

    private FleetCallSiteTransformerTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fleet call sites: HullVariantSpec bridge and invalidation hooks", FleetCallSiteTransformerTest::hullVariantShape);
        runner.run("fleet call sites: CampaignFleet.advance hullmod filter redirect", FleetCallSiteTransformerTest::fleetAdvanceShape);
        runner.run("fleet call sites: DModManager.getNumDMods head cache", FleetCallSiteTransformerTest::dmodShape);
        runner.run("fleet call sites: TacticalModule pickEncounterOption bridge", FleetCallSiteTransformerTest::tacticalShape);
        runner.run("fleet call sites: CampaignFleet.advance patch order", FleetCallSiteTransformerTest::advanceCombined);
        runner.run("fleet call sites: empty hullmod bridge cache path", FleetCallSiteTransformerTest::emptyBridge);
        runner.run("fleet call sites: CampaignHookClassifier override detection", FleetCallSiteTransformerTest::classifier);
    }

    private static void hullVariantShape() {
        final byte[] patched = FleetHullModTransformer.patchHullVariantSpec(readClassBytes(HULL_VARIANT));
        check(patched != null, "HullVariantSpec patch returned null");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains("perf/galaxy/fleet/HullVariantCampaignModsBridge"), "bridge interface missing");
        final MethodNode accessor = method(node, "ssoptimizer$getHullModsRaw", "()Ljava/util/LinkedHashSet;");
        check(accessor != null && hasField(accessor, HULL_VARIANT, "hullMods"), "raw hullMods accessor");
        final String[] mutators = { "addMod", "removeMod", "clearHullMods", "addPermaMod", "removePermaMod",
                "clearPermaMods", "setHullSpec", "setHullSpecAPI" };
        for (String mutator : mutators) {
            int hooks = 0;
            for (MethodNode m : node.methods) {
                if (mutator.equals(m.name)) {
                    hooks += countCalls(m, HULL_SUPPORT, "invalidate");
                }
            }
            check(hooks >= 1, "missing invalidation hook on " + mutator);
        }
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        check(readResolve != null && countCalls(readResolve, HULL_SUPPORT, "invalidate") >= 1, "readResolve invalidate");
        int cloneHooks = 0;
        for (MethodNode m : node.methods) {
            if ("clone".equals(m.name) && m.desc.startsWith("()L")) {
                cloneHooks += countCalls(m, HULL_SUPPORT, "invalidate");
            }
        }
        check(cloneHooks >= 2, "clone invalidation hooks=" + cloneHooks);
        check(FleetHullModTransformer.patchHullVariantSpec(readClassBytes(FLEET)) == null, "wrong class rejected");
    }

    private static void fleetAdvanceShape() {
        final byte[] patched = FleetHullModTransformer.patchCampaignFleet(readClassBytes(FLEET));
        check(patched != null, "CampaignFleet hullmod patch returned null");
        final ClassNode node = parse(patched);
        final MethodNode advance = method(node, "advance", "(F)V");
        check(advance != null, "advance missing");
        int redirects = 0;
        int leftovers = 0;
        for (AbstractInsnNode insn : advance.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (FLEET_SUPPORT.equals(call.owner) && "getCampaignAdvanceMods".equals(call.name)) {
                    redirects++;
                    check("(Lcom/fs/starfarer/loading/specs/HullVariantSpec;)Ljava/util/List;".equals(call.desc), "redirect desc");
                } else if (HULL_VARIANT.equals(call.owner) && "getAllMods".equals(call.name)) {
                    leftovers++;
                }
            }
        }
        check(redirects == 1 && leftovers == 0, "advance redirects=" + redirects + " leftovers=" + leftovers);
        check(FleetHullModTransformer.patchCampaignFleet(readClassBytes(TACTICAL)) == null, "wrong class rejected");
    }

    private static void dmodShape() {
        final byte[] patched = FleetHullModTransformer.patchDModManager(readClassBytes(DMOD));
        check(patched != null, "DModManager patch returned null");
        final ClassNode node = parse(patched);
        final MethodNode target = method(node, "getNumDMods",
                "(Lcom/fs/starfarer/api/combat/ShipVariantAPI;)I");
        check(target != null, "getNumDMods missing");
        final AbstractInsnNode[] insns = target.instructions.toArray();
        boolean head = false;
        for (int i = 0; i + 5 < insns.length; i++) {
            if (insns[i] instanceof MethodInsnNode
                    && DMOD_SUPPORT.equals(((MethodInsnNode) insns[i]).owner)
                    && "isCachedVariant".equals(((MethodInsnNode) insns[i]).name)
                    && insns[i + 1].getOpcode() == Opcodes.IFEQ
                    && insns[i + 2].getOpcode() == Opcodes.ALOAD
                    && insns[i + 3] instanceof MethodInsnNode
                    && "getCachedDModCount".equals(((MethodInsnNode) insns[i + 3]).name)
                    && insns[i + 4].getOpcode() == Opcodes.IRETURN) {
                boolean label = false;
                boolean frame = false;
                for (int j = i + 5; j < Math.min(insns.length, i + 9); j++) {
                    if (insns[j] instanceof LabelNode) {
                        label = true;
                    } else if (insns[j] instanceof FrameNode) {
                        frame = true;
                        break;
                    } else if (insns[j].getOpcode() >= 0) {
                        break;
                    }
                }
                head = label && frame;
                if (head) {
                    break;
                }
            }
        }
        check(head, "getNumDMods head cache shape");
        int fallbackCalls = 0;
        for (AbstractInsnNode insn : insns) {
            if (insn instanceof MethodInsnNode && DMOD.equals(((MethodInsnNode) insn).owner)
                    && "getMod".equals(((MethodInsnNode) insn).name)) {
                fallbackCalls++;
            }
        }
        check(fallbackCalls >= 1, "vanilla body preserved");
        check(FleetHullModTransformer.patchDModManager(readClassBytes(FLEET)) == null, "wrong class rejected");
    }

    private static void tacticalShape() {
        final byte[] patched = FleetStrengthTransformer.patchTacticalModule(readClassBytes(TACTICAL));
        check(patched != null, "TacticalModule patch returned null");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains("perf/galaxy/fleet/TacticalModuleEncounterBridge"), "encounter bridge missing");
        final MethodNode replacement = method(node, "pickEncounterOption", PICK_DESC);
        check(replacement != null && countCalls(replacement, ENCOUNTER_SUPPORT, "pickEncounterOption") == 1,
                "replacement helper call");
        check(countReturns(replacement) == 1, "replacement returns once");
        final MethodNode vanilla = method(node, "ssoptimizer$pickEncounterOptionVanilla", PICK_DESC);
        check(vanilla != null && (vanilla.access & Opcodes.ACC_PUBLIC) != 0, "vanilla method kept public");
        check(method(node, "pickEncounterOption",
                "(Lcom/fs/starfarer/api/campaign/FleetEncounterContextPlugin;Lcom/fs/starfarer/api/campaign/CampaignFleetAPI;)"
                        + "Lcom/fs/starfarer/api/campaign/ai/CampaignFleetAIAPI$EncounterOption;") != null, "two-arg overload kept");
        final MethodNode fleetAccessor = method(node, "ssoptimizer$getTacticalFleet",
                "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;");
        check(fleetAccessor != null && hasField(fleetAccessor, TACTICAL, "fleet"), "fleet accessor");
        check(method(node, "ssoptimizer$allNonPlayerShipsAreCiv", "()Z") != null, "allNonPlayerShipsAreCiv accessor");
        check(method(node, "ssoptimizer$allNonPlayerShipsAreMothballed", "()Z") != null, "allNonPlayerShipsAreMothballed accessor");
        check(method(node, "ssoptimizer$getEncounterOptionCache",
                "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;") != null, "option cache accessor");
        check(FleetStrengthTransformer.patchTacticalModule(readClassBytes(FLEET)) == null, "wrong class rejected");
    }

    private static void advanceCombined() {
        final byte[] counts = FleetHullModTransformer.patchCampaignFleet(readClassBytes(FLEET));
        final byte[] both = FleetStrengthTransformer.patchCampaignFleet(counts);
        check(both != null, "strength patch after hullmod patch failed");
        final ClassNode node = parse(both);
        check(node.interfaces.contains("perf/galaxy/fleet/FleetStrengthCacheBridge"), "combined bridge interface");
        final MethodNode advance = method(node, "advance", "(F)V");
        check(advance != null && countCalls(advance, FLEET_SUPPORT, "getCampaignAdvanceMods") == 1, "advance redirect preserved");
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        check(countCalls(readResolve, "perf/galaxy/fleet/FleetStrengthCacheSupport", "invalidate") >= 1, "strength invalidate preserved");
    }

    private static void emptyBridge() {
        final HullVariantCampaignModsBridge bridge = new EmptyModsBridge();
        final List<?> mods = bridge.ssoptimizer$getCampaignAdvanceMods();
        check(mods.isEmpty(), "empty hullmod bridge advance mods");
        check(bridge.ssoptimizer$getDModCount() == 0, "empty hullmod bridge dmod count");
        bridge.ssoptimizer$invalidateCampaignAdvanceMods();
        check(bridge.ssoptimizer$getCampaignAdvanceMods().isEmpty(), "invalidated bridge still empty");
    }

    private static void classifier() {
        check(!CampaignHookClassifier.hasShipCampaignAdvance(null), "null effect is inactive");
        check(!CampaignHookClassifier.hasShipCampaignAdvance(new EmptyHook()), "empty override is inactive");
        check(CampaignHookClassifier.hasShipCampaignAdvance(new ActiveHook()), "non-empty override is active");
        check(CampaignHookClassifier.hasShipCampaignAdvance(new NoHook()), "no override walks to Object => active");
    }

    public static final class EmptyHook {
        public void advanceInCampaign(final FleetMemberAPI member, final float amount) {
        }
    }

    public static final class ActiveHook {
        public void advanceInCampaign(final FleetMemberAPI member, final float amount) {
            Math.abs(amount);
        }
    }

    public static final class NoHook {
    }

    private static final class EmptyModsBridge implements HullVariantCampaignModsBridge {
        @Override
        public LinkedHashSet<String> ssoptimizer$getHullModsRaw() {
            return new LinkedHashSet<String>();
        }
    }

    private static boolean hasField(final MethodNode method, final String owner, final String name) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof FieldInsnNode) {
                final FieldInsnNode field = (FieldInsnNode) insn;
                if (owner.equals(field.owner) && name.equals(field.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int countCalls(final MethodNode method, final String owner, final String name) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (owner.equals(call.owner) && name.equals(call.name)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static int countReturns(final MethodNode method) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.ARETURN) {
                count++;
            }
        }
        return count;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static ClassNode parse(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = FleetCallSiteTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("missing class resource: " + internalName);
            }
            return in.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
