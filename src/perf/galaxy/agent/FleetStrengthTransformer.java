package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Fleet strength call-site transformer:
 * - adds FleetStrengthCacheBridge to CampaignFleet and invalidates the strength cache on
 *   readResolve/clone (SSOptimizer CampaignFleetStrengthCacheMixin);
 * - rewrites TacticalModule.pickEncounterOption to delegate to TacticalModuleStrengthCacheSupport,
 *   keeping the original method as ssoptimizer$pickEncounterOptionVanilla for fallback and adding
 *   the TacticalModuleEncounterBridge accessors (SSOptimizer TacticalModuleStrengthCacheMixin).
 */
public final class FleetStrengthTransformer implements ClassFileTransformer {
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String BRIDGE = "perf/galaxy/fleet/FleetStrengthCacheBridge";
    private static final String SUPPORT = "perf/galaxy/fleet/FleetStrengthCacheSupport";
    private static final String TACTICAL = "com/fs/starfarer/campaign/ai/TacticalModule";
    private static final String ENCOUNTER_BRIDGE = "perf/galaxy/fleet/TacticalModuleEncounterBridge";
    private static final String ENCOUNTER_SUPPORT = "perf/galaxy/fleet/TacticalModuleStrengthCacheSupport";
    private static final String PICK_DESC = "(Lcom/fs/starfarer/api/campaign/FleetEncounterContextPlugin;"
            + "Lcom/fs/starfarer/api/campaign/CampaignFleetAPI;Z)"
            + "Lcom/fs/starfarer/api/campaign/ai/CampaignFleetAIAPI$EncounterOption;";
    private static final String PICK_HELPER_DESC = "(Lperf/galaxy/fleet/TacticalModuleEncounterBridge;"
            + "Lcom/fs/starfarer/api/campaign/FleetEncounterContextPlugin;"
            + "Lcom/fs/starfarer/api/campaign/CampaignFleetAPI;Z)"
            + "Lcom/fs/starfarer/api/campaign/ai/CampaignFleetAIAPI$EncounterOption;";
    private static final String VANILLA = "ssoptimizer$pickEncounterOptionVanilla";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        try {
            if (FLEET.equals(className)) {
                return patchCampaignFleet(classfileBuffer);
            }
            if (TACTICAL.equals(className)) {
                return patchTacticalModule(classfileBuffer);
            }
        } catch (final Throwable failure) {
            GalaxyAgent.log("fleet strength patch failed for " + className + ": " + failure);
        }
        return null;
    }

    public static byte[] patchCampaignFleet(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!FLEET.equals(node.name)) {
            return null;
        }
        if (!node.interfaces.contains(BRIDGE)) {
            node.interfaces.add(BRIDGE);
        }
        boolean patched = false;
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        if (readResolve != null) {
            insertReturnHook(readResolve, true);
            patched = true;
        }
        final MethodNode clone = method(node, "clone", "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;");
        if (clone != null) {
            insertReturnHook(clone, false);
            patched = true;
        }
        if (!patched) {
            return null;
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static byte[] patchTacticalModule(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!TACTICAL.equals(node.name)) {
            return null;
        }
        final MethodNode original = method(node, "pickEncounterOption", PICK_DESC);
        if (original == null) {
            return null;
        }
        original.name = VANILLA;
        if (!node.interfaces.contains(ENCOUNTER_BRIDGE)) {
            node.interfaces.add(ENCOUNTER_BRIDGE);
        }
        final MethodNode replacement = new MethodNode(Opcodes.ACC_PUBLIC, "pickEncounterOption", PICK_DESC,
                null, null);
        replacement.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        replacement.instructions.add(new VarInsnNode(Opcodes.ALOAD, 2));
        replacement.instructions.add(new VarInsnNode(Opcodes.ILOAD, 3));
        replacement.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENCOUNTER_SUPPORT,
                "pickEncounterOption", PICK_HELPER_DESC, false));
        replacement.instructions.add(new InsnNode(Opcodes.ARETURN));
        node.methods.add(replacement);
        addAccessor(node, "ssoptimizer$getTacticalFleet",
                "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;", new InsnList() {{
                    add(new VarInsnNode(Opcodes.ALOAD, 0));
                    add(new org.objectweb.asm.tree.FieldInsnNode(Opcodes.GETFIELD, TACTICAL, "fleet",
                            "Lcom/fs/starfarer/campaign/fleet/CampaignFleet;"));
                    add(new InsnNode(Opcodes.ARETURN));
                }});
        addAccessor(node, "ssoptimizer$allNonPlayerShipsAreCiv", "()Z", wrapInvoke("allNonPlayerShipsAreCiv", "()Z"));
        addAccessor(node, "ssoptimizer$allNonPlayerShipsAreMothballed", "()Z",
                wrapInvoke("allNonPlayerShipsAreMothballed", "()Z"));
        addAccessor(node, "ssoptimizer$getEncounterOptionCache",
                "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;",
                wrapInvoke("getOptionCache", "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;"));
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static InsnList wrapInvoke(final String name, final String desc) {
        final InsnList list = new InsnList();
        list.add(new VarInsnNode(Opcodes.ALOAD, 0));
        list.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, TACTICAL, name, desc, false));
        if ("()Z".equals(desc)) {
            list.add(new InsnNode(Opcodes.IRETURN));
        } else {
            list.add(new InsnNode(Opcodes.ARETURN));
        }
        return list;
    }

    private static void addAccessor(final ClassNode node, final String name, final String desc,
                                    final InsnList code) {
        if (method(node, name, desc) != null) {
            return;
        }
        final MethodNode accessor = new MethodNode(Opcodes.ACC_PUBLIC, name, desc, null, null);
        accessor.instructions.add(code);
        node.methods.add(accessor);
    }

    private static void insertReturnHook(final MethodNode method, final boolean preserveThis) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.ARETURN) {
                final InsnList hook = new InsnList();
                if (preserveThis) {
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                } else {
                    hook.add(new InsnNode(Opcodes.DUP));
                }
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SUPPORT, "invalidate",
                        "(Ljava/lang/Object;)V", false));
                method.instructions.insertBefore(insn, hook);
            }
        }
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
