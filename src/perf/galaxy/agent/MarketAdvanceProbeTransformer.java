package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.parallel.MarketBatchRegistry;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps Market.advance with the pre-advance skip gate and/or an inclusive timing probe. */
public final class MarketAdvanceProbeTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/econ/Market";
    private static final String RAW = "ssoptimizer$marketAdvanceProbeRaw";
    private static final String PROBE = "perf/galaxy/parallel/HotspotProbe";
    private final boolean skipGate;
    private final boolean diagnostics;

    public MarketAdvanceProbeTransformer() {
        this(true, true);
    }

    public MarketAdvanceProbeTransformer(final boolean skipGate, final boolean diagnostics) {
        this.skipGate = skipGate;
        this.diagnostics = diagnostics;
    }

    private static boolean skip(String name) {
        if (name == null) return true;
        if (name.startsWith("java/") || name.startsWith("jdk/") || name.startsWith("sun/") || name.startsWith("com/sun/")) return true;
        if (name.startsWith("org/objectweb/asm/") || name.startsWith("perf/galaxy/") || name.startsWith("org/lwjgl/") || name.startsWith("com/genir/")) return true;
        return false;
    }

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (skip(className)) return null;
        if (!skipGate && !diagnostics) return null;
        if (OWNER.equals(className)) {
            try {
                byte[] patched = patch(bytes, skipGate, diagnostics);
                if (patched != null) MarketBatchRegistry.register(OWNER);
                return patched;
            } catch (Throwable failure) {
                return null;
            }
        }
        if (!className.startsWith("com/fs/starfarer/") && !className.startsWith("data/") && !className.startsWith("exerelin/")) return null;
        try {
            ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
            if (!MarketBatchRegistry.isWrappedClass(node.superName)) return null;
            byte[] patched = patch(bytes, node, skipGate, diagnostics);
            if (patched != null) MarketBatchRegistry.register(node.name);
            return patched;
        } catch (Throwable failure) {
            return null;
        }
    }

    public static byte[] patch(final byte[] bytes) {
        return patch(bytes, true, true);
    }

    public static byte[] patch(final byte[] bytes, final boolean skipGate, final boolean diagnostics) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        return patch(bytes, node, skipGate, diagnostics);
    }

    private static byte[] patch(final byte[] bytes, final ClassNode node, final boolean skipGate, final boolean diagnostics) {
        if (node == null || (!skipGate && !diagnostics)) return null;
        final String owner = node.name;
        if (!OWNER.equals(owner) && !MarketBatchRegistry.isWrappedClass(node.superName)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && "(F)V".equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "advance", "(F)V", null, null);
        InsnList code = wrapper.instructions;
        if (skipGate) {
            LabelNode run = new LabelNode();
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveMarketBatch", "skipIfPreAdvanced",
                    "(Lcom/fs/starfarer/campaign/econ/Market;)Z", false));
            code.add(new JumpInsnNode(Opcodes.IFEQ, run));
            code.add(new InsnNode(Opcodes.RETURN));
            code.add(run);
        }
        if (diagnostics) {
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
            code.add(new VarInsnNode(Opcodes.LSTORE, 2));
        }
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, RAW, "(F)V", false));
        if (diagnostics) {
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
            code.add(new VarInsnNode(Opcodes.LLOAD, 2));
            code.add(new InsnNode(Opcodes.LSUB));
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "market", "(J)V", false));
        }
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = diagnostics ? 4 : 2;
        wrapper.maxLocals = diagnostics ? 4 : 2;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
