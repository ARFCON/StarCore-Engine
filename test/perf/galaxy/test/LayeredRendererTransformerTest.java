package perf.galaxy.test;

import com.fs.graphics.LayeredRenderable;
import com.fs.graphics.LayeredRenderer;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.LayeredRendererTransformer;
import perf.galaxy.combat.BatchRemovable;
import perf.galaxy.combat.LayeredRendererIndex;

public final class LayeredRendererTransformerTest {
    private static final String OWNER = "com/fs/graphics/LayeredRenderer";
    private static final String BATCH = "perf/galaxy/combat/BatchRemovable";
    private static final String INDEX = "perf/galaxy/combat/LayeredRendererIndex";
    private static final String INDEX_DESC = "Lperf/galaxy/combat/LayeredRendererIndex;";
    private static final String FIELD = "ssoptimizer$index";
    private static final String RENDERABLE = "Lcom/fs/graphics/LayeredRenderable;";
    private static final String SCENARIO = "perf/galaxy/test/LayeredRendererTransformerTest$RendererScenario";

    public enum TestLayer {
        FRONT, MIDDLE, BACK
    }

    public static final class TestRenderable implements LayeredRenderable<TestLayer, List<String>> {
        private final String id;
        private final EnumSet<TestLayer> activeLayers;

        public TestRenderable(final String id, final EnumSet<TestLayer> activeLayers) {
            this.id = id;
            this.activeLayers = activeLayers;
        }

        @Override
        public EnumSet<TestLayer> getActiveLayers() {
            return activeLayers;
        }

        @Override
        public void render(final TestLayer layer, final List<String> view) {
            if (view != null) {
                view.add(layer.name() + ":" + id);
            }
        }
    }

