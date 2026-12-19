package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Hullmod campaign cache transformer:
 * - HullVariantSpec: implements HullVariantCampaignModsBridge, exposes the raw hullMods set and
 *   invalidates cached campaign-advance mods / dmod count on every hullmod mutation, readResolve
 *   and clone (SSOptimizer HullVariantSpecCampaignModsMixin);
 * - CampaignFleet.advance: redirects HullVariantSpec.getAllMods() to FleetHullModSupport so only
 *   mods with a campaign advance hook are visited (SSOptimizer CampaignFleetHullModFilterMixin);
 * - DModManager.getNumDMods(ShipVariantAPI): HEAD cache lookup through the variant bridge
 *   (SSOptimizer DModManagerCacheMixin).
 */
public final class FleetHullModTransformer implements ClassFileTransformer {
    private static final String HULL_VARIANT = "com/fs/starfarer/loading/specs/HullVariantSpec";
    private static final String HULL_VARIANT_BRIDGE = "perf/galaxy/fleet/HullVariantCampaignModsBridge";
    private static final String HULL_VARIANT_SUPPORT = "perf/galaxy/fleet/HullVariantModsCacheSupport";
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String FLEET_SUPPORT = "perf/galaxy/fleet/FleetHullModSupport";
    private static final String DMOD_MANAGER = "com/fs/starfarer/api/impl/campaign/DModManager";
    private static final String DMOD_SUPPORT = "perf/galaxy/fleet/DModManagerCacheSupport";
    private static final String SHIP_VARIANT = "Lcom/fs/starfarer/api/combat/ShipVariantAPI;";
    private static final Set<String> MUTATORS = new HashSet<String>(Arrays.asList(
            "addMod", "removeMod", "clearHullMods", "addPermaMod", "removePermaMod",
            "clearPermaMods", "setHullSpec", "setHullSpecAPI"));
    private static final Set<String> CORE_MUTATORS = new HashSet<String>(Arrays.asList(
            "addMod", "removeMod", "clearHullMods", "addPermaMod", "removePermaMod",
            "clearPermaMods", "setHullSpec"));

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        try {
            if (HULL_VARIANT.equals(className)) {
                return patchHullVariantSpec(classfileBuffer);
            }
            if (FLEET.equals(className)) {
                return patchCampaignFleet(classfileBuffer);
            }
            if (DMOD_MANAGER.equals(className)) {
                return patchDModManager(classfileBuffer);
            }
        } catch (final Throwable failure) {
            GalaxyAgent.log("fleet hullmod patch failed for " + className + ": " + failure);
        }
        return null;
    }

    public static byte[] patchHullVariantSpec(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!HULL_VARIANT.equals(node.name)) {
            return null;
        }
        if (!node.interfaces.contains(HULL_VARIANT_BRIDGE)) {
            node.interfaces.add(HULL_VARIANT_BRIDGE);
        }
        if (method(node, "ssoptimizer$getHullModsRaw", "()Ljava/util/LinkedHashSet;") == null) {
            final MethodNode accessor = new MethodNode(Opcodes.ACC_PUBLIC, "ssoptimizer$getHullModsRaw",
                    "()Ljava/util/LinkedHashSet;", null, null);
            accessor.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
            accessor.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, HULL_VARIANT, "hullMods",
                    "Ljava/util/LinkedHashSet;"));
            accessor.instructions.add(new InsnNode(Opcodes.ARETURN));
            node.methods.add(accessor);
        }
        final Set<String> found = new HashSet<String>();
        for (MethodNode method : node.methods) {
            if (!MUTATORS.contains(method.name)) {
                continue;
            }
            found.add(method.name);
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.RETURN) {
                    final InsnList hook = new InsnList();
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HULL_VARIANT_SUPPORT, "invalidate",
                            "(Ljava/lang/Object;)V", false));
                    method.instructions.insertBefore(insn, hook);
                }
            }
        }
        if (!found.containsAll(CORE_MUTATORS)) {
            return null;
        }
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        if (readResolve == null) {
            return null;
        }
        for (AbstractInsnNode insn : readResolve.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.ARETURN) {
                final InsnList hook = new InsnList();
                hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HULL_VARIANT_SUPPORT, "invalidate",
                        "(Ljava/lang/Object;)V", false));
                readResolve.instructions.insertBefore(insn, hook);
            }
        }
        int cloneHooks = 0;
        for (MethodNode method : node.methods) {
            if (!"clone".equals(method.name) || !method.desc.startsWith("()L")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.ARETURN) {
                    final InsnList hook = new InsnList();
                    hook.add(new InsnNode(Opcodes.DUP));
                    hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HULL_VARIANT_SUPPORT, "invalidate",
                            "(Ljava/lang/Object;)V", false));
                    method.instructions.insertBefore(insn, hook);
                    cloneHooks++;
                }
            }
        }
        if (cloneHooks == 0) {
            return null;
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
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
        final MethodNode advance = method(node, "advance", "(F)V");
        if (advance == null) {
            return null;
        }
        int replaced = 0;
        for (AbstractInsnNode insn : advance.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && HULL_VARIANT.equals(call.owner)
                    && "getAllMods".equals(call.name)
                    && "()Ljava/util/List;".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = FLEET_SUPPORT;
                call.name = "getCampaignAdvanceMods";
                call.desc = "(Lcom/fs/starfarer/loading/specs/HullVariantSpec;)Ljava/util/List;";
                call.itf = false;
                replaced++;
            }
        }
        if (replaced == 0) {
            return null;
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static byte[] patchDModManager(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!DMOD_MANAGER.equals(node.name)) {
            return null;
        }
        final MethodNode target = method(node, "getNumDMods", "(" + SHIP_VARIANT + ")I");
        if (target == null) {
            return null;
        }
        final LabelNode miss = new LabelNode();
        final InsnList head = new InsnList();
        head.add(new VarInsnNode(Opcodes.ALOAD, 0));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DMOD_SUPPORT, "isCachedVariant",
                "(" + SHIP_VARIANT + ")Z", false));
        head.add(new JumpInsnNode(Opcodes.IFEQ, miss));
        head.add(new VarInsnNode(Opcodes.ALOAD, 0));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DMOD_SUPPORT, "getCachedDModCount",
                "(" + SHIP_VARIANT + ")I", false));
        head.add(new InsnNode(Opcodes.IRETURN));
        head.add(miss);
        head.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        target.instructions.insert(head);
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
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
