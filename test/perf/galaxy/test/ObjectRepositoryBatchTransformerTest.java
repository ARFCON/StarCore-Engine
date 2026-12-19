package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.ObjectRepositoryBatchTransformer;
import perf.galaxy.combat.BatchRemovable;
import perf.galaxy.combat.ObjectRepositoryBatchCompactor;

public final class ObjectRepositoryBatchTransformerTest {
    private static final String OWNER = "com/fs/util/container/repo/ObjectRepository";
    private static final String BATCH = "perf/galaxy/combat/BatchRemovable";
    private static final String COMPACTOR = "perf/galaxy/combat/ObjectRepositoryBatchCompactor";
    private static final String FIELD = "ssoptimizer$compactor";
    private static final String SCENARIO =
            "perf/galaxy/test/ObjectRepositoryBatchTransformerTest$RepositoryScenario";

    private ObjectRepositoryBatchTransformerTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("object repository batch: compactor defers and compacts", ObjectRepositoryBatchTransformerTest::compactor);
        runner.run("object repository batch: transformer hooks and idempotency", ObjectRepositoryBatchTransformerTest::shape);
        runner.run("object repository batch: patched repository behavior", ObjectRepositoryBatchTransformerTest::behavior);
    }

    private static void compactor() {
        final ObjectRepositoryBatchCompactor compactor = new ObjectRepositoryBatchCompactor();
        check(!compactor.isBatchActive() && compactor.batchDepth() == 0, "initial state");
        expectIllegal(new Runnable() {
            @Override
            public void run() {
                compactor.deferRemove(new ArrayList<String>(), "x");
            }
        });
        final List<String> a = new ArrayList<String>(Arrays.asList("a", "b", "c", "d"));
        final List<String> b = new ArrayList<String>(Arrays.asList("b", "a", "d"));
        compactor.beginBatchRemove();
        compactor.beginBatchRemove();
        check(compactor.isBatchActive() && compactor.batchDepth() == 2, "nested begin");
        compactor.deferRemove(a, "b");
        compactor.deferRemove(a, "d");
        compactor.deferRemove(b, "d");
        check(a.size() == 4 && b.size() == 3, "deferred removes leave lists unchanged");
        compactor.compactIfDirty(a);
        check(a.equals(Arrays.asList("a", "c")) && b.size() == 3, "compact dirty list only");
        compactor.endBatchRemove();
        check(compactor.batchDepth() == 1 && b.size() == 3, "inner end keeps batching");
        compactor.endBatchRemove();
        check(!compactor.isBatchActive() && b.equals(Collections.singletonList("a")), "end compacts all");
        reAddAndClear(compactor);
        foreignThread(compactor);
    }

    private static void reAddAndClear(final ObjectRepositoryBatchCompactor compactor) {
        compactor.beginBatchRemove();
        final List<String> c = new ArrayList<String>(Arrays.asList("x", "y", "z"));
        compactor.deferRemove(c, "y");
        compactor.beforeAdd("unrelated");
        check(c.size() == 3, "unrelated add keeps deferral");
        compactor.beforeAdd("y");
        check(c.equals(Arrays.asList("x", "z")), "pending re-add flushes");
        c.add("y");
        check(c.equals(Arrays.asList("x", "z", "y")), "re-added item appended");
        compactor.endBatchRemove();
        compactor.beginBatchRemove();
        final List<String> d = new ArrayList<String>(Arrays.asList("1", "2"));
        compactor.deferRemove(d, "1");
        compactor.onClear();
        compactor.endBatchRemove();
        check(d.equals(Arrays.asList("1", "2")), "onClear drops pending state");
    }

    private static void foreignThread(final ObjectRepositoryBatchCompactor compactor) {
        final List<String> list = new ArrayList<String>(Arrays.asList("p", "q"));
        compactor.beginBatchRemove();
        final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
        final Thread other = new Thread(new Runnable() {
            @Override
            public void run() {
                foreignChecks(compactor, list, failure);
            }
        });
        other.start();
        join(other, failure);
        compactor.endBatchRemove();
        check(failure.get() == null, "foreign guards: " + failure.get());
        check(!compactor.isBatchActive(), "idle after end");
    }

    private static void foreignChecks(final ObjectRepositoryBatchCompactor compactor, final List<String> list,
                                      final AtomicReference<Throwable> failure) {
        check(!compactor.isBatchActive(), "foreign thread inactive");
        try {
            compactor.deferRemove(list, "p");
            failure.set(new AssertionError("foreign defer allowed"));
        } catch (final IllegalStateException expected) {
            // expected
        }
        try {
            compactor.endBatchRemove();
            failure.set(new AssertionError("foreign end allowed"));
        } catch (final IllegalStateException expected) {
            // expected
        }
        try {
            compactor.beginBatchRemove();
            failure.set(new AssertionError("foreign begin allowed"));
        } catch (final IllegalStateException expected) {
            // expected
        }
    }
    private static void shape() {
        final byte[] original = readClassBytes(OWNER);
        final byte[] patched = ObjectRepositoryBatchTransformer.patch(original);
        check(patched != null, "ObjectRepository not patched");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains(BATCH), "BatchRemovable missing");
        final FieldNode field = field(node, FIELD);
        check(field != null && "Lperf/galaxy/combat/ObjectRepositoryBatchCompactor;".equals(field.desc),
                "compactor field descriptor");
        check((field.access & Opcodes.ACC_TRANSIENT) != 0 && (field.access & Opcodes.ACC_VOLATILE) != 0,
                "compactor transient volatile");
        check(method(node, "ssoptimizer$beginBatchRemove", "()V") != null, "begin method");
        check(method(node, "ssoptimizer$endBatchRemove", "()V") != null, "end method");
        check(method(node, "ssoptimizer$removeFromList", "(Ljava/util/List;Ljava/lang/Object;)Z") != null,
                "remove helper method");
        check(calls(method(node, "add", "(Ljava/lang/Object;)Z"), COMPACTOR, "beforeAddIfPresent") == 1,
                "add head hook");
        check(calls(method(node, "getList", "(Ljava/lang/Class;)Ljava/util/List;"),
                COMPACTOR, "compactIfDirtyIfPresent") == 1, "getList return hook");
        check(calls(method(node, "clear", "()V"), COMPACTOR, "onClearIfPresent") == 1, "clear head hook");
        check(calls(method(node, "remove", "(Ljava/lang/Object;)Z"), OWNER, "ssoptimizer$removeFromList") == 1,
                "remove redirect");
        check(ObjectRepositoryBatchTransformer.patch(patched) == null, "patched class ignored");
        check(ObjectRepositoryBatchTransformer.patch(readClassBytes(
                "perf/galaxy/test/ObjectRepositoryBatchTransformerTest")) == null, "unrelated class ignored");
    }

    private static void behavior() {
        try {
            final IsolatedLoader loader = new IsolatedLoader(ObjectRepositoryBatchTransformerTest.class.getClassLoader());
            loader.define(OWNER, ObjectRepositoryBatchTransformer.patch(readClassBytes(OWNER)));
            defineScenario(loader, SCENARIO);
            final Runnable scenario = (Runnable) loader.loadClass(SCENARIO.replace('/', '.'))
                    .getDeclaredConstructor().newInstance();
            scenario.run();
        } catch (final AssertionError failure) {
            throw failure;
        } catch (final Exception failure) {
            throw new AssertionError(failure);
        }
    }

    @SuppressWarnings("unchecked")
    public static final class RepositoryScenario implements Runnable {
        public RepositoryScenario() {
        }

        @Override
        public void run() {
            final com.fs.util.container.repo.ObjectRepository repo =
                    new com.fs.util.container.repo.ObjectRepository();
            final int[] added = new int[1];
            final int[] removed = new int[1];
            repo.setListener(new com.fs.util.container.repo.ObjectRepository.o() {
                @Override
                public void objectAdded(final Object object) {
                    added[0]++;
                }

                @Override
                public void objectRemoved(final Object object) {
                    removed[0]++;
                }
            });
            check(repo.add("a") && repo.add("b") && repo.add("c") && repo.add("d"), "adds");
            check(!repo.add("b") && added[0] == 4, "duplicate add and listener");
            final List<Object> all = repo.getList(Object.class);
            check(all.equals(Arrays.asList("a", "b", "c", "d")), "initial order");
            batchFlow(repo, all, removed);
            clearAndForeignRead(repo);
        }

        private static void batchFlow(final com.fs.util.container.repo.ObjectRepository repo,
                                      final List<Object> all, final int[] removed) {
            final BatchRemovable batch = (BatchRemovable) repo;
            batch.ssoptimizer$beginBatchRemove();
            check(repo.remove("b") && repo.remove("d"), "batch removes");
            check(removed[0] == 2 && !repo.contains("b") && !repo.contains("d"), "membership immediate");
            check(all.equals(Arrays.asList("a", "b", "c", "d")), "list removal deferred");
            check(repo.getList(Object.class) == all && all.equals(Arrays.asList("a", "c")), "read compacts");
            check(repo.remove("a"), "remove a in batch");
            check(repo.add("a") && repo.getList(Object.class).equals(Arrays.asList("c", "a")),
                    "re-add flushes then appends");
            batch.ssoptimizer$endBatchRemove();
            batch.ssoptimizer$beginBatchRemove();
            check(repo.remove("c"), "remove c in batch");
            check(repo.getList(String.class).equals(Collections.singletonList("a")), "string list flushed");
            check(all.equals(Arrays.asList("c", "a")), "object list still deferred");
            batch.ssoptimizer$endBatchRemove();
            check(all.equals(Collections.singletonList("a")), "end compacts remaining lists");
            check(repo.remove("a") && !repo.remove("a") && !repo.contains("a") && all.isEmpty(),
                    "non-batch removal immediate");
        }

        private static void clearAndForeignRead(final com.fs.util.container.repo.ObjectRepository repo) {
            final BatchRemovable batch = (BatchRemovable) repo;
            clearDropsPending(repo, batch);
            foreignRead(repo, batch);
        }

        private static void clearDropsPending(final com.fs.util.container.repo.ObjectRepository repo,
                                              final BatchRemovable batch) {
            check(repo.add("x") && repo.add("y"), "add x y");
            batch.ssoptimizer$beginBatchRemove();
            check(repo.remove("x"), "remove x in batch");
            repo.clear();
            check(!repo.contains("x") && repo.getList(Object.class).isEmpty(), "clear drops pending");
            batch.ssoptimizer$endBatchRemove();
        }

        @SuppressWarnings("unchecked")
        private static void foreignRead(final com.fs.util.container.repo.ObjectRepository repo,
                                        final BatchRemovable batch) {
            check(repo.add("m") && repo.add("n"), "add m n");
            final List<Object> current = repo.getList(Object.class);
            batch.ssoptimizer$beginBatchRemove();
            check(repo.remove("m"), "remove m in batch");
            final Object[] seen = new Object[1];
            final Throwable[] failure = new Throwable[1];
            final Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        seen[0] = repo.getList(Object.class);
                    } catch (final Throwable failure0) {
                        failure[0] = failure0;
                    }
                }
            });
            reader.start();
            join(reader);
            check(failure[0] == null && seen[0] == current && current.equals(Arrays.asList("m", "n")),
                    "foreign read leaves dirty state");
            batch.ssoptimizer$endBatchRemove();
            check(current.equals(Collections.singletonList("n")), "end compacts after foreign read");
        }

        private static void join(final Thread thread) {
            try {
                thread.join();
            } catch (final InterruptedException failure) {
                throw new AssertionError(failure);
            }
        }
        private static void check(final boolean condition, final String message) {
            if (!condition) {
                throw new AssertionError(message);
            }
        }
    }

    private static final class IsolatedLoader extends ClassLoader {
        private final Map<String, Class<?>> defined = new HashMap<String, Class<?>>();

        IsolatedLoader(final ClassLoader parent) {
            super(parent);
        }

        Class<?> define(final String name, final byte[] bytes) {
            final String dotted = name.replace('/', '.');
            final Class<?> cls = defineClass(dotted, bytes, 0, bytes.length);
            defined.put(dotted, cls);
            return cls;
        }

        @Override
        protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            final Class<?> local = defined.get(name);
            if (local != null) {
                if (resolve) {
                    resolveClass(local);
                }
                return local;
            }
            return super.loadClass(name, resolve);
        }
    }

    private static void expectIllegal(final Runnable action) {
        try {
            action.run();
            throw new AssertionError("expected IllegalStateException");
        } catch (final IllegalStateException expected) {
            // expected
        }
    }

    private static void join(final Thread thread, final AtomicReference<Throwable> failure) {
        try {
            thread.join();
        } catch (final InterruptedException interrupted) {
            failure.set(interrupted);
        }
    }

    private static void defineScenario(final IsolatedLoader loader, final String internalName) {
        loader.define(internalName, readClassBytes(internalName));
        for (int i = 1; i <= 4; i++) {
            final String inner = internalName + "$" + i;
            final byte[] bytes = readOptionalClassBytes(inner);
            if (bytes != null) {
                loader.define(inner, bytes);
            }
        }
    }

    private static byte[] readOptionalClassBytes(final String internalName) {
        try (InputStream in = ObjectRepositoryBatchTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            return in == null ? null : in.readAllBytes();
        } catch (final IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = ObjectRepositoryBatchTransformerTest.class.getClassLoader()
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

    private static FieldNode field(final ClassNode node, final String name) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name)) {
                return field;
            }
        }
        return null;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static int calls(final MethodNode method, final String owner, final String name) {
        if (method == null) {
            return -1;
        }
        int count = 0;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name)) {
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