    private LayeredRendererTransformerTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("layered renderer: index add remove batch clear semantics", LayeredRendererTransformerTest::index);
        runner.run("layered renderer: transformer index field and hooks", LayeredRendererTransformerTest::shape);
        runner.run("layered renderer: patched renderer order and batching", LayeredRendererTransformerTest::behavior);
    }

    private static void index() {
        indexAddRemove();
        indexBatch();
        indexClear();
    }

    private static void indexAddRemove() {
        final Map<TestLayer, List<String>> layers = newLayers();
        final LayeredRendererIndex<TestLayer, String> index =
                new LayeredRendererIndex<TestLayer, String>(TestLayer.class);
        index.add("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE), layers);
        index.add("r2", EnumSet.of(TestLayer.FRONT), layers);
        index.add("r1", EnumSet.of(TestLayer.FRONT), layers);
        index.add("r3", EnumSet.of(TestLayer.BACK), layers);
        index.add("ignored", null, layers);
        index.add("ignored", EnumSet.noneOf(TestLayer.class), layers);
        check(layers.get(TestLayer.FRONT).equals(Arrays.asList("r1", "r2")), "front order and dedupe");
        check(layers.get(TestLayer.MIDDLE).equals(Collections.singletonList("r1")), "middle");
        check(layers.get(TestLayer.BACK).equals(Collections.singletonList("r3")), "back");
        index.remove("r2", layers);
        check(layers.get(TestLayer.FRONT).equals(Collections.singletonList("r1"))
                && layers.get(TestLayer.BACK).size() == 1, "remove only actual layer");
        index.remove("missing", layers);
        index.remove("r1", layers);
        check(layers.get(TestLayer.FRONT).isEmpty() && layers.get(TestLayer.MIDDLE).isEmpty()
                && layers.get(TestLayer.BACK).equals(Collections.singletonList("r3")), "remove all actual layers");
        indexBackfill();
    }

    private static void indexBackfill() {
        final Map<TestLayer, List<String>> pre = newLayers();
        pre.put(TestLayer.FRONT, new ArrayList<String>(Collections.singletonList("a")));
        pre.put(TestLayer.MIDDLE, new ArrayList<String>(Arrays.asList("a", "b")));
        final LayeredRendererIndex<TestLayer, String> backfilled =
                new LayeredRendererIndex<TestLayer, String>(TestLayer.class);
        backfilled.backfillFromLayers(pre);
        backfilled.add("a", EnumSet.of(TestLayer.FRONT), pre);
        check(pre.get(TestLayer.FRONT).equals(Collections.singletonList("a"))
                && pre.get(TestLayer.MIDDLE).equals(Arrays.asList("a", "b")), "backfill dedupes add");
        backfilled.remove("a", pre);
        check(pre.get(TestLayer.FRONT).isEmpty()
                && pre.get(TestLayer.MIDDLE).equals(Collections.singletonList("b")), "backfill remove");
    }

    private static void indexBatch() {
        final Map<TestLayer, List<String>> layers = newLayers();
        final LayeredRendererIndex<TestLayer, String> index =
                new LayeredRendererIndex<TestLayer, String>(TestLayer.class);
        index.add("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE), layers);
        index.add("r2", EnumSet.of(TestLayer.FRONT), layers);
        index.add("r3", EnumSet.of(TestLayer.BACK), layers);
        index.add("r4", EnumSet.of(TestLayer.FRONT), layers);
        index.beginBatchRemove();
        index.beginBatchRemove();
        index.remove("r1", layers);
        index.remove("r2", layers);
        index.remove("r3", layers);
        check(layers.get(TestLayer.FRONT).size() == 3 && layers.get(TestLayer.MIDDLE).size() == 1
                && layers.get(TestLayer.BACK).size() == 1, "batch removals deferred");
        index.flushLayerIfDirty(TestLayer.FRONT, layers);
        check(layers.get(TestLayer.FRONT).equals(Collections.singletonList("r4"))
                && layers.get(TestLayer.MIDDLE).size() == 1, "flush single dirty layer");
        index.endBatchRemove(layers);
        check(layers.get(TestLayer.MIDDLE).size() == 1, "inner end keeps dirty layers");
        index.endBatchRemove(layers);
        check(layers.get(TestLayer.MIDDLE).isEmpty() && layers.get(TestLayer.BACK).isEmpty(),
                "end compacts all dirty layers");
        indexReAddAndForeign();
    }

    private static void indexReAddAndForeign() {
        final Map<TestLayer, List<String>> readd = newLayers();
        final LayeredRendererIndex<TestLayer, String> second =
                new LayeredRendererIndex<TestLayer, String>(TestLayer.class);
        second.add("a", EnumSet.of(TestLayer.FRONT), readd);
        second.add("b", EnumSet.of(TestLayer.FRONT), readd);
        second.beginBatchRemove();
        second.remove("a", readd);
        second.add("a", EnumSet.of(TestLayer.FRONT), readd);
        check(readd.get(TestLayer.FRONT).equals(Arrays.asList("b", "a")), "re-add flushes then appends");
        second.endBatchRemove(readd);
        second.beginBatchRemove();
        second.remove("b", readd);
        final Thread other = new Thread(new Runnable() {
            @Override
            public void run() {
                second.flushLayerIfDirty(TestLayer.FRONT, readd);
            }
        });
        other.start();
        join(other);
        check(readd.get(TestLayer.FRONT).equals(Arrays.asList("b", "a")), "foreign flush ignored");
        second.endBatchRemove(readd);
        check(readd.get(TestLayer.FRONT).equals(Collections.singletonList("a")), "end after foreign read");
    }
    private static void indexClear() {
        final Map<TestLayer, List<String>> layers = newLayers();
        final LayeredRendererIndex<TestLayer, String> index =
                new LayeredRendererIndex<TestLayer, String>(TestLayer.class);
        index.add("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE), layers);
        index.add("r2", EnumSet.of(TestLayer.FRONT), layers);
        index.add("r3", EnumSet.of(TestLayer.BACK), layers);
        index.beginBatchRemove();
        index.remove("r1", layers);
        index.clearLayer(TestLayer.MIDDLE, layers);
        check(layers.get(TestLayer.MIDDLE).isEmpty() && layers.get(TestLayer.FRONT).size() == 2,
                "clearLayer clears middle while front stays deferred");
        index.clearLayer(TestLayer.BACK, layers);
        index.endBatchRemove(layers);
        check(layers.get(TestLayer.FRONT).equals(Collections.singletonList("r2"))
                && layers.get(TestLayer.BACK).isEmpty(), "batch resets after clearLayer");
        index.add("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE), layers);
        check(layers.get(TestLayer.FRONT).equals(Arrays.asList("r2", "r1"))
                && layers.get(TestLayer.MIDDLE).equals(Collections.singletonList("r1")), "re-add after clearLayer");
        index.beginBatchRemove();
        index.remove("r1", layers);
        index.clearAll(layers);
        check(layers.get(TestLayer.FRONT).isEmpty() && layers.get(TestLayer.MIDDLE).isEmpty(),
                "clearAll clears layers");
        index.endBatchRemove(layers);
        index.add("r4", EnumSet.of(TestLayer.FRONT), layers);
        check(layers.get(TestLayer.FRONT).equals(Collections.singletonList("r4")), "add after clearAll");
    }

    private static void shape() {
        final byte[] patched = LayeredRendererTransformer.patch(readClassBytes(OWNER));
        check(patched != null, "LayeredRenderer not patched");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains(BATCH), "BatchRemovable missing");
        final FieldNode field = field(node, FIELD);
        check(field != null && INDEX_DESC.equals(field.desc), "index field descriptor");
        check(field != null && (field.access & Opcodes.ACC_TRANSIENT) != 0
                && (field.access & Opcodes.ACC_VOLATILE) != 0, "index transient volatile");
        check(method(node, "ssoptimizer$index", "()" + INDEX_DESC) != null, "lazy index method");
        check(method(node, "ssoptimizer$beginBatchRemove", "()V") != null, "begin method");
        check(method(node, "ssoptimizer$endBatchRemove", "()V") != null, "end method");
        check(calls(method(node, "add", "(" + RENDERABLE + ")V"), INDEX, "add") == 1, "add index call");
        check(calls(method(node, "remove", "(" + RENDERABLE + ")V"), INDEX, "remove") == 1, "remove index call");
        check(calls(method(node, "clearLayer", "(Ljava/lang/Enum;)V"), INDEX, "clearLayer") == 1,
                "clearLayer index call");
        check(calls(method(node, "clearAll", "()V"), INDEX, "clearAll") == 1, "clearAll index call");
        check(calls(method(node, "getList", "(Ljava/lang/Enum;)Ljava/util/List;"),
                INDEX, "flushLayerIfDirtyIfPresent") == 1, "getList flush hook");
        check(LayeredRendererTransformer.patch(patched) == null, "patched class ignored");
        check(LayeredRendererTransformer.patch(readClassBytes(
                "perf/galaxy/test/LayeredRendererTransformerTest")) == null, "unrelated class ignored");
    }

    private static void behavior() {
        try {
            final IsolatedLoader loader = new IsolatedLoader(LayeredRendererTransformerTest.class.getClassLoader());
            loader.define(OWNER, LayeredRendererTransformer.patch(readClassBytes(OWNER)));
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

    public static final class RendererScenario implements Runnable {
        public RendererScenario() {
        }
        @Override
        public void run() {
            final LayeredRenderer<TestLayer, List<String>> renderer =
                    new LayeredRenderer<TestLayer, List<String>>(TestLayer.class);
            final TestRenderable r1 = new TestRenderable("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE));
            final TestRenderable r2 = new TestRenderable("r2", EnumSet.of(TestLayer.FRONT));
            final TestRenderable r3 = new TestRenderable("r3", EnumSet.of(TestLayer.BACK));
            renderer.add(r1);
            renderer.add(r2);
            renderer.add(r3);
            renderer.add(r1);
            check(render(renderer).equals(Arrays.asList("FRONT:r1", "FRONT:r2", "MIDDLE:r1", "BACK:r3")),
                    "initial render order with dedupe");
            renderer.remove(r2);
            check(render(renderer).equals(Arrays.asList("FRONT:r1", "MIDDLE:r1", "BACK:r3")),
                    "remove only actual layer");
            batchFlow();
            reAddFlow();
            clearFlow(renderer);
            foreignReadFlow();
        }
        private static void batchFlow() {
            final LayeredRenderer<TestLayer, List<String>> renderer =
                    new LayeredRenderer<TestLayer, List<String>>(TestLayer.class);
            final TestRenderable r1 = new TestRenderable("r1", EnumSet.of(TestLayer.FRONT, TestLayer.MIDDLE));
            final TestRenderable r2 = new TestRenderable("r2", EnumSet.of(TestLayer.FRONT));
            final TestRenderable r3 = new TestRenderable("r3", EnumSet.of(TestLayer.BACK));
            final TestRenderable r4 = new TestRenderable("r4", EnumSet.of(TestLayer.FRONT, TestLayer.BACK));
            renderer.add(r1);
            renderer.add(r2);
            renderer.add(r3);
            renderer.add(r4);
            final BatchRemovable batch = (BatchRemovable) renderer;
            batch.ssoptimizer$beginBatchRemove();
            renderer.remove(r1);
            renderer.remove(r2);
            renderer.remove(r3);
            final Map<TestLayer, List<String>> layers = layersOf(renderer);
            check(layers.get(TestLayer.FRONT).size() == 3 && layers.get(TestLayer.MIDDLE).size() == 1
                    && layers.get(TestLayer.BACK).size() == 2, "batch removes deferred");
            check(renderOnly(renderer, TestLayer.MIDDLE).isEmpty(), "owner read flushes middle");
            check(layers.get(TestLayer.FRONT).size() == 3 && layers.get(TestLayer.BACK).size() == 2,
                    "other dirty layers untouched");
            check(renderOnly(renderer, TestLayer.FRONT).equals(Collections.singletonList("FRONT:r4")),
                    "owner read flushes front");
            batch.ssoptimizer$endBatchRemove();
            check(renderOnly(renderer, TestLayer.BACK).equals(Collections.singletonList("BACK:r4")),
                    "end compacts back");
        }
        private static void reAddFlow() {
            final LayeredRenderer<TestLayer, List<String>> renderer =
                    new LayeredRenderer<TestLayer, List<String>>(TestLayer.class);
            final TestRenderable a = new TestRenderable("a", EnumSet.of(TestLayer.FRONT));
            final TestRenderable b = new TestRenderable("b", EnumSet.of(TestLayer.FRONT));
            renderer.add(a);
            renderer.add(b);
            final BatchRemovable batch = (BatchRemovable) renderer;
            batch.ssoptimizer$beginBatchRemove();
            renderer.remove(a);
            renderer.add(a);
            batch.ssoptimizer$endBatchRemove();
            check(renderOnly(renderer, TestLayer.FRONT).equals(Arrays.asList("FRONT:b", "FRONT:a")),
                    "re-add flushes then appends");
            renderer.add(a);
            check(renderOnly(renderer, TestLayer.FRONT).equals(Arrays.asList("FRONT:b", "FRONT:a")),
                    "duplicate add ignored");
        }
        private static void clearFlow(final LayeredRenderer<TestLayer, List<String>> renderer) {
            final TestRenderable r5 = new TestRenderable("r5", EnumSet.of(TestLayer.MIDDLE));
            renderer.add(r5);
            renderer.clearLayer(TestLayer.MIDDLE);
            check(renderOnly(renderer, TestLayer.MIDDLE).isEmpty(), "clearLayer middle");
            renderer.add(r5);
            check(renderOnly(renderer, TestLayer.MIDDLE).equals(Collections.singletonList("MIDDLE:r5")),
                    "re-add after clearLayer");
            renderer.clearAll();
            check(render(renderer).isEmpty(), "clearAll empties");
            final TestRenderable r6 = new TestRenderable("r6", EnumSet.of(TestLayer.FRONT));
            renderer.add(r6);
            check(render(renderer).equals(Collections.singletonList("FRONT:r6")), "add after clearAll");
        }
        private static void foreignReadFlow() {
            final LayeredRenderer<TestLayer, List<String>> renderer =
                    new LayeredRenderer<TestLayer, List<String>>(TestLayer.class);
            final TestRenderable x = new TestRenderable("x", EnumSet.of(TestLayer.FRONT));
            final TestRenderable y = new TestRenderable("y", EnumSet.of(TestLayer.FRONT));
            renderer.add(x);
            renderer.add(y);
            final BatchRemovable batch = (BatchRemovable) renderer;
            batch.ssoptimizer$beginBatchRemove();
            renderer.remove(x);
            final Object[] seen = new Object[1];
            final Throwable[] failure = new Throwable[1];
            final Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    foreignRender(renderer, seen, failure);
                }
            });
            reader.start();
            join(reader);
            check(failure[0] == null && seen[0] instanceof List && ((List<?>) seen[0]).size() == 2,
                    "foreign read sees deferred list");
            check(layersOf(renderer).get(TestLayer.FRONT).size() == 2, "foreign read leaves dirty state");
            batch.ssoptimizer$endBatchRemove();
            check(renderOnly(renderer, TestLayer.FRONT).equals(Collections.singletonList("FRONT:y")),
                    "end compacts after foreign read");
        }
        static void foreignRender(final LayeredRenderer<TestLayer, List<String>> renderer,
                                  final Object[] seen, final Throwable[] failure) {
            try {
                seen[0] = renderOnly(renderer, TestLayer.FRONT);
            } catch (final Throwable failure0) {
                failure[0] = failure0;
            }
        }
        static void join(final Thread thread) {
            try {
                thread.join();
            } catch (final InterruptedException failure) {
                throw new AssertionError(failure);
            }
        }
        private static List<String> render(final LayeredRenderer<TestLayer, List<String>> renderer) {
            final List<String> view = new ArrayList<String>();
            renderer.render(view);
            return view;
        }
        static List<String> renderOnly(final LayeredRenderer<TestLayer, List<String>> renderer,
                                               final TestLayer layer) {
            final List<String> view = new ArrayList<String>();
            renderer.renderOnly(view, layer);
            return view;
        }
        @SuppressWarnings("unchecked")
        private static Map<TestLayer, List<String>> layersOf(final Object renderer) {
            try {
                final java.lang.reflect.Field field = renderer.getClass().getDeclaredField("layers");
                field.setAccessible(true);
                return (Map<TestLayer, List<String>>) field.get(renderer);
            } catch (final Exception failure) {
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
    private static Map<TestLayer, List<String>> newLayers() {
        return new EnumMap<TestLayer, List<String>>(TestLayer.class);
    }
    private static void join(final Thread thread) {
        try {
            thread.join();
        } catch (final InterruptedException failure) {
            throw new AssertionError(failure);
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
        try (InputStream in = LayeredRendererTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            return in == null ? null : in.readAllBytes();
        } catch (final IOException failure) {
            throw new IllegalStateException(failure);
        }
    }
    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = LayeredRendererTransformerTest.class.getClassLoader()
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
