/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.RandomAccessLoop;
import io.combatturbo.agent.ShapePatch;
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
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.List;

public final class AiIncomingThreatNoCopyPatch
extends ShapePatch {
    static final String OWNER = "com/fs/starfarer/combat/ai/ooOO";
    static final String OWNER10 = "com/fs/starfarer/combat/ai/Object";
    static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
    static final String GROUP = "com/fs/starfarer/combat/systems/WeaponGroup";
    static final String LIST = "java/util/List";
    static final String ARRAY = "java/util/ArrayList";
    static final String LIST_GET = "()Ljava/util/List;";
    static final String COLL_CTOR = "(Ljava/util/Collection;)V";

    public AiIncomingThreatNoCopyPatch() {
        super(OWNER, OWNER10, "ai-incoming-threat-nocopy", "Defer incoming threat group snapshots and optimize group/weapon traversal");
    }

    @Override
    void check(ClassNode classNode, boolean bl) {
        this.visit(classNode, bl, false);
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        this.visit(classNode, false, true);
    }

    static MethodNode target(ClassNode classNode) {
        List<MethodNode> list = classNode.methods.stream().filter(methodNode -> {
            Type[] typeArray = Type.getArgumentTypes(methodNode.desc);
            return (methodNode.access & 8) == 0 && Type.getReturnType(methodNode.desc).equals(Type.VOID_TYPE) && typeArray.length == 4 && typeArray[0].equals(Type.FLOAT_TYPE) && typeArray[1].equals(Type.FLOAT_TYPE) && typeArray[2].equals(Type.FLOAT_TYPE) && typeArray[3].getSort() == 10 && typeArray[3].getInternalName().startsWith(classNode.name + "$") && AiIncomingThreatNoCopyPatch.count(CollisionGridPatch.ops(methodNode), abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, SHIP, "getGroups", LIST_GET)) == 1L;
        }).toList();
        CollisionGridPatch.need(list.size() == 1, "unique incoming threat method descriptor and getGroups anchor");
        return list.get(0);
    }

    private static String objectGetterOwner(AbstractInsnNode abstractInsnNode, String string, String string2) {
        MethodInsnNode methodInsnNode;
        CollisionGridPatch.need(abstractInsnNode instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode.owner.equals(string) && methodInsnNode.name.equals(string2) && Type.getArgumentTypes(methodInsnNode.desc).length == 0 && Type.getReturnType(methodInsnNode.desc).getSort() == 10, "object getter " + string2);
        return Type.getReturnType(((MethodInsnNode)abstractInsnNode).desc).getInternalName();
    }

    private void visit(ClassNode classNode, boolean bl, boolean bl2) {
        int n;
        MethodNode methodNode = AiIncomingThreatNoCopyPatch.target(classNode);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        CollisionGridPatch.need(methodNode.tryCatchBlocks.isEmpty(), "incoming threat handlers");
        int n2 = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, SHIP, "getGroups", LIST_GET), "getGroups");
        int n3 = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, GROUP, "getWeapons", LIST_GET), "group weapons");
        int n4 = CollisionGridPatch.one(list, abstractInsnNode -> {
            MethodInsnNode methodInsnNode;
            return abstractInsnNode instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode.name.equals("getThreatAmount") && methodInsnNode.desc.equals("()F");
        }, "getThreatAmount");
        if (bl) {
            CollisionGridPatch.need(AiIncomingThreatNoCopyPatch.count(list, abstractInsnNode -> CollisionGridPatch.type(abstractInsnNode, 193, "java/util/RandomAccess")) == 2L && AiIncomingThreatNoCopyPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, LIST, "get", "(I)Ljava/lang/Object;")) == 2L && AiIncomingThreatNoCopyPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 183, ARRAY, "<init>", COLL_CTOR)) == 2L, "snapshot and indexed arms");
            return;
        }
        int n5 = n2 - 6;
        int n6 = AiIncomingThreatNoCopyPatch.slot(list.get(n2 - 1), 25);
        int n7 = AiIncomingThreatNoCopyPatch.slot(list.get(n5 + 3), 58);
        CollisionGridPatch.need(CollisionGridPatch.type(list.get(n5), 187, ARRAY) && list.get(n5 + 1).getOpcode() == 89 && CollisionGridPatch.call(list.get(n5 + 2), 183, ARRAY, "<init>", "()V") && AiIncomingThreatNoCopyPatch.v(list.get(n5 + 4), 25, n7) && CollisionGridPatch.call(list.get(n2 + 1), 185, LIST, "addAll", "(Ljava/util/Collection;)Z") && list.get(n2 + 2).getOpcode() == 87, "original group snapshot");
        String string = AiIncomingThreatNoCopyPatch.objectGetterOwner(list.get(n2 + 4), SHIP, "getSystem");
        String string2 = AiIncomingThreatNoCopyPatch.objectGetterOwner(list.get(n2 + 10), string, "getSpec");
        CollisionGridPatch.need(n4 == n2 + 11 && CollisionGridPatch.call(list.get(n4), 182, string2, "getThreatAmount", "()F") && AiIncomingThreatNoCopyPatch.v(list.get(n2 + 3), 25, n6) && CollisionGridPatch.call(list.get(n2 + 4), 182, SHIP, "getSystem", "()L" + string + ";") && AiIncomingThreatNoCopyPatch.v(list.get(n2 + 6), 25, n6) && CollisionGridPatch.call(list.get(n2 + 7), 182, SHIP, "getSystem", "()L" + string + ";") && AiIncomingThreatNoCopyPatch.v(list.get(n2 + 9), 25, AiIncomingThreatNoCopyPatch.slot(list.get(n2 + 8), 58)) && CollisionGridPatch.call(list.get(n2 + 10), 182, string, "getSpec", "()L" + string2 + ";") && list.get(n4 + 1).getOpcode() == 11 && list.get(n4 + 2).getOpcode() == 149 && list.get(n2 + 5) instanceof JumpInsnNode, "system filter");
        int n8 = list.indexOf(AiIncomingThreatNoCopyPatch.real(((JumpInsnNode)list.get((int)(n2 + 5))).label));
        CollisionGridPatch.need(n8 > n4 + 3 && n3 > n8 && AiIncomingThreatNoCopyPatch.v(list.get(n8), 25, n7) && AiIncomingThreatNoCopyPatch.jumps(list.get(n2 + 5), 198, list.get(n8)) && AiIncomingThreatNoCopyPatch.jumps(list.get(n4 + 3), 158, list.get(n8)), "system skip join");
        int n9 = -1;
        for (n = n4 + 4; n < n8; ++n) {
            if (!AiIncomingThreatNoCopyPatch.jumps(list.get(n), 153, list.get(n8))) continue;
            CollisionGridPatch.need(n9 < 0, "unique system activation");
            n9 = n + 1;
        }
        CollisionGridPatch.need(n9 > n4 + 4 && list.get(n9 + 1) instanceof TypeInsnNode && list.get(n9 + 1).getOpcode() == 193 && AiIncomingThreatNoCopyPatch.v(list.get(n9), 25, AiIncomingThreatNoCopyPatch.slot(list.get(n2 + 8), 58)) && list.get(n9 + 2) instanceof JumpInsnNode && list.get(n9 + 2).getOpcode() == 153 && AiIncomingThreatNoCopyPatch.v(list.get(n9 + 3), 25, AiIncomingThreatNoCopyPatch.slot(list.get(n2 + 8), 58)) && CollisionGridPatch.type(list.get(n9 + 4), 192, ((TypeInsnNode)list.get((int)(n9 + 1))).desc), "system active arm");
        n = 0;
        for (int i = n2 + 3; i < n8; ++i) {
            AbstractInsnNode abstractInsnNode2 = list.get(i);
            if (!(abstractInsnNode2 instanceof VarInsnNode)) continue;
            VarInsnNode varInsnNode = (VarInsnNode)abstractInsnNode2;
            if (varInsnNode.var != n7) continue;
            CollisionGridPatch.need(i > n9 && varInsnNode.getOpcode() == 25 && list.get(i + 1).getOpcode() == 25 && CollisionGridPatch.call(list.get(i + 2), 185, LIST, "add", "(Ljava/lang/Object;)Z") && list.get(i + 3).getOpcode() == 87, "only synthetic groups appended");
            ++n;
        }
        CollisionGridPatch.need(n == 2, "two synthetic append arms");
        RandomAccessLoop randomAccessLoop = RandomAccessLoop.inspect(methodNode, list.get(n8 + 1), GROUP);
        int n10 = n9;
        int n11 = CollisionGridPatch.one(list, abstractInsnNode -> {
            MethodInsnNode methodInsnNode;
            Object e;
            MethodInsnNode methodInsnNode2;
            return abstractInsnNode instanceof MethodInsnNode && (methodInsnNode2 = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode2.owner.equals(GROUP) && methodInsnNode2.name.equals("addWeapon") && Type.getArgumentTypes(methodInsnNode2.desc).length == 1 && Type.getArgumentTypes(methodInsnNode2.desc)[0].getSort() == 10 && Type.getReturnType(methodInsnNode2.desc).equals(Type.VOID_TYPE) && list.indexOf(methodInsnNode2) > n10 && list.indexOf(methodInsnNode2) < n8 && (e = list.get(list.indexOf(methodInsnNode2) - 1)) instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)e).getOpcode() == 183 && methodInsnNode.name.equals("<init>");
        }, "synthetic weapon type");
        RandomAccessLoop randomAccessLoop2 = RandomAccessLoop.inspect(methodNode, list.get(n3 + 1), Type.getArgumentTypes(((MethodInsnNode)list.get((int)n11)).desc)[0].getInternalName());
        if (bl2) {
            int n12 = methodNode.maxLocals++;
            int n13 = methodNode.maxLocals++;
            LabelNode labelNode = new LabelNode();
            LabelNode labelNode2 = new LabelNode();
            LabelNode labelNode3 = new LabelNode();
            InsnList insnList = methodNode.instructions;
            insnList.insertBefore(list.get(n5), AiIncomingThreatNoCopyPatch.seq(AiIncomingThreatNoCopyPatch.ld(n6), AiIncomingThreatNoCopyPatch.copyCall((MethodInsnNode)list.get(n2)), new VarInsnNode(58, n12), AiIncomingThreatNoCopyPatch.ld(n12), new JumpInsnNode(198, labelNode), AiIncomingThreatNoCopyPatch.ld(n12), new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false), new LdcInsnNode(Type.getObjectType(ARRAY)), new JumpInsnNode(166, labelNode), new InsnNode(4), new VarInsnNode(54, n13), AiIncomingThreatNoCopyPatch.ld(n12), new JumpInsnNode(167, labelNode2), labelNode, new InsnNode(3), new VarInsnNode(54, n13), new TypeInsnNode(187, ARRAY), new InsnNode(89), AiIncomingThreatNoCopyPatch.ld(n12), new MethodInsnNode(183, ARRAY, "<init>", COLL_CTOR, false), labelNode2, new VarInsnNode(58, n7)));
            for (int i = n5; i <= n2 + 2; ++i) {
                insnList.remove(list.get(i));
            }
            insnList.insertBefore(list.get(n9), AiIncomingThreatNoCopyPatch.seq(new VarInsnNode(21, n13), new JumpInsnNode(153, labelNode3), new TypeInsnNode(187, ARRAY), new InsnNode(89), AiIncomingThreatNoCopyPatch.ld(n7), new MethodInsnNode(183, ARRAY, "<init>", COLL_CTOR, false), new VarInsnNode(58, n7), labelNode3));
            randomAccessLoop.apply();
            randomAccessLoop2.apply();
        }
    }

    private static MethodInsnNode copyCall(MethodInsnNode methodInsnNode) {
        return new MethodInsnNode(methodInsnNode.getOpcode(), methodInsnNode.owner, methodInsnNode.name, methodInsnNode.desc, methodInsnNode.itf);
    }
}

