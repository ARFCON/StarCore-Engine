/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.ai;

import io.combatturbo.agent.FastGridState;
import io.combatturbo.agent.FighterMissileSquadCachePatch;
import io.combatturbo.agent.ai.DualLaneGate;
import io.combatturbo.agent.ai.MissileCandidateRegistry;
import io.combatturbo.agent.ai.WaveContext;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.LongAdder;

public final class MissileCandidateRuntime {
    public static final String MODE_PROPERTY = "combatturbo.fighter.missileCacheMode";
    private static final String C = "com.fs.starfarer.combat.";
    private static final String SHIP = "com.fs.starfarer.combat.entities.Ship";
    private static final String FIGHTER = "com.fs.starfarer.combat.ai.FighterAI";
    private static final String ENGINE = "com.fs.starfarer.combat.CombatEngine";
    private static final String GRID = "com.fs.starfarer.combat.E.G";
    private static final String GRID_STATE_FIELD = "io$ct$state";
    private static final String VECTOR = "org.lwjgl.util.vector.Vector2f";
    private static final LongAdder PUBLISHED = new LongAdder();
    private static final LongAdder WAVE2_HIT = new LongAdder();
    private static final LongAdder LEADER_HIT = new LongAdder();
    private static final LongAdder VANILLA_FALLBACK = new LongAdder();
    private static final Field[] NO_FIELDS = new Field[0];
    private static final Iterator<Object> EMPTY = Collections.emptyIterator();
    private static final MissileCandidateRegistry.Entry[] NO_ENTRIES = new MissileCandidateRegistry.Entry[0];
    private static final EntityAccess NO_ENTITY = new EntityAccess(null, null);
    private static final ClassValue<EntityAccess> ENTITY_ACCESS = new ClassValue<EntityAccess>(){

        @Override
        protected EntityAccess computeValue(Class<?> clazz) {
            MethodHandle methodHandle = MissileCandidateRuntime.methodFor(clazz, "getLocation");
            MethodHandle methodHandle2 = MissileCandidateRuntime.methodFor(clazz, "getCollisionRadius");
            if (methodHandle == null || methodHandle2 == null) {
                return NO_ENTITY;
            }
            return new EntityAccess(methodHandle, methodHandle2);
        }
    };
    private static final ClassValue<Field[]> VECTOR_FIELDS = new ClassValue<Field[]>(){

        @Override
        protected Field[] computeValue(Class<?> clazz) {
            try {
                Field field = clazz.getField("x");
                Field field2 = clazz.getField("y");
                if (field.getType() != Float.TYPE || field2.getType() != Float.TYPE) {
                    return NO_FIELDS;
                }
                if (!field.trySetAccessible() || !field2.trySetAccessible()) {
                    return NO_FIELDS;
                }
                return new Field[]{field, field2};
            }
            catch (Throwable throwable) {
                return NO_FIELDS;
            }
        }
    };
    private static final EngineAccess NO_ENGINE = new EngineAccess(null, null, null);
    private static final ClassValue<EngineAccess> ENGINE_ACCESS = new ClassValue<EngineAccess>(){

        @Override
        protected EngineAccess computeValue(Class<?> clazz) {
            try {
                ClassLoader classLoader = clazz.getClassLoader();
                Class<?> clazz2 = Class.forName(MissileCandidateRuntime.ENGINE, false, classLoader);
                if (clazz2.isInterface()) {
                    return NO_ENGINE;
                }
                Method method = clazz2.getMethod("getInstance", new Class[0]);
                if (!Modifier.isStatic(method.getModifiers())) {
                    return NO_ENGINE;
                }
                Method method2 = clazz2.getMethod("getAiGridMissiles", new Class[0]);
                MethodHandle methodHandle = MissileCandidateRuntime.methodHandle(method);
                MethodHandle methodHandle2 = MissileCandidateRuntime.methodHandle(method2);
                if (methodHandle == null || methodHandle2 == null) {
                    return NO_ENGINE;
                }
                return new EngineAccess(clazz2, methodHandle, methodHandle2);
            }
            catch (Throwable throwable) {
                return NO_ENGINE;
            }
        }
    };
    private static final ClassValue<MethodHandle> GRID_QUERY = new ClassValue<MethodHandle>(){

        @Override
        protected MethodHandle computeValue(Class<?> clazz) {
            try {
                Class<?> clazz2 = Class.forName(MissileCandidateRuntime.VECTOR, false, clazz.getClassLoader());
                return MissileCandidateRuntime.methodHandle(clazz.getMethod("getCheckIterator", clazz2, Float.TYPE, Float.TYPE));
            }
            catch (Throwable throwable) {
                return null;
            }
        }
    };
    private static final ClassValue<Field[]> GRID_FIELDS = new ClassValue<Field[]>(){

        @Override
        protected Field[] computeValue(Class<?> clazz) {
            if (!MissileCandidateRuntime.GRID.equals(clazz.getName())) {
                return NO_FIELDS;
            }
            try {
                Field[] fieldArray;
                Field field = clazz.getDeclaredField("new");
                Field field2 = clazz.getDeclaredField("o00000");
                Field field3 = clazz.getDeclaredField("\u00f500000");
                Field field4 = clazz.getDeclaredField("\u00d300000");
                Field field5 = clazz.getDeclaredField("float");
                Field field6 = clazz.getDeclaredField(MissileCandidateRuntime.GRID_STATE_FIELD);
                if (field6.getType() != FastGridState.class || Modifier.isStatic(field6.getModifiers())) {
                    return NO_FIELDS;
                }
                for (Field field7 : fieldArray = new Field[]{field, field2, field3, field4, field5, field6}) {
                    if (field7.trySetAccessible()) continue;
                    return NO_FIELDS;
                }
                return fieldArray;
            }
            catch (Throwable throwable) {
                return NO_FIELDS;
            }
        }
    };

