package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import perf.galaxy.compat.CompatRuntime;

/**
 * P3 Genir bridge optimization (rollback: -Dstarsector.galaxy.genirBatch=false).
 * 1) Frame: coalesces consecutive immediate-mode GL11 commands into one pooled
 *    batch command (order preserved by flushing before any non-batchable command
 *    and before Executor.swapFrames). 2) VertexInterceptor: preallocates the
 *    vertex scratchpad/FloatBuffer and only checks/grows capacity every 256
 *    vertices instead of on every glVertex3f. No GL call or vertex arithmetic changes.
 */
public final class GenirBatchTransformer implements ClassFileTransformer {
    private static final String FRAME = "com/genir/renderer/bridge/context/Frame";
    private static final String EXECUTOR = "com/genir/renderer/bridge/context/Executor";
    private static final String VERTEX = "com/genir/renderer/bridge/context/VertexInterceptor";
    private static final String BUFFER_UTIL = "com/genir/renderer/BufferUtil";
    private static final String GL_COMMAND = "com/genir/renderer/bridge/interfaces/GLCommand";
    private static final String GL_COMMAND_DESC = "L" + GL_COMMAND + ";";
    private static final String SINK = "perf/galaxy/render/GenirRawSink";
    private static final String SINK_DESC = "L" + SINK + ";";
    private static final String BATCHER = "perf/galaxy/render/GenirCommandBatcher";
    private static final String COMPAT = "perf/galaxy/compat/CompatRuntime";
    private static final String FRAME_MARK = "ssoptimizer$batch";
    private static final String RAW_ADD = "rawAdd";
    private static final String VERTEX_MARK = "ssoptimizer$genirBatch";
    private static final int CHUNK = 256;
    private static final int CHUNK_MASK = 255;
    private static final int DEFAULT_INITIAL_VERTICES = 4096;
    private static final int MIN_INITIAL_VERTICES = 16;
    private static final int MAX_INITIAL_VERTICES = 65536;

