/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.render.EngineFlameBatchPatch;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;

final class CombatRenderPass {
    static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
    static final String B = "io/combatturbo/agent/render/RenderBatch";
    static final String P = "io/combatturbo/agent/render/ParticleHooks";
    static final String GROUP = "com/fs/graphics/particle/DynamicParticleGroup";
    static final String EXP = "com/fs/starfarer/renderers/damage/ExplosionParticleSystem";
    static final String DEBRIS = "com/fs/starfarer/renderers/damage/DebrisParticleSystem";

    CombatRenderPass() {
    }

    static MethodNode render(ClassNode classNode) {
        for (MethodNode methodNode : classNode.methods) {
            if (!methodNode.name.equals("render") || !methodNode.desc.equals("(Z)V")) continue;
            return methodNode;
        }
        return null;
    }

    static boolean vanilla(ClassNode classNode) {
        try {
            return "c75abc50104624ddef2c7e584fed650c4a0f56c823d50b8600695c7aa4ef9498".equals(EngineFlameBatchPatch.proof(CombatRenderPass.render(classNode)));
        }
        catch (Exception exception) {
            return false;
        }
    }

    static boolean wrapped(ClassNode classNode) {
        MethodNode methodNode = CombatRenderPass.render(classNode);
        if (methodNode == null) {
            return false;
        }
        int n = 0;
        int n2 = 0;
        int n3 = 0;
        int n4 = 0;
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
            MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
            if (methodInsnNode.owner.equals(B) && methodInsnNode.name.equals("enterPass")) {
                ++n;
            }
            if (methodInsnNode.owner.equals(B) && methodInsnNode.name.equals("exitPass")) {
                ++n2;
            }
            if (methodInsnNode.owner.equals(P) && methodInsnNode.name.equals("authorize")) {
                ++n3;
            }
            if (!methodInsnNode.owner.equals(B) || !methodInsnNode.name.equals("beforeCarrier")) continue;
            ++n4;
        }
        return n == 1 && n2 == 2 && n3 == 13 && n4 == 15;
    }

    static MethodInsnNode call(String string, String string2, String string3) {
        return new MethodInsnNode(184, string, string2, string3, false);
    }

    static void instrument(ClassNode classNode) {
        MethodNode methodNode = CombatRenderPass.render(classNode);
        AbstractInsnNode[] abstractInsnNodeArray = methodNode.instructions.toArray();
        int n = methodNode.maxLocals;
        methodNode.maxLocals += 3;
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        LabelNode labelNode4 = new LabelNode();
        InsnList insnList = new InsnList();
        insnList.add(CombatRenderPass.call(B, "enterPass", "()V"));
        insnList.add(labelNode);
        methodNode.instructions.insert(insnList);
        for (AbstractInsnNode abstractInsnNode : abstractInsnNodeArray) {
            if (abstractInsnNode.getOpcode() == 177) {
                methodNode.instructions.set(abstractInsnNode, new JumpInsnNode(167, labelNode3));
                continue;
            }
            if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
            MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
            if ((methodInsnNode.owner.equals(GROUP) || methodInsnNode.owner.equals(EXP) || methodInsnNode.owner.equals(DEBRIS)) && methodInsnNode.name.equals("render") && methodInsnNode.desc.equals("(FF)V")) {
                InsnList insnList2 = new InsnList();
                insnList2.add(new VarInsnNode(56, n + 1));
                insnList2.add(new VarInsnNode(56, n));
                insnList2.add(new InsnNode(89));
                insnList2.add(new LdcInsnNode(Type.getObjectType(methodInsnNode.owner)));
                insnList2.add(CombatRenderPass.call(B, "beforeCarrier", "(Ljava/lang/Object;Ljava/lang/Class;)Z"));
                insnList2.add(new VarInsnNode(54, n + 2));
                if (methodInsnNode.owner.equals(GROUP)) {
                    insnList2.add(new InsnNode(89));
                    insnList2.add(CombatRenderPass.call(P, "authorize", "(Ljava/lang/Object;)V"));
                }
                insnList2.add(new VarInsnNode(23, n));
                insnList2.add(new VarInsnNode(23, n + 1));
                methodNode.instructions.insertBefore(abstractInsnNode, insnList2);
                InsnList insnList3 = new InsnList();
                if (methodInsnNode.owner.equals(GROUP)) {
                    insnList3.add(CombatRenderPass.call(P, "revoke", "()V"));
                }
                insnList3.add(new VarInsnNode(21, n + 2));
                insnList3.add(CombatRenderPass.call(B, "afterCarrier", "(Z)V"));
                methodNode.instructions.insert(abstractInsnNode, insnList3);
                continue;
            }
            boolean bl = methodInsnNode.owner.equals("com/fs/graphics/LayeredRenderer");
            methodNode.instructions.insertBefore(abstractInsnNode, CombatRenderPass.call(B, bl ? "beforeLayer" : "barrierBeforeOpaque", "()V"));
            methodNode.instructions.insert(abstractInsnNode, CombatRenderPass.call(B, bl ? "afterLayer" : "barrierAfterOpaque", "()V"));
        }
        methodNode.instructions.add(labelNode2);
        methodNode.instructions.add(labelNode3);
        methodNode.instructions.add(CombatRenderPass.call(B, "exitPass", "()V"));
        methodNode.instructions.add(new InsnNode(177));
        methodNode.instructions.add(labelNode4);
        methodNode.instructions.add(CombatRenderPass.call(P, "revoke", "()V"));
        methodNode.instructions.add(CombatRenderPass.call(B, "exitPass", "()V"));
        methodNode.instructions.add(new InsnNode(191));
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(labelNode, labelNode2, labelNode4, null));
    }
}

