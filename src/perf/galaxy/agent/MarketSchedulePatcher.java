package perf.galaxy.agent;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Routes Economy.advance's market loop through the optional MarketBatch scheduler. */
public final class MarketSchedulePatcher {
    private static final String ECONOMY = "com/fs/starfarer/campaign/econ/Economy";
    private static final String MARKET_API = "com/fs/starfarer/api/campaign/econ/MarketAPI";
    private static final String MARKET_BATCH = "perf/galaxy/schedule/MarketBatch";
    private static final String ADVANCE_DESC = "(F)V";

    private MarketSchedulePatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findMethod(node, "advance", ADVANCE_DESC);
        if (method == null) {
            return null;
        }
        List<AbstractInsnNode> real = realInstructions(method);
        MethodInsnNode getMarkets = null;
        VarInsnNode advanceAmount = null;
        for (int i = 0; i < real.size(); i++) {
            AbstractInsnNode insn = real.get(i);
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && ECONOMY.equals(call.owner)
                        && "getMarketsCopy".equals(call.name) && "()Ljava/util/List;".equals(call.desc)) {
                    getMarkets = call;
                }
            }
            if (insn instanceof VarInsnNode && insn.getOpcode() == Opcodes.FLOAD
                    && ((VarInsnNode) insn).var == 1 && i + 1 < real.size()) {
                AbstractInsnNode next = real.get(i + 1);
                if (next instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) next;
                    if (call.getOpcode() == Opcodes.INVOKEINTERFACE && MARKET_API.equals(call.owner)
                            && "advance".equals(call.name) && "(F)V".equals(call.desc)) {
                        if (advanceAmount != null) {
                            return null;
                        }
                        advanceAmount = (VarInsnNode) insn;
                    }
                }
            }
        }
        if (getMarkets == null || advanceAmount == null) {
            return null;
        }
        getMarkets.name = "getMarkets";
        InsnList wrap = new InsnList();
        wrap.add(new VarInsnNode(Opcodes.FLOAD, 1));
        wrap.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MARKET_BATCH, "beginFrame",
                "(Ljava/util/List;F)Ljava/util/List;", false));
        method.instructions.insert(getMarkets, wrap);
        method.instructions.insertBefore(advanceAmount, new MethodInsnNode(Opcodes.INVOKESTATIC,
                MARKET_BATCH, "amountForFrame", "()F", false));
        method.instructions.remove(advanceAmount);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static List<AbstractInsnNode> realInstructions(MethodNode method) {
        List<AbstractInsnNode> real = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() >= 0) {
                real.add(insn);
            }
        }
        return real;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
