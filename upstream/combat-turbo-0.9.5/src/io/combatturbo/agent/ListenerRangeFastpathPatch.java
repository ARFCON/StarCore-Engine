/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import java.util.List;

public final class ListenerRangeFastpathPatch
extends ShapePatch {
    static final String C = "com/fs/starfarer/api/combat/";
    static final String L = "com/fs/starfarer/api/combat/listeners/";
    static final String TARGET = "com/fs/starfarer/api/combat/listeners/CombatListenerUtil";
    static final String SHIP = "com/fs/starfarer/api/combat/ShipAPI";
    static final String DESC = "(Lcom/fs/starfarer/api/combat/ShipAPI;Lcom/fs/starfarer/api/combat/WeaponAPI;)F";
    static final String HAS = "(Ljava/lang/Class;)Z";
    static final String GET = "(Ljava/lang/Class;)Ljava/util/List;";

    public ListenerRangeFastpathPatch() {
        super(TARGET, "listener-range-fastpath", "Skip empty listener snapshots for six range queries");
    }

    @Override
    void check(ClassNode classNode, boolean bl) {
        this.visit(classNode, bl, false);
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        this.visit(classNode, false, true);
    }

    void visit(ClassNode classNode, boolean bl, boolean bl2) {
        for (String string : new String[]{"WeaponRange", "WeaponBaseRange"}) {
            for (String string2 : new String[]{"Percent", "Mult", "Flat"}) {
                String string3 = "get" + string + string2 + "Mod";
                String string4 = L + string + "Modifier";
                MethodNode methodNode = CollisionGridPatch.method(classNode, string3, DESC);
                CollisionGridPatch.hasFlags(methodNode, 9);
                CollisionGridPatch.need(methodNode.tryCatchBlocks.isEmpty(), "range handlers");
                List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
                int n = CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.type(abstractInsnNode, 187, "java/util/ArrayList"), "snapshot");
                int n2 = list.size() - 2;
                CollisionGridPatch.need(list.get(0).getOpcode() == (string2.equals("Mult") ? 12 : 11) && ListenerRangeFastpathPatch.v(list.get(1), 56, 2) && ListenerRangeFastpathPatch.v(list.get(2), 25, 0) && ListenerRangeFastpathPatch.v(list.get(n2), 23, 2) && list.get(n2 + 1).getOpcode() == 174 && ListenerRangeFastpathPatch.jumps(list.get(3), 198, list.get(n2)), "identity/null return");
                int n3 = n - (bl ? 16 : 0);
                CollisionGridPatch.need(n3 == 4 || n3 == 7 && ListenerRangeFastpathPatch.v(list.get(4), 25, 0) && CollisionGridPatch.call(list.get(5), 185, SHIP, "getListenerManager", "()Lcom/fs/starfarer/api/combat/listeners/CombatListenerManagerAPI;") && ListenerRangeFastpathPatch.jumps(list.get(6), 198, list.get(n2)), "manager guard");
                CollisionGridPatch.need(list.get(n + 1).getOpcode() == 89 && ListenerRangeFastpathPatch.v(list.get(n + 2), 25, 0) && ListenerRangeFastpathPatch.literal(list.get(n + 3), string4) && CollisionGridPatch.call(list.get(n + 4), 185, SHIP, "getListeners", GET) && CollisionGridPatch.call(list.get(n + 5), 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V") && CollisionGridPatch.call(list.get(n + 6), 182, "java/util/ArrayList", "iterator", "()Ljava/util/Iterator;"), "snapshot chain");
                CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, SHIP, "getListeners", GET), "single getListeners");
                CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.type(abstractInsnNode, 192, string4), "cast");
                CollisionGridPatch.one(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, string4, string3, DESC), "listener callback");
                CollisionGridPatch.need(ListenerRangeFastpathPatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, SHIP, "hasListenerOfClass", HAS)) == (long)(bl ? 1 : 0), "presence count");
                if (bl) {
                    CollisionGridPatch.need(ListenerRangeFastpathPatch.v(list.get(n - 4), 25, 0) && ListenerRangeFastpathPatch.literal(list.get(n - 3), string4) && CollisionGridPatch.call(list.get(n - 2), 185, SHIP, "hasListenerOfClass", HAS) && ListenerRangeFastpathPatch.jumps(list.get(n - 1), 153, list.get(n2)), "presence guard");
                }
                if (!bl2) continue;
                LabelNode labelNode = new LabelNode();
                methodNode.instructions.insertBefore(list.get(n), labelNode);
                InsnList insnList = ListenerRangeFastpathPatch.seq(ListenerRangeFastpathPatch.ld(0), ListenerRangeFastpathPatch.virt("java/lang/Object", "getClass", "()Ljava/lang/Class;"), ListenerRangeFastpathPatch.virt("java/lang/Class", "getName", "()Ljava/lang/String;"), new LdcInsnNode("com.fs.starfarer.combat.entities.Ship"), ListenerRangeFastpathPatch.virt("java/lang/String", "equals", "(Ljava/lang/Object;)Z"), new JumpInsnNode(153, labelNode), ListenerRangeFastpathPatch.ld(0), ListenerRangeFastpathPatch.virt("java/lang/Object", "getClass", "()Ljava/lang/Class;"), ListenerRangeFastpathPatch.virt("java/lang/Class", "getClassLoader", "()Ljava/lang/ClassLoader;"), new LdcInsnNode(Type.getObjectType(TARGET)), ListenerRangeFastpathPatch.virt("java/lang/Class", "getClassLoader", "()Ljava/lang/ClassLoader;"), new JumpInsnNode(166, labelNode), ListenerRangeFastpathPatch.ld(0), new LdcInsnNode(Type.getObjectType(string4)), ListenerRangeFastpathPatch.iface(SHIP, "hasListenerOfClass", HAS), new JumpInsnNode(153, ((JumpInsnNode)list.get((int)3)).label));
                methodNode.instructions.insertBefore((AbstractInsnNode)labelNode, insnList);
            }
        }
    }

    static MethodInsnNode virt(String string, String string2, String string3) {
        return new MethodInsnNode(182, string, string2, string3, false);
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean literal(AbstractInsnNode abstractInsnNode, String string) {
        if (!(abstractInsnNode instanceof LdcInsnNode)) return false;
        LdcInsnNode ldcInsnNode = (LdcInsnNode)abstractInsnNode;
        if (!Type.getObjectType(string).equals(ldcInsnNode.cst)) return false;
        return true;
    }
}

