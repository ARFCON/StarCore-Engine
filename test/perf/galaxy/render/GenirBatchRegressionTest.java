package perf.galaxy.render;

import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.GenirBatchTransformer;
import perf.galaxy.test.TestRunner;

public final class GenirBatchRegressionTest {
    private GenirBatchRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("genir batch: frame patch idempotent and implements sink", GenirBatchRegressionTest::framePatch);
        runner.run("genir batch: command add/reset contract", GenirBatchRegressionTest::commandContract);
        runner.run("genir batch: executor patch idempotent", GenirBatchRegressionTest::executorPatch);
        runner.run("genir batch: vertex patch idempotent", GenirBatchRegressionTest::vertexPatch);
    }

    private static void framePatch() {
        try {
        framePatchUnsafe();
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void framePatchUnsafe() throws Exception {
        byte[] original = gameClass("com.genir.renderer.bridge.context.Frame");
        if (original == null) throw new AssertionError("missing Frame class");
        byte[] once = GenirBatchTransformer.patchFrame(original);
        if (once == null) throw new AssertionError("patchFrame returned null");
        byte[] twice = GenirBatchTransformer.patchFrame(once);
        if (twice != null) throw new AssertionError("patch not idempotent: second call should be no-op");
        ClassNode node = new ClassNode();
        new ClassReader(once).accept(node, 0);
        if (!node.interfaces.contains("perf/galaxy/render/GenirRawSink")) throw new AssertionError("Frame not GenirRawSink");
        MethodNode addOne = method(node, "add", "(Lcom/genir/renderer/bridge/interfaces/GLCommand;)V");
        MethodNode rawOne = method(node, "rawAdd", "(Lcom/genir/renderer/bridge/interfaces/GLCommand;)V");
        if (addOne == null || !hasCall(addOne, "perf/galaxy/render/GenirCommandBatcher", "append")) throw new AssertionError("add wrapper missing append");
        if (rawOne == null) throw new AssertionError("rawAdd missing");
    }

    private static void executorPatch() {
        try {
            byte[] original = gameClass("com.genir.renderer.bridge.context.Executor");
            if (original == null) throw new AssertionError("missing Executor class");
            byte[] once = GenirBatchTransformer.patchExecutor(original);
            if (once == null) throw new AssertionError("patchExecutor returned null");
            ClassNode node = new ClassNode(); new ClassReader(once).accept(node, 0);
            MethodNode swap = method(node, "swapFrames", "()V");
            if (swap == null || !hasCall(swap, "perf/galaxy/render/GenirCommandBatcher", "flush")) throw new AssertionError("flush injection missing");
            byte[] twice = GenirBatchTransformer.patchExecutor(once);
            if (twice != null) throw new AssertionError("executor patch not idempotent");
        } catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static void vertexPatch() {
        try {
            byte[] original = gameClass("com.genir.renderer.bridge.context.VertexInterceptor");
            if (original == null) throw new AssertionError("missing VertexInterceptor class");
            byte[] once = GenirBatchTransformer.patchVertex(original, 256);
            if (once == null) throw new AssertionError("patchVertex returned null");
            byte[] twice = GenirBatchTransformer.patchVertex(once, 256);
            if (twice != null) throw new AssertionError("vertex patch not idempotent");
        } catch (Exception failure) { throw new RuntimeException(failure); }
    }

    private static void commandContract() {
        GenirBatchCommand command = new GenirBatchCommand();
        if (!command.isEmpty()) throw new AssertionError("new command not empty");
        command.add(GenirBatchCommand.BEGIN, 0x0004, 0, 0, 0);
        command.add(GenirBatchCommand.VERTEX, 1, 2, 3, 0);
        command.add(GenirBatchCommand.END, 0, 0, 0, 0);
        if (command.isEmpty()) throw new AssertionError("added command is empty");
        command.resetForPool();
        if (!command.isEmpty()) throw new AssertionError("reset did not clear");
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode m : node.methods) if (name.equals(m.name) && desc.equals(m.desc)) return m;
        return null;
    }

    private static boolean hasCall(final MethodNode method, final String owner, final String name) {
        for (org.objectweb.asm.tree.AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (owner.equals(call.owner) && name.equals(call.name)) return true;
            }
        }
        return false;
    }

    private static byte[] gameClass(final String name) throws Exception {
        InputStream in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class");
        if (in == null) return null;
        try (InputStream stream = in) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }
}
