package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Guards the vanilla campaign-music setters against a missing music-set spec (mod or old-save
 * music id absent from SpecStore). The game assigns the result of
 * SpecStore.o00000(Class, String) to a specs.b field and immediately dereferences it, so a null
 * spec kills encounter startup with an NPE. Two vanilla classes use that pattern:
 * com/fs/starfarer/D/class.null() (market/campaign tokens) and the encounter class
 * com/fs/starfarer/D/OO0...OO0000() (275-char obfuscated name in RC8, 253 trailing O characters).
 * After the field assignment this transformer checks the stored spec: null logs MUSIC_SPEC_GUARD
 * once and returns from the void setter; non-null specs follow the original instructions.
 */
public final class MusicSpecGuardTransformer implements ClassFileTransformer {
    private static final String MARKET_OWNER = "com/fs/starfarer/D/class";
    private static final String ENCOUNTER_PREFIX = "com/fs/starfarer/D/OO0";
    private static final String SPEC_STORE = "com/fs/starfarer/loading/SpecStore";
    private static final String SPEC_TYPE = "com/fs/starfarer/loading/specs/b";
    private static final String SPEC_DESC = "Lcom/fs/starfarer/loading/specs/b;";
    private static final String MARKER_FIELD = "music$specGuard";
    private static final String GUARD_OWNER = "perf/galaxy/agent/MusicSpecGuardTransformer";
    private static final String GUARD_METHOD = "onNullSpec";
    private static final String GUARD_DESC = "(Ljava/lang/String;Ljava/lang/String;)V";
    private static final AtomicBoolean NULL_REPORTED = new AtomicBoolean(false);

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (className == null || !isTargetOwner(className)) return null;
        try {
            return patch(bytes);
        } catch (Throwable failure) {
            GalaxyAgent.log("music spec guard patch failed: " + failure);
            return null;
        }
    }

    /** Returns patched bytes, or null when the class is not a targeted music setter or is already patched. */
    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!isTargetOwner(node.name)) return null;
        for (FieldNode field : node.fields) {
            if (MARKER_FIELD.equals(field.name)) return null;
        }
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (!"()V".equals(method.desc) || method.name.startsWith("<")) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!SPEC_STORE.equals(call.owner) || !"o00000".equals(call.name)) continue;
                AbstractInsnNode castNode = nextReal(call);
                AbstractInsnNode putNode = nextReal(castNode);
                if (!(castNode instanceof TypeInsnNode) || !(putNode instanceof FieldInsnNode)) continue;
                TypeInsnNode cast = (TypeInsnNode) castNode;
                FieldInsnNode field = (FieldInsnNode) putNode;
                if (cast.getOpcode() != Opcodes.CHECKCAST || !SPEC_TYPE.equals(cast.desc)) continue;
                if (field.getOpcode() != Opcodes.PUTFIELD) continue;
                if (!node.name.equals(field.owner) || !SPEC_DESC.equals(field.desc)) continue;
                insertGuard(method, field);
                changed = true;
                break;
            }
        }
        if (!changed) return null;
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

    /** One-shot, exception-safe diagnostic called from the injected null-spec branch. */
    public static void onNullSpec(final String owner, final String method) {
        try {
            if (!NULL_REPORTED.compareAndSet(false, true)) return;
            String where = String.valueOf(owner).replace('/', '.') + "." + method;
            GalaxyAgent.log("MUSIC_SPEC_GUARD null-spec at=" + where
                    + " action=early-return (logged once; further null specs suppressed)");
        } catch (Throwable ignored) {
            // Diagnostics must never turn a recoverable missing spec into a new audio failure.
        }
    }

    static void resetForTests() {
        NULL_REPORTED.set(false);
    }

    static boolean isTargetOwner(final String owner) {
        return MARKET_OWNER.equals(owner)
                || (owner != null && owner.startsWith(ENCOUNTER_PREFIX));
    }

    private static AbstractInsnNode nextReal(final AbstractInsnNode from) {
        if (from == null) return null;
        for (AbstractInsnNode next = from.getNext(); next != null; next = next.getNext()) {
            if (next.getOpcode() >= 0) return next;
        }
        return null;
    }

    private static void insertGuard(final MethodNode method, final FieldInsnNode field) {
        LabelNode cont = new LabelNode();
        InsnList guard = new InsnList();
        guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
        guard.add(new FieldInsnNode(Opcodes.GETFIELD, field.owner, field.name, field.desc));
        guard.add(new JumpInsnNode(Opcodes.IFNONNULL, cont));
        guard.add(new LdcInsnNode(field.owner));
        guard.add(new LdcInsnNode(method.name));
        guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD_OWNER, GUARD_METHOD, GUARD_DESC, false));
        guard.add(new InsnNode(Opcodes.RETURN));
        guard.add(cont);
        method.instructions.insert(field, guard);
    }
}
