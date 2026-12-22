/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.BytecodeChecks;
import io.combatturbo.agent.CollisionGridPatch;
import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.ShapePatch;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public final class TaskManagerReadonlyViewPatch
implements CombatPatch {
    static final String M = "com/fs/starfarer/combat/tasks/CombatTaskManager";
    static final String C = "com/fs/starfarer/combat/tasks/A/o0OO";
    static final String T = "com/fs/starfarer/combat/tasks/CombatTask";
    static final String E = "com/fs/starfarer/combat/tasks/CombatTask$CombatTaskType";
    static final String ET = "Lcom/fs/starfarer/combat/tasks/CombatTask$CombatTaskType;";
    static final String LIST = "java/util/List";
    static final String ARRAY = "java/util/ArrayList";
    static final String GET = "()Ljava/util/List;";
    static final String VIEW = "io$ct$tasksView";
    static final String C_RC10 = "com/fs/starfarer/combat/tasks/A/class";
    static final String ID = "task-manager-readonly-view";
    static final String OBJ = "java/lang/Object";
    static final int ACCESS = 4097;
    private static final String CLASS = "()Ljava/lang/Class;";

    static String companion(boolean bl) {
        return bl ? C_RC10 : C;
    }

    static boolean callerName(String string) {
        return C.equals(string) || C_RC10.equals(string);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return "Use live task list for four pure assignment queries";
    }

    @Override
    public boolean defaultEnabled() {
        return true;
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        VersionProfile versionProfile = VersionProfile.current();
        return M.equals(string) || (versionProfile == VersionProfile.UNKNOWN ? TaskManagerReadonlyViewPatch.callerName(string) : TaskManagerReadonlyViewPatch.companion(versionProfile.isRc10()).equals(string));
    }

    private static MethodNode find(ClassNode classNode, String string, String string2) {
        List<MethodNode> list = classNode.methods.stream().filter(methodNode -> methodNode.name.equals(string) && methodNode.desc.equals(string2)).toList();
        CollisionGridPatch.need(list.size() == 1, "unique " + string + string2);
        return list.get(0);
    }

    static String backing(ClassNode classNode) {
        MethodNode methodNode = TaskManagerReadonlyViewPatch.find(classNode, "getAllTasks", GET);
        List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
        CollisionGridPatch.need(methodNode.access == 1 && methodNode.tryCatchBlocks.isEmpty() && list.size() == 6 && CollisionGridPatch.type(list.get(0), 187, ARRAY) && list.get(1).getOpcode() == 89 && ShapePatch.v(list.get(2), 25, 0) && ShapePatch.f(list.get(3), 180, M, null, "Ljava/util/List;") && CollisionGridPatch.call(list.get(4), 183, ARRAY, "<init>", "(Ljava/util/Collection;)V") && list.get(5).getOpcode() == 176, "defensive-copy getter");
        String string = ((FieldInsnNode)list.get((int)3)).name;
        CollisionGridPatch.need(classNode.fields.stream().filter(fieldNode -> fieldNode.name.equals(string) && fieldNode.desc.equals("Ljava/util/List;") && (fieldNode.access & 0xA) == 2).count() == 1L, "backing list field");
        return string;
    }

    static List<Query> queries(ClassNode classNode) {
        ArrayList<Query> arrayList = new ArrayList<Query>();
        HashSet<String> hashSet = new HashSet<String>();
        int n = 0;
        for (MethodNode methodNode : classNode.methods) {
            String string;
            List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
            long l = ShapePatch.count(list, abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getAllTasks", GET));
            if (l == 0L) continue;
            CollisionGridPatch.need(l == 1L, "one snapshot per caller");
            if (methodNode.desc.equals("(F)V")) {
                ++n;
                continue;
            }
            boolean bl = methodNode.desc.equals("(Lcom/fs/starfarer/combat/tasks/CombatTask$CombatTaskType;)Z");
            CollisionGridPatch.need((bl || methodNode.desc.equals("()Z")) && methodNode.access == 1 && methodNode.tryCatchBlocks.isEmpty(), "query signature");
            int n2 = bl ? 2 : 1;
            int n3 = n2 + 1;
            CollisionGridPatch.need((list.size() == 21 || list.size() == 27) && ShapePatch.v(list.get(0), 25, 0) && ShapePatch.f(list.get(1), 180, classNode.name, null, "Lcom/fs/starfarer/combat/tasks/CombatTaskManager;") && CollisionGridPatch.call(list.get(2), 182, M, "getAllTasks", GET) && CollisionGridPatch.call(list.get(3), 185, LIST, "iterator", "()Ljava/util/Iterator;") && ShapePatch.v(list.get(4), 58, n3) && ShapePatch.v(list.get(6), 25, n3) && CollisionGridPatch.call(list.get(7), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;") && CollisionGridPatch.type(list.get(8), 192, T) && ShapePatch.v(list.get(9), 58, n2) && ShapePatch.v(list.get(10), 25, n2) && TaskManagerReadonlyViewPatch.isTaskGetter(list.get(11), "()Lcom/fs/starfarer/combat/tasks/CombatTask$CombatTaskType;"), "query head/type getter");
            if (bl) {
                CollisionGridPatch.need(ShapePatch.v(list.get(12), 25, 1), "type arg");
                string = list.size() == 21 ? "type" : "unfilled";
            } else {
                CollisionGridPatch.need(ShapePatch.f(list.get(12), 178, E, null, ET) && list.size() == 27, "fixed enum load");
                string = ((FieldInsnNode)list.get((int)12)).name;
                CollisionGridPatch.need(string.equals("STRIKE") || string.equals("STRIKE_FORCE"), "known fixed enum");
            }
            int n4 = list.size() - 5;
            CollisionGridPatch.need(ShapePatch.jumps(list.get(5), 167, list.get(n4)) && ShapePatch.jumps(list.get(13), 166, list.get(n4)) && list.get(n4 - 2).getOpcode() == 4 && list.get(n4 - 1).getOpcode() == 172 && ShapePatch.v(list.get(n4), 25, n3) && CollisionGridPatch.call(list.get(n4 + 1), 185, "java/util/Iterator", "hasNext", "()Z") && ShapePatch.jumps(list.get(n4 + 2), 154, list.get(6)) && list.get(n4 + 3).getOpcode() == 3 && list.get(n4 + 4).getOpcode() == 172, "exact query branches");
            if (list.size() == 27) {
                CollisionGridPatch.need(ShapePatch.v(list.get(14), 25, n2) && TaskManagerReadonlyViewPatch.isTaskGetter(list.get(15), "()F") && ShapePatch.v(list.get(16), 25, n2) && TaskManagerReadonlyViewPatch.isTaskGetter(list.get(17), "()F") && list.get(18).getOpcode() == 150 && ShapePatch.jumps(list.get(19), 156, list.get(n4)), "exact float test");
            }
            CollisionGridPatch.need(hashSet.add(string), "unique query kind");
            arrayList.add(new Query(methodNode, (FieldInsnNode)list.get(1), list.subList(10, n4)));
        }
        CollisionGridPatch.need(n == 1 && arrayList.size() == 4, "four queries and one untouched advance");
        return arrayList;
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    static boolean isTaskGetter(AbstractInsnNode abstractInsnNode, String string) {
        if (!(abstractInsnNode instanceof MethodInsnNode)) return false;
        MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
        if (!CollisionGridPatch.call(abstractInsnNode, 182, T, methodInsnNode.name, string)) return false;
        return true;
    }

    static void pureGetters(ClassNode classNode, List<Query> list) {
        CollisionGridPatch.need(T.equals(classNode.name), "task resource owner");
        for (Query query : list) {
            for (AbstractInsnNode abstractInsnNode : query.predicate) {
                if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
                MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
                MethodNode methodNode = TaskManagerReadonlyViewPatch.find(classNode, methodInsnNode.name, methodInsnNode.desc);
                List<AbstractInsnNode> list2 = CollisionGridPatch.ops(methodNode);
                String string = Type.getReturnType(methodInsnNode.desc).getDescriptor();
                CollisionGridPatch.need(methodNode.access == 1 && methodNode.tryCatchBlocks.isEmpty() && list2.size() == 3 && ShapePatch.v(list2.get(0), 25, 0) && ShapePatch.f(list2.get(1), 180, T, null, string) && list2.get(2).getOpcode() == (string.equals("F") ? 174 : 176), "task pure field getter");
            }
        }
    }

    private static void original(ClassNode classNode) {
        if (M.equals(classNode.name)) {
            TaskManagerReadonlyViewPatch.backing(classNode);
            CollisionGridPatch.need(classNode.methods.stream().noneMatch(methodNode -> methodNode.name.equals(VIEW)), " accessor reserved");
        } else if (TaskManagerReadonlyViewPatch.callerName(classNode.name)) {
            TaskManagerReadonlyViewPatch.queries(classNode);
        } else {
            throw new CollisionGridPatch.Drift("unexpected class");
        }
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        try {
            TaskManagerReadonlyViewPatch.original(classNode);
            return MatchPlan.hit(ID, "Verified defensive copy and four pure task queries");
        }
        catch (CollisionGridPatch.Drift | IndexOutOfBoundsException runtimeException) {
            return MatchPlan.miss("task-manager-readonly-view: " + runtimeException.getMessage());
        }
    }

    static ClassNode read(ClassLoader classLoader, String string) throws IOException {
        try (InputStream inputStream = classLoader == null ? ClassLoader.getSystemResourceAsStream(string + ".class") : classLoader.getResourceAsStream(string + ".class");){
            if (inputStream == null) {
                throw new IOException("missing " + string);
            }
            ClassNode classNode = BytecodeChecks.read(inputStream.readAllBytes());
            return classNode;
        }
    }

    @Override
    public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        try {
            VersionProfile versionProfile = VersionProfile.detect(classLoader);
            CollisionGridPatch.need(versionProfile != VersionProfile.UNKNOWN, "unknown core symbols");
            String string = TaskManagerReadonlyViewPatch.companion(versionProfile.isRc10());
            CollisionGridPatch.need(M.equals(classNode.name) || string.equals(classNode.name), "defining loader/profile mismatch");
            ClassNode classNode2 = M.equals(classNode.name) ? classNode : TaskManagerReadonlyViewPatch.read(classLoader, M);
            ClassNode classNode3 = string.equals(classNode.name) ? classNode : TaskManagerReadonlyViewPatch.read(classLoader, string);
            CollisionGridPatch.need(M.equals(classNode2.name) && string.equals(classNode3.name), "dependency owners");
            TaskManagerReadonlyViewPatch.original(classNode2);
            TaskManagerReadonlyViewPatch.pureGetters(TaskManagerReadonlyViewPatch.read(classLoader, T), TaskManagerReadonlyViewPatch.queries(classNode3));
            return matchPlan;
        }
        catch (IOException | RuntimeException exception) {
            return MatchPlan.miss("task-manager-readonly-view: " + exception.getMessage());
        }
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        if (M.equals(classNode.name)) {
            MethodNode methodNode = new MethodNode(4097, VIEW, GET, null, null);
            methodNode.instructions.add(ShapePatch.seq(ShapePatch.ld(0), ShapePatch.fld(180, M, TaskManagerReadonlyViewPatch.backing(classNode), "Ljava/util/List;"), new InsnNode(176)));
            classNode.methods.add(methodNode);
        } else {
            for (Query query : TaskManagerReadonlyViewPatch.queries(classNode)) {
                TaskManagerReadonlyViewPatch.prepend(query);
            }
        }
    }

    private static void prepend(Query query) {
        MethodNode methodNode = query.method;
        int n = methodNode.maxLocals++;
        int n2 = methodNode.maxLocals++;
        int n3 = methodNode.maxLocals++;
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        LabelNode labelNode4 = new LabelNode();
        LabelNode labelNode5 = new LabelNode();
        LabelNode labelNode6 = new LabelNode();
        LabelNode labelNode7 = new LabelNode();
        LabelNode labelNode8 = new LabelNode();
        FieldInsnNode fieldInsnNode = query.manager;
        InsnList insnList = ShapePatch.seq(ShapePatch.ld(0), ShapePatch.fld(180, fieldInsnNode.owner, fieldInsnNode.name, fieldInsnNode.desc), new InsnNode(89), new VarInsnNode(58, n), new JumpInsnNode(198, labelNode3), ShapePatch.ld(n), new MethodInsnNode(182, OBJ, "getClass", CLASS, false), new LdcInsnNode(Type.getObjectType(M)), new JumpInsnNode(166, labelNode3), ShapePatch.ld(n), labelNode7, new MethodInsnNode(182, M, VIEW, GET, false), labelNode8, new VarInsnNode(58, n), ShapePatch.ld(n), new JumpInsnNode(198, labelNode3), ShapePatch.ld(n), new MethodInsnNode(182, OBJ, "getClass", CLASS, false), new LdcInsnNode(Type.getObjectType(ARRAY)), new JumpInsnNode(166, labelNode3), ShapePatch.ld(n), ShapePatch.iface(LIST, "size", "()I"), new VarInsnNode(54, n3), new InsnNode(3), new VarInsnNode(54, n2), labelNode, ShapePatch.ld(n), ShapePatch.iface(LIST, "size", "()I"), new VarInsnNode(21, n3), new JumpInsnNode(160, labelNode3), new VarInsnNode(21, n2), new VarInsnNode(21, n3), new JumpInsnNode(162, labelNode2), ShapePatch.ld(n), new VarInsnNode(21, n2), labelNode5, ShapePatch.iface(LIST, "get", "(I)Ljava/lang/Object;"), labelNode6, new VarInsnNode(58, n3 + 1));
        ++methodNode.maxLocals;
        int n4 = methodNode.desc.equals("()Z") ? 1 : 2;
        insnList.add(ShapePatch.seq(ShapePatch.ld(n3 + 1), new JumpInsnNode(198, labelNode3), ShapePatch.ld(n3 + 1), new MethodInsnNode(182, OBJ, "getClass", CLASS, false), new LdcInsnNode(Type.getObjectType(T)), new JumpInsnNode(166, labelNode3), ShapePatch.ld(n3 + 1), new TypeInsnNode(192, T), new VarInsnNode(58, n4)));
        LabelNode labelNode9 = new LabelNode();
        HashMap<LabelNode, LabelNode> hashMap = new HashMap<LabelNode, LabelNode>();
        for (AbstractInsnNode abstractInsnNode : query.predicate) {
            if (abstractInsnNode instanceof JumpInsnNode) {
                JumpInsnNode jumpInsnNode = (JumpInsnNode)abstractInsnNode;
                hashMap.put(jumpInsnNode.label, labelNode9);
            }
            insnList.add(abstractInsnNode.clone(hashMap));
        }
        insnList.add(ShapePatch.seq(labelNode9, new IincInsnNode(n2, 1), new JumpInsnNode(167, labelNode), labelNode2, new InsnNode(3), new InsnNode(172), labelNode4, new InsnNode(87), labelNode3));
        methodNode.instructions.insert(insnList);
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(labelNode7, labelNode8, labelNode4, "java/lang/NoSuchMethodError"));
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(labelNode5, labelNode6, labelNode4, "java/lang/IndexOutOfBoundsException"));
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        try {
            if (M.equals(classNode.name)) {
                MethodNode methodNode2 = TaskManagerReadonlyViewPatch.find(classNode, VIEW, GET);
                List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode2);
                return methodNode2.access == 4097 && methodNode2.tryCatchBlocks.isEmpty() && list.size() == 3 && ShapePatch.v(list.get(0), 25, 0) && ShapePatch.f(list.get(1), 180, M, TaskManagerReadonlyViewPatch.backing(classNode), "Ljava/util/List;") && list.get(2).getOpcode() == 176;
            }
            return classNode.methods.stream().filter(methodNode -> ShapePatch.count(CollisionGridPatch.ops(methodNode), abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, VIEW, GET)) == 1L && ShapePatch.count(CollisionGridPatch.ops(methodNode), abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 182, M, "getAllTasks", GET)) == 1L && ShapePatch.count(CollisionGridPatch.ops(methodNode), abstractInsnNode -> CollisionGridPatch.call(abstractInsnNode, 185, LIST, "get", "(I)Ljava/lang/Object;")) == 1L && methodNode.tryCatchBlocks.size() == 2 && methodNode.tryCatchBlocks.get((int)1).type.equals("java/lang/IndexOutOfBoundsException") && methodNode.tryCatchBlocks.get((int)0).type.equals("java/lang/NoSuchMethodError")).count() == 4L;
        }
        catch (RuntimeException runtimeException) {
            return false;
        }
    }

    @Override
    public boolean postVerify(ClassNode classNode, ClassNode classNode2) {
        if (!this.postVerify(classNode2) || classNode.fields.size() != classNode2.fields.size()) {
            return false;
        }
        if (M.equals(classNode.name)) {
            return classNode.methods.size() + 1 == classNode2.methods.size() && ShapePatch.mapCode(TaskManagerReadonlyViewPatch.find(classNode, "getAllTasks", GET)).equals(ShapePatch.mapCode(TaskManagerReadonlyViewPatch.find(classNode2, "getAllTasks", GET)));
        }
        if (classNode.methods.size() != classNode2.methods.size()) {
            return false;
        }
        return TaskManagerReadonlyViewPatch.queries(classNode).stream().allMatch(query -> {
            MethodNode methodNode = TaskManagerReadonlyViewPatch.find(classNode2, query.method.name, query.method.desc);
            List<AbstractInsnNode> list = CollisionGridPatch.ops(methodNode);
            List<AbstractInsnNode> list2 = CollisionGridPatch.ops(query.method);
            return list.size() > list2.size() && list.subList(list.size() - list2.size(), list.size()).stream().map(AbstractInsnNode::getOpcode).toList().equals(list2.stream().map(AbstractInsnNode::getOpcode).toList());
        });
    }

    record Query(MethodNode method, FieldInsnNode manager, List<AbstractInsnNode> predicate) {
    }
}

