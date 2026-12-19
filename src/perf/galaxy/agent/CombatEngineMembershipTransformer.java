/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * mixin/combat/CombatEngineFastMembershipMixin.java.
 */
package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Replaces CombatEngine's pending add/remove and launch-bay lists with
 * O(1)-contains FastContainsArrayList and routes executeRemoves() through the
 * batch-aware membership helper (SSOptimizer CombatEngineFastMembershipMixin).
 */
public final class CombatEngineMembershipTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/combat/CombatEngine";
    private static final String HOST = "perf/galaxy/combat/CombatEngineMembershipHost";
    private static final String SUPPORT = "perf/galaxy/combat/CombatEngineMembershipSupport";
    private static final String LIST_DESC = "Ljava/util/List;";
    private static final String OBJECTS_DESC = "Lcom/fs/util/container/repo/ObjectRepository;";
    private static final String RENDERER_DESC = "Lcom/fs/graphics/LayeredRenderer;";
    // Obfuscated CombatEngine field names in the 0.98a-RC8 obfuscated core jar.
    private static final String OBJECTS_TO_ADD = "\u00d8O0000";
    private static final String OBJECTS_TO_REMOVE = "while.Object";
    private static final String FIGHTERS = "null.String";
    private static final String OBJECTS = "\u00d6\u00d30000";
    private static final String RENDERER = "new.Object";
    // private void o00000(Object) is the original removeObjectFromEngine routine.
    private static final String REMOVE_OBJECT = "o00000";
    private static final String REMOVE_OBJECT_DESC = "(Ljava/lang/Object;)V";

    /**
     * Always returns null on the agent path. CombatEngine's class file contains
     * illegal JVM field names (e.g. {@code while.String}); on JDK28 a non-null
     * ClassFileTransformer result for such a class fails loading with
     * ClassFormatError (same constraint as BaseCampaignEntity). Use
     * {@link #patch(byte[])} from the offline GalaxyJarConverter instead.
     */
    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        return null;
    }

    public static byte[] patch(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!OWNER.equals(node.name) || node.interfaces.contains(HOST)) {
            return null;
        }
        final MethodNode ctor = method(node, "<init>", "()V");
        final MethodNode executeRemoves = method(node, "executeRemoves", "()V");
        if (ctor == null || executeRemoves == null
                || !hasField(node, OBJECTS_TO_ADD, LIST_DESC)
                || !hasField(node, OBJECTS_TO_REMOVE, LIST_DESC)
                || !hasField(node, FIGHTERS, LIST_DESC)
                || !hasField(node, OBJECTS, OBJECTS_DESC)
                || !hasField(node, RENDERER, RENDERER_DESC)
                || method(node, REMOVE_OBJECT, REMOVE_OBJECT_DESC) == null) {
            return null;
        }
        node.interfaces.add(HOST);
        hookConstructor(ctor);
        replaceExecuteRemoves(executeRemoves);
        addHostMethods(node);
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void hookConstructor(final MethodNode constructor) {
        for (final AbstractInsnNode insn : constructor.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) {
                continue;
            }
            final InsnList hook = new InsnList();
            hook.add(replaceList(OBJECTS_TO_ADD));
            hook.add(replaceList(OBJECTS_TO_REMOVE));
            hook.add(replaceList(FIGHTERS));
            constructor.instructions.insertBefore(insn, hook);
        }
    }

    private static InsnList replaceList(final String field) {
        final InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, field, LIST_DESC));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SUPPORT, "toFastList",
                "(Ljava/util/List;)Ljava/util/List;", false));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, field, LIST_DESC));
        return code;
    }

    private static void replaceExecuteRemoves(final MethodNode executeRemoves) {
        executeRemoves.instructions.clear();
        executeRemoves.tryCatchBlocks.clear();
        executeRemoves.localVariables.clear();
        executeRemoves.maxStack = 0;
        executeRemoves.maxLocals = 0;
        executeRemoves.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        executeRemoves.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SUPPORT, "executeRemoves",
                "(L" + HOST + ";)V", false));
        executeRemoves.instructions.add(new InsnNode(Opcodes.RETURN));
    }

    private static void addHostMethods(final ClassNode node) {
        addMethod(node, "ssoptimizer$getObjectsToRemove", "()" + LIST_DESC, fieldGetter(OBJECTS_TO_REMOVE,
                LIST_DESC, Opcodes.ARETURN));
        addMethod(node, "ssoptimizer$getObjects", "()Ljava/lang/Object;", fieldGetter(OBJECTS,
                OBJECTS_DESC, Opcodes.ARETURN));
        addMethod(node, "ssoptimizer$getRenderer", "()Ljava/lang/Object;", fieldGetter(RENDERER,
                RENDERER_DESC, Opcodes.ARETURN));
        final InsnList remove = new InsnList();
        remove.add(new VarInsnNode(Opcodes.ALOAD, 0));
        remove.add(new VarInsnNode(Opcodes.ALOAD, 1));
        remove.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, OWNER, REMOVE_OBJECT, REMOVE_OBJECT_DESC, false));
        remove.add(new InsnNode(Opcodes.RETURN));
        addMethod(node, "ssoptimizer$removeObjectFromEngine", REMOVE_OBJECT_DESC, remove);
    }

    private static InsnList fieldGetter(final String field, final String fieldDesc, final int returnOpcode) {
        final InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, field, fieldDesc));
        code.add(new InsnNode(returnOpcode));
        return code;
    }

    private static void addMethod(final ClassNode node, final String name, final String desc, final InsnList code) {
        if (method(node, name, desc) != null) {
            return;
        }
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, desc, null, null);
        method.instructions.add(code);
        node.methods.add(method);
    }

    private static boolean hasField(final ClassNode node, final String name, final String desc) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