    public GenirBatchTransformer() { }

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (FRAME.equals(className)) return patchSafely(bytes, 0, "frame");
        if (EXECUTOR.equals(className)) return patchSafely(bytes, 1, "executor");
        if (VERTEX.equals(className)) return patchSafely(bytes, 2, "vertex");
        return null;
    }

    private static byte[] patchSafely(final byte[] bytes, final int target, final String label) {
        String version = frVersionLabel();
        try {
            byte[] patched = target == 0 ? patchFrame(bytes) : target == 1 ? patchExecutor(bytes) : patchVertex(bytes);
            if (patched == null) {
                GalaxyAgent.log("genir batch " + label + " patch skipped version=" + version
                        + " reason=" + skipReason(bytes, target));
            } else {
                GalaxyAgent.log("genir batch " + label + " patch ok version=" + version);
            }
            return patched;
        } catch (Throwable failure) {
            GalaxyAgent.log("genir batch " + label + " patch failed version=" + version + ": " + failure);
            return null;
        }
    }

    /** fr.jar version for startup/patch diagnostics; never throws. */
    public static String frVersionLabel() {
        try {
            Class<?> type = Class.forName("com.genir.renderer.Version", false,
                    GenirBatchTransformer.class.getClassLoader());
            Object value = type.getMethod("getVersion").invoke(null);
            return value == null ? "unknown" : String.valueOf(value);
        } catch (Throwable failure) {
            return "unknown(" + failure.getClass().getSimpleName() + ")";
        }
    }

    private static String skipReason(final byte[] bytes, final int target) {
        if (bytes == null) return "NO_BYTES";
        try {
            ClassNode node = read(bytes);
            String expected = target == 0 ? FRAME : target == 1 ? EXECUTOR : VERTEX;
            if (!expected.equals(node.name)) return "UNEXPECTED_CLASS:" + node.name;
            if (target == 0 && hasField(node, FRAME_MARK)) return "ALREADY_PATCHED";
            if (target == 2 && hasField(node, VERTEX_MARK)) return "ALREADY_PATCHED";
            if (target == 1) {
                MethodNode swap = findMethod(node, "swapFrames", "()V");
                if (swap != null && hasCall(swap, BATCHER, "flush", "(Ljava/lang/Object;)V")) return "ALREADY_PATCHED";
            }
            return "SHAPE_MISMATCH";
        } catch (Throwable failure) {
            return "UNREADABLE";
        }
    }

    public static byte[] patchFrame(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = read(bytes);
        if (!FRAME.equals(node.name) || hasField(node, FRAME_MARK)) return null;
        MethodNode addOne = findMethod(node, "add", "(" + GL_COMMAND_DESC + ")V");
        MethodNode addArgs = findMethod(node, "add", "(" + GL_COMMAND_DESC + "FFFF)V");
        MethodNode addFence = findMethod(node, "add", "(" + GL_COMMAND_DESC
                + "Lcom/genir/renderer/bridge/commands/GLSync;)V");
        if (addOne == null || addArgs == null || addFence == null) return null;
        if (!patchFence(addFence)) return null;
        addOne.name = RAW_ADD;
        addArgs.name = RAW_ADD;
        if (!node.interfaces.contains(SINK)) node.interfaces.add(SINK);
        node.fields.add(new FieldNode(Opcodes.ACC_PUBLIC | Opcodes.ACC_TRANSIENT | Opcodes.ACC_SYNTHETIC,
                FRAME_MARK, "Ljava/lang/Object;", null, null));
        boolean compatGuard = CompatRuntime.hasRenderClassDenies();
        node.methods.add(wrapperOne(compatGuard));
        node.methods.add(wrapperArgs(compatGuard));
        node.methods.add(batchGetter());
        node.methods.add(batchSetter());
        return write(node, true);
    }

    private static boolean patchFence(final MethodNode method) {
        int rewritten = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (FRAME.equals(call.owner) && "add".equals(call.name)
                    && ("(" + GL_COMMAND_DESC + ")V").equals(call.desc)) {
                call.name = RAW_ADD;
                rewritten++;
            }
        }
        if (rewritten != 1) return false;
        InsnList flush = new InsnList();
        flush.add(new VarInsnNode(Opcodes.ALOAD, 0));
        flush.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BATCHER, "flush", "(Ljava/lang/Object;)V", false));
        method.instructions.insert(flush);
        return true;
    }

    private static MethodNode wrapperOne(boolean compatGuard) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "add", "(" + GL_COMMAND_DESC + ")V", null, null);
        InsnList code = method.instructions;
        if (compatGuard) addCompatGuard(code, false, method);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BATCHER, "append",
                "(" + SINK_DESC + GL_COMMAND_DESC + ")V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        method.maxStack = 2;
        method.maxLocals = 2;
        return method;
    }

    private static MethodNode wrapperArgs(boolean compatGuard) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "add",
                "(" + GL_COMMAND_DESC + "FFFF)V", null, null);
        InsnList code = method.instructions;
        if (compatGuard) addCompatGuard(code, true, method);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        for (int slot = 2; slot <= 5; slot++) code.add(new VarInsnNode(Opcodes.FLOAD, slot));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BATCHER, "append",
                "(" + SINK_DESC + GL_COMMAND_DESC + "FFFF)V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        method.maxStack = 6;
        method.maxLocals = 6;
        return method;
    }

    /**
     * Render denyBatchClasses gate. The check is generated only when the frozen snapshot has at
     * least one deny rule (default batching keeps its original wrapper bytecode). On a denied
     * command class the pending batch is flushed and the original Frame.rawAdd path is used.
     */
    private static void addCompatGuard(InsnList code, boolean withArgs, MethodNode method) {
        LabelNode normal = new LabelNode();
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Object", "getClass",
                "()Ljava/lang/Class;", false));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "getName",
                "()Ljava/lang/String;", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, COMPAT, "isRenderClassDenied",
                "(Ljava/lang/String;)Z", false));
        code.add(new JumpInsnNode(Opcodes.IFEQ, normal));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BATCHER, "flush", "(Ljava/lang/Object;)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        if (withArgs) {
            for (int slot = 2; slot <= 5; slot++) code.add(new VarInsnNode(Opcodes.FLOAD, slot));
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FRAME, RAW_ADD,
                    "(" + GL_COMMAND_DESC + "FFFF)V", false));
        } else {
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FRAME, RAW_ADD,
                    "(" + GL_COMMAND_DESC + ")V", false));
        }
        code.add(new InsnNode(Opcodes.RETURN));
        code.add(normal);
    }

    private static MethodNode batchGetter() {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "ssoptimizer$getBatch",
                "()Ljava/lang/Object;", null, null);
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new FieldInsnNode(Opcodes.GETFIELD, FRAME, FRAME_MARK, "Ljava/lang/Object;"));
        method.instructions.add(new InsnNode(Opcodes.ARETURN));
        method.maxStack = 1;
        method.maxLocals = 1;
        return method;
    }

    private static MethodNode batchSetter() {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, "ssoptimizer$setBatch",
                "(Ljava/lang/Object;)V", null, null);
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.add(new VarInsnNode(Opcodes.ALOAD, 1));
        method.instructions.add(new FieldInsnNode(Opcodes.PUTFIELD, FRAME, FRAME_MARK, "Ljava/lang/Object;"));
        method.instructions.add(new InsnNode(Opcodes.RETURN));
        method.maxStack = 2;
        method.maxLocals = 2;
        return method;
    }

    public static byte[] patchExecutor(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = read(bytes);
        if (!EXECUTOR.equals(node.name)) return null;
        MethodNode swap = findMethod(node, "swapFrames", "()V");
        if (swap == null || hasCall(swap, BATCHER, "flush", "(Ljava/lang/Object;)V")) return null;
        AbstractInsnNode anchor = findSwapAnchor(swap);
        if (anchor == null) return null;
        InsnList flush = new InsnList();
        flush.add(new VarInsnNode(Opcodes.ALOAD, 0));
        flush.add(new FieldInsnNode(Opcodes.GETFIELD, EXECUTOR, "currentFrame",
                "Lcom/genir/renderer/bridge/context/Frame;"));
        flush.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BATCHER, "flush", "(Ljava/lang/Object;)V", false));
        swap.instructions.insertBefore(anchor, flush);
        return write(node, false);
    }

    private static AbstractInsnNode findSwapAnchor(final MethodNode method) {
        AbstractInsnNode[] insns = realInsns(method);
        for (int i = 0; i + 2 < insns.length; i++) {
            if (insns[i].getOpcode() != Opcodes.ALOAD || ((VarInsnNode) insns[i]).var != 0) continue;
            FieldInsnNode field = asField(insns[i + 1]);
            if (field == null || field.getOpcode() != Opcodes.GETFIELD) continue;
            if (!EXECUTOR.equals(field.owner) || !"currentFrame".equals(field.name)) continue;
            if (insns[i + 2].getOpcode() == Opcodes.ASTORE) return insns[i];
        }
        return null;
    }

    public static int configuredInitialVertices() {
        int value = DEFAULT_INITIAL_VERTICES;
        String raw = System.getProperty("starsector.galaxy.genirBatch.initialVertices");
        if (raw != null) {
            try {
                value = Integer.parseInt(raw.trim());
            } catch (NumberFormatException ignored) {
                value = DEFAULT_INITIAL_VERTICES;
            }
        }
        return clamp(value);
    }

    private static int clamp(final int value) {
        if (value < MIN_INITIAL_VERTICES) return MIN_INITIAL_VERTICES;
        if (value > MAX_INITIAL_VERTICES) return MAX_INITIAL_VERTICES;
        return value;
    }

    public static byte[] patchVertex(final byte[] bytes) {
        return patchVertex(bytes, configuredInitialVertices());
    }

    public static byte[] patchVertex(final byte[] bytes, final int initialVertices) {
        if (bytes == null) return null;
        ClassNode node = read(bytes);
        if (!VERTEX.equals(node.name) || hasField(node, VERTEX_MARK)) return null;
        int capacityFloats = clamp(initialVertices) * 16;
        MethodNode init = findMethod(node, "<init>",
                "(Lcom/genir/renderer/bridge/context/AttribManager;"
                        + "Lcom/genir/renderer/bridge/context/MatrixManager;)V");
        MethodNode vertex = findMethod(node, "glVertex3f", "(FFF)V");
        if (init == null || vertex == null) return null;
        if (!patchInitCapacity(init, capacityFloats)) return null;
        if (!patchVertexResize(vertex)) return null;
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL
                | Opcodes.ACC_SYNTHETIC, VERTEX_MARK, "I", null, Integer.valueOf(1)));
        return write(node, true);
    }

    private static boolean patchInitCapacity(final MethodNode init, final int capacityFloats) {
        int patched = 0;
        AbstractInsnNode[] insns = realInsns(init);
        for (int i = 0; i + 2 < insns.length; i++) {
            FieldInsnNode field = asField(insns[i + 2]);
            if (field == null || field.getOpcode() != Opcodes.PUTFIELD) continue;
            if (!VERTEX.equals(field.owner) || !"vertexScratchpad".equals(field.name)) continue;
            if (insns[i + 1].getOpcode() != Opcodes.NEWARRAY) continue;
            if (replaceIntPush(init, insns[i], capacityFloats)) patched++;
        }
        for (int i = 1; i < insns.length; i++) {
            if (!(insns[i] instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insns[i];
            if (!BUFFER_UTIL.equals(call.owner) || !"createFloatBuffer".equals(call.name)) continue;
            if (!"(I)Ljava/nio/FloatBuffer;".equals(call.desc)) continue;
            if (replaceIntPush(init, insns[i - 1], capacityFloats)) patched++;
        }
        return patched == 2;
    }

    private static boolean replaceIntPush(final MethodNode method, final AbstractInsnNode node, final int value) {
        if (!(node instanceof IntInsnNode)) return false;
        IntInsnNode push = (IntInsnNode) node;
        if (push.getOpcode() != Opcodes.BIPUSH && push.getOpcode() != Opcodes.SIPUSH) return false;
        if (push.operand != 16) return false;
        method.instructions.set(push, new LdcInsnNode(Integer.valueOf(value)));
        return true;
    }

    private static boolean patchVertexResize(final MethodNode method) {
        AbstractInsnNode[] insns = realInsns(method);
        int callIndex = -1;
        for (int i = 0; i < insns.length; i++) {
            if (!(insns[i] instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insns[i];
            if (VERTEX.equals(call.owner) && "resizeVertexScratchpad".equals(call.name)
                    && "(I)V".equals(call.desc)) {
                callIndex = i;
                break;
            }
        }
        if (callIndex < 5) return false;
        int first = callIndex - 5;
        if (!matchesResizeSequence(insns, first, callIndex)) return false;
        method.instructions.insertBefore(insns[first], chunkedResize());
        for (int i = first; i <= callIndex; i++) method.instructions.remove(insns[i]);
        return true;
    }

    private static boolean matchesResizeSequence(final AbstractInsnNode[] insns, final int first, final int call) {
        if (insns[first].getOpcode() != Opcodes.ALOAD || ((VarInsnNode) insns[first]).var != 0) return false;
        if (insns[first + 1].getOpcode() != Opcodes.ALOAD || ((VarInsnNode) insns[first + 1]).var != 0) return false;
        FieldInsnNode field = asField(insns[first + 2]);
        if (field == null || field.getOpcode() != Opcodes.GETFIELD) return false;
        if (!VERTEX.equals(field.owner) || !"cachedVertices".equals(field.name)) return false;
        if (insns[first + 3].getOpcode() != Opcodes.ICONST_1) return false;
        if (insns[first + 4].getOpcode() != Opcodes.IADD) return false;
        return insns[call] instanceof MethodInsnNode;
    }

    private static InsnList chunkedResize() {
        LabelNode skip = new LabelNode();
        LabelNode done = new LabelNode();
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, VERTEX, "cachedVertices", "I"));
        code.add(new IntInsnNode(Opcodes.SIPUSH, CHUNK_MASK));
        code.add(new InsnNode(Opcodes.IAND));
        code.add(new JumpInsnNode(Opcodes.IFNE, skip));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, VERTEX, "cachedVertices", "I"));
        code.add(new IntInsnNode(Opcodes.SIPUSH, CHUNK));
        code.add(new InsnNode(Opcodes.IADD));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, VERTEX, "resizeVertexScratchpad", "(I)V", false));
        code.add(new JumpInsnNode(Opcodes.GOTO, done));
        code.add(skip);
        code.add(new InsnNode(Opcodes.POP));
        code.add(done);
        return code;
    }

    private static ClassNode read(final byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode findMethod(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) return method;
        }
        return null;
    }

    private static boolean hasField(final ClassNode node, final String name) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name)) return true;
        }
        return false;
    }

    private static boolean hasCall(final MethodNode method, final String owner, final String name, final String desc) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc)) return true;
        }
        return false;
    }

    private static AbstractInsnNode[] realInsns(final MethodNode method) {
        List<AbstractInsnNode> list = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() >= 0) list.add(insn);
        }
        return list.toArray(new AbstractInsnNode[0]);
    }

    private static FieldInsnNode asField(final AbstractInsnNode insn) {
        return insn instanceof FieldInsnNode ? (FieldInsnNode) insn : null;
    }

    private static byte[] write(final ClassNode node, final boolean computeFrames) {
        ClassWriter writer = computeFrames ? new FrameWriter() : new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static final class FrameWriter extends ClassWriter {
        FrameWriter() { super(ClassWriter.COMPUTE_FRAMES); }

        @Override
        protected String getCommonSuperClass(final String type1, final String type2) {
            return "java/lang/Object";
        }
    }
}
