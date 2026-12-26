package perf.galaxy.agent;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.test.TestRunner;

/**
 * Offline bytecode regression tests for MusicSpecGuardTransformer. The synthetic fixtures mirror
 * the RC8 vanilla music-set assignment pattern in both market (D/class.null) and encounter
 * (D/OO0...OO0000) setters: SpecStore.o00000 returns null for a missing mod/old-save music id,
 * gets stored in the specs.b field, and the following dereference throws an NPE.
 */
public final class MusicSpecGuardTransformerTest {
    private static final String MARKET_OWNER = "com/fs/starfarer/D/class";
    private static final String MARKET_METHOD = "null";
    // RC8 actual class: 275 chars, prefix "com/fs/starfarer/D/OO0" + 253 trailing O characters.
    private static final String ENCOUNTER_OWNER = "com/fs/starfarer/D/OO0" + "O".repeat(253);
    private static final String ENCOUNTER_METHOD = "OO0000";
    private static final String SPEC_STORE = "com/fs/starfarer/loading/SpecStore";
    private static final String SPEC_STORE_BINARY = "com.fs.starfarer.loading.SpecStore";
    private static final String SPEC_B = "com/fs/starfarer/loading/specs/b";
    private static final String SPEC_B_BINARY = "com.fs.starfarer.loading.specs.b";
    private static final String SPEC_DESC = "Lcom/fs/starfarer/loading/specs/b;";
    private static final String FIELD_NAME = "?00000";
    private static final String GUARD_OWNER = "perf/galaxy/agent/MusicSpecGuardTransformer";
    private static final String LOG_KEY = "com.fs.starfarer.settings.paths.logs";

    private MusicSpecGuardTransformerTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("music spec guard: market+encounter null specs return safely with one-shot log",
                MusicSpecGuardTransformerTest::nullSpecsSafeAndLogged);
        runner.run("music spec guard: non-null spec path preserved",
                MusicSpecGuardTransformerTest::nonNullSpecPreserved);
        runner.run("music spec guard: unrelated owners untouched and patch idempotent",
                MusicSpecGuardTransformerTest::unrelatedAndIdempotent);
    }

    public static void main(final String[] args) {
        TestRunner runner = new TestRunner();
        register(runner);
        if (runner.finish() != 0) System.exit(1);
    }

    private static void nullSpecsSafeAndLogged() {
        try {
            for (String[] target : targets()) {
                String owner = target[0];
                String methodName = target[1];
                byte[] original = targetBytes(owner, methodName);
                Fixture control = fixture(original, owner, null);
                Throwable controlFailure = invokeCatching(control, methodName);
                check(controlFailure instanceof NullPointerException,
                        "control fixture did not reproduce NPE for " + owner);
                byte[] patched = MusicSpecGuardTransformer.patch(original);
                check(patched != null, "patch returned null for " + owner);
                ClassNode node = read(patched);
                check(hasMarker(node), "idempotency marker missing for " + owner);
                check(guardCalls(method(node, methodName)) == 1, "expected one guard in " + methodName);
                check(guardCalls(method(node, "<init>")) == 0, "constructor must not be guarded");
                check(MusicSpecGuardTransformer.patch(patched) == null, "second patch must return null");
                String oldLogs = System.getProperty(LOG_KEY);
                Path temp = Files.createTempDirectory("gk-music-guard-");
                System.setProperty(LOG_KEY, temp.toString());
                try {
                    MusicSpecGuardTransformer.resetForTests();
                    Fixture guarded = fixture(patched, owner, null);
                    check(invokeCatching(guarded, methodName) == null, "null spec still failed for " + methodName);
                    check(invokeCatching(guarded, methodName) == null, "second null spec failed for " + methodName);
                    Path log = temp.resolve("galaxy-agent.log");
                    check(Files.isRegularFile(log), "one-shot diagnostic log was not created");
                    List<String> logLines = Files.readAllLines(log, StandardCharsets.UTF_8);
                    int guardLines = 0;
                    String hit = null;
                    for (String line : logLines) {
                        if (line.contains("MUSIC_SPEC_GUARD")) {
                            guardLines++;
                            hit = line;
                        }
                    }
                    check(guardLines == 1, "expected one MUSIC_SPEC_GUARD line, got " + guardLines);
                    check(hit != null && hit.contains(owner.replace('/', '.')) && hit.contains("." + methodName),
                            "MUSIC_SPEC_GUARD log did not identify target/method: " + hit);
                } finally {
                    if (oldLogs == null) System.clearProperty(LOG_KEY);
                    else System.setProperty(LOG_KEY, oldLogs);
                    Files.deleteIfExists(temp.resolve("galaxy-agent.log"));
                    Files.deleteIfExists(temp);
                }
            }
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void nonNullSpecPreserved() {
        try {
            for (String[] target : targets()) {
                String owner = target[0];
                String methodName = target[1];
                byte[] patched = MusicSpecGuardTransformer.patch(targetBytes(owner, methodName));
                check(patched != null, "patch returned null for " + owner);
                Fixture guarded = fixture(patched, owner, "present");
                Throwable failure = invokeCatching(guarded, methodName);
                check(failure == null, "non-null spec failed for " + owner + ": " + failure);
                Object stored = call(guarded, "currentSpec");
                check(stored != null && stored == guarded.spec, "non-null spec was not preserved for " + owner);
            }
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void unrelatedAndIdempotent() {
        try {
            check(MusicSpecGuardTransformer.patch(null) == null, "null bytes must return null");
            String unrelated = "com/fs/starfarer/D/OO1Unrelated";
            byte[] unrelatedBytes = targetBytes(unrelated, ENCOUNTER_METHOD);
            check(MusicSpecGuardTransformer.patch(unrelatedBytes) == null, "unrelated D class was patched");
            MusicSpecGuardTransformer transformer = new MusicSpecGuardTransformer();
            check(transformer.transform(null, unrelated, null, null, unrelatedBytes) == null,
                    "transform accepted unrelated D class");
            check(transformer.transform(null, "java/lang/String", null, null, new byte[0]) == null,
                    "transform accepted non-target class");
            for (String[] target : targets()) {
                byte[] original = targetBytes(target[0], target[1]);
                byte[] patched = transformer.transform(null, target[0], null, null, original);
                check(patched != null, "transform did not patch " + target[0]);
                check(transformer.transform(null, target[0], null, null, patched) == null,
                        "already patched class was patched again");
            }
            byte[] noPattern = plainBytes("com/fs/starfarer/D/OO0NoPattern");
            check(MusicSpecGuardTransformer.patch(noPattern) == null, "pattern-less class was patched");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static String[][] targets() {
        return new String[][] {
                {MARKET_OWNER, MARKET_METHOD},
                {ENCOUNTER_OWNER, ENCOUNTER_METHOD},
        };
    }

    private static Fixture fixture(final byte[] targetBytes, final String owner, final String resultKind)
            throws Exception {
        Map<String, byte[]> classes = new LinkedHashMap<String, byte[]>();
        classes.put(SPEC_STORE_BINARY, specStoreBytes());
        classes.put(SPEC_B_BINARY, specBBytes());
        classes.put(owner.replace('/', '.'), targetBytes);
        Definer loader = new Definer(classes);
        Object spec = null;
        if (resultKind != null) spec = loader.loadClass(SPEC_B_BINARY).getDeclaredConstructor().newInstance();
        Class<?> store = loader.loadClass(SPEC_STORE_BINARY);
        Field result = store.getField("result");
        result.set(null, spec);
        Class<?> type = loader.loadClass(owner.replace('/', '.'));
        Object instance = type.getDeclaredConstructor().newInstance();
        return new Fixture(type, instance, spec);
    }

    private static Throwable invokeCatching(final Fixture fixture, final String methodName) throws Exception {
        try {
            fixture.type.getMethod(methodName).invoke(fixture.instance);
            return null;
        } catch (InvocationTargetException failure) {
            return failure.getCause();
        }
    }

    private static Object call(final Fixture fixture, final String methodName) throws Exception {
        return fixture.type.getMethod(methodName).invoke(fixture.instance);
    }

    private static byte[] targetBytes(final String owner, final String methodName) {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, FIELD_NAME, SPEC_DESC, null, null).visitEnd();
        MethodVisitor ctor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(0, 0);
        ctor.visitEnd();
        MethodVisitor setter = writer.visitMethod(Opcodes.ACC_PUBLIC, methodName, "()V", null, null);
        setter.visitCode();
        setter.visitVarInsn(Opcodes.ALOAD, 0);
        setter.visitInsn(Opcodes.ACONST_NULL);
        setter.visitFieldInsn(Opcodes.PUTFIELD, owner, FIELD_NAME, SPEC_DESC);
        setter.visitVarInsn(Opcodes.ALOAD, 0);
        setter.visitLdcInsn(Type.getObjectType(SPEC_B));
        setter.visitLdcInsn("missing-campaign-music-id");
        setter.visitMethodInsn(Opcodes.INVOKESTATIC, SPEC_STORE, "o00000",
                "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Object;", false);
        setter.visitTypeInsn(Opcodes.CHECKCAST, SPEC_B);
        setter.visitFieldInsn(Opcodes.PUTFIELD, owner, FIELD_NAME, SPEC_DESC);
        setter.visitVarInsn(Opcodes.ALOAD, 0);
        setter.visitFieldInsn(Opcodes.GETFIELD, owner, FIELD_NAME, SPEC_DESC);
        setter.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SPEC_B, "o00000", "()Ljava/util/List;", false);
        setter.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "size", "()I", true);
        setter.visitInsn(Opcodes.POP);
        setter.visitInsn(Opcodes.RETURN);
        setter.visitMaxs(0, 0);
        setter.visitEnd();
        MethodVisitor current = writer.visitMethod(Opcodes.ACC_PUBLIC, "currentSpec", "()Ljava/lang/Object;", null, null);
        current.visitCode();
        current.visitVarInsn(Opcodes.ALOAD, 0);
        current.visitFieldInsn(Opcodes.GETFIELD, owner, FIELD_NAME, SPEC_DESC);
        current.visitInsn(Opcodes.ARETURN);
        current.visitMaxs(0, 0);
        current.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] plainBytes(final String owner) {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, owner, null, "java/lang/Object", null);
        MethodVisitor ctor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(0, 0);
        ctor.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] specStoreBytes() {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, SPEC_STORE, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "result", "Ljava/lang/Object;", null, null).visitEnd();
        MethodVisitor lookup = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "o00000",
                "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Object;", null, null);
        lookup.visitCode();
        lookup.visitFieldInsn(Opcodes.GETSTATIC, SPEC_STORE, "result", "Ljava/lang/Object;");
        lookup.visitInsn(Opcodes.ARETURN);
        lookup.visitMaxs(0, 0);
        lookup.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] specBBytes() {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, SPEC_B, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, "items", "Ljava/util/List;", null, null).visitEnd();
        MethodVisitor ctor = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        ctor.visitCode();
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        ctor.visitVarInsn(Opcodes.ALOAD, 0);
        ctor.visitLdcInsn("music-set");
        ctor.visitMethodInsn(Opcodes.INVOKESTATIC, "java/util/Collections", "singletonList",
                "(Ljava/lang/Object;)Ljava/util/List;", false);
        ctor.visitFieldInsn(Opcodes.PUTFIELD, SPEC_B, "items", "Ljava/util/List;");
        ctor.visitInsn(Opcodes.RETURN);
        ctor.visitMaxs(0, 0);
        ctor.visitEnd();
        MethodVisitor picker = writer.visitMethod(Opcodes.ACC_PUBLIC, "o00000", "()Ljava/util/List;", null, null);
        picker.visitCode();
        picker.visitVarInsn(Opcodes.ALOAD, 0);
        picker.visitFieldInsn(Opcodes.GETFIELD, SPEC_B, "items", "Ljava/util/List;");
        picker.visitInsn(Opcodes.ARETURN);
        picker.visitMaxs(0, 0);
        picker.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static ClassWriter writer() {
        return new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
            @Override protected String getCommonSuperClass(final String type1, final String type2) {
                return "java/lang/Object";
            }
        };
    }

    private static ClassNode read(final byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode method(final ClassNode node, final String name) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && "()V".equals(method.desc)) return method;
        }
        throw new AssertionError("missing method " + name);
    }

    private static int guardCalls(final MethodNode method) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (GUARD_OWNER.equals(call.owner) && "onNullSpec".equals(call.name)) count++;
        }
        return count;
    }

    private static boolean hasMarker(final ClassNode node) {
        for (FieldNode field : node.fields) {
            if ("music$specGuard".equals(field.name)) return true;
        }
        return false;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Fixture {
        final Class<?> type;
        final Object instance;
        final Object spec;

        Fixture(final Class<?> type, final Object instance, final Object spec) {
            this.type = type;
            this.instance = instance;
            this.spec = spec;
        }
    }

    private static final class Definer extends ClassLoader {
        private final Map<String, byte[]> classes;

        Definer(final Map<String, byte[]> classes) {
            super(MusicSpecGuardTransformerTest.class.getClassLoader());
            this.classes = classes;
        }

        @Override protected Class<?> loadClass(final String name, final boolean resolve) throws ClassNotFoundException {
            if (classes.containsKey(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) loaded = findClass(name);
                if (resolve) resolveClass(loaded);
                return loaded;
            }
            return super.loadClass(name, resolve);
        }

        @Override protected Class<?> findClass(final String name) throws ClassNotFoundException {
            byte[] bytes = classes.get(name);
            if (bytes != null) return defineClass(name, bytes, 0, bytes.length);
            throw new ClassNotFoundException(name);
        }
    }
}
