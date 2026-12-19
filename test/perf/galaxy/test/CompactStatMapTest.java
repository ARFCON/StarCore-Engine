package perf.galaxy.test;

import com.fs.starfarer.api.combat.MutableStat;
import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.StaxDriver;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import perf.galaxy.stat.CompactStatMapOwner;
import perf.galaxy.stat.CompactStatModHashMapView;
import perf.galaxy.stat.CompactStatModMap;
import perf.galaxy.stat.SyncCompactStatModMap;

public final class CompactStatMapTest {
    private CompactStatMapTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("stat map: storage tiers preserve insertion order", CompactStatMapTest::tiers);
        runner.run("stat map: iterators drain overflow and inline entries", CompactStatMapTest::iterators);
        runner.run("stat map: null keys and values plus statModsEqual", CompactStatMapTest::nullsAndEquality);
        runner.run("stat map: sync map concurrent writes and snapshots", CompactStatMapTest::syncConcurrency);
        runner.run("stat map: hash map view is live and marks dirty", CompactStatMapTest::hashMapView);
        runner.run("stat map: xstream implicit map round-trip", CompactStatMapTest::xstreamRoundTrip);
    }

    private static MutableStat.StatMod mod(final String source, final float value) {
        return new MutableStat.StatMod(source, MutableStat.StatModType.FLAT, value, null);
    }

    private static void tiers() {
        final CompactStatModMap map = new CompactStatModMap();
        check(map.isEmpty(), "empty map");
        check(map.sumValues() == 0.0F && map.multiplyValues() == 1.0F, "empty aggregation");
        check(map.put("k0", mod("k0", 2.0F)) == null && map.size() == 1, "singleton put");
        check(map.get("k0").value == 2.0F && map.sumValues() == 2.0F && map.multiplyValues() == 2.0F, "singleton values");
        check(map.put("k0", mod("k0", 3.0F)).value == 2.0F && map.size() == 1 && map.get("k0").value == 3.0F, "singleton overwrite");
        for (int i = 1; i <= 7; i++) {
            check(map.put("k" + i, mod("k" + i, i + 1.0F)) == null, "inline put " + i);
        }
        check(map.size() == 8, "inline full");
        check(new ArrayList<String>(map.keySet()).equals(List.of("k0", "k1", "k2", "k3", "k4", "k5", "k6", "k7")), "inline order");
        map.put("k3", mod("k3", 30.0F));
        check(new ArrayList<String>(map.keySet()).equals(List.of("k0", "k1", "k2", "k3", "k4", "k5", "k6", "k7")), "overwrite keeps order");
        check(map.get("k3").value == 30.0F, "overwrite value");
        for (int i = 8; i <= 11; i++) {
            check(map.put("k" + i, mod("k" + i, 1.5F)) == null, "overflow put " + i);
        }
        check(map.size() == 12, "overflow size");
        check(new ArrayList<String>(map.keySet()).equals(List.of("k0", "k1", "k2", "k3", "k4", "k5", "k6", "k7", "k8", "k9", "k10", "k11")), "overflow order");
        for (int i = 0; i < 12; i++) {
            check(map.remove("k" + i) != null, "remove " + i);
        }
        check(map.isEmpty() && map.size() == 0, "drained to empty");
        map.put("a", mod("a", 4.0F));
        map.put("b", mod("b", 5.0F));
        check(map.sumValues() == 9.0F && map.multiplyValues() == 20.0F, "inline aggregation");
        check(map.remove("a").value == 4.0F && map.size() == 1, "remove inline head");
        check(map.get("b").value == 5.0F && map.sumValues() == 5.0F && map.remove("b").value == 5.0F, "shrink to empty");
        check(map.isEmpty(), "empty again");
        final Map<String, MutableStat.StatMod> ref = new LinkedHashMap<String, MutableStat.StatMod>();
        for (int i = 0; i < 6; i++) {
            map.put("x" + i, mod("x" + i, i + 1.0F));
            ref.put("x" + i, map.get("x" + i));
        }
        check(map.equals(ref) && ref.equals(map) && map.hashCode() == ref.hashCode(), "equals/hashCode parity");
        check(map.toString().equals(ref.toString()), "toString parity");
        check(new ArrayList<Map.Entry<String, MutableStat.StatMod>>(map.entrySet()).size() == 6, "entrySet size");
    }

    private static void iterators() {
        final CompactStatModMap drainAll = new CompactStatModMap();
        for (int i = 0; i < 10; i++) {
            drainAll.put("k" + i, mod("k" + i, i + 1.0F));
        }
        final List<String> visited = new ArrayList<String>();
        final Iterator<String> it = drainAll.keySet().iterator();
        while (it.hasNext()) {
            visited.add(it.next());
            it.remove();
        }
        check(visited.size() == 10 && drainAll.isEmpty(), "overflow key iterator drain");
        final CompactStatModMap keepFirst = new CompactStatModMap();
        for (int i = 0; i < 10; i++) {
            keepFirst.put("k" + i, mod("k" + i, i + 1.0F));
        }
        final Iterator<Map.Entry<String, MutableStat.StatMod>> it2 = keepFirst.entrySet().iterator();
        while (it2.hasNext()) {
            final Map.Entry<String, MutableStat.StatMod> entry = it2.next();
            if ("k1".equals(entry.getKey())) {
                entry.setValue(mod("k1", 99.0F));
            }
            if (!"k0".equals(entry.getKey())) {
                it2.remove();
            }
        }
        check(keepFirst.size() == 1 && keepFirst.get("k0").value == 1.0F, "entry iterator keeps first");
        final Iterator<MutableStat.StatMod> vit = keepFirst.values().iterator();
        check(vit.next() != null, "value iterator next");
        vit.remove();
        check(keepFirst.isEmpty(), "value iterator remove");
    }

    private static void nullsAndEquality() {
        final CompactStatModMap map = new CompactStatModMap();
        map.put(null, null);
        check(map.size() == 1 && map.containsKey(null) && map.containsValue(null) && map.get(null) == null, "null key and value");
        check(map.sumValues() == 0.0F && map.multiplyValues() == 1.0F, "null value aggregation");
        map.put("a", mod("a", 10.0F));
        map.put("b", null);
        check(map.size() == 3 && map.containsKey("b") && map.sumValues() == 10.0F, "mixed null entries");
        final Iterator<String> it = map.keySet().iterator();
        while (it.hasNext()) {
            if ("a".equals(it.next())) {
                it.remove();
            }
        }
        check(map.size() == 2 && !map.containsKey("a") && map.containsKey(null) && map.containsKey("b"), "null key iteration remove");
        final CompactStatModMap first = new CompactStatModMap();
        final CompactStatModMap second = new CompactStatModMap();
        check(CompactStatModMap.statModsEqual(null, null) && CompactStatModMap.statModsEqual(null, first) && CompactStatModMap.statModsEqual(first, second), "empty statModsEqual");
        first.put("s1", new MutableStat.StatMod("s1", MutableStat.StatModType.FLAT, 5.0F, "descA"));
        second.put("s1", new MutableStat.StatMod("s1", MutableStat.StatModType.FLAT, 5.0F, "descB"));
        check(CompactStatModMap.statModsEqual(first, second), "desc ignored in statModsEqual");
        second.put("s1", new MutableStat.StatMod("s1", MutableStat.StatModType.FLAT, 6.0F, "descB"));
        check(!CompactStatModMap.statModsEqual(first, second), "value compared in statModsEqual");
    }

    private static void syncConcurrency() {
        final SyncCompactStatModMap mapA = new SyncCompactStatModMap();
        final SyncCompactStatModMap mapB = new SyncCompactStatModMap();
        final AtomicBoolean running = new AtomicBoolean(true);
        final ExecutorService pool = Executors.newFixedThreadPool(4);
        final CountDownLatch started = new CountDownLatch(4);
        try {
            final Future<?> writerA = pool.submit(() -> {
                started.countDown();
                int i = 0;
                while (running.get()) {
                    final String key = "mod_" + (i++ & 15);
                    mapA.put(key, mod(key, (i & 7) + 1.0F));
                    if ((i & 7) == 0) {
                        mapA.remove("mod_" + ((i + 5) & 15));
                    }
                }
            });
            final Future<?> writerB = pool.submit(() -> {
                started.countDown();
                int i = 0;
                while (running.get()) {
                    final String key = "mod_" + (i++ & 7);
                    mapB.put(key, mod(key, 2.0F));
                    mapA.putAll(mapB);
                    mapB.putAll(mapA);
                }
            });
            final Future<?> reader = pool.submit(() -> {
                started.countDown();
                while (running.get()) {
                    mapA.sumValues();
                    mapA.multiplyValues();
                    for (MutableStat.StatMod value : mapA.values()) {
                        check(value.source != null, "snapshot value non-null");
                    }
                    check(mapA.entrySet() != null && mapA.keySet() != null, "snapshot views");
                }
            });
            final Future<?> equality = pool.submit(() -> {
                started.countDown();
                while (running.get()) {
                    CompactStatModMap.statModsEqual(mapA, mapB);
                }
            });
            check(started.await(5, TimeUnit.SECONDS), "threads started");
            Thread.sleep(120L);
            running.set(false);
            writerA.get(5, TimeUnit.SECONDS);
            writerB.get(5, TimeUnit.SECONDS);
            reader.get(5, TimeUnit.SECONDS);
            equality.get(5, TimeUnit.SECONDS);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            running.set(false);
            pool.shutdownNow();
        }
    }

    private static void hashMapView() {
        final DummyOwner owner = new DummyOwner(false);
        final HashMap<String, MutableStat.StatMod> view = new CompactStatModHashMapView(owner, CompactStatMapOwner.SLOT_FLAT);
        check(view.isEmpty() && view.size() == 0 && view.get("missing") == null && !view.containsKey("missing"), "read empty view");
        check(view.keySet().isEmpty() && view.values().isEmpty() && view.entrySet().isEmpty(), "empty collection views");
        view.clear();
        check(owner.slots[0] == null && owner.dirtyCount == 0, "clear on empty slot stays lazy");
        view.put("a", mod("a", 12.0F));
        view.put("b", mod("b", 8.0F));
        check(owner.slots[0] != null && owner.dirtyCount == 2 && view.size() == 2, "view writes create slot and mark dirty");
        check(view.get("a").value == 12.0F, "view get");
        check(new LinkedHashMap<String, MutableStat.StatMod>(Map.of("a", view.get("a"), "b", view.get("b"))).equals(view), "view map equals");
        check(view.keySet().remove("a") && owner.dirtyCount == 3 && view.size() == 1, "keySet removes through view");
        final Map.Entry<String, MutableStat.StatMod> only = view.entrySet().iterator().next();
        only.setValue(mod("b", 20.0F));
        check(owner.dirtyCount == 4 && owner.slots[0].get("b").value == 20.0F, "entry setValue marks dirty");
        view.values().clear();
        check(view.isEmpty() && owner.dirtyCount == 5, "values clear marks dirty");
        final DummyOwner syncOwner = new DummyOwner(true);
        final HashMap<String, MutableStat.StatMod> syncView = new CompactStatModHashMapView(syncOwner, CompactStatMapOwner.SLOT_FLAT);
        syncView.put("x", mod("x", 3.0F));
        syncView.put("y", mod("y", 4.0F));
        final Iterator<String> keyIt = syncView.keySet().iterator();
        check("x".equals(keyIt.next()), "sync view order");
        keyIt.remove();
        check(syncOwner.slots[0].size() == 1 && syncOwner.slots[0].get("x") == null && syncOwner.dirtyCount == 3, "sync view iterator remove");
        view.putIfAbsent("z", mod("z", 1.0F));
        view.putIfAbsent("z", mod("z", 2.0F));
        check(view.get("z").value == 1.0F, "putIfAbsent");
        view.computeIfAbsent("c", key -> mod(key, 7.0F));
        view.computeIfPresent("c", (key, value) -> mod(key, 8.0F));
        view.merge("c", mod("c", 2.0F), (left, right) -> mod(left.source, left.value + right.value));
        check(view.get("c").value == 10.0F && view.remove("c", view.get("c")), "compute and merge");
    }

    private static final String[] XSTREAM_OPENS = {
            "java.base/java.util=ALL-UNNAMED",
            "java.base/java.lang=ALL-UNNAMED",
            "java.base/java.lang.reflect=ALL-UNNAMED",
            "java.base/java.text=ALL-UNNAMED",
            "java.base/java.io=ALL-UNNAMED",
            "java.base/java.net=ALL-UNNAMED",
            "java.base/java.time=ALL-UNNAMED",
            "java.base/java.math=ALL-UNNAMED",
            "java.desktop/java.awt.font=ALL-UNNAMED",
            "java.desktop/java.awt=ALL-UNNAMED",
            "java.desktop/java.beans=ALL-UNNAMED"
    };

    private static void xstreamRoundTrip() {
        try {
            Path javaHome = Paths.get(System.getProperty("java.home"), "bin");
            Path javaExe = javaHome.resolve("java.exe");
            if (!Files.isRegularFile(javaExe)) {
                javaExe = javaHome.resolve("java");
            }
            List<String> command = new ArrayList<String>();
            command.add(javaExe.toString());
            for (String open : XSTREAM_OPENS) {
                command.add("--add-opens");
                command.add(open);
            }
            command.add("-cp");
            command.add(System.getProperty("java.class.path"));
            command.add(XStreamRoundTripMain.class.getName());
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            byte[] outputBytes = process.getInputStream().readAllBytes();
            boolean finished = process.waitFor(60L, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new AssertionError("xstream child timed out");
            }
            String output = new String(outputBytes, StandardCharsets.UTF_8);
            check(process.exitValue() == 0, "xstream round-trip child failed (" + process.exitValue() + "): " + output);
        } catch (IOException | InterruptedException failure) {
            if (failure instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new AssertionError(failure);
        }
    }

    public static final class XStreamRoundTripMain {
        private XStreamRoundTripMain() {
        }

        public static void main(String[] args) {
            final XStream xstream = new XStream(new StaxDriver());
            xstream.alias("holder", ImplicitHolder.class);
            xstream.alias("SMod", MutableStat.StatMod.class);
            xstream.aliasAttribute(MutableStat.StatMod.class, "source", "s");
            xstream.aliasAttribute(MutableStat.StatMod.class, "desc", "d");
            xstream.aliasAttribute(MutableStat.StatMod.class, "value", "v");
            xstream.addImplicitMap(ImplicitHolder.class, "flatMods", "fMs", MutableStat.StatMod.class, "source");
            xstream.addImplicitMap(ImplicitHolder.class, "flatBonuses", "fBs", MutableStat.StatMod.class, "source");
            final ImplicitHolder original = new ImplicitHolder();
            original.flatMods = new CompactStatModMap();
            original.flatMods.put("hullmod_a", new MutableStat.StatMod("hullmod_a", MutableStat.StatModType.FLAT, 15.0F, "A"));
            original.flatMods.put("skill_b", new MutableStat.StatMod("skill_b", MutableStat.StatModType.FLAT, -5.0F, "B"));
            original.flatBonuses = new SyncCompactStatModMap();
            original.flatBonuses.put("bonus_1", new MutableStat.StatMod("bonus_1", MutableStat.StatModType.FLAT, 25.0F, "C"));
            final String xml = xstream.toXML(original);
            check(!xml.contains("CompactStatModMap") && !xml.contains("SyncCompactStatModMap"), "no internal map class names in xml");
            check(xml.contains("<fMs ") && xml.contains("<fBs "), "implicit map tags");
            final ImplicitHolder restored = (ImplicitHolder) xstream.fromXML(xml);
            check(restored.flatMods != null && restored.flatMods.getClass() == CompactStatModMap.class, "restored compact map class");
            check(restored.flatMods.size() == 2 && restored.flatMods.sumValues() == 10.0F, "restored compact map values");
            check(new ArrayList<String>(restored.flatMods.keySet()).equals(List.of("hullmod_a", "skill_b")), "restored compact map order");
            check(restored.flatBonuses != null && restored.flatBonuses.getClass() == SyncCompactStatModMap.class, "restored sync map class");
            check(restored.flatBonuses.size() == 1 && restored.flatBonuses.sumValues() == 25.0F, "restored sync map values");
        }
    }

    private static final class DummyOwner implements CompactStatMapOwner {
        final CompactStatModMap[] slots = new CompactStatModMap[3];
        private final boolean sync;
        int dirtyCount;

        DummyOwner(final boolean sync) {
            this.sync = sync;
        }

        @Override
        public CompactStatModMap ssoptimizer$getMapSlot(final int slot, final boolean create) {
            if (slots[slot] == null && create) {
                slots[slot] = sync ? new SyncCompactStatModMap() : new CompactStatModMap();
            }
            return slots[slot];
        }

        @Override
        public void ssoptimizer$markDirtyFromMapView() {
            dirtyCount++;
        }
    }

    private static final class ImplicitHolder {
        private CompactStatModMap flatMods;
        private SyncCompactStatModMap flatBonuses;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