    private MissileCandidateRuntime() {
    }

    public static long publishedCount() {
        return PUBLISHED.sum();
    }

    public static long wave2HitCount() {
        return WAVE2_HIT.sum();
    }

    public static long leaderHitCount() {
        return LEADER_HIT.sum();
    }

    public static long vanillaFallbackCount() {
        return VANILLA_FALLBACK.sum();
    }

    public static void resetStatsForTest() {
        PUBLISHED.reset();
        WAVE2_HIT.reset();
        LEADER_HIT.reset();
        VANILLA_FALLBACK.reset();
    }

    public static String statsLine() {
        return "published=" + MissileCandidateRuntime.publishedCount() + " wave2Hits=" + MissileCandidateRuntime.wave2HitCount() + " leaderHits=" + MissileCandidateRuntime.leaderHitCount() + " vanillaFallbacks=" + MissileCandidateRuntime.vanillaFallbackCount();
    }

    private static MethodHandle methodFor(Class<?> clazz, String string) {
        try {
            return MissileCandidateRuntime.methodHandle(clazz.getMethod(string, new Class[0]));
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static MethodHandle methodHandle(Method method) {
        try {
            try {
                return MethodHandles.publicLookup().unreflect(method);
            }
            catch (IllegalAccessException illegalAccessException) {
                if (!method.trySetAccessible()) {
                    return null;
                }
                return MethodHandles.privateLookupIn(method.getDeclaringClass(), MethodHandles.lookup()).unreflect(method);
            }
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    public static void publishIfRouteA(Object object) {
        try {
            MissileCandidateRuntime.publishIfRouteAChecked(object);
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    public static Iterator<Object> iterator(Object object) {
        try {
            Iterator<Object> iterator = MissileCandidateRuntime.iteratorChecked(object);
            if (iterator != null) {
                return iterator;
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        VANILLA_FALLBACK.increment();
        return MissileCandidateRuntime.vanilla(object);
    }

    private static void publishIfRouteAChecked(Object object) throws Throwable {
        if (object == null || !FighterMissileSquadCachePatch.isApplied(object.getClass().getClassLoader()) || !MissileCandidateRuntime.routeA()) {
            return;
        }
        if (!WaveContext.isWave1()) {
            return;
        }
        if (!FastGridState.readOnlyAiPhase()) {
            return;
        }
        if (!DualLaneGate.exact(object, FIGHTER)) {
            return;
        }
        Object object2 = DualLaneGate.get(object, "ship");
        Object object3 = DualLaneGate.get(object, "wing");
        if (object2 == null || object3 == null || !DualLaneGate.exact(object2, SHIP)) {
            return;
        }
        if (DualLaneGate.wing(object, object2) != object3) {
            return;
        }
        if (DualLaneGate.leader(object3) != object2) {
            return;
        }
        if (DualLaneGate.isReturning(object3, object2) || !DualLaneGate.cleanWing(object3)) {
            return;
        }
        MissileCandidateRegistry.Snapshot snapshot = MissileCandidateRegistry.find(object3);
        long l = MissileCandidateRegistry.epoch();
        if (snapshot != null && snapshot.epoch == l && snapshot.wing == object3 && snapshot.leader == object2) {
            return;
        }
        Geo geo = MissileCandidateRuntime.geography(object2);
        if (!MissileCandidateRuntime.reuseGate(geo)) {
            return;
        }
        MissileCandidateRuntime.publish(object2, object3, object2, geo);
    }

    private static Iterator<Object> iteratorChecked(Object object) throws Throwable {
        if (object == null || !FighterMissileSquadCachePatch.isApplied(object.getClass().getClassLoader()) || !DualLaneGate.exact(object, FIGHTER)) {
            return null;
        }
        Object object2 = DualLaneGate.get(object, "ship");
        Object object3 = DualLaneGate.get(object, "wing");
        if (object2 == null || object3 == null || !DualLaneGate.exact(object2, SHIP)) {
            return null;
        }
        if (DualLaneGate.wing(object, object2) != object3) {
            return null;
        }
        Object object4 = DualLaneGate.leader(object3);
        if (object4 == null) {
            return null;
        }
        if (WaveContext.isWave1()) {
            MissileCandidateRegistry.Snapshot snapshot;
            if (object4 != object2) {
                return null;
            }
            if (DualLaneGate.isReturning(object3, object2) || !DualLaneGate.cleanWing(object3)) {
                return null;
            }
            if (!FastGridState.readOnlyAiPhase()) {
                return null;
            }
            Geo geo = MissileCandidateRuntime.geography(object2);
            if (!MissileCandidateRuntime.reuseGate(geo)) {
                return null;
            }
            if (MissileCandidateRuntime.routeA() ? (snapshot = MissileCandidateRegistry.find(object3)) == null || snapshot.epoch != MissileCandidateRegistry.epoch() || snapshot.wing != object3 || snapshot.leader != object4 || !MissileCandidateRuntime.geometryMatches(snapshot, geo) : (snapshot = MissileCandidateRuntime.publish(object2, object3, object4, geo)) == null) {
                return null;
            }
            Object object5 = MissileCandidateRuntime.location(object2);
            float f = MissileCandidateRuntime.vectorX(object5);
            float f2 = MissileCandidateRuntime.vectorY(object5);
            float f3 = MissileCandidateRuntime.radius(object2);
            if (!(MissileCandidateRuntime.finite(f) && MissileCandidateRuntime.finite(f2) && MissileCandidateRuntime.finite(f3) && f3 > 0.0f)) {
                return null;
            }
            if (Float.compare(f, snapshot.leaderX) != 0 || Float.compare(f2, snapshot.leaderY) != 0 || Float.compare(f3, snapshot.rLeader) != 0) {
                return null;
            }
            int[] nArray = MissileCandidateRegistry.queryRect(snapshot, f, f2, f3);
            List<Object> list = MissileCandidateRegistry.orderedForQuery(snapshot, nArray);
            if (list == null) {
                return null;
            }
            LEADER_HIT.increment();
            return list.iterator();
        }
        if (WaveContext.isWave2()) {
            if (object4 == object2) {
                return null;
            }
            if (DualLaneGate.isReturning(object3, object2) || !DualLaneGate.cleanWing(object3)) {
                return null;
            }
            if (!FastGridState.readOnlyAiPhase()) {
                return null;
            }
            MissileCandidateRegistry.Snapshot snapshot = MissileCandidateRegistry.find(object3);
            if (snapshot == null) {
                return null;
            }
            if (snapshot.epoch != MissileCandidateRegistry.epoch()) {
                return null;
            }
            if (snapshot.wing != object3 || snapshot.leader != object4) {
                return null;
            }
            Geo geo = MissileCandidateRuntime.geography(object2);
            if (!MissileCandidateRuntime.reuseGate(geo) || !MissileCandidateRuntime.geometryMatches(snapshot, geo)) {
                return null;
            }
            Object object6 = MissileCandidateRuntime.location(object2);
            float f = MissileCandidateRuntime.vectorX(object6);
            float f4 = MissileCandidateRuntime.vectorY(object6);
            float f5 = MissileCandidateRuntime.radius(object2);
            if (!(MissileCandidateRuntime.finite(f) && MissileCandidateRuntime.finite(f4) && MissileCandidateRuntime.finite(f5) && f5 > 0.0f)) {
                return null;
            }
            float f6 = f - snapshot.leaderX;
            float f7 = f4 - snapshot.leaderY;
            float f8 = (float)Math.sqrt((double)f6 * (double)f6 + (double)f7 * (double)f7);
            if (!MissileCandidateRegistry.wingmanReuseAllowed(f6, f7, f8, snapshot.rLeader, f5, snapshot.rWing)) {
                return null;
            }
            int[] nArray = MissileCandidateRegistry.queryRect(snapshot, f, f4, f5);
            List<Object> list = MissileCandidateRegistry.orderedForQuery(snapshot, nArray);
            if (list == null) {
                return null;
            }
            WAVE2_HIT.increment();
            return list.iterator();
        }
        return null;
    }

    private static MissileCandidateRegistry.Snapshot publish(Object object, Object object2, Object object3, Geo geo) {
        try {
            Object[][] objectArray;
            int n;
            int n2;
            int n3;
            int n4;
            if (!WaveContext.isWave1() || !FastGridState.readOnlyAiPhase()) {
                return null;
            }
            if (DualLaneGate.isReturning(object2, object) || !DualLaneGate.cleanWing(object2)) {
                return null;
            }
            long l = MissileCandidateRegistry.epoch();
            Object object4 = MissileCandidateRuntime.location(object);
            float f = MissileCandidateRuntime.vectorX(object4);
            float f2 = MissileCandidateRuntime.vectorY(object4);
            float f3 = MissileCandidateRuntime.radius(object);
            if (!(MissileCandidateRuntime.finite(f) && MissileCandidateRuntime.finite(f2) && MissileCandidateRuntime.finite(f3) && f3 > 0.0f)) {
                return null;
            }
            float f4 = 400.0f + 2.0f * f3 + 700.0f;
            int[] nArray = MissileCandidateRegistry.cellRect(f, f2, f4 / 2.0f, geo.cell, geo.offX, geo.offY);
            int[] nArray2 = MissileCandidateRuntime.clamp(nArray, geo.width, geo.height);
            if (nArray2 == null) {
                n4 = nArray[0];
                n3 = nArray[2];
                n2 = 0;
                n = 0;
                objectArray = FastGridState.EMPTY_RECT;
            } else {
                n4 = nArray2[0];
                n3 = nArray2[2];
                n2 = nArray2[1] - n4 + 1;
                n = nArray2[3] - n3 + 1;
                objectArray = geo.fastState.copyRectCells(n4, n3, n2, n);
                if (objectArray == null) {
                    return null;
                }
            }
            if (l != MissileCandidateRegistry.epoch() || !WaveContext.isWave1()) {
                return null;
            }
            MissileCandidateRegistry.Snapshot snapshot = new MissileCandidateRegistry.Snapshot(l, object2, object3, geo.grid, geo.offX, geo.offY, geo.cell, geo.width, geo.height, n4, n3, n2, n, f, f2, f3, f3, NO_ENTRIES, objectArray, objectArray != FastGridState.EMPTY_RECT);
            MissileCandidateRegistry.publish(snapshot);
            PUBLISHED.increment();
            return snapshot;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static Iterator<Object> vanilla(Object object) {
        try {
            Object object2 = DualLaneGate.get(object, "ship");
            if (object2 == null) {
                return EMPTY;
            }
            Class<?> clazz = object2.getClass();
            EngineAccess engineAccess = ENGINE_ACCESS.get(clazz);
            if (engineAccess == NO_ENGINE) {
                return EMPTY;
            }
            Object object3 = engineAccess.getInstance.invoke();
            if (object3 == null || !engineAccess.engineType.isInstance(object3)) {
                return EMPTY;
            }
            Object object4 = engineAccess.getAiGridMissiles.invoke(object3);
            if (object4 == null) {
                return EMPTY;
            }
            EntityAccess entityAccess = ENTITY_ACCESS.get(clazz);
            if (entityAccess.getLocation == null || entityAccess.getCollisionRadius == null) {
                return EMPTY;
            }
            Object object5 = entityAccess.getLocation.invoke(object2);
            if (object5 == null) {
                return EMPTY;
            }
            Object object6 = entityAccess.getCollisionRadius.invoke(object2);
            if (!(object6 instanceof Number)) {
                return EMPTY;
            }
            float f = ((Number)object6).floatValue();
            MethodHandle methodHandle = GRID_QUERY.get(object4.getClass());
            if (methodHandle == null) {
                return EMPTY;
            }
            Object object7 = methodHandle.invoke(object4, object5, 400.0f + 2.0f * f, 400.0f + 2.0f * f);
            if (!(object7 instanceof Iterator)) {
                return EMPTY;
            }
            Iterator iterator = (Iterator)object7;
            return iterator;
        }
        catch (Throwable throwable) {
            return EMPTY;
        }
    }

    private static Geo geography(Object object) {
        try {
            FastGridState fastGridState;
            Class<?> clazz = object.getClass();
            EngineAccess engineAccess = ENGINE_ACCESS.get(clazz);
            if (engineAccess == NO_ENGINE) {
                return null;
            }
            Object object2 = engineAccess.getInstance.invoke();
            if (object2 == null || object2.getClass() != engineAccess.engineType) {
                return null;
            }
            Object object3 = engineAccess.getAiGridMissiles.invoke(object2);
            if (object3 == null) {
                return null;
            }
            Class<?> clazz2 = object3.getClass();
            if (clazz2.getClassLoader() != clazz.getClassLoader()) {
                return null;
            }
            if (!GRID.equals(clazz2.getName())) {
                return null;
            }
            Field[] fieldArray = GRID_FIELDS.get(clazz2);
            if (fieldArray == NO_FIELDS) {
                return null;
            }
            float f = fieldArray[0].getFloat(object3);
            float f2 = fieldArray[1].getFloat(object3);
            float f3 = fieldArray[2].getFloat(object3);
            int n = fieldArray[3].getInt(object3);
            int n2 = fieldArray[4].getInt(object3);
            Object object4 = fieldArray[5].get(object3);
            if (!(Float.isFinite(f) && Float.isFinite(f2) && Float.isFinite(f3))) {
                return null;
            }
            if (n <= 0 || n2 <= 0) {
                return null;
            }
            if (!(object4 instanceof FastGridState) || (fastGridState = (FastGridState)object4).width() != n || fastGridState.height() != n2) {
                return null;
            }
            return new Geo(object3, f, f2, f3, n, n2, fastGridState);
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static boolean reuseGate(Geo geo) {
        return geo != null && geo.fastState != null && Float.compare(geo.cell, 300.0f) == 0 && geo.width > 0 && geo.height > 0;
    }

    private static boolean geometryMatches(MissileCandidateRegistry.Snapshot snapshot, Geo geo) {
        return snapshot.grid == geo.grid && Float.compare(snapshot.cell, geo.cell) == 0 && Float.compare(snapshot.offsetX, geo.offX) == 0 && Float.compare(snapshot.offsetY, geo.offY) == 0 && snapshot.width == geo.width && snapshot.height == geo.height;
    }

    private static boolean routeA() {
        try {
            return "always".equals(System.getProperty(MODE_PROPERTY));
        }
        catch (Throwable throwable) {
            return false;
        }
    }

    private static Object location(Object object) throws Throwable {
        if (object == null) {
            throw new NoSuchMethodException("null entity");
        }
        EntityAccess entityAccess = ENTITY_ACCESS.get(object.getClass());
        if (entityAccess.getLocation == null) {
            throw new NoSuchMethodException("getLocation");
        }
        Object object2 = entityAccess.getLocation.invoke(object);
        if (object2 == null) {
            throw new NoSuchFieldException("null location");
        }
        return object2;
    }

    private static Field[] vectorFields(Object object) {
        if (object == null) {
            return NO_FIELDS;
        }
        return VECTOR_FIELDS.get(object.getClass());
    }

    private static float vectorX(Object object) throws ReflectiveOperationException {
        Field[] fieldArray = MissileCandidateRuntime.vectorFields(object);
        if (fieldArray == NO_FIELDS) {
            throw new NoSuchFieldException("Vector2f.x");
        }
        return fieldArray[0].getFloat(object);
    }

    private static float vectorY(Object object) throws ReflectiveOperationException {
        Field[] fieldArray = MissileCandidateRuntime.vectorFields(object);
        if (fieldArray == NO_FIELDS) {
            throw new NoSuchFieldException("Vector2f.y");
        }
        return fieldArray[1].getFloat(object);
    }

    private static float radius(Object object) throws Throwable {
        if (object == null) {
            throw new NoSuchMethodException("null entity");
        }
        EntityAccess entityAccess = ENTITY_ACCESS.get(object.getClass());
        if (entityAccess.getCollisionRadius == null) {
            throw new NoSuchMethodException("getCollisionRadius");
        }
        Object object2 = entityAccess.getCollisionRadius.invoke(object);
        return ((Number)object2).floatValue();
    }

    private static boolean finite(float f) {
        return Float.isFinite(f);
    }

    private static int[] clamp(int[] nArray, int n, int n2) {
        if (nArray == null || nArray.length < 4 || n <= 0 || n2 <= 0) {
            return null;
        }
        int n3 = Math.max(nArray[0], 0);
        int n4 = Math.min(nArray[1], n - 1);
        int n5 = Math.max(nArray[2], 0);
        int n6 = Math.min(nArray[3], n2 - 1);
        if (n3 > n4 || n5 > n6) {
            return null;
        }
        return new int[]{n3, n4, n5, n6};
    }

    private static final class Geo {
        final Object grid;
        final float cell;
        final float offX;
        final float offY;
        final int width;
        final int height;
        final FastGridState fastState;

        Geo(Object object, float f, float f2, float f3, int n, int n2, FastGridState fastGridState) {
            this.grid = object;
            this.cell = f;
            this.offX = f2;
            this.offY = f3;
            this.width = n;
            this.height = n2;
            this.fastState = fastGridState;
        }
    }

    private static final class EngineAccess {
        final Class<?> engineType;
        final MethodHandle getInstance;
        final MethodHandle getAiGridMissiles;

        EngineAccess(Class<?> clazz, MethodHandle methodHandle, MethodHandle methodHandle2) {
            this.engineType = clazz;
            this.getInstance = methodHandle;
            this.getAiGridMissiles = methodHandle2;
        }
    }

    private static final class EntityAccess {
        final MethodHandle getLocation;
        final MethodHandle getCollisionRadius;

        EntityAccess(MethodHandle methodHandle, MethodHandle methodHandle2) {
            this.getLocation = methodHandle;
            this.getCollisionRadius = methodHandle2;
        }
    }
}

