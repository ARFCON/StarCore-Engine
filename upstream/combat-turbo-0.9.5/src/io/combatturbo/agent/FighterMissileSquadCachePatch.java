/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CommittedLoaders;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.List;

public final class FighterMissileSquadCachePatch
extends ShapePatch {
    static final String F = "com/fs/starfarer/combat/ai/FighterAI";
    static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
    static final String MISSILE = "com/fs/starfarer/combat/entities/Missile";
    static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
    static final String GRID = "com/fs/starfarer/combat/E/G";
    static final String RUNTIME = "io/combatturbo/agent/ai/MissileCandidateRuntime";
    static final String WING = "Lcom/fs/starfarer/combat/ai/M;";
    static final String QUERY = "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;";
    static final String ITERATOR_CALL = "(Ljava/lang/Object;)Ljava/util/Iterator;";
    static final String PUBLISH_CALL = "(Ljava/lang/Object;)V";
    private static final CommittedLoaders APPLIED_LOADERS = new CommittedLoaders();

    public FighterMissileSquadCachePatch() {
        super(F, "fighter-ai-missile-squad-cache", "Reuse one expanded missile candidate scan per fighter wing during the read-only AI phase");
    }

    @Override
    void check(ClassNode classNode, boolean bl) {
        CollisionGridPatch.need(F.equals(classNode.name), "owner");
        FighterMissileSquadCachePatch.avoidMissiles(classNode, bl);
        FighterMissileSquadCachePatch.advance(classNode, bl);
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        FighterMissileSquadCachePatch.editAvoidMissiles(classNode);
        FighterMissileSquadCachePatch.editAdvance(classNode);
    }

    public static boolean isApplied(ClassLoader classLoader) {
        return APPLIED_LOADERS.contains(classLoader);
    }

    @Override
    public void onCommit(ClassLoader classLoader, String string) {
        APPLIED_LOADERS.add(classLoader, string);
    }

    @Override
    public void onReject(ClassLoader classLoader, String string) {
        APPLIED_LOADERS.remove(classLoader, string);
    }

    private static void avoidMissiles(ClassNode classNode, boolean bl) {
        MethodNode methodNode = CollisionGridPatch.method(classNode, "avoidMissiles", "()V");
        CollisionGridPatch.hasFlags(methodNode, 2);
        CollisionGridPatch.need(methodNode.tryCatchBlocks.isEmpty(), "avoidMissiles handlers");
        CollisionGridPatch.need(methodNode.maxLocals >= 7 && methodNode.maxStack >= 1, "avoidMissiles locals/stack");
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        CollisionGridPatch.need(list.size() == (bl ? 37 : 50), "avoidMissiles opcode count");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.v(list.get(0), 25, 0) && FighterMissileSquadCachePatch.f(list.get(1), 180, F, "ship", "Lcom/fs/starfarer/combat/entities/Ship;") && CollisionGridPatch.call(list.get(2), 182, SHIP, "getOwner", "()I") && FighterMissileSquadCachePatch.v(list.get(3), 54, 1) && CollisionGridPatch.call(list.get(4), 184, ENGINE, "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;") && CollisionGridPatch.call(list.get(5), 182, ENGINE, "getAiGridMissiles", "()Lcom/fs/starfarer/combat/E/G;") && FighterMissileSquadCachePatch.v(list.get(6), 58, 2) && FighterMissileSquadCachePatch.v(list.get(7), 25, 0) && FighterMissileSquadCachePatch.f(list.get(8), 180, F, "ship", "Lcom/fs/starfarer/combat/entities/Ship;") && CollisionGridPatch.call(list.get(9), 182, SHIP, "getCollisionRadius", "()F") && FighterMissileSquadCachePatch.v(list.get(10), 56, 3), "avoidMissiles setup");
        if (!bl) {
            int n = 11;
            CollisionGridPatch.need(FighterMissileSquadCachePatch.v(list.get(n), 25, 2) && FighterMissileSquadCachePatch.v(list.get(n + 1), 25, 0) && FighterMissileSquadCachePatch.f(list.get(n + 2), 180, F, "ship", "Lcom/fs/starfarer/combat/entities/Ship;") && CollisionGridPatch.call(list.get(n + 3), 182, SHIP, "getLocation", "()Lorg/lwjgl/util/vector/Vector2f;") && FighterMissileSquadCachePatch.fourHundred(list.get(n + 4)) && FighterMissileSquadCachePatch.v(list.get(n + 5), 23, 3) && list.get(n + 6).getOpcode() == 13 && list.get(n + 7).getOpcode() == 106 && list.get(n + 8).getOpcode() == 98 && FighterMissileSquadCachePatch.fourHundred(list.get(n + 9)) && FighterMissileSquadCachePatch.v(list.get(n + 10), 23, 3) && list.get(n + 11).getOpcode() == 13 && list.get(n + 12).getOpcode() == 106 && list.get(n + 13).getOpcode() == 98 && CollisionGridPatch.call(list.get(n + 14), 182, GRID, "getCheckIterator", QUERY) && FighterMissileSquadCachePatch.v(list.get(n + 15), 58, 4), "avoidMissiles stock query");
            FighterMissileSquadCachePatch.loop(list, 27, false);
        } else {
            CollisionGridPatch.need(FighterMissileSquadCachePatch.v(list.get(11), 25, 0) && CollisionGridPatch.call(list.get(12), 184, RUNTIME, "iterator", ITERATOR_CALL) && FighterMissileSquadCachePatch.v(list.get(13), 58, 4), "missile cache dispatch");
            FighterMissileSquadCachePatch.loop(list, 14, true);
        }
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, GRID, "getCheckIterator", QUERY)) == (long)(bl ? 0 : 1), "vanilla query count");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, RUNTIME, "iterator", ITERATOR_CALL)) == (long)(bl ? 1 : 0), "cache dispatch count");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.type(abstractInsnNode, 193, MISSILE)) == 1L, "missile instanceof count");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.type(abstractInsnNode, 192, MISSILE)) == 1L, "missile cast count");
    }

    private static void loop(List<AbstractInsnNode> list, int n, boolean bl) {
        CollisionGridPatch.need(FighterMissileSquadCachePatch.jumps(list.get(n), 167, list.get(n + 19)) && FighterMissileSquadCachePatch.v(list.get(n + 1), 25, 4) && CollisionGridPatch.call(list.get(n + 2), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;") && FighterMissileSquadCachePatch.v(list.get(n + 3), 58, 5) && FighterMissileSquadCachePatch.v(list.get(n + 4), 25, 5) && CollisionGridPatch.type(list.get(n + 5), 193, MISSILE) && FighterMissileSquadCachePatch.jumps(list.get(n + 6), 153, list.get(n + 19)) && FighterMissileSquadCachePatch.v(list.get(n + 7), 25, 5) && CollisionGridPatch.type(list.get(n + 8), 192, MISSILE) && FighterMissileSquadCachePatch.v(list.get(n + 9), 58, 6) && FighterMissileSquadCachePatch.v(list.get(n + 10), 25, 6) && CollisionGridPatch.call(list.get(n + 11), 182, MISSILE, "getOwner", "()I") && FighterMissileSquadCachePatch.v(list.get(n + 12), 21, 1) && FighterMissileSquadCachePatch.jumps(list.get(n + 13), 160, list.get(n + 15)) && FighterMissileSquadCachePatch.jumps(list.get(n + 14), 167, list.get(n + 19)) && FighterMissileSquadCachePatch.v(list.get(n + 15), 25, 0) && FighterMissileSquadCachePatch.flocking(list.get(n + 16)) && FighterMissileSquadCachePatch.v(list.get(n + 17), 25, 6) && FighterMissileSquadCachePatch.dispatch(list.get(n + 18), (FieldInsnNode)list.get(n + 16)) && FighterMissileSquadCachePatch.v(list.get(n + 19), 25, 4) && CollisionGridPatch.call(list.get(n + 20), 185, "java/util/Iterator", "hasNext", "()Z") && FighterMissileSquadCachePatch.jumps(list.get(n + 21), 154, list.get(n + 1)) && list.get(n + 22).getOpcode() == 177, "avoidMissiles loop");
        CollisionGridPatch.need(bl || n == 27, "loop anchor");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> {
            MethodInsnNode methodInsnNode;
            return abstractInsnNode instanceof MethodInsnNode && (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() == 182 && methodInsnNode.owner.startsWith("com/fs/starfarer/combat/ai/movement/");
        }) == 1L, "flocking dispatch count");
    }

    private static boolean flocking(AbstractInsnNode abstractInsnNode) {
        FieldInsnNode fieldInsnNode;
        return abstractInsnNode instanceof FieldInsnNode && (fieldInsnNode = (FieldInsnNode)abstractInsnNode).getOpcode() == 180 && fieldInsnNode.owner.equals(F) && fieldInsnNode.name.equals("flockingAI") && fieldInsnNode.desc.startsWith("L") && fieldInsnNode.desc.endsWith(";");
    }

    private static boolean dispatch(AbstractInsnNode abstractInsnNode, FieldInsnNode fieldInsnNode) {
        MethodInsnNode methodInsnNode;
        if (!(abstractInsnNode instanceof MethodInsnNode) || (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() != 182) {
            return false;
        }
        String string = fieldInsnNode.desc.substring(1, fieldInsnNode.desc.length() - 1);
        return methodInsnNode.owner.equals(string);
    }

    private static void editAvoidMissiles(ClassNode classNode) {
        MethodNode methodNode = CollisionGridPatch.method(classNode, "avoidMissiles", "()V");
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, GRID, "getCheckIterator", QUERY), "avoidMissiles query");
        CollisionGridPatch.need(n >= 14, "avoidMissiles query position");
        int n2 = n - 14;
        int n3 = n + 1;
        CollisionGridPatch.need(n2 >= 11 && FighterMissileSquadCachePatch.v(list.get(n2), 25, 2) && FighterMissileSquadCachePatch.v(list.get(n3), 58, 4), "avoidMissiles replacement bounds");
        AbstractInsnNode abstractInsnNode2 = list.get(n2);
        AbstractInsnNode abstractInsnNode3 = list.get(n3);
        AbstractInsnNode abstractInsnNode4 = abstractInsnNode3.getNext();
        methodNode.instructions.insertBefore(abstractInsnNode2, FighterMissileSquadCachePatch.seq(new VarInsnNode(25, 0), new MethodInsnNode(184, RUNTIME, "iterator", ITERATOR_CALL, false), new VarInsnNode(58, 4)));
        AbstractInsnNode abstractInsnNode5 = abstractInsnNode2;
        while (abstractInsnNode5 != abstractInsnNode4) {
            AbstractInsnNode abstractInsnNode6 = abstractInsnNode5.getNext();
            methodNode.instructions.remove(abstractInsnNode5);
            abstractInsnNode5 = abstractInsnNode6;
        }
        methodNode.localVariables = null;
        methodNode.visibleLocalVariableAnnotations = null;
        methodNode.invisibleLocalVariableAnnotations = null;
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static boolean fourHundred(AbstractInsnNode abstractInsnNode) {
        if (!(abstractInsnNode instanceof LdcInsnNode)) return false;
        LdcInsnNode ldcInsnNode = (LdcInsnNode)abstractInsnNode;
        Object object = ldcInsnNode.cst;
        if (!(object instanceof Float)) return false;
        Float f = (Float)object;
        if (Float.floatToIntBits(f.floatValue()) != Float.floatToIntBits(400.0f)) return false;
        return true;
    }

    private static void advance(ClassNode classNode, boolean bl) {
        MethodNode methodNode = CollisionGridPatch.method(classNode, "advance", "(F)V");
        CollisionGridPatch.hasFlags(methodNode, 1);
        CollisionGridPatch.need(methodNode.maxLocals >= 2 && methodNode.maxStack >= 1, "advance locals/stack");
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        int n = 0;
        if (bl) {
            CollisionGridPatch.need(list.size() >= 4 && FighterMissileSquadCachePatch.v(list.get(0), 25, 0) && CollisionGridPatch.call(list.get(1), 184, RUNTIME, "publishIfRouteA", PUBLISH_CALL), "advance entry hook");
            CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, RUNTIME, "publishIfRouteA", PUBLISH_CALL)) == 1L, "advance hook count");
            n = 2;
        } else {
            CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, RUNTIME, "publishIfRouteA", PUBLISH_CALL)) == 0L, "advance hook absent");
        }
        CollisionGridPatch.need(FighterMissileSquadCachePatch.v(list.get(n), 25, 0) && FighterMissileSquadCachePatch.f(list.get(n + 1), 180, F, "ship", "Lcom/fs/starfarer/combat/entities/Ship;") && list.get(n + 2).getOpcode() == 198 && FighterMissileSquadCachePatch.v(list.get(n + 3), 25, 0) && FighterMissileSquadCachePatch.v(list.get(n + 4), 25, 0) && FighterMissileSquadCachePatch.f(list.get(n + 5), 180, F, "ship", "Lcom/fs/starfarer/combat/entities/Ship;") && CollisionGridPatch.call(list.get(n + 6), 182, SHIP, "getWing", "()Lcom/fs/starfarer/combat/ai/M;") && FighterMissileSquadCachePatch.f(list.get(n + 7), 181, F, "wing", WING) && FighterMissileSquadCachePatch.v(list.get(n + 8), 25, 0) && FighterMissileSquadCachePatch.f(list.get(n + 9), 180, F, "wing", WING) && list.get(n + 10).getOpcode() == 199, "advance entry");
        CollisionGridPatch.need(FighterMissileSquadCachePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, F, "avoidMissiles", "()V")) == 1L, "advance avoidMissiles call");
    }

    private static void editAdvance(ClassNode classNode) {
        MethodNode methodNode = CollisionGridPatch.method(classNode, "advance", "(F)V");
        AbstractInsnNode abstractInsnNode = FighterMissileSquadCachePatch.real(methodNode.instructions.getFirst());
        CollisionGridPatch.need(abstractInsnNode != null && FighterMissileSquadCachePatch.v(abstractInsnNode, 25, 0), "advance first instruction");
        methodNode.instructions.insertBefore(abstractInsnNode, FighterMissileSquadCachePatch.seq(new VarInsnNode(25, 0), new MethodInsnNode(184, RUNTIME, "publishIfRouteA", PUBLISH_CALL, false)));
    }
}

