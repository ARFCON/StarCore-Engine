/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CommittedLoaders;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.List;
import java.util.TreeSet;

public final class FighterAiReturningRaceGuardPatch
extends ShapePatch {
    private static final CommittedLoaders APPLIED_LOADERS = new CommittedLoaders();
    static final String ID = "fighter-ai-returning-race-guard";
    static final String OWNER = "com/fs/starfarer/combat/ai/FighterAI";
    static final String M = "com/fs/starfarer/combat/ai/M";
    static final String D = "com/fs/starfarer/combat/ai/D";
    static final String F = "com/fs/starfarer/combat/ai/F";
    static final String SYSTEM = "com/fs/starfarer/combat/ai/system/M";
    static final String FLA = "com/fs/starfarer/combat/ai/movement/A";
    static final String FLO = "com/fs/starfarer/combat/ai/movement/oOOO";
    static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
    static final String SPEC = "com/fs/starfarer/loading/specs/FighterWingSpec";
    static final String VEC = "Lorg/lwjgl/util/vector/Vector2f;";
    static final String WING = "wing";
    static final String WING_DESC = "Lcom/fs/starfarer/combat/ai/M;";
    static final String THREAT = "threatEvalAI";
    static final String FLOCKING = "flockingAI";
    static final String SYSTEM_AI = "systemAI";
    static final String TARGET = "target";
    static final String GETTER = "getLeaderFlockingAI";
    static final String SET_TER = "setLeaderThreatEval";
    static final String SET_FLO = "setLeaderFlockingAI";
    static final String ADVANCE = "(F)V";
    static final String THREAT_DESC = "(Lcom/fs/starfarer/combat/ai/D;)V";
    static final String VEC_GET = "()Lorg/lwjgl/util/vector/Vector2f;";
    static final String SYSTEM_CALL = "(FLorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;Lcom/fs/starfarer/combat/entities/Ship;)V";
    static final String SPEC_GET = "()Lcom/fs/starfarer/loading/specs/FighterWingSpec;";
    static final String IS_BOMBER = "()Z";
    static final String D_MANEUVER = "(F)Lcom/fs/starfarer/combat/ai/D$o;";

    public static boolean isApplied(ClassLoader classLoader) {
        return APPLIED_LOADERS.contains(classLoader);
    }

    public static boolean isApplied() {
        return APPLIED_LOADERS.any();
    }

    @Override
    public void onCommit(ClassLoader classLoader, String string) {
        APPLIED_LOADERS.add(classLoader, string);
    }

    @Override
    public void onReject(ClassLoader classLoader, String string) {
        APPLIED_LOADERS.remove(classLoader, string);
    }

    public FighterAiReturningRaceGuardPatch() {
        super(OWNER, OWNER, ID, "Skip leader setters for non-leader returning fighters and guard the RC8 leader flocking read");
    }

    static String getterDesc(List<AbstractInsnNode> list) {
        TreeSet<String> treeSet = new TreeSet<String>();
        for (AbstractInsnNode object2 : list) {
            MethodInsnNode methodInsnNode;
            if (!(object2 instanceof MethodInsnNode) || (methodInsnNode = (MethodInsnNode)object2).getOpcode() != 182 || !M.equals(methodInsnNode.owner) || !GETTER.equals(methodInsnNode.name) || Type.getArgumentTypes(methodInsnNode.desc).length != 0) continue;
            treeSet.add(methodInsnNode.desc);
        }
        CollisionGridPatch.need(treeSet.size() == 1, "unique getLeaderFlockingAI signature");
        String string = (String)treeSet.first();
        String string2 = Type.getReturnType(string).getInternalName();
        CollisionGridPatch.need(FLA.equals(string2) || FLO.equals(string2), "known flocking type " + string2);
        return string;
    }

    static int outerBranch(List<AbstractInsnNode> list) {
        int n = -1;
        int n2 = 0;
        while (n2 + 3 < list.size()) {
            JumpInsnNode jumpInsnNode;
            JumpInsnNode jumpInsnNode2;
            AbstractInsnNode abstractInsnNode;
            if (FighterAiReturningRaceGuardPatch.v(list.get(n2), 21, 2) && (abstractInsnNode = list.get(n2 + 1)) instanceof JumpInsnNode && (jumpInsnNode2 = (JumpInsnNode)abstractInsnNode).getOpcode() == 154 && FighterAiReturningRaceGuardPatch.v(list.get(n2 + 2), 21, 3) && (abstractInsnNode = list.get(n2 + 3)) instanceof JumpInsnNode && (jumpInsnNode = (JumpInsnNode)abstractInsnNode).getOpcode() == 153) {
                CollisionGridPatch.need(n < 0, "multiple leader-setter entry branches");
                n = n2;
            }
            ++n2;
        }
        CollisionGridPatch.need(n >= 0, "leader-setter entry branch");
        return n;
    }

    static long guardCount(List<AbstractInsnNode> list, String string) {
        long l = 0L;
        int n = 0;
        while (n + 3 < list.size()) {
            if (FighterAiReturningRaceGuardPatch.v(list.get(n), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n + 1), 180, OWNER, WING, WING_DESC) && CollisionGridPatch.call(list.get(n + 2), 182, M, GETTER, string) && list.get(n + 3).getOpcode() == 198) {
                ++l;
            }
            ++n;
        }
        return l;
    }

    static boolean vectorCall(AbstractInsnNode abstractInsnNode, String string) {
        MethodInsnNode methodInsnNode;
        return abstractInsnNode instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode.owner.equals(string) && methodInsnNode.desc.equals(VEC_GET);
    }

    static int systemCall(List<AbstractInsnNode> list) {
        return CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, SYSTEM, null, SYSTEM_CALL), "systemAI call");
    }

    static boolean maneuverCall(AbstractInsnNode abstractInsnNode) {
        MethodInsnNode methodInsnNode;
        return abstractInsnNode instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode.owner.equals(D) && methodInsnNode.desc.equals(D_MANEUVER);
    }

    static int checkBomber(List<AbstractInsnNode> list, int n) {
        JumpInsnNode jumpInsnNode;
        AbstractInsnNode abstractInsnNode;
        CollisionGridPatch.need(list.get(n).getOpcode() == 1 && FighterAiReturningRaceGuardPatch.v(list.get(n + 1), 58, 4), "PC324 maneuver null");
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n + 2), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n + 3), 180, OWNER, WING, WING_DESC) && CollisionGridPatch.call(list.get(n + 4), 182, M, "getSpec", SPEC_GET) && CollisionGridPatch.call(list.get(n + 5), 182, SPEC, "isBomber", IS_BOMBER) && FighterAiReturningRaceGuardPatch.jumps(list.get(n + 6), 153, list.get(n + 9)) && FighterAiReturningRaceGuardPatch.v(list.get(n + 7), 21, 3) && FighterAiReturningRaceGuardPatch.jumps(list.get(n + 8), 153, list.get(n + 15)), "BOMBER test");
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n + 9), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n + 10), 180, OWNER, THREAT, "Lcom/fs/starfarer/combat/ai/D;") && FighterAiReturningRaceGuardPatch.v(list.get(n + 11), 23, 1) && FighterAiReturningRaceGuardPatch.maneuverCall(list.get(n + 12)) && FighterAiReturningRaceGuardPatch.v(list.get(n + 13), 58, 4) && FighterAiReturningRaceGuardPatch.jumps(list.get(n + 14), 167, list.get(n + 20)), "returning BOMBER maneuver");
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n + 15), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n + 16), 180, OWNER, THREAT, "Lcom/fs/starfarer/combat/ai/D;") && FighterAiReturningRaceGuardPatch.v(list.get(n + 17), 23, 1) && FighterAiReturningRaceGuardPatch.maneuverCall(list.get(n + 18)) && ((MethodInsnNode)list.get((int)(n + 18))).name.equals(((MethodInsnNode)list.get((int)(n + 12))).name) && list.get(n + 19).getOpcode() == 87 && FighterAiReturningRaceGuardPatch.v(list.get(n + 20), 25, 4) && (abstractInsnNode = list.get(n + 21)) instanceof JumpInsnNode && (jumpInsnNode = (JumpInsnNode)abstractInsnNode).getOpcode() == 198, "non-returning BOMBER maneuver");
        int n2 = list.indexOf(FighterAiReturningRaceGuardPatch.real(((JumpInsnNode)list.get((int)(n + 21))).label));
        CollisionGridPatch.need(n2 > n + 21 && list.get(n2).getOpcode() == 11 && FighterAiReturningRaceGuardPatch.v(list.get(n2 + 1), 56, 4), "returning exit join");
        return n2;
    }

    @Override
    void check(ClassNode classNode, boolean bl) {
        CollisionGridPatch.need(OWNER.equals(classNode.name), "FighterAI owner");
        MethodNode methodNode = CollisionGridPatch.method(classNode, "advance", ADVANCE);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        String string = FighterAiReturningRaceGuardPatch.getterDesc(list);
        String string2 = Type.getReturnType(string).getInternalName();
        boolean bl2 = FLA.equals(string2);
        String string3 = "(L" + string2 + ";)V";
        int n = FighterAiReturningRaceGuardPatch.outerBranch(list);
        int n2 = bl ? 2 : 0;
        int n3 = n + 4 + n2;
        int n4 = n3 + 10;
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.jumps(list.get(n + 1), 154, list.get(n + 4)), "leader branch target");
        if (bl) {
            CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n + 4), 21, 2) && FighterAiReturningRaceGuardPatch.jumps(list.get(n + 5), 153, list.get(n4)), "leader-only guard");
        }
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n3), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n3 + 1), 180, OWNER, WING, WING_DESC) && FighterAiReturningRaceGuardPatch.v(list.get(n3 + 2), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n3 + 3), 180, OWNER, THREAT, "Lcom/fs/starfarer/combat/ai/D;") && CollisionGridPatch.call(list.get(n3 + 4), 182, M, SET_TER, THREAT_DESC) && FighterAiReturningRaceGuardPatch.v(list.get(n3 + 5), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n3 + 6), 180, OWNER, WING, WING_DESC) && FighterAiReturningRaceGuardPatch.v(list.get(n3 + 7), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n3 + 8), 180, OWNER, FLOCKING, "L" + string2 + ";") && CollisionGridPatch.call(list.get(n3 + 9), 182, M, SET_FLO, string3), "leader setter block");
        int n5 = FighterAiReturningRaceGuardPatch.checkBomber(list, n4);
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.jumps(list.get(n + 3), 153, list.get(n5)), "returning skip target");
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, SET_TER, THREAT_DESC)) == 1L && FighterAiReturningRaceGuardPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, SET_FLO, string3)) == 1L, "setter counts");
        int n6 = FighterAiReturningRaceGuardPatch.systemCall(list);
        CollisionGridPatch.need(n6 >= 21 && n6 + 1 < list.size() && FighterAiReturningRaceGuardPatch.v(list.get(n6 + 1), 25, 0), "systemAI join PC865");
        CollisionGridPatch.need(FighterAiReturningRaceGuardPatch.v(list.get(n6 - 16), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n6 - 15), 180, OWNER, SYSTEM_AI, "Lcom/fs/starfarer/combat/ai/system/M;") && FighterAiReturningRaceGuardPatch.v(list.get(n6 - 14), 23, 1) && FighterAiReturningRaceGuardPatch.v(list.get(n6 - 13), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n6 - 12), 180, OWNER, WING, WING_DESC) && CollisionGridPatch.call(list.get(n6 - 11), 182, M, GETTER, string) && FighterAiReturningRaceGuardPatch.vectorCall(list.get(n6 - 10), string2) && FighterAiReturningRaceGuardPatch.v(list.get(n6 - 9), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n6 - 8), 180, OWNER, FLOCKING, "L" + string2 + ";") && FighterAiReturningRaceGuardPatch.vectorCall(list.get(n6 - 7), string2) && FighterAiReturningRaceGuardPatch.v(list.get(n6 - 6), 21, 6) && FighterAiReturningRaceGuardPatch.jumps(list.get(n6 - 5), 153, list.get(n6 - 2)) && list.get(n6 - 4).getOpcode() == 1 && FighterAiReturningRaceGuardPatch.jumps(list.get(n6 - 3), 167, list.get(n6)) && FighterAiReturningRaceGuardPatch.v(list.get(n6 - 2), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n6 - 1), 180, OWNER, TARGET, "Lcom/fs/starfarer/combat/entities/Ship;"), "systemAI call block");
        long l = FighterAiReturningRaceGuardPatch.guardCount(list, string);
        boolean bl3 = FighterAiReturningRaceGuardPatch.v(list.get(n6 - 20), 25, 0) && FighterAiReturningRaceGuardPatch.f(list.get(n6 - 19), 180, OWNER, WING, WING_DESC) && CollisionGridPatch.call(list.get(n6 - 18), 182, M, GETTER, string) && FighterAiReturningRaceGuardPatch.jumps(list.get(n6 - 17), 198, list.get(n6 + 1));
        long l2 = FighterAiReturningRaceGuardPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, GETTER, string));
        if (bl2) {
            CollisionGridPatch.need(l == (long)(bl ? 2 : 1), "RC8 leader flocking guards");
            CollisionGridPatch.need(l2 == (long)(bl ? 4 : 3), "RC8 flocking reads");
            CollisionGridPatch.need(bl3 == bl, "RC8 systemAI leader guard");
        } else {
            CollisionGridPatch.need(l == 3L, "RC10 leader flocking guards");
            CollisionGridPatch.need(l2 == 5L, "RC10 flocking reads");
            CollisionGridPatch.need(bl3, "RC10 original systemAI guard");
        }
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        this.check(classNode, false);
        MethodNode methodNode = CollisionGridPatch.method(classNode, "advance", ADVANCE);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        String string = FighterAiReturningRaceGuardPatch.getterDesc(list);
        boolean bl = FLA.equals(Type.getReturnType(string).getInternalName());
        int n = FighterAiReturningRaceGuardPatch.outerBranch(list);
        InsnList insnList = methodNode.instructions;
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        insnList.insertBefore(list.get(n + 4), FighterAiReturningRaceGuardPatch.seq(labelNode, new VarInsnNode(21, 2), new JumpInsnNode(153, labelNode2)));
        insnList.insertBefore(list.get(n + 14), labelNode2);
        if (bl) {
            int n2 = FighterAiReturningRaceGuardPatch.systemCall(list);
            LabelNode labelNode3 = new LabelNode();
            insnList.insertBefore(list.get(n2 - 16), FighterAiReturningRaceGuardPatch.seq(FighterAiReturningRaceGuardPatch.ld(0), FighterAiReturningRaceGuardPatch.fld(180, OWNER, WING, WING_DESC), new MethodInsnNode(182, M, GETTER, string, false), new JumpInsnNode(198, labelNode3)));
            insnList.insertBefore(list.get(n2 + 1), labelNode3);
        }
    }
}

