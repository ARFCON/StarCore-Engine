package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.CombatEngineMembershipTransformer;
import perf.galaxy.combat.BatchRemovable;
import perf.galaxy.combat.CombatEngineMembershipHost;
import perf.galaxy.combat.CombatEngineMembershipSupport;
import perf.galaxy.index.FastContainsArrayList;

public final class CombatEngineMembershipTransformerTest {
    private static final String OWNER = "com/fs/starfarer/combat/CombatEngine";
    private static final String HOST = "perf/galaxy/combat/CombatEngineMembershipHost";
    private static final String SUPPORT = "perf/galaxy/combat/CombatEngineMembershipSupport";
    private static final String LIST_DESC = "Ljava/util/List;";
    private static final String OBJECTS_DESC = "Lcom/fs/util/container/repo/ObjectRepository;";
    private static final String RENDERER_DESC = "Lcom/fs/graphics/LayeredRenderer;";
    // Obfuscated field names in the 0.98a-RC8 starfarer_obf.jar.
    private static final String OBJECTS_TO_ADD = "\u00d8O0000";
    private static final String OBJECTS_TO_REMOVE = "while.Object";
    private static final String FIGHTERS = "null.String";
    private static final String OBJECTS = "\u00d6\u00d30000";
    private static final String RENDERER = "new.Object";

    private CombatEngineMembershipTransformerTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("combat engine membership: support lists and batch scopes", CombatEngineMembershipTransformerTest::support);
        runner.run("combat engine membership: transformer rewrites fields and executeRemoves", CombatEngineMembershipTransformerTest::shape);
    }

    private static void support() {
        fastLists();
        basicBatch();
        nonBatchable();
        exceptionPaths();
        chainIteration();
    }

    private static void fastLists() {
        check(CombatEngineMembershipSupport.toFastList(null) instanceof FastContainsArrayList, "null list");
        check(CombatEngineMembershipSupport.toFastList(new ArrayList<Object>()) instanceof FastContainsArrayList,
                "empty list");
        final List<Object> source = new ArrayList<Object>(Arrays.asList("a", null, "a", "b"));
        final List<Object> fast = CombatEngineMembershipSupport.toFastList(source);
        check(fast instanceof FastContainsArrayList && fast.equals(source), "copy preserves order and duplicates");
        check(fast.contains("a") && fast.contains(null) && fast.contains("b"), "fast contains");
        check(CombatEngineMembershipSupport.toFastList(fast) == fast, "already fast list unchanged");
        source.add("c");
        check(!fast.contains("c"), "copy is independent");
    }

    private static void basicBatch() {
        final FakeHost host = new FakeHost();
        host.objects = new FakeContainer("repo", host.log);
        host.renderer = new FakeContainer("renderer", host.log);
        host.pending.addAll(Arrays.asList("a", "b", "c"));
        CombatEngineMembershipSupport.executeRemoves(host);
        check(host.pending.isEmpty(), "pending cleared");
        check(host.log.equals(Arrays.asList("begin:repo", "begin:renderer", "remove:a", "remove:b",
                "remove:c", "end:renderer", "end:repo")), "batch order: " + host.log);
    }

    private static void nonBatchable() {
        final FakeHost one = new FakeHost();
        one.objects = new FakeContainer("repo", one.log);
        one.renderer = new Object();
        one.pending.add("a");
        one.pending.add("b");
        CombatEngineMembershipSupport.executeRemoves(one);
        check(one.log.equals(Arrays.asList("begin:repo", "remove:a", "remove:b", "end:repo")),
                "single batchable source: " + one.log);
        final FakeHost single = new FakeHost();
        single.objects = new FakeContainer("repo", single.log);
        single.renderer = new FakeContainer("renderer", single.log);
        single.pending.add("a");
        CombatEngineMembershipSupport.executeRemoves(single);
        check(single.log.equals(Collections.singletonList("remove:a")), "single item no batch: " + single.log);
    }

    private static void exceptionPaths() {
        final FakeHost beginFail = new FakeHost();
        beginFail.objects = new FakeContainer("repo", beginFail.log);
        final FakeContainer renderer1 = new FakeContainer("renderer", beginFail.log);
        renderer1.throwOnBegin = true;
        beginFail.renderer = renderer1;
        beginFail.pending.addAll(Arrays.asList("a", "b"));
        expectIllegal(beginFail);
        check(beginFail.log.equals(Arrays.asList("begin:repo", "begin:renderer", "end:repo")),
                "renderer begin failure: " + beginFail.log);
        final FakeHost removeFail = new FakeHost();
        removeFail.objects = new FakeContainer("repo", removeFail.log);
        removeFail.renderer = new FakeContainer("renderer", removeFail.log);
        removeFail.throwOnRemove = true;
        removeFail.pending.addAll(Arrays.asList("a", "b"));
        expectIllegal(removeFail);
        check(removeFail.log.equals(Arrays.asList("begin:repo", "begin:renderer", "remove:a",
                "end:renderer", "end:repo")), "remove failure: " + removeFail.log);
        final FakeHost endFail = new FakeHost();
        endFail.objects = new FakeContainer("repo", endFail.log);
        final FakeContainer renderer3 = new FakeContainer("renderer", endFail.log);
        renderer3.throwOnEnd = true;
        endFail.renderer = renderer3;
        endFail.pending.addAll(Arrays.asList("a", "b"));
        expectIllegal(endFail);
        check(endFail.log.equals(Arrays.asList("begin:repo", "begin:renderer", "remove:a", "remove:b",
                "end:renderer", "end:repo")), "end failure: " + endFail.log);
    }

    private static void chainIteration() {
        final FakeHost host = new FakeHost();
        host.objects = new FakeContainer("repo", host.log);
        host.renderer = new FakeContainer("renderer", host.log);
        host.addOnRemove = true;
        host.pending.addAll(Arrays.asList("chain", "x"));
        CombatEngineMembershipSupport.executeRemoves(host);
        check(host.log.equals(Arrays.asList("begin:repo", "begin:renderer", "remove:chain", "remove:x",
                "end:renderer", "end:repo", "remove:later")), "re-populated iteration: " + host.log);
    }

    private static void shape() {
        final byte[] original = readClassBytes(OWNER);
        final byte[] patched = CombatEngineMembershipTransformer.patch(original);
        check(patched != null, "CombatEngine not patched");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains(HOST), "membership host interface missing");
        check(method(node, "ssoptimizer$getObjectsToRemove", "()" + LIST_DESC) != null, "pending getter");
        check(method(node, "ssoptimizer$getObjects", "()Ljava/lang/Object;") != null, "objects getter");
        check(method(node, "ssoptimizer$getRenderer", "()Ljava/lang/Object;") != null, "renderer getter");
        check(method(node, "ssoptimizer$removeObjectFromEngine", "(Ljava/lang/Object;)V") != null,
                "remove bridge");
        checkConstructor(node);
        checkHostMethods(node);
        checkExecuteRemoves(node);
        check(CombatEngineMembershipTransformer.patch(patched) == null, "patched class ignored");
        check(CombatEngineMembershipTransformer.patch(readClassBytes(
                "perf/galaxy/test/CombatEngineMembershipTransformerTest")) == null, "unrelated class ignored");
        check(new CombatEngineMembershipTransformer().transform(null, OWNER, null, null, original) == null,
                "agent path must skip CombatEngine (illegal field names)");
    }

    private static void checkConstructor(final ClassNode node) {
        final MethodNode ctor = method(node, "<init>", "()V");
        check(ctor != null, "constructor missing");
        check(calls(ctor, SUPPORT, "toFastList", "(Ljava/util/List;)Ljava/util/List;") == 3,
                "constructor list replacements");
        check(fieldRefs(ctor, Opcodes.GETFIELD, OBJECTS_TO_ADD, LIST_DESC) == 1, "objectsToAdd hook");
        check(fieldRefs(ctor, Opcodes.GETFIELD, OBJECTS_TO_REMOVE, LIST_DESC) == 1, "objectsToRemove hook");
        check(fieldRefs(ctor, Opcodes.GETFIELD, FIGHTERS, LIST_DESC) == 1, "fighters hook");
    }

    private static void checkHostMethods(final ClassNode node) {
        check(fieldRefs(method(node, "ssoptimizer$getObjectsToRemove", "()" + LIST_DESC),
                Opcodes.GETFIELD, OBJECTS_TO_REMOVE, LIST_DESC) == 1, "pending getter field");
        check(fieldRefs(method(node, "ssoptimizer$getObjects", "()Ljava/lang/Object;"),
                Opcodes.GETFIELD, OBJECTS, OBJECTS_DESC) == 1, "objects getter field");
        check(fieldRefs(method(node, "ssoptimizer$getRenderer", "()Ljava/lang/Object;"),
                Opcodes.GETFIELD, RENDERER, RENDERER_DESC) == 1, "renderer getter field");
        check(calls(method(node, "ssoptimizer$removeObjectFromEngine", "(Ljava/lang/Object;)V"),
                OWNER, "o00000", "(Ljava/lang/Object;)V") == 1, "remove bridge target");
    }

    private static void checkExecuteRemoves(final ClassNode node) {
        final MethodNode execute = method(node, "executeRemoves", "()V");
        check(execute != null, "executeRemoves missing");
        check(calls(execute, SUPPORT, "executeRemoves", "(L" + HOST + ";)V") == 1,
                "executeRemoves delegate");
        check(calls(execute, OWNER, "o00000", "(Ljava/lang/Object;)V") == 0, "original remove loop replaced");
        check(hasField(node, OBJECTS_TO_ADD, LIST_DESC) && hasField(node, OBJECTS_TO_REMOVE, LIST_DESC)
                && hasField(node, FIGHTERS, LIST_DESC) && hasField(node, OBJECTS, OBJECTS_DESC)
                && hasField(node, RENDERER, RENDERER_DESC), "fields preserved");
    }

    private static void expectIllegal(final CombatEngineMembershipHost host) {
        try {
            CombatEngineMembershipSupport.executeRemoves(host);
            throw new AssertionError("expected IllegalStateException");
        } catch (final IllegalStateException expected) {
            // expected
        }
    }

    private static final class FakeContainer implements BatchRemovable {
        private final String tag;
        private final List<String> log;
        private boolean throwOnBegin;
        private boolean throwOnEnd;

        FakeContainer(final String tag, final List<String> log) {
            this.tag = tag;
            this.log = log;
        }

        @Override
        public void ssoptimizer$beginBatchRemove() {
            log.add("begin:" + tag);
            if (throwOnBegin) {
                throw new IllegalStateException("begin " + tag);
            }
        }

        @Override
        public void ssoptimizer$endBatchRemove() {
            log.add("end:" + tag);
            if (throwOnEnd) {
                throw new IllegalStateException("end " + tag);
            }
        }
    }

    private static final class FakeHost implements CombatEngineMembershipHost {
        private final List<Object> pending = new ArrayList<Object>();
        private final List<String> log = new ArrayList<String>();
        private Object objects;
        private Object renderer;
        private boolean throwOnRemove;
        private boolean addOnRemove;

        @Override
        public List<Object> ssoptimizer$getObjectsToRemove() {
            return pending;
        }

        @Override
        public Object ssoptimizer$getObjects() {
            return objects;
        }

        @Override
        public Object ssoptimizer$getRenderer() {
            return renderer;
        }

        @Override
        public void ssoptimizer$removeObjectFromEngine(final Object object) {
            log.add("remove:" + object);
            if (throwOnRemove) {
                throw new IllegalStateException("remove");
            }
            if (addOnRemove && "chain".equals(object)) {
                pending.add("later");
            }
        }
    }

    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = CombatEngineMembershipTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("missing class resource: " + internalName);
            }
            return in.readAllBytes();
        } catch (final IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static ClassNode parse(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static boolean hasField(final ClassNode node, final String name, final String desc) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static int calls(final MethodNode method, final String owner, final String name, final String desc) {
        if (method == null) {
            return -1;
        }
        int count = 0;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc)) {
                count++;
            }
        }
        return count;
    }

    private static int fieldRefs(final MethodNode method, final int opcode, final String name,
                                 final String desc) {
        if (method == null) {
            return -1;
        }
        int count = 0;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof FieldInsnNode)) {
                continue;
            }
            final FieldInsnNode field = (FieldInsnNode) insn;
            if (field.getOpcode() == opcode && OWNER.equals(field.owner) && name.equals(field.name)
                    && desc.equals(field.desc)) {
                count++;
            }
        }
        return count;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
