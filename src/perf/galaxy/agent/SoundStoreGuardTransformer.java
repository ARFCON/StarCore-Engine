package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Guards the vanilla sound-store ageing pass against null source entries.
 *
 * <p>{@code sound.C.public()} iterates a private LinkedHashMap keySet and then calls
 * {@code map.get(key)} for each key. The map never stores null values; a null only appears when
 * another thread removes the key between {@code Iterator.next()} and {@code Map.get()} (the same
 * pass is reachable from campaign/combat state advance). The null then reaches
 * {@code getfield sound/C$o.super} and kills the game thread. This transformer: (1) skips null
 * entries with a one-time diagnostic log, and (2) synchronizes the methods that access those two
 * maps so concurrent ageing passes/writers serialize instead of racing. Normal non-null sound
 * entries follow the original instructions unchanged. Disable with
 * {@code -Dstarsector.galaxy.soundStoreGuard=false}.
 */
public final class SoundStoreGuardTransformer implements ClassFileTransformer {
    private static final String OWNER = "sound/C";
    private static final String ENTRY_METHOD = "public";
    private static final String ENTRY_DESC = "()V";
    private static final String ENTRY_TYPE = "sound/C$o";
    private static final String MARKER_FIELD = "ss$soundStoreGuard";
    private static final AtomicBoolean NULL_REPORTED = new AtomicBoolean(false);

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try {
            return patch(bytes);
        } catch (Throwable failure) {
            GalaxyAgent.log("sound store guard patch failed: " + failure);
            return null;
        }
    }

    /** Returns patched bytes, or null when the class is not the supported sound.C / already patched. */
    public static byte[] patch(final byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        for (FieldNode field : node.fields) {
            if (MARKER_FIELD.equals(field.name)) return null;
        }
        MethodNode entry = null;
        for (MethodNode method : node.methods) {
            if (ENTRY_METHOD.equals(method.name) && ENTRY_DESC.equals(method.desc)) { entry = method; break; }
        }
        if (entry == null) return null;
        Set<String> mapFields = mapFields(entry);
        if (mapFields.isEmpty()) return null;
        List<GuardSite> sites = guardSites(entry);
        if (sites.isEmpty()) return null;
        for (GuardSite site : sites) insertGuard(entry, site);
        entry.access |= Opcodes.ACC_SYNCHRONIZED;
        for (MethodNode method : node.methods) {
            if (method == entry || "<init>".equals(method.name) || "<clinit>".equals(method.name)) continue;
            if (touchesAnyMapField(method, mapFields)) method.access |= Opcodes.ACC_SYNCHRONIZED;
        }
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                MARKER_FIELD, "Z", null, null));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(final String type1, final String type2) {
                return "java/lang/Object";
            }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    /** One-shot, exception-safe reporting called from the injected null-entry branch. */
    public static void onNullSkipped() {
        try {
            if (!NULL_REPORTED.compareAndSet(false, true)) return;
            GalaxyAgent.log("SOUND_STORE_GUARD skipped=null-entry at=sound.C.public "
                    + "switch=starsector.galaxy.soundStoreGuard (logged once; further null entries suppressed)");
        } catch (Throwable ignored) {
            // Diagnostics must never turn a recoverable stale entry into a new audio failure.
        }
    }

    private static Set<String> mapFields(final MethodNode entry) {
        Set<String> fields = new LinkedHashSet<String>();
        for (AbstractInsnNode insn : entry.instructions.toArray()) {
            if (!(insn instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) insn;
            if ((field.getOpcode() == Opcodes.GETFIELD || field.getOpcode() == Opcodes.PUTFIELD)
                    && OWNER.equals(field.owner) && "Ljava/util/Map;".equals(field.desc)) {
                fields.add(field.name);
            }
        }
        return fields;
    }

    private static List<GuardSite> guardSites(final MethodNode entry) {
        List<GuardSite> sites = new ArrayList<GuardSite>();
        for (AbstractInsnNode insn : entry.instructions.toArray()) {
            if (!(insn instanceof TypeInsnNode)) continue;
            TypeInsnNode cast = (TypeInsnNode) insn;
            if (cast.getOpcode() != Opcodes.CHECKCAST || !ENTRY_TYPE.equals(cast.desc)) continue;
            AbstractInsnNode storeNode = cast.getNext();
            if (!(storeNode instanceof VarInsnNode)) continue;
            VarInsnNode store = (VarInsnNode) storeNode;
            if (store.getOpcode() != Opcodes.ASTORE) continue;
            VarInsnNode iteratorLoad = iteratorLoadAfter(store);
            if (iteratorLoad == null) continue;
            sites.add(new GuardSite(store, store.var, iteratorLoad));
        }
        return sites;
    }

    private static VarInsnNode iteratorLoadAfter(final AbstractInsnNode from) {
        for (AbstractInsnNode insn = from.getNext(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!"java/util/Iterator".equals(call.owner) || !"hasNext".equals(call.name)
                    || !"()Z".equals(call.desc)) continue;
            AbstractInsnNode previous = call.getPrevious();
            while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
            if (previous instanceof VarInsnNode && previous.getOpcode() == Opcodes.ALOAD) {
                return (VarInsnNode) previous;
            }
            return null;
        }
        return null;
    }

    private static void insertGuard(final MethodNode entry, final GuardSite site) {
        LabelNode cont = new LabelNode();
        LabelNode proceed = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new VarInsnNode(Opcodes.ALOAD, site.local));
        guard.add(new JumpInsnNode(Opcodes.IFNONNULL, proceed));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                "perf/galaxy/agent/SoundStoreGuardTransformer", "onNullSkipped", "()V", false));
        guard.add(new JumpInsnNode(Opcodes.GOTO, cont));
        guard.add(proceed);
        entry.instructions.insert(site.store, guard);
        entry.instructions.insertBefore(site.iteratorLoad, cont);
    }

    private static boolean touchesAnyMapField(final MethodNode method, final Set<String> mapFields) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof FieldInsnNode)) continue;
            FieldInsnNode field = (FieldInsnNode) insn;
            if (!OWNER.equals(field.owner)) continue;
            if ((field.getOpcode() == Opcodes.GETFIELD || field.getOpcode() == Opcodes.PUTFIELD)
                    && mapFields.contains(field.name)) return true;
        }
        return false;
    }

    private static final class GuardSite {
        final VarInsnNode store;
        final int local;
        final VarInsnNode iteratorLoad;

        GuardSite(final VarInsnNode store, final int local, final VarInsnNode iteratorLoad) {
            this.store = store;
            this.local = local;
            this.iteratorLoad = iteratorLoad;
        }
    }
}
