/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class FighterAiTargetWingFastpathPatch
implements CombatPatch {
    static final String ID = "fighter-ai-target-wing-fastpath";
    static final String FIGHTER_AI = "com/fs/starfarer/combat/ai/FighterAI";
    static final String M = "com/fs/starfarer/combat/ai/M";
    static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
    static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
    static final String REPO = "com/fs/util/container/repo/ObjectRepository";
    static final String LIST = "java/util/List";
    static final String LOOKUP = "io/combatturbo/agent/FighterTargetLookup";
    static final String LIST_GET = "()Ljava/util/List;";
    static final String GET_LIST_DESC = "(Ljava/lang/Class;)Ljava/util/List;";
    static final String CONTAINS_DESC = "(Ljava/lang/Object;)Z";
    static final String IS_HULK = "()Z";
    static final String IS_EXPIRED = "()Z";
    static final String LOOKUP_DESC = "(Ljava/lang/Object;Ljava/lang/Object;)Z";
    static final String VALID_RC8 = "(Lcom/fs/starfarer/combat/E/B;)Z";
    static final String VALID_RC10 = "(Lcom/fs/starfarer/combat/E/OoOO;)Z";
    static final String REFIT = "(Lcom/fs/starfarer/combat/entities/Ship;)Z";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "Use stock repository membership and live wing members for fighter target checks";
    }

    @Override
    public boolean defaultEnabled() {
        return true;
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return FIGHTER_AI.equals(string) || M.equals(string);
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        try {
            FighterAiTargetWingFastpathPatch.check(classNode, false);
            return MatchPlan.hit(ID, VersionProfile.current().name());
        }
        catch (CollisionGridPatch.Drift | IndexOutOfBoundsException runtimeException) {
            return MatchPlan.miss("fighter-ai-target-wing-fastpath: " + runtimeException.getMessage());
        }
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        FighterAiTargetWingFastpathPatch.check(classNode, false);
        if (FIGHTER_AI.equals(classNode.name)) {
            FighterAiTargetWingFastpathPatch.editFighter(classNode);
        } else if (M.equals(classNode.name)) {
            FighterAiTargetWingFastpathPatch.editM(classNode);
        } else {
            throw new CollisionGridPatch.Drift("unexpected class " + classNode.name);
        }
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        try {
            FighterAiTargetWingFastpathPatch.check(classNode, true);
            return true;
        }
        catch (CollisionGridPatch.Drift | IndexOutOfBoundsException runtimeException) {
            return false;
        }
    }

    @Override
    public boolean postVerify(ClassNode classNode, ClassNode classNode2) {
        Object object;
        Object object2;
        int n;
        if (classNode == null || classNode2 == null || !classNode.name.equals(classNode2.name)) {
            return false;
        }
        if (!this.postVerify(classNode2)) {
            return false;
        }
        if (classNode.fields.size() != classNode2.fields.size() || classNode.methods.size() != classNode2.methods.size()) {
            return false;
        }
        for (n = 0; n < classNode.fields.size(); ++n) {
            object2 = classNode.fields.get(n);
            object = classNode2.fields.get(n);
            if (((FieldNode)object2).access == ((FieldNode)object).access && ((FieldNode)object2).name.equals(((FieldNode)object).name) && ((FieldNode)object2).desc.equals(((FieldNode)object).desc) && Objects.equals(((FieldNode)object2).signature, ((FieldNode)object).signature) && Objects.equals(((FieldNode)object2).value, ((FieldNode)object).value)) continue;
            return false;
        }
        for (n = 0; n < classNode.methods.size(); ++n) {
            object2 = classNode.methods.get(n);
            object = classNode2.methods.get(n);
            if (!(((MethodNode)object2).access == ((MethodNode)object).access && ((MethodNode)object2).name.equals(((MethodNode)object).name) && ((MethodNode)object2).desc.equals(((MethodNode)object).desc) && Objects.equals(((MethodNode)object2).signature, ((MethodNode)object).signature) && Objects.equals(((MethodNode)object2).exceptions, ((MethodNode)object).exceptions) && ((MethodNode)object2).tryCatchBlocks.size() == ((MethodNode)object).tryCatchBlocks.size())) {
                return false;
            }
            for (int i = 0; i < ((MethodNode)object2).tryCatchBlocks.size(); ++i) {
                if (Objects.equals(((MethodNode)object2).tryCatchBlocks.get((int)i).type, ((MethodNode)object).tryCatchBlocks.get((int)i).type)) continue;
                return false;
            }
            if (FighterAiTargetWingFastpathPatch.editedMethod(classNode.name, (MethodNode)object2) || FighterAiTargetWingFastpathPatch.codeShape((MethodNode)object2).equals(FighterAiTargetWingFastpathPatch.codeShape((MethodNode)object))) continue;
            return false;
        }
        return true;
    }

    static boolean editedMethod(String string, MethodNode methodNode) {
        if (FIGHTER_AI.equals(string)) {
            return methodNode.name.equals("isValidTarget") && (methodNode.desc.equals(VALID_RC8) || methodNode.desc.equals(VALID_RC10));
        }
        if (M.equals(string)) {
            return methodNode.name.equals("fighterNeedsRefit") && methodNode.desc.equals(REFIT);
        }
        return false;
    }

    static List<String> codeShape(MethodNode methodNode) {
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        ArrayList<String> arrayList = new ArrayList<String>();
        for (AbstractInsnNode abstractInsnNode : list) {
            StringBuilder stringBuilder = new StringBuilder().append(abstractInsnNode.getOpcode());
            if (abstractInsnNode instanceof VarInsnNode) {
                VarInsnNode varInsnNode = (VarInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(varInsnNode.var);
            } else if (abstractInsnNode instanceof FieldInsnNode) {
                FieldInsnNode fieldInsnNode = (FieldInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(fieldInsnNode.owner).append(':').append(fieldInsnNode.name).append(':').append(fieldInsnNode.desc);
            } else if (abstractInsnNode instanceof MethodInsnNode) {
                MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(methodInsnNode.owner).append(':').append(methodInsnNode.name).append(':').append(methodInsnNode.desc).append(':').append(methodInsnNode.itf);
            } else if (abstractInsnNode instanceof TypeInsnNode) {
                TypeInsnNode typeInsnNode = (TypeInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(typeInsnNode.desc);
            } else if (abstractInsnNode instanceof LdcInsnNode) {
                LdcInsnNode ldcInsnNode = (LdcInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(String.valueOf(ldcInsnNode.cst));
            } else if (abstractInsnNode instanceof JumpInsnNode) {
                JumpInsnNode jumpInsnNode = (JumpInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(list.indexOf(ShapePatch.real(jumpInsnNode.label)));
            } else if (abstractInsnNode instanceof IincInsnNode) {
                IincInsnNode iincInsnNode = (IincInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(iincInsnNode.var).append(':').append(iincInsnNode.incr);
            } else if (abstractInsnNode instanceof IntInsnNode) {
                IntInsnNode intInsnNode = (IntInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(intInsnNode.operand);
            } else if (abstractInsnNode instanceof TableSwitchInsnNode) {
                TableSwitchInsnNode tableSwitchInsnNode = (TableSwitchInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(list.indexOf(ShapePatch.real(tableSwitchInsnNode.dflt)));
                for (LabelNode labelNode : tableSwitchInsnNode.labels) {
                    stringBuilder.append(':').append(list.indexOf(ShapePatch.real(labelNode)));
                }
            } else if (abstractInsnNode instanceof LookupSwitchInsnNode) {
                LookupSwitchInsnNode lookupSwitchInsnNode = (LookupSwitchInsnNode)abstractInsnNode;
                stringBuilder.append(':').append(list.indexOf(ShapePatch.real(lookupSwitchInsnNode.dflt)));
                for (LabelNode labelNode : lookupSwitchInsnNode.labels) {
                    stringBuilder.append(':').append(list.indexOf(ShapePatch.real(labelNode)));
                }
            } else if (!(abstractInsnNode instanceof InsnNode)) {
                stringBuilder.append(':').append(abstractInsnNode.getClass().getName());
            }
            arrayList.add(stringBuilder.toString());
        }
        return arrayList;
    }

    static void check(ClassNode classNode, boolean bl) {
        if (FIGHTER_AI.equals(classNode.name)) {
            FighterAiTargetWingFastpathPatch.checkFighterAi(classNode, bl);
        } else if (M.equals(classNode.name)) {
            FighterAiTargetWingFastpathPatch.checkM(classNode, bl);
        } else {
            throw new CollisionGridPatch.Drift("unexpected class " + classNode.name);
        }
    }

    static MethodNode validTarget(ClassNode classNode) {
        List<MethodNode> list = classNode.methods.stream().filter(methodNode -> methodNode.name.equals("isValidTarget") && methodNode.desc.equals(VALID_RC8)).toList();
        List<MethodNode> list2 = classNode.methods.stream().filter(methodNode -> methodNode.name.equals("isValidTarget") && methodNode.desc.equals(VALID_RC10)).toList();
        CollisionGridPatch.need(list.size() + list2.size() == 1, "unique isValidTarget");
        return list.size() == 1 ? list.get(0) : list2.get(0);
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean ldcClass(AbstractInsnNode abstractInsnNode, String string) {
        if (!(abstractInsnNode instanceof LdcInsnNode)) return false;
        LdcInsnNode ldcInsnNode = (LdcInsnNode)abstractInsnNode;
        Object object = ldcInsnNode.cst;
        if (!(object instanceof Type)) return false;
        Type type = (Type)object;
        if (type.getSort() != 10) return false;
        if (!type.getInternalName().equals(string)) return false;
        return true;
    }

    static void checkFighterAi(ClassNode classNode, boolean bl) {
        CollisionGridPatch.need(FIGHTER_AI.equals(classNode.name), "FighterAI owner");
        MethodNode methodNode = FighterAiTargetWingFastpathPatch.validTarget(classNode);
        CollisionGridPatch.need((methodNode.access & 0xF) == 2, "private isValidTarget");
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        CollisionGridPatch.need(list.size() == (bl ? 31 : 33), "isValidTarget shape");
        int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, ENGINE, "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;"), "CombatEngine.getInstance");
        CollisionGridPatch.need(n == 6, "isValidTarget head");
        CollisionGridPatch.need(ShapePatch.v(list.get(0), 25, 1) && CollisionGridPatch.type(list.get(1), 193, SHIP) && list.get(2) instanceof JumpInsnNode && ShapePatch.v(list.get(3), 25, 1) && CollisionGridPatch.type(list.get(4), 192, SHIP) && ShapePatch.v(list.get(5), 58, 2), "Ship test head");
        CollisionGridPatch.need(CollisionGridPatch.call(list.get(n + 1), 182, ENGINE, "getObjects", "()Lcom/fs/util/container/repo/ObjectRepository;"), "getObjects");
        String string = Type.getArgumentTypes(methodNode.desc)[0].getInternalName();
        int n2 = n + (bl ? 16 : 18);
        CollisionGridPatch.need(ShapePatch.jumps(list.get(2), 153, list.get(n2)), "non-Ship branch target");
        CollisionGridPatch.need(ShapePatch.v(list.get(n2), 25, 1) && ShapePatch.jumps(list.get(n2 + 1), 198, list.get(n2 + 7)) && ShapePatch.v(list.get(n2 + 2), 25, 1) && CollisionGridPatch.call(list.get(n2 + 3), 185, string, "isExpired", "()Z") && ShapePatch.jumps(list.get(n2 + 4), 154, list.get(n2 + 7)) && list.get(n2 + 5).getOpcode() == 4 && list.get(n2 + 6).getOpcode() == 172 && list.get(n2 + 7).getOpcode() == 3 && list.get(n2 + 8).getOpcode() == 172, "non-Ship branch");
        if (!bl) {
            CollisionGridPatch.need(FighterAiTargetWingFastpathPatch.ldcClass(list.get(n + 2), SHIP) && CollisionGridPatch.call(list.get(n + 3), 182, REPO, "getList", GET_LIST_DESC), "getList(Ship.class) anchor");
            CollisionGridPatch.need(ShapePatch.v(list.get(n + 4), 58, 3) && ShapePatch.v(list.get(n + 5), 25, 2) && ShapePatch.jumps(list.get(n + 6), 198, list.get(n + 16)) && ShapePatch.v(list.get(n + 7), 25, 2) && CollisionGridPatch.call(list.get(n + 8), 182, SHIP, "isHulk", "()Z") && ShapePatch.jumps(list.get(n + 9), 154, list.get(n + 16)) && ShapePatch.v(list.get(n + 10), 25, 3) && ShapePatch.v(list.get(n + 11), 25, 2) && CollisionGridPatch.call(list.get(n + 12), 185, LIST, "contains", CONTAINS_DESC) && ShapePatch.jumps(list.get(n + 13), 153, list.get(n + 16)) && list.get(n + 14).getOpcode() == 4 && list.get(n + 15).getOpcode() == 172 && list.get(n + 16).getOpcode() == 3 && list.get(n + 17).getOpcode() == 172, "Ship branch anchor");
            CollisionGridPatch.need(ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, REPO, "getList", GET_LIST_DESC)) == 1L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, LIST, "contains", CONTAINS_DESC)) == 1L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, LOOKUP, "contains", LOOKUP_DESC)) == 0L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, SHIP, "isHulk", "()Z")) == 1L, "unpatched member lookup counts");
        } else {
            CollisionGridPatch.need(ShapePatch.v(list.get(n + 2), 58, 3) && ShapePatch.v(list.get(n + 3), 25, 2) && ShapePatch.jumps(list.get(n + 4), 198, list.get(n + 14)) && ShapePatch.v(list.get(n + 5), 25, 2) && CollisionGridPatch.call(list.get(n + 6), 182, SHIP, "isHulk", "()Z") && ShapePatch.jumps(list.get(n + 7), 154, list.get(n + 14)) && ShapePatch.v(list.get(n + 8), 25, 3) && ShapePatch.v(list.get(n + 9), 25, 2) && CollisionGridPatch.call(list.get(n + 10), 184, LOOKUP, "contains", LOOKUP_DESC) && ShapePatch.jumps(list.get(n + 11), 153, list.get(n + 14)) && list.get(n + 12).getOpcode() == 4 && list.get(n + 13).getOpcode() == 172 && list.get(n + 14).getOpcode() == 3 && list.get(n + 15).getOpcode() == 172, "patched Ship branch anchor");
            CollisionGridPatch.need(ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, REPO, "getList", GET_LIST_DESC)) == 0L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, LIST, "contains", CONTAINS_DESC)) == 0L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, LOOKUP, "contains", LOOKUP_DESC)) == 1L && ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, SHIP, "isHulk", "()Z")) == 1L, "patched member lookup counts");
        }
    }

    static void checkM(ClassNode classNode, boolean bl) {
        CollisionGridPatch.need(M.equals(classNode.name), "M owner");
        MethodNode methodNode2 = CollisionGridPatch.method(classNode, "fighterNeedsRefit", REFIT);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode2);
        MethodNode methodNode3 = CollisionGridPatch.method(classNode, "getWingMembers", LIST_GET);
        List<AbstractInsnNode> list2 = CollisionGridPatch.ops(methodNode3);
        CollisionGridPatch.need(list2.size() == 6 && CollisionGridPatch.type(list2.get(0), 187, "java/util/ArrayList") && list2.get(1).getOpcode() == 89 && ShapePatch.v(list2.get(2), 25, 0) && CollisionGridPatch.call(list2.get(3), 182, M, "getMembers", LIST_GET) && CollisionGridPatch.call(list2.get(4), 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V") && list2.get(5).getOpcode() == 176, "getWingMembers defensive copy");
        long l = ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getWingMembers", LIST_GET));
        long l2 = ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getMembers", LIST_GET));
        long l3 = classNode.methods.stream().flatMap(methodNode -> CollisionGridPatch.ops(methodNode).stream()).filter(abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getWingMembers", LIST_GET)).count();
        if (!bl) {
            CollisionGridPatch.need(l == 1L && l2 == 0L && l3 == 1L, "original wing scan");
            int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getWingMembers", LIST_GET), "getWingMembers scan");
            CollisionGridPatch.need(CollisionGridPatch.call(list.get(n + 1), 185, LIST, "size", "()I"), "wing size read");
        } else {
            CollisionGridPatch.need(l == 0L && l2 == 1L && l3 == 0L, "patched wing scan");
            int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getMembers", LIST_GET), "getMembers scan");
            CollisionGridPatch.need(CollisionGridPatch.call(list.get(n + 1), 185, LIST, "size", "()I"), "wing size read");
        }
    }

    static void editFighter(ClassNode classNode) {
        MethodNode methodNode = FighterAiTargetWingFastpathPatch.validTarget(classNode);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 184, ENGINE, "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;"), "CombatEngine.getInstance");
        InsnList insnList = methodNode.instructions;
        insnList.remove(list.get(n + 2));
        insnList.remove(list.get(n + 3));
        insnList.set(list.get(n + 12), new MethodInsnNode(184, LOOKUP, "contains", LOOKUP_DESC, false));
    }

    static void editM(ClassNode classNode) {
        MethodNode methodNode = CollisionGridPatch.method(classNode, "fighterNeedsRefit", REFIT);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getWingMembers", LIST_GET), "getWingMembers scan");
        methodNode.instructions.set(list.get(n), new MethodInsnNode(182, M, "getMembers", LIST_GET, false));
    }
}

