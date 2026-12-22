/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CombatEngineFogCachePatch;
import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ObjectRepositoryGetListCachePatch;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

abstract class ShapePatch
implements CombatPatch {
    final String owner;
    final String alternate;
    final String id;
    final String description;

    ShapePatch(String string, String string2, String string3) {
        this(string, string, string2, string3);
    }

    ShapePatch(String string, String string2, String string3, String string4) {
        this.owner = string;
        this.alternate = string2;
        this.id = string3;
        this.description = string4;
    }

    @Override
    public final String id() {
        return this.id;
    }

    @Override
    public final String description() {
        return this.description;
    }

    @Override
    public final boolean defaultEnabled() {
        return true;
    }

    @Override
    public final boolean targetCandidateFilter(String string) {
        VersionProfile versionProfile = VersionProfile.current();
        return versionProfile == VersionProfile.UNKNOWN ? this.owner.equals(string) || this.alternate.equals(string) : (versionProfile.isRc10() ? this.alternate : this.owner).equals(string);
    }

    abstract void check(ClassNode var1, boolean var2);

    @Override
    public final MatchPlan inspect(ClassNode classNode) {
        try {
            CollisionGridPatch.need(this.targetCandidateFilter(classNode.name), "owner");
            this.check(classNode, false);
            return MatchPlan.hit(this.id, VersionProfile.current().name());
        }
        catch (CollisionGridPatch.Drift | IndexOutOfBoundsException runtimeException) {
            return MatchPlan.miss(this.id + ": " + runtimeException.getMessage());
        }
    }

    @Override
    public final boolean postVerify(ClassNode classNode) {
        try {
            this.check(classNode, true);
            return true;
        }
        catch (CollisionGridPatch.Drift | IndexOutOfBoundsException runtimeException) {
            return false;
        }
    }

    int addedFields() {
        return this instanceof ObjectRepositoryGetListCachePatch ? 8 : (this instanceof CombatEngineFogCachePatch ? 2 : 0);
    }

    int expectedMethodAccess(ClassNode classNode, MethodNode methodNode) {
        return methodNode.access;
    }

    int addedHandlers(MethodNode methodNode) {
        return 0;
    }

    @Override
    public boolean postVerify(ClassNode classNode, ClassNode classNode2) {
        Object object;
        Object object2;
        int n;
        if (!this.postVerify(classNode2)) {
            return false;
        }
        int n2 = this.addedFields();
        if (classNode.fields.size() + n2 != classNode2.fields.size() || classNode.methods.size() != classNode2.methods.size()) {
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
            if (this.expectedMethodAccess(classNode, (MethodNode)object2) != ((MethodNode)object).access || !((MethodNode)object2).name.equals(((MethodNode)object).name) || !((MethodNode)object2).desc.equals(((MethodNode)object).desc) || ((MethodNode)object2).tryCatchBlocks.size() + this.addedHandlers((MethodNode)object2) != ((MethodNode)object).tryCatchBlocks.size()) {
                return false;
            }
            for (int i = 0; i < ((MethodNode)object2).tryCatchBlocks.size(); ++i) {
                if (Objects.equals(((MethodNode)object2).tryCatchBlocks.get((int)i).type, ((MethodNode)object).tryCatchBlocks.get((int)(i + this.addedHandlers((MethodNode)object2))).type)) continue;
                return false;
            }
            if (!(this instanceof ObjectRepositoryGetListCachePatch) || !((MethodNode)object2).name.equals("getMap") || ShapePatch.mapCode((MethodNode)object2).equals(ShapePatch.mapCode((MethodNode)object))) continue;
            return false;
        }
        return true;
    }

    static List<String> mapCode(MethodNode methodNode) {
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        ArrayList<String> arrayList = new ArrayList<String>();
        for (AbstractInsnNode abstractInsnNode : list) {
            String string = "" + abstractInsnNode.getOpcode();
            if (abstractInsnNode instanceof VarInsnNode) {
                VarInsnNode varInsnNode = (VarInsnNode)abstractInsnNode;
                string = string + ":" + varInsnNode.var;
            } else if (abstractInsnNode instanceof FieldInsnNode) {
                FieldInsnNode fieldInsnNode = (FieldInsnNode)abstractInsnNode;
                string = string + ":" + fieldInsnNode.owner + ":" + fieldInsnNode.name + ":" + fieldInsnNode.desc;
            } else if (abstractInsnNode instanceof MethodInsnNode) {
                MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
                string = string + ":" + methodInsnNode.owner + ":" + methodInsnNode.name + ":" + methodInsnNode.desc + ":" + methodInsnNode.itf;
            } else if (abstractInsnNode instanceof TypeInsnNode) {
                TypeInsnNode typeInsnNode = (TypeInsnNode)abstractInsnNode;
                string = string + ":" + typeInsnNode.desc;
            } else if (abstractInsnNode instanceof JumpInsnNode) {
                JumpInsnNode jumpInsnNode = (JumpInsnNode)abstractInsnNode;
                string = string + ":" + list.indexOf(ShapePatch.real(jumpInsnNode.label));
            } else if (!(abstractInsnNode instanceof InsnNode)) {
                throw new CollisionGridPatch.Drift("unexpected getMap operand");
            }
            arrayList.add(string);
        }
        return arrayList;
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean v(AbstractInsnNode abstractInsnNode, int n, int n2) {
        if (!(abstractInsnNode instanceof VarInsnNode)) return false;
        VarInsnNode varInsnNode = (VarInsnNode)abstractInsnNode;
        if (abstractInsnNode.getOpcode() != n) return false;
        if (varInsnNode.var != n2) return false;
        return true;
    }

    static int slot(AbstractInsnNode abstractInsnNode, int n) {
        CollisionGridPatch.need(abstractInsnNode instanceof VarInsnNode && abstractInsnNode.getOpcode() == n, "variable opcode");
        return ((VarInsnNode)abstractInsnNode).var;
    }

    static VarInsnNode ld(int n) {
        return new VarInsnNode(25, n);
    }

    static FieldInsnNode fld(int n, String string, String string2, String string3) {
        return new FieldInsnNode(n, string, string2, string3);
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean f(AbstractInsnNode abstractInsnNode, int n, String string, String string2, String string3) {
        if (!(abstractInsnNode instanceof FieldInsnNode)) return false;
        FieldInsnNode fieldInsnNode = (FieldInsnNode)abstractInsnNode;
        if (abstractInsnNode.getOpcode() != n) return false;
        if (!fieldInsnNode.owner.equals(string)) return false;
        if (string2 != null) {
            if (!fieldInsnNode.name.equals(string2)) return false;
        }
        if (!fieldInsnNode.desc.equals(string3)) return false;
        return true;
    }

    static MethodInsnNode iface(String string, String string2, String string3) {
        return new MethodInsnNode(185, string, string2, string3, true);
    }

    static InsnList seq(AbstractInsnNode ... abstractInsnNodeArray) {
        InsnList insnList = new InsnList();
        for (AbstractInsnNode abstractInsnNode : abstractInsnNodeArray) {
            insnList.add(abstractInsnNode);
        }
        return insnList;
    }

    static AbstractInsnNode real(AbstractInsnNode abstractInsnNode) {
        while (abstractInsnNode != null && abstractInsnNode.getOpcode() < 0) {
            abstractInsnNode = abstractInsnNode.getNext();
        }
        return abstractInsnNode;
    }

    static boolean jumps(AbstractInsnNode abstractInsnNode, int n, AbstractInsnNode abstractInsnNode2) {
        JumpInsnNode jumpInsnNode;
        return abstractInsnNode instanceof JumpInsnNode && (jumpInsnNode = (JumpInsnNode)abstractInsnNode).getOpcode() == n && ShapePatch.real(jumpInsnNode.label) == abstractInsnNode2;
    }

    static long count(List<AbstractInsnNode> list, Predicate<AbstractInsnNode> predicate) {
        return list.stream().filter(predicate).count();
    }
}

