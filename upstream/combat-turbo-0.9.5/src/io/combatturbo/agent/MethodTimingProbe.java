/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.SystemBridgePatch;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;

public abstract class MethodTimingProbe
implements SystemBridgePatch {
    protected static final String BRIDGE = "io/combatturbo/agent/TurboRuntime";

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        MethodNode methodNode2 = classNode.methods.stream().filter(methodNode -> methodNode.name.equals(matchPlan.method()) && methodNode.desc.equals(matchPlan.desc())).findFirst().orElseThrow();
        if (methodNode2.name.startsWith("<") || (methodNode2.access & 0x500) != 0) {
            throw new IllegalArgumentException("ordinary concrete methods only");
        }
        int n = methodNode2.maxLocals;
        methodNode2.maxLocals += 2;
        for (AbstractInsnNode abstractInsnNode : methodNode2.instructions.toArray()) {
            if (abstractInsnNode.getOpcode() < 172 || abstractInsnNode.getOpcode() > 177) continue;
            InsnList insnList = new InsnList();
            insnList.add(new VarInsnNode(22, n));
            insnList.add(new MethodInsnNode(184, BRIDGE, "sample", "(J)V", false));
            methodNode2.instructions.insertBefore(abstractInsnNode, insnList);
        }
        InsnList insnList = new InsnList();
        insnList.add(new MethodInsnNode(184, "java/lang/System", "nanoTime", "()J", false));
        insnList.add(new VarInsnNode(55, n));
        methodNode2.instructions.insert(insnList);
    }
}

