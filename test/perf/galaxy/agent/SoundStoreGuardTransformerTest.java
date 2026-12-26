package perf.galaxy.agent;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.test.TestRunner;

/** Offline ASM regression tests for SoundStoreGuardTransformer (synthetic sound.C bytecode). */
public final class SoundStoreGuardTransformerTest {
    private static final String OWNER = "sound/C";
    private static final String ENTRY_TYPE = "sound/C$o";
    private static final String OWNER_BINARY = "sound.C";
    private static final String ENTRY_BINARY = "sound.C$o";
    private static final String LOG_KEY = "com.fs.starfarer.settings.paths.logs";
    private static final String GUARD_CALL_OWNER = "perf/galaxy/agent/SoundStoreGuardTransformer";

    private SoundStoreGuardTransformerTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("sound store guard: null entries skipped with one-shot log", SoundStoreGuardTransformerTest::nullEntriesSkipped);
        runner.run("sound store guard: map access synchronized and patch idempotent", SoundStoreGuardTransformerTest::synchronizedAndIdempotent);
        runner.run("sound store guard: concurrent ageing passes are safe", SoundStoreGuardTransformerTest::concurrentAgeing);
    }

    public static void main(final String[] args) {
        TestRunner runner = new TestRunner();
        register(runner);
        if (runner.finish() != 0) System.exit(1);
    }

    private static void nullEntriesSkipped() {
        try {
            byte[] original = syntheticOwner();
            Object control = instantiate(original);
            call(control, "seed1", new Class<?>[] {int.class, int.class}, 1, 0);
            call(control, "seed1", new Class<?>[] {int.class, int.class}, 2, 0);
            call(control, "injectNull1", new Class<?>[] {int.class}, 3);
            try {
                call(control, "public", new Class<?>[0]);
                throw new AssertionError("control fixture did not reproduce NPE");
            } catch (RuntimeException failure) {
                if (!(failure instanceof NullPointerException)) {
                    throw new AssertionError("control failure was not NPE: " + failure, failure);
                }
            }
            byte[] patched = SoundStoreGuardTransformer.patch(original);
            check(patched != null, "patch returned null");
            String oldLogs = System.getProperty(LOG_KEY);
            Path temp = Files.createTempDirectory("gk-sound-guard-");
            System.setProperty(LOG_KEY, temp.toString());
            try {
                resetNullReported();
                Object target = instantiate(patched);
                call(target, "seed1", new Class<?>[] {int.class, int.class}, 1, 0);
                call(target, "seed1", new Class<?>[] {int.class, int.class}, 2, 0);
                call(target, "injectNull1", new Class<?>[] {int.class}, 3);
                call(target, "seed2", new Class<?>[] {int.class, int.class}, 1, 0);
                call(target, "injectNull2", new Class<?>[] {int.class}, 2);
                call(target, "public", new Class<?>[0]);
                call(target, "public", new Class<?>[0]);
                check(((Integer) call(target, "super1", new Class<?>[] {int.class}, 1)).intValue() == 2,
                        "valid entry in first map was not aged twice");
                check(((Integer) call(target, "super2", new Class<?>[] {int.class}, 1)).intValue() == 2,
                        "valid entry in second map was not aged twice");
                Path log = temp.resolve("galaxy-agent.log");
                check(Files.isRegularFile(log), "one-shot diagnostic log was not created");
                int guardLines = 0;
                for (String line : Files.readAllLines(log, StandardCharsets.UTF_8)) {
                    if (line.contains("SOUND_STORE_GUARD")) guardLines++;
                }
                check(guardLines == 1, "expected one SOUND_STORE_GUARD log line but got " + guardLines);
            } finally {
                if (oldLogs == null) System.clearProperty(LOG_KEY);
                else System.setProperty(LOG_KEY, oldLogs);
                Files.deleteIfExists(temp.resolve("galaxy-agent.log"));
                Files.deleteIfExists(temp);
            }
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void synchronizedAndIdempotent() {
        try {
            byte[] original = syntheticOwner();
            byte[] patched = SoundStoreGuardTransformer.patch(original);
            check(patched != null, "first patch returned null");
            ClassNode node = read(patched);
            MethodNode entry = method(node, "public", "()V");
            check((entry.access & Opcodes.ACC_SYNCHRONIZED) != 0, "sound.C.public() not synchronized");
            check(method(node, "seed1", "(II)V").access == (Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNCHRONIZED),
                    "map-writing helper seed1 not synchronized");
            check(method(node, "injectNull1", "(I)V").access == (Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNCHRONIZED),
                    "map-writing helper injectNull1 not synchronized");
            check((method(node, "<init>", "()V").access & Opcodes.ACC_SYNCHRONIZED) == 0,
                    "constructor must stay unsynchronized");
            check(guardCalls(entry) == 2, "expected two null guards in sound.C.public()");
            check(hasMarkerField(node), "idempotency marker field missing");
            check(SoundStoreGuardTransformer.patch(patched) == null, "second patch must return null");
            check(SoundStoreGuardTransformer.patch(syntheticEntryType()) == null, "non-sound.C class patched");
            check(SoundStoreGuardTransformer.patch(null) == null, "null bytes must return null");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void concurrentAgeing() {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            byte[] patched = SoundStoreGuardTransformer.patch(syntheticOwner());
            check(patched != null, "patch returned null");
            Object target = instantiate(patched);
            for (int i = 1; i <= 64; i++) {
                call(target, "seed1", new Class<?>[] {int.class, int.class}, i, 3);
                call(target, "seed2", new Class<?>[] {int.class, int.class}, i, 3);
            }
            CountDownLatch start = new CountDownLatch(1);
            AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
            List<Future<?>> futures = new ArrayList<Future<?>>();
            for (int t = 0; t < 2; t++) {
                futures.add(pool.submit(() -> {
                    try {
                        start.await();
                        for (int i = 0; i < 50; i++) call(target, "public", new Class<?>[0]);
                    } catch (Throwable error) {
                        failure.compareAndSet(null, error);
                    }
                }));
            }
            start.countDown();
            for (Future<?> future : futures) future.get(30, TimeUnit.SECONDS);
            check(failure.get() == null, "concurrent sound.C.public() failed: " + failure.get());
            check(((Integer) call(target, "size1", new Class<?>[0])).intValue() == 0, "first map not drained");
            check(((Integer) call(target, "size2", new Class<?>[0])).intValue() == 0, "second map not drained");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        } finally {
            pool.shutdownNow();
        }
    }

    private static Object instantiate(final byte[] ownerBytes) throws Exception {
        Map<String, byte[]> classes = new LinkedHashMap<String, byte[]>();
        classes.put(ENTRY_BINARY, syntheticEntryType());
        classes.put(OWNER_BINARY, ownerBytes);
        Class<?> type = new Definer(classes).loadClass(OWNER_BINARY);
        return type.getDeclaredConstructor().newInstance();
    }

    private static Object call(final Object target, final String name, final Class<?>[] types, final Object... args) {
        try {
            Method method = target.getClass().getMethod(name, types);
            return method.invoke(target, args);
        } catch (InvocationTargetException failure) {
            if (failure.getCause() instanceof RuntimeException) throw (RuntimeException) failure.getCause();
            if (failure.getCause() instanceof Error) throw (Error) failure.getCause();
            throw new RuntimeException(failure.getCause());
        } catch (ReflectiveOperationException failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void resetNullReported() throws Exception {
        Field field = SoundStoreGuardTransformer.class.getDeclaredField("NULL_REPORTED");
        field.setAccessible(true);
        ((AtomicBoolean) field.get(null)).set(false);
    }

    private static byte[] syntheticEntryType() {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, ENTRY_TYPE, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PUBLIC, "?00000", "I", null, null).visitEnd();
        writer.visitField(Opcodes.ACC_PUBLIC, "super", "I", null, null).visitEnd();
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitFieldInsn(Opcodes.PUTFIELD, ENTRY_TYPE, "?00000", "I");
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static byte[] syntheticOwner() {
        ClassWriter writer = writer();
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, OWNER, null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PRIVATE, "m1", "Ljava/util/Map;", null, null).visitEnd();
        writer.visitField(Opcodes.ACC_PRIVATE, "m2", "Ljava/util/Map;", null, null).visitEnd();
        writeConstructor(writer);
        writeAgeingEntry(writer);
        writeSeed(writer, "seed1", "m1");
        writeSeed(writer, "seed2", "m2");
        writeInjectNull(writer, "injectNull1", "m1");
        writeInjectNull(writer, "injectNull2", "m2");
        writeSuperLookup(writer, "super1", "m1");
        writeSuperLookup(writer, "super2", "m2");
        writeSize(writer, "size1", "m1");
        writeSize(writer, "size2", "m2");
        writer.visitEnd();
        return writer.toByteArray();
    }

    private static void writeConstructor(final ClassWriter writer) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        for (String field : new String[] {"m1", "m2"}) {
            method.visitVarInsn(Opcodes.ALOAD, 0);
            method.visitTypeInsn(Opcodes.NEW, "java/util/LinkedHashMap");
            method.visitInsn(Opcodes.DUP);
            method.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/LinkedHashMap", "<init>", "()V", false);
            method.visitFieldInsn(Opcodes.PUTFIELD, OWNER, field, "Ljava/util/Map;");
        }
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void writeAgeingEntry(final ClassWriter writer) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, "public", "()V", null, null);
        method.visitCode();
        for (String field : new String[] {"m1", "m2"}) {
            int valueLocal = "m1".equals(field) ? 4 : 5;
            org.objectweb.asm.Label body = new org.objectweb.asm.Label();
            org.objectweb.asm.Label condition = new org.objectweb.asm.Label();
            method.visitVarInsn(Opcodes.ALOAD, 0);
            method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "keySet", "()Ljava/util/Set;", true);
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Set", "iterator", "()Ljava/util/Iterator;", true);
            method.visitVarInsn(Opcodes.ASTORE, 3);
            method.visitJumpInsn(Opcodes.GOTO, condition);
            method.visitLabel(body);
            method.visitVarInsn(Opcodes.ALOAD, 0);
            method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
            method.visitVarInsn(Opcodes.ALOAD, 3);
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Iterator", "next", "()Ljava/lang/Object;", true);
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
            method.visitTypeInsn(Opcodes.CHECKCAST, ENTRY_TYPE);
            method.visitVarInsn(Opcodes.ASTORE, valueLocal);
            method.visitVarInsn(Opcodes.ALOAD, valueLocal);
            method.visitInsn(Opcodes.DUP);
            method.visitFieldInsn(Opcodes.GETFIELD, ENTRY_TYPE, "super", "I");
            method.visitInsn(Opcodes.ICONST_1);
            method.visitInsn(Opcodes.IADD);
            method.visitFieldInsn(Opcodes.PUTFIELD, ENTRY_TYPE, "super", "I");
            method.visitVarInsn(Opcodes.ALOAD, valueLocal);
            method.visitFieldInsn(Opcodes.GETFIELD, ENTRY_TYPE, "super", "I");
            method.visitInsn(Opcodes.ICONST_3);
            method.visitJumpInsn(Opcodes.IF_ICMPLE, condition);
            method.visitVarInsn(Opcodes.ALOAD, 3);
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Iterator", "remove", "()V", true);
            method.visitLabel(condition);
            method.visitVarInsn(Opcodes.ALOAD, 3);
            method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Iterator", "hasNext", "()Z", true);
            method.visitJumpInsn(Opcodes.IFNE, body);
        }
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void writeSeed(final ClassWriter writer, final String name, final String field) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "(II)V", null, null);
        method.visitCode();
        method.visitTypeInsn(Opcodes.NEW, ENTRY_TYPE);
        method.visitInsn(Opcodes.DUP);
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, ENTRY_TYPE, "<init>", "(I)V", false);
        method.visitVarInsn(Opcodes.ASTORE, 3);
        method.visitVarInsn(Opcodes.ALOAD, 3);
        method.visitVarInsn(Opcodes.ILOAD, 2);
        method.visitFieldInsn(Opcodes.PUTFIELD, ENTRY_TYPE, "super", "I");
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
        method.visitVarInsn(Opcodes.ALOAD, 3);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", true);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void writeInjectNull(final ClassWriter writer, final String name, final String field) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "(I)V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
        method.visitInsn(Opcodes.ACONST_NULL);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", true);
        method.visitInsn(Opcodes.POP);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void writeSuperLookup(final ClassWriter writer, final String name, final String field) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "(I)I", null, null);
        method.visitCode();
        org.objectweb.asm.Label nullValue = new org.objectweb.asm.Label();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
        method.visitVarInsn(Opcodes.ILOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;", false);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
        method.visitTypeInsn(Opcodes.CHECKCAST, ENTRY_TYPE);
        method.visitVarInsn(Opcodes.ASTORE, 2);
        method.visitVarInsn(Opcodes.ALOAD, 2);
        method.visitJumpInsn(Opcodes.IFNULL, nullValue);
        method.visitVarInsn(Opcodes.ALOAD, 2);
        method.visitFieldInsn(Opcodes.GETFIELD, ENTRY_TYPE, "super", "I");
        method.visitInsn(Opcodes.IRETURN);
        method.visitLabel(nullValue);
        method.visitInsn(Opcodes.ICONST_M1);
        method.visitInsn(Opcodes.IRETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private static void writeSize(final ClassWriter writer, final String name, final String field) {
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PUBLIC, name, "()I", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, field, "Ljava/util/Map;");
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "size", "()I", true);
        method.visitInsn(Opcodes.IRETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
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

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) return method;
        }
        throw new AssertionError("missing method " + name + desc);
    }

    private static int guardCalls(final MethodNode method) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (GUARD_CALL_OWNER.equals(call.owner) && "onNullSkipped".equals(call.name)) count++;
            }
        }
        return count;
    }

    private static boolean hasMarkerField(final ClassNode node) {
        for (FieldNode field : node.fields) {
            if ("ss$soundStoreGuard".equals(field.name)) return true;
        }
        return false;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Definer extends ClassLoader {
        private final Map<String, byte[]> classes;

        Definer(final Map<String, byte[]> classes) {
            super(SoundStoreGuardTransformerTest.class.getClassLoader());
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
