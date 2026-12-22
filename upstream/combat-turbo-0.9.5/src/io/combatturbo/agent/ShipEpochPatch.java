/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.agent.SystemBridgePatch;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.Analyzer;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.AnalyzerException;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.Frame;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.SourceInterpreter;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.SourceValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

abstract class ShipEpochPatch
extends ShapePatch
implements SystemBridgePatch {
    static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
    static final String EPOCH = "io/combatturbo/agent/EpochMembershipSet";
    static final String ED = "Lio/combatturbo/agent/EpochMembershipSet;";
    static final String SET_D = "Ljava/util/Set;";
    static final String LIST = "java/util/List";
    static final String LD = "Ljava/util/List;";
    static final String ITER = "java/util/Iterator";
    static final String ID = "()Ljava/util/Iterator;";
    static final String OBJECT_TEST = "(Ljava/lang/Object;)Z";
    static final int FIELD_FLAGS = 4226;
    final String field;

    ShipEpochPatch(String string, String string2, String string3) {
        super(SHIP, string, string2);
        this.field = string3;
    }

    static AbstractInsnNode target(LabelNode labelNode) {
        return ShipEpochPatch.real(labelNode);
    }

    static List<LabelNode> exits(AbstractInsnNode abstractInsnNode) {
        if (abstractInsnNode instanceof JumpInsnNode) {
            JumpInsnNode jumpInsnNode = (JumpInsnNode)abstractInsnNode;
            return List.of(jumpInsnNode.label);
        }
        if (abstractInsnNode instanceof TableSwitchInsnNode) {
            TableSwitchInsnNode tableSwitchInsnNode = (TableSwitchInsnNode)abstractInsnNode;
            ArrayList<LabelNode> arrayList = new ArrayList<LabelNode>(tableSwitchInsnNode.labels);
            arrayList.add(tableSwitchInsnNode.dflt);
            return arrayList;
        }
        if (abstractInsnNode instanceof LookupSwitchInsnNode) {
            LookupSwitchInsnNode lookupSwitchInsnNode = (LookupSwitchInsnNode)abstractInsnNode;
            ArrayList<LabelNode> arrayList = new ArrayList<LabelNode>(lookupSwitchInsnNode.labels);
            arrayList.add(lookupSwitchInsnNode.dflt);
            return arrayList;
        }
        return List.of();
    }

    void region(ClassNode classNode, MethodNode methodNode, List<AbstractInsnNode> list, int n, int n2, Set<AbstractInsnNode> set) {
        int n3;
        CollisionGridPatch.need(classNode.fields.stream().noneMatch(fieldNode -> fieldNode.name.equals(this.field)), "scratch name already present");
        for (int i = 0; i < list.size(); ++i) {
            boolean bl = i >= n && i <= n2;
            n3 = list.get(i).getOpcode();
            if (bl) {
                CollisionGridPatch.need((n3 < 172 || n3 > 177) && n3 != 169 && n3 != 168, "early return/subroutine");
            }
            for (LabelNode labelNode : ShipEpochPatch.exits(list.get(i))) {
                int n4 = list.indexOf(ShipEpochPatch.target(labelNode));
                CollisionGridPatch.need(!bl || n4 >= n && n4 <= n2 || set.contains(list.get(i)), "unexpected scratch exit");
                CollisionGridPatch.need(bl || n4 < n || n4 > n2, "jump into scratch lifetime");
            }
        }
        for (TryCatchBlockNode tryCatchBlockNode : methodNode.tryCatchBlocks) {
            n3 = list.indexOf(ShipEpochPatch.target(tryCatchBlockNode.start));
            int n5 = list.indexOf(ShipEpochPatch.target(tryCatchBlockNode.end));
            int n6 = list.indexOf(ShipEpochPatch.target(tryCatchBlockNode.handler));
            if (n5 < 0) {
                n5 = list.size();
            }
            CollisionGridPatch.need(n6 < n || n6 > n2, "handler enters scratch lifetime");
            CollisionGridPatch.need(n5 <= n || n3 > n2 || n3 <= n && n5 > n2, "partial overlap with existing exception handler");
        }
    }

    static void noReadAfter(MethodNode methodNode, AbstractInsnNode abstractInsnNode, AbstractInsnNode abstractInsnNode2, int n) {
        try {
            Analyzer<SourceValue> analyzer = new Analyzer<SourceValue>(new SourceInterpreter());
            Frame<SourceValue>[] frameArray = analyzer.analyze(SHIP, methodNode);
            for (int i = methodNode.instructions.indexOf(abstractInsnNode2) + 1; i < frameArray.length; ++i) {
                Frame<SourceValue> frame = frameArray[i];
                if (frame == null || !ShipEpochPatch.v(methodNode.instructions.get(i), 25, n)) continue;
                CollisionGridPatch.need(!frame.getLocal((int)n).insns.contains(abstractInsnNode), "scratch set observed after release");
            }
        }
        catch (AnalyzerException analyzerException) {
            throw new CollisionGridPatch.Drift("scratch local provenance: " + analyzerException.getMessage());
        }
    }

    void replaceAllocation(ClassNode classNode, MethodNode methodNode, List<AbstractInsnNode> list, int n, int n2, String string, LabelNode labelNode, LabelNode labelNode2) {
        classNode.fields.add(new FieldNode(4226, this.field, ED, null, null));
        LabelNode labelNode3 = new LabelNode();
        LabelNode labelNode4 = new LabelNode();
        InsnList insnList = methodNode.instructions;
        AbstractInsnNode abstractInsnNode = list.get(n + 2);
        InsnList insnList2 = labelNode == null ? ShipEpochPatch.seq(new InsnNode(1), new JumpInsnNode(167, labelNode4)) : ShipEpochPatch.seq(new MethodInsnNode(184, "java/util/Collections", "emptySet", "()Ljava/util/Set;", false), new VarInsnNode(58, n2), new JumpInsnNode(167, labelNode));
        insnList.insertBefore(list.get(n), ShipEpochPatch.seq(ShipEpochPatch.ld(0), ShipEpochPatch.fld(180, SHIP, string, LD), ShipEpochPatch.iface(LIST, "isEmpty", "()Z"), new JumpInsnNode(153, labelNode3)));
        insnList.insertBefore(list.get(n), insnList2);
        insnList.insertBefore(list.get(n), ShipEpochPatch.seq(labelNode3, ShipEpochPatch.ld(0), ShipEpochPatch.fld(180, SHIP, this.field, ED), new InsnNode(89), new JumpInsnNode(199, this.readyEpoch(abstractInsnNode, insnList)), new InsnNode(87), new TypeInsnNode(187, EPOCH), new InsnNode(89), new MethodInsnNode(183, EPOCH, "<init>", "()V", false), new InsnNode(89), ShipEpochPatch.ld(0), new InsnNode(95), ShipEpochPatch.fld(181, SHIP, this.field, ED)));
        AbstractInsnNode abstractInsnNode2 = abstractInsnNode.getNext();
        insnList.insert(abstractInsnNode2, ShipEpochPatch.seq(new MethodInsnNode(182, EPOCH, "acquire", "()Ljava/util/Set;", false), labelNode4));
        insnList.insert(list.get(n + 3), labelNode2);
        for (int i = 0; i < 3; ++i) {
            insnList.remove(list.get(n + i));
        }
    }

    private LabelNode readyEpoch(AbstractInsnNode abstractInsnNode, InsnList insnList) {
        LabelNode labelNode = new LabelNode();
        insnList.insert(abstractInsnNode, labelNode);
        return labelNode;
    }

    static MethodInsnNode release() {
        return new MethodInsnNode(184, EPOCH, "release", "(Ljava/util/Set;)V", false);
    }

    static void cleanup(MethodNode methodNode, AbstractInsnNode abstractInsnNode, LabelNode labelNode, int n, List<JumpInsnNode> list) {
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        LabelNode labelNode4 = new LabelNode();
        LabelNode labelNode5 = new LabelNode();
        InsnList insnList = ShipEpochPatch.seq(labelNode2, ShipEpochPatch.ld(n), ShipEpochPatch.release(), new JumpInsnNode(167, labelNode4), labelNode3, ShipEpochPatch.ld(n), ShipEpochPatch.release(), new InsnNode(191));
        if (!list.isEmpty()) {
            LabelNode labelNode6 = list.get((int)0).label;
            for (JumpInsnNode jumpInsnNode : list) {
                jumpInsnNode.label = labelNode5;
            }
            insnList.add(ShipEpochPatch.seq(labelNode5, ShipEpochPatch.ld(n), ShipEpochPatch.release(), new JumpInsnNode(167, labelNode6)));
        }
        insnList.add(labelNode4);
        methodNode.tryCatchBlocks.add(0, new TryCatchBlockNode(labelNode, labelNode2, labelNode3, null));
        methodNode.instructions.insert(abstractInsnNode, insnList);
    }

    void checkPatched(ClassNode classNode, int n) {
        CollisionGridPatch.need(classNode.fields.stream().filter(fieldNode -> fieldNode.name.equals(this.field) && fieldNode.desc.equals(ED) && fieldNode.access == 4226).count() == 1L, "scratch field shape");
        MethodNode methodNode = CollisionGridPatch.method(classNode, "advance", "(F)V");
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        int n2 = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, EPOCH, "acquire", "()Ljava/util/Set;") && abstractInsnNode.getPrevious() != null && ShipEpochPatch.ownedAcquire(abstractInsnNode, this.field), "owned acquire");
        int n3 = ShipEpochPatch.slot(list.get(n2 + 1), 58);
        TryCatchBlockNode tryCatchBlockNode = methodNode.tryCatchBlocks.get(0);
        AbstractInsnNode abstractInsnNode2 = ShipEpochPatch.target(tryCatchBlockNode.handler);
        AbstractInsnNode abstractInsnNode3 = ShipEpochPatch.target(tryCatchBlockNode.end);
        CollisionGridPatch.need(tryCatchBlockNode.type == null && ShipEpochPatch.target(tryCatchBlockNode.start) == list.get(n2 + 2) && ShipEpochPatch.v(abstractInsnNode2, 25, n3) && CollisionGridPatch.call(ShipEpochPatch.real(abstractInsnNode2.getNext()), 184, EPOCH, "release", "(Ljava/util/Set;)V") && ShipEpochPatch.real(ShipEpochPatch.real(abstractInsnNode2.getNext()).getNext()).getOpcode() == 191 && ShipEpochPatch.v(abstractInsnNode3, 25, n3) && CollisionGridPatch.call(ShipEpochPatch.real(abstractInsnNode3.getNext()), 184, EPOCH, "release", "(Ljava/util/Set;)V"), "scratch finally structure");
        CollisionGridPatch.need(n == 2 || n == 3, "release contract");
        if (n == 3) {
            AbstractInsnNode abstractInsnNode4 = ShipEpochPatch.real(ShipEpochPatch.real(ShipEpochPatch.real(abstractInsnNode2.getNext()).getNext()).getNext());
            CollisionGridPatch.need(ShipEpochPatch.v(abstractInsnNode4, 25, n3) && CollisionGridPatch.call(ShipEpochPatch.real(abstractInsnNode4.getNext()), 184, EPOCH, "release", "(Ljava/util/Set;)V"), "early taken release");
        }
    }

    private static boolean ownedAcquire(AbstractInsnNode abstractInsnNode, String string) {
        for (AbstractInsnNode abstractInsnNode2 = abstractInsnNode.getPrevious(); abstractInsnNode2 != null; abstractInsnNode2 = abstractInsnNode2.getPrevious()) {
            if (abstractInsnNode2.getOpcode() < 0) continue;
            return ShipEpochPatch.f(abstractInsnNode2, 181, SHIP, string, ED);
        }
        return false;
    }

    @Override
    int addedFields() {
        return 1;
    }

    @Override
    int addedHandlers(MethodNode methodNode) {
        return methodNode.name.equals("advance") && methodNode.desc.equals("(F)V") ? 1 : 0;
    }
}

