package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.CompactStatMapTransformer;
import perf.galaxy.stat.CompactStatMapOwner;

public final class CompactStatMapTransformerTest {
    private static final String MUTABLE_STAT = "com/fs/starfarer/api/combat/MutableStat";
    private static final String STAT_BONUS = "com/fs/starfarer/api/combat/StatBonus";
    private static final String TEMP = "com/fs/starfarer/api/combat/MutableStatWithTempMods";
    private static final String OWNER = "perf/galaxy/stat/CompactStatMapOwner";
    private static final String COMPACT = "Lperf/galaxy/stat/CompactStatModMap;";
    private static final String SYNC = "Lperf/galaxy/stat/SyncCompactStatModMap;";
    private static final String SCENARIO = "perf/galaxy/test/CompactStatMapTransformerTest$StatBehaviorScenario";

    private CompactStatMapTransformerTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("stat transformer: rewrites three API classes with valid shape", CompactStatMapTransformerTest::shape);
        runner.run("stat transformer: transformed classes keep vanilla stat semantics", CompactStatMapTransformerTest::behavior);
    }

    private static void shape() {
        final byte[] ms = CompactStatMapTransformer.patch(readClassBytes(MUTABLE_STAT));
        final byte[] sb = CompactStatMapTransformer.patch(readClassBytes(STAT_BONUS));
        final byte[] temp = CompactStatMapTransformer.patch(readClassBytes(TEMP));
        check(ms != null && sb != null && temp != null, "all three target classes patched");
        final ClassNode msNode = parse(ms);
        check(msNode.interfaces.contains(OWNER), "MutableStat implements owner");
        assertField(msNode, "flatMods", COMPACT, false);
        assertField(msNode, "percentMods", COMPACT, false);
        assertField(msNode, "multMods", COMPACT, false);
        check(hasMethod(msNode, "ssoptimizer$getMapSlot", "(IZ)" + COMPACT), "getMapSlot added");
        check(hasMethod(msNode, "ssoptimizer$markDirtyFromMapView", "()V"), "markDirty added");
        final ClassNode sbNode = parse(sb);
        check(sbNode.interfaces.contains(OWNER), "StatBonus implements owner");
        assertField(sbNode, "flatBonuses", SYNC, true);
        assertField(sbNode, "percentBonuses", SYNC, true);
        assertField(sbNode, "multBonuses", SYNC, true);
        final MethodNode createSync = findMethod(sbNode, "ssoptimizer$createSyncSlot", "(I)" + SYNC);
        check(createSync != null && (createSync.access & Opcodes.ACC_SYNCHRONIZED) != 0
                && (createSync.access & Opcodes.ACC_PRIVATE) != 0, "createSyncSlot private synchronized");
        final ClassNode tempNode = parse(temp);
        assertField(tempNode, "tempMods", "Ljava/util/LinkedHashMap;", false);
        check(findMethod(tempNode, "hasMod", "(Ljava/lang/String;)Z") != null, "hasMod present");
        check(findMethod(tempNode, "removeTemporaryMod", "(Ljava/lang/String;)V") != null, "removeTemporaryMod present");
        check(CompactStatMapTransformer.patch(readClassBytes("perf/galaxy/test/CompactStatMapTransformerTest")) == null, "unrelated class ignored");
    }

    private static void behavior() {
        try {
            final byte[] ms = CompactStatMapTransformer.patch(readClassBytes(MUTABLE_STAT));
            final byte[] sb = CompactStatMapTransformer.patch(readClassBytes(STAT_BONUS));
            final byte[] temp = CompactStatMapTransformer.patch(readClassBytes(TEMP));
            final IsolatedStatClassLoader loader = new IsolatedStatClassLoader(CompactStatMapTransformerTest.class.getClassLoader());
            loader.define("com.fs.starfarer.api.combat.MutableStat", ms);
            loader.define("com.fs.starfarer.api.combat.StatBonus", sb);
            loader.define("com.fs.starfarer.api.combat.MutableStatWithTempMods", temp);
            loader.define("com.fs.starfarer.api.combat.MutableStatWithTempMods$TemporaryStatMod",
                    readClassBytes("com/fs/starfarer/api/combat/MutableStatWithTempMods$TemporaryStatMod"));
            final Class<?> scenarioClass = loader.define("perf.galaxy.test.CompactStatMapTransformerTest$StatBehaviorScenario", readClassBytes(SCENARIO));
            final Runnable scenario = (Runnable) scenarioClass.getDeclaredConstructor().newInstance();
            scenario.run();
        } catch (AssertionError failure) {
            throw failure;
        } catch (Exception failure) {
            throw new AssertionError(failure);
        }
    }

    public static final class StatBehaviorScenario implements Runnable {
        public StatBehaviorScenario() {
        }

        @Override
        public void run() {
            final com.fs.starfarer.api.combat.MutableStat stat = new com.fs.starfarer.api.combat.MutableStat(100.0F);
            final CompactStatMapOwner owner = (CompactStatMapOwner) stat;
            stat.modifyFlat("zero", 0.0F);
            stat.modifyPercent("zero", 0.0F);
            stat.modifyMult("one", 1.0F);
            check(stat.getFlatStatMod("missing") == null && stat.getPercentStatMod("missing") == null
                    && stat.getMultStatMod("missing") == null, "missing stat mods");
            check(stat.getFlatMods().isEmpty() && stat.isUnmodified(), "zero mods stay lazy");
            check(owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false) == null
                    && owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_PERCENT, false) == null
                    && owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_MULT, false) == null, "empty slots lazy");
            stat.modifyFlat("f1", 20.0F, "flat");
            stat.modifyPercent("p1", 50.0F, "pct");
            stat.modifyMult("m1", 2.0F, "mult");
            check(Math.abs(stat.getModifiedValue() - 340.0F) < 1e-4F, "modified value 340, got " + stat.getModifiedValue());
            check(Math.abs(stat.getFlatMod() - 20.0F) < 1e-4F && Math.abs(stat.getPercentMod() - 50.0F) < 1e-4F
                    && Math.abs(stat.getMult() - 2.0F) < 1e-4F && Math.abs(stat.computeMultMod() - 2.0F) < 1e-4F, "derived mods");
            final com.fs.starfarer.api.combat.MutableStat copy = stat.createCopy();
            check(Math.abs(copy.getModifiedValue() - 340.0F) < 1e-4F, "copy value");
            check(((CompactStatMapOwner) copy).ssoptimizer$getMapSlot(0, false).getClass()
                    == perf.galaxy.stat.CompactStatModMap.class, "copy uses compact map");
            final java.util.HashMap<String, com.fs.starfarer.api.combat.MutableStat.StatMod> flatView = stat.getFlatMods();
            check(flatView.size() == 1, "flat view size");
            flatView.clear();
            check(Math.abs(stat.getModifiedValue() - 300.0F) < 1e-4F, "view clear marks dirty");
            stat.unmodify();
            check(stat.isUnmodified() && Math.abs(stat.getModifiedValue() - 100.0F) < 1e-4F, "unmodify all");
            check(owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false) == null, "unmodify resets flat slot");
            stat.modifyFlat("s1", 10.0F, "descF");
            stat.modifyPercent("s1", 25.0F, "descP");
            stat.unmodify("s1");
            check(stat.isUnmodified(), "unmodify by source");
            stat.modifyFlat("a", 5.0F, "a");
            final com.fs.starfarer.api.combat.MutableStat viewStat = new com.fs.starfarer.api.combat.MutableStat(10.0F);
            viewStat.modifyFlat("x", 5.0F, "x");
            viewStat.getFlatMods().put("y", new com.fs.starfarer.api.combat.MutableStat.StatMod(
                    "y", com.fs.starfarer.api.combat.MutableStat.StatModType.FLAT, 20.0F, null));
            check(Math.abs(viewStat.getModifiedValue() - 35.0F) < 1e-4F, "external view write marks dirty, got " + viewStat.getModifiedValue());
            readResolveCheck(stat);

            final com.fs.starfarer.api.combat.StatBonus bonusA = new com.fs.starfarer.api.combat.StatBonus();
            final CompactStatMapOwner bonusOwner = (CompactStatMapOwner) bonusA;
            bonusA.modifyFlat("zero", 0.0F);
            bonusA.modifyMult("one", 1.0F);
            check(bonusA.getFlatBonus("missing") == null && bonusA.getFlatBonuses().isEmpty(), "bonus empty");
            check(bonusOwner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false) == null, "bonus slot lazy");
            bonusA.modifyFlat("b1", 10.0F);
            bonusA.modifyPercent("b2", 25.0F);
            bonusA.modifyMult("b3", 1.5F);
            check(bonusOwner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false).getClass()
                    == perf.galaxy.stat.SyncCompactStatModMap.class, "bonus uses sync map");
            check(Math.abs(bonusA.computeEffective(40.0F) - 90.0F) < 1e-4F, "bonus effective 90, got " + bonusA.computeEffective(40.0F));
            final com.fs.starfarer.api.combat.StatBonus bonusB = bonusA.createCopy();
            check(Math.abs(bonusB.computeEffective(40.0F) - 90.0F) < 1e-4F && bonusA.equals(bonusB), "bonus copy equals");
            final com.fs.starfarer.api.combat.MutableStat fromBonus = new com.fs.starfarer.api.combat.MutableStat(40.0F);
            fromBonus.applyMods(bonusA);
            check(Math.abs(fromBonus.getModifiedValue() - 90.0F) < 1e-4F, "applyMods(StatBonus)");
            bonusA.getMultBonuses().clear();
            check(Math.abs(bonusA.computeEffective(40.0F) - 60.0F) < 1e-4F, "bonus view clear marks dirty");
            bonusA.getFlatBonuses().put("b4", new com.fs.starfarer.api.combat.MutableStat.StatMod(
                    "b4", com.fs.starfarer.api.combat.MutableStat.StatModType.FLAT, 1.0F, null));
            check(Math.abs(bonusA.computeEffective(40.0F) - 61.0F) < 1e-4F, "bonus external view write, got " + bonusA.computeEffective(40.0F));
            StatBonusReadResolveCheck(bonusA);

            final com.fs.starfarer.api.combat.MutableStatWithTempMods temp =
                    new com.fs.starfarer.api.combat.MutableStatWithTempMods(10.0F);
            check(!temp.hasMod("none"), "temp empty hasMod");
            temp.removeTemporaryMod("none");
            temp.advance(5.0F);
            temp.addTemporaryModFlat(2.0F, "raid", "raid", -4.0F);
            check(temp.hasMod("raid"), "temp mod registered");
            check(Math.abs(temp.getModifiedValue() - 6.0F) < 1e-4F, "temp mod value 6");
            temp.advance(3.0F);
            check(!temp.hasMod("raid") && Math.abs(temp.getModifiedValue() - 10.0F) < 1e-4F, "temp mod expired");
        }

        private static void readResolveCheck(final com.fs.starfarer.api.combat.MutableStat stat) {
            try {
                final java.lang.reflect.Method readResolve =
                        com.fs.starfarer.api.combat.MutableStat.class.getDeclaredMethod("readResolve");
                readResolve.setAccessible(true);
                stat.modifyFlat("rr", 1.0F, "rr");
                check(readResolve.invoke(stat) == stat, "MutableStat readResolve returns this");
                final java.lang.reflect.Field mult =
                        com.fs.starfarer.api.combat.MutableStat.class.getDeclaredField("mult");
                mult.setAccessible(true);
                check(mult.getFloat(stat) == 1.0F, "readResolve resets mult to 1");
                final java.lang.reflect.Field dirty =
                        com.fs.starfarer.api.combat.MutableStat.class.getDeclaredField("needsRecompute");
                dirty.setAccessible(true);
                check(dirty.getBoolean(stat), "readResolve marks needsRecompute");
                check(Math.abs(stat.getModifiedValue() - 106.0F) < 1e-4F, "recompute after readResolve, got " + stat.getModifiedValue());
            } catch (AssertionError failure) {
                throw failure;
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        }

        private static void StatBonusReadResolveCheck(final com.fs.starfarer.api.combat.StatBonus bonus) {
            try {
                final java.lang.reflect.Method readResolve =
                        com.fs.starfarer.api.combat.StatBonus.class.getDeclaredMethod("readResolve");
                readResolve.setAccessible(true);
                check(readResolve.invoke(bonus) == bonus, "StatBonus readResolve returns this");
            } catch (AssertionError failure) {
                throw failure;
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        }

        private static void check(boolean condition, String message) {
            if (!condition) {
                throw new AssertionError(message);
            }
        }
    }

    private static final class IsolatedStatClassLoader extends ClassLoader {
        private final Map<String, Class<?>> defined = new HashMap<String, Class<?>>();

        IsolatedStatClassLoader(final ClassLoader parent) {
            super(parent);
        }

        Class<?> define(final String name, final byte[] bytes) {
            final Class<?> cls = defineClass(name, bytes, 0, bytes.length);
            defined.put(name, cls);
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

    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = CompactStatMapTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("missing class resource: " + internalName);
            }
            return in.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static ClassNode parse(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static void assertField(final ClassNode node, final String name, final String desc, final boolean expectVolatile) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name)) {
                check(desc.equals(field.desc), node.name + "." + name + " desc=" + field.desc);
                check(((field.access & Opcodes.ACC_VOLATILE) != 0) == expectVolatile, node.name + "." + name + " volatile");
                return;
            }
        }
        throw new AssertionError("missing field " + node.name + "." + name);
    }

    private static boolean hasMethod(final ClassNode node, final String name, final String desc) {
        return findMethod(node, name, desc) != null;
    }

    private static MethodNode findMethod(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
