/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.render.RenderBatch;
import io.combatturbo.agent.render.SpriteHooks;
import java.awt.Color;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.LinkedList;

public final class ParticleHooks {
    private static final ThreadLocal<Group> GROUP = ThreadLocal.withInitial(Group::new);
    private static volatile Thread ownerThread;
    private static Group ownerGroup;
    private static final Access UNKNOWN;
    private static final ClassValue<Access> PARTICLE;
    private static final ClassValue<Boolean> PATCHED;

    private ParticleHooks() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static Group group() {
        Thread thread = Thread.currentThread();
        if (thread == ownerThread) {
            return ownerGroup;
        }
        Group group = GROUP.get();
        if (ownerThread != null) return group;
        Class<ParticleHooks> clazz = ParticleHooks.class;
        synchronized (ParticleHooks.class) {
            if (ownerThread != null) return group;
            ownerGroup = group;
            ownerThread = thread;
            // ** MonitorExit[var2_2] (shouldn't be in output)
            return group;
        }
    }

    public static void authorize(Object object) {
        Group group = ParticleHooks.group();
        if (!group.entered && RenderBatch.inPass() && object != null && object.getClass().getName().equals("com.fs.graphics.particle.DynamicParticleGroup")) {
            group.authorization = object;
        }
    }

    public static boolean patchedCarrier(Object object, Class<?> clazz) {
        return object != null && object.getClass() == clazz && PATCHED.get(clazz) != false;
    }

    public static int authorizeSubgroup(Object object, Class<?> clazz) {
        if (!RenderBatch.inPass()) {
            return 0;
        }
        if (!ParticleHooks.patchedCarrier(object, clazz)) {
            RenderBatch.barrierBeforeOpaque();
            return 2;
        }
        ParticleHooks.authorize(object);
        return ParticleHooks.group().authorization == object ? 1 : 0;
    }

    public static void revokeSubgroup(int n) {
        if (n == 2) {
            RenderBatch.barrierAfterOpaque();
        }
        if (n == 1) {
            ParticleHooks.revoke();
        }
    }

    public static void revoke() {
        Group group = ParticleHooks.group();
        if (group.authorization != null) {
            group.authorization = null;
            RenderBatch.barrierBeforeOpaque();
            RenderBatch.barrierAfterOpaque();
        }
    }

    public static boolean enter(Object object, Object object2) {
        Group group = ParticleHooks.group();
        if (group.entered || group.authorization != object) {
            return false;
        }
        group.authorization = null;
        if (object2 == null || object2.getClass() != LinkedList.class) {
            ParticleHooks.taint(group);
        }
        group.entered = true;
        group.groupLoader = object.getClass().getClassLoader();
        return true;
    }

    private static void taint(Group group) {
        if (!group.opaque) {
            RenderBatch.barrierBeforeOpaque();
            group.opaque = true;
        }
    }

    public static void beforePre(Object object, boolean bl) {
        if (!bl) {
            return;
        }
        Group group = ParticleHooks.group();
        if (group.opaque) {
            return;
        }
        if (object != null) {
            Access access;
            Class<?> clazz = object.getClass();
            Access access2 = access = clazz.getClassLoader() == group.groupLoader && PATCHED.get(clazz) != false ? PARTICLE.get(clazz) : UNKNOWN;
            if (access != UNKNOWN) {
                try {
                    Object object2 = access.texture.invokeExact(object);
                    group.texture = object2 != null && object2.getClass() == access.textureType ? SpriteHooks.textureId(object2) : 0;
                }
                catch (LinkageError | RuntimeException throwable) {
                }
                catch (Error error) {
                    throw error;
                }
                catch (Throwable throwable) {
                    throw new IllegalStateException(throwable);
                }
                if (group.texture > 0) {
                    group.particleClass = clazz;
                    group.first = object;
                    return;
                }
            }
        }
        ParticleHooks.taint(group);
    }

    public static void preWitness(Object object) {
        Group group = ParticleHooks.group();
        if (group.first == object) {
            group.preWitness = true;
        }
    }

    public static void afterPre(boolean bl) {
        if (!bl) {
            return;
        }
        Group group = ParticleHooks.group();
        if (!group.preWitness) {
            ParticleHooks.taint(group);
        }
        group.first = null;
        if (!group.opaque) {
            RenderBatch.enterScope();
            group.scoped = true;
        }
    }

    public static void beforeDraw(Object object, boolean bl) {
        if (!bl) {
            return;
        }
        Group group = ParticleHooks.group();
        if (group.opaque) {
            return;
        }
        if (object == null || object.getClass() != group.particleClass) {
            ParticleHooks.taint(group);
            return;
        }
        group.receiver = object;
    }

    public static void beforePost(boolean bl) {
        if (!bl) {
            return;
        }
        Group group = ParticleHooks.group();
        group.receiver = null;
        if (group.scoped) {
            group.scoped = false;
            RenderBatch.exitScope();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void exit(boolean bl) {
        if (!bl) {
            return;
        }
        Group group = ParticleHooks.group();
        try {
            ParticleHooks.beforePost(true);
        }
        finally {
            try {
                if (group.opaque) {
                    RenderBatch.barrierAfterOpaque();
                }
            }
            finally {
                group.preWitness = false;
                group.opaque = false;
                group.entered = false;
                group.texture = 0;
                group.particleClass = null;
                group.groupLoader = null;
                group.first = null;
            }
        }
    }

    public static boolean armed(Object object) {
        boolean bl;
        Group group = ParticleHooks.group();
        boolean bl2 = bl = group.receiver == object;
        if (bl) {
            group.receiver = null;
        }
        return bl && RenderBatch.active();
    }

    public static boolean submit(Color color, float f, int n, int n2, int n3, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10) {
        Group group = ParticleHooks.group();
        if (color == null || color.getClass() != Color.class || n != 770 || n2 != 1 && n2 != 771 || n3 <= 0 || n3 > 64 || !Float.isFinite(f2 + f3 + f4 + f5 + f6 + f7 + f8 + f9 + f10)) {
            ParticleHooks.taint(group);
            return false;
        }
        if (!RenderBatch.particle(group.texture, n, n2)) {
            ParticleHooks.taint(group);
            return false;
        }
        int n4 = color.getRGB() << 8 | (int)((float)color.getAlpha() * f) & 0xFF;
        float f11 = (float)Math.cos(Math.toRadians(f4));
        float f12 = (float)Math.sin(Math.toRadians(f4));
        for (int i = 0; i < n3; ++i) {
            if (i != 0 && !RenderBatch.particle(group.texture, n, n2)) {
                throw new IllegalStateException("particle scope became invalid mid-primitive");
            }
            ParticleHooks.quad(f2, f3, f11, f12, f5 + (float)i, f6, f7, f8, f9, f10, n4);
        }
        return true;
    }

    static void quad(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, float f9, float f10, int n) {
        float f11 = f5 + f7;
        float f12 = f6 + f8;
        ParticleHooks.vertex(f, f2, f3, f4, f5, f6, 0.0f, 0.0f, n);
        ParticleHooks.vertex(f, f2, f3, f4, f5, f12, 0.0f, f10, n);
        ParticleHooks.vertex(f, f2, f3, f4, f11, f12, f9, f10, n);
        ParticleHooks.vertex(f, f2, f3, f4, f11, f6, f9, 0.0f, n);
        RenderBatch.post(f9, 0.0f, n);
    }

    private static void vertex(float f, float f2, float f3, float f4, float f5, float f6, float f7, float f8, int n) {
        RenderBatch.vertex(f + (f3 * f5 - f4 * f6), f2 + (f4 * f5 + f3 * f6), f7, f8, n);
    }

    static {
        UNKNOWN = new Access(null, null);
        PARTICLE = new ClassValue<Access>(){

            @Override
            protected Access computeValue(Class<?> clazz) {
                try {
                    MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(clazz, MethodHandles.lookup());
                    Field field = clazz.getDeclaredField("texture");
                    if (!field.getType().getName().equals("com.fs.graphics.Object")) {
                        return UNKNOWN;
                    }
                    if (clazz.getName().equals("com.fs.graphics.particle.GenericTextureParticle")) {
                        return new Access(lookup.unreflectGetter(field).asType(MethodType.methodType(Object.class, Object.class)), field.getType());
                    }
                    if (clazz.getName().equals("com.fs.starfarer.renderers.fx.DetailedSmokeParticle")) {
                        return new Access(MethodHandles.dropArguments(lookup.unreflectGetter(field).asType(MethodType.methodType(Object.class)), 0, Object.class), field.getType());
                    }
                }
                catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                    // empty catch block
                }
                return UNKNOWN;
            }
        };
        PATCHED = new ClassValue<Boolean>(){

            @Override
            protected Boolean computeValue(Class<?> clazz) {
                try {
                    Field field = clazz.getDeclaredField("combatTurbo$particle16");
                    return field.isSynthetic() && field.getType() == Boolean.TYPE && field.getModifiers() == 4122;
                }
                catch (LinkageError | NoSuchFieldException | RuntimeException throwable) {
                    return false;
                }
            }
        };
    }

    private static final class Group {
        Object authorization;
        Object receiver;
        Object first;
        ClassLoader groupLoader;
        boolean preWitness;
        Class<?> particleClass;
        int texture;
        boolean entered;
        boolean scoped;
        boolean opaque;

        private Group() {
        }
    }

    private record Access(MethodHandle texture, Class<?> textureType) {
    }
}

