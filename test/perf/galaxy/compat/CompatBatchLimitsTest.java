package perf.galaxy.compat;

import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import perf.galaxy.api.CompatReport;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.Verdict;
import perf.galaxy.test.TestRunner;

/** W6 B7 offline coverage for T2 multi-provider/caps/lifecycle and T9 empty hot path. */
public final class CompatBatchLimitsTest {
    private CompatBatchLimitsTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T2 multi-provider jar deterministic duplicate version isolation", CompatBatchLimitsTest::multiProvider);
        runner.run("compat T2 limit 256 manifests enforced with structured log", CompatBatchLimitsTest::manifestLimit);
        runner.run("compat T2 limit 64 adapters enforced with structured log", CompatBatchLimitsTest::adapterLimit);
        runner.run("compat T2 adapter jar over 8MiB rejected with structured log", CompatBatchLimitsTest::adapterTooLarge);
        runner.run("compat T2 lifecycle register/sessionStart/unregister/reload fault isolation", CompatBatchLimitsTest::lifecycle);
        runner.run("compat T9 no adapter no json hot path near zero offline microbench", CompatBatchLimitsTest::hotPath);
    }

    private static String providerBody(String id, String api, String version, String ctor, String yield) {
        return "public " + ctor + "() { record(\"" + ctor + "\"); }\n"
                + "private static synchronized void record(String value) {\n"
                + "  String key = \"b7.multi.order\";\n"
                + "  String old = System.getProperty(key);\n"
                + "  System.setProperty(key, old == null || old.isEmpty() ? value : old + \",\" + value);\n"
                + "}\n"
                + "public String id() { return \"" + id + "\"; }\n"
                + "public String version() { return \"" + version + "\"; }\n"
                + "public String apiVersion() { return \"" + api + "\"; }\n"
                + "public java.util.List<String> yields() { return java.util.List.of(\"" + yield + "\"); }\n";
    }

    private static void multiProvider() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        String orderKey = "b7.multi.order";
        for (String key : new String[] {orderKey, "b7.multi.registered", "b7.multi.session"}) System.clearProperty(key);
        try {
            CompatTestSupport.writeMod(mods, "mod.multi", "mod.multi",
                    "{\"schemaVersion\":1,\"id\":\"mod.multi\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\"}");
            String valid = providerBody("mod.multi", "1.0", "1.0.0", "Valid", "render.frame-probe")
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { System.setProperty(\"b7.multi.registered\", \"Valid\"); host.hooks().parallel((phase, item, className) -> \"x.Blocked\".equals(className) ? perf.galaxy.api.Verdict.DENY : perf.galaxy.api.Verdict.ALLOW); }\n"
                    + "public void onGameSessionStart(perf.galaxy.api.GalaxyHost host) { System.setProperty(\"b7.multi.session\", \"Valid\"); }\n";
            String wrongId = providerBody("mod.other", "1.0", "1.0.0", "WrongId", "campaign.parallel");
            String badApi = providerBody("mod.multi", "2.0", "9.9.9", "BadApi", "combat.ai.parallel");
            String duplicate = providerBody("mod.multi", "1.0", "1.0.0", "Duplicate", "render.genir-batch");
            List<String> names = List.of("fixture.BadApi", "fixture.WrongId", "fixture.Valid", "fixture.Duplicate");
            List<String> sources = List.of(
                    CompatTestSupport.adapterSource("fixture", "BadApi", badApi),
                    CompatTestSupport.adapterSource("fixture", "WrongId", wrongId),
                    CompatTestSupport.adapterSource("fixture", "Valid", valid),
                    CompatTestSupport.adapterSource("fixture", "Duplicate", duplicate));
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.multi"), "adapter.jar", names, sources, true);
            CompatTestSupport.writeEnabled(mods, "mod.multi");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check("BadApi,WrongId,Valid,Duplicate".equals(System.getProperty(orderKey)),
                    "providers instantiated in deterministic service order: " + System.getProperty(orderKey));
            CompatTestSupport.check("Valid".equals(System.getProperty("b7.multi.registered")), "only valid matching provider registered");
            CompatTestSupport.check("Valid".equals(System.getProperty("b7.multi.session")), "first matching provider got session start");
            CompatTestSupport.check(report.active().contains("mod.multi"), "mod active");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "accepted provider yield applied");
            CompatTestSupport.check(!CompatRuntime.isYielded("campaign.parallel") && !CompatRuntime.isYielded("combat.ai.parallel") && !CompatRuntime.isYielded("render.genir-batch"), "rejected/duplicate provider yields ignored");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "x.Blocked") == Verdict.DENY, "accepted provider hook active");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "x.Ok") == Verdict.DEFAULT, "accepted provider hook allow");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "mod.multi:INVALID_DECLARATION:adapter id mismatch"), "wrong id recorded");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "mod.multi:UNSUPPORTED_API_VERSION:adapter/JSON apiVersion mismatch"), "api mismatch recorded");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "mod.multi:DUPLICATE_ID:extra adapter provider fixture.Duplicate"), "duplicate provider recorded");
            CompatTestSupport.check(!CompatTestSupport.anyContains(report.disabled(), "mod.multi:ADAPTER_DISABLED_AFTER_ERRORS"), "diagnostics do not disable valid provider");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_WARNING id=mod.multi adapter version differs from declaration"), "version warning logged");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_REJECTED id=mod.multi code=INVALID_DECLARATION reason=id-mismatch provider=fixture.WrongId"), "wrong id logged with provider");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_REJECTED id=mod.multi code=UNSUPPORTED_API_VERSION provider=fixture.BadApi"), "bad api logged with provider");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_DUPLICATE_ID id=mod.multi provider=fixture.Duplicate"), "duplicate provider logged");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            for (String key : new String[] {orderKey, "b7.multi.registered", "b7.multi.session"}) System.clearProperty(key);
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void manifestLimit() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String[] ids = new String[257];
            for (int i = 1; i <= 257; i++) {
                String id = String.format("m%03d", i);
                ids[i - 1] = id;
                CompatTestSupport.writeMod(mods, id, id, CompatTestSupport.declaration(id, "\"yields\":[\"render.frame-probe\"]"));
            }
            CompatTestSupport.writeEnabled(mods, ids);
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.registered().size() == 256, "256 declarations accepted: " + report.registered().size());
            CompatTestSupport.check(!report.registered().contains("m257") && !report.active().contains("m257"), "257th declaration skipped");
            CompatTestSupport.check("m001".equals(CompatRuntime.yieldedBy("render.frame-probe")), "first deterministic yielder wins");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "m257:MANIFEST_LIMIT:exceeds 256 declarations"), "manifest cap failure recorded");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_LIMIT_REACHED kind=manifests limit=256 id=m257 action=skip"), "manifest cap structured log");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterLimit() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String[] ids = new String[65];
            for (int i = 1; i <= 65; i++) {
                String id = String.format("a%03d", i);
                ids[i - 1] = id;
                CompatTestSupport.writeMod(mods, id, id, "{\"schemaVersion\":1,\"id\":\"" + id
                        + "\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\",\"yields\":[\"render.frame-probe\"]}");
                emptyJar(mods.resolve(id).resolve("adapter.jar"));
            }
            CompatTestSupport.writeEnabled(mods, ids);
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.registered().size() == 65 && report.active().size() == 65, "all JSON declarations survive adapter cap");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "a065:ADAPTER_LIMIT:exceeds 64 adapters"), "65th adapter cap failure recorded");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "a001:SERVICE_NOT_FOUND:no GalaxyCompatAdapter provider"), "first 64 adapter attempts ran");
            CompatTestSupport.check(!CompatTestSupport.anyContains(report.failed(), "a064:ADAPTER_LIMIT:exceeds 64 adapters"), "64th adapter not capped");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_LIMIT_REACHED kind=adapters limit=64 id=a065 action=skip"), "adapter cap structured log");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_REJECTED id=a065 code=ADAPTER_LIMIT"), "adapter cap reject log");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterTooLarge() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.big", "mod.big",
                    "{\"schemaVersion\":1,\"id\":\"mod.big\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\",\"yields\":[\"render.frame-probe\"]}");
            Path jar = mods.resolve("mod.big").resolve("adapter.jar");
            Files.createDirectories(jar.getParent());
            try (RandomAccessFile file = new RandomAccessFile(jar.toFile(), "rw")) {
                file.setLength(8L * 1024L * 1024L + 1L);
            }
            CompatTestSupport.writeEnabled(mods, "mod.big");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(CompatTestSupport.anyContains(report.failed(), "mod.big:ADAPTER_TOO_LARGE:jar exceeds 8 MiB"), "oversize jar failure recorded");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_LIMIT_REACHED kind=adapterJar limit=8388608 id=mod.big action=skip"), "oversize jar structured log");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_REJECTED id=mod.big code=ADAPTER_TOO_LARGE"), "oversize jar reject log");
            CompatTestSupport.check(report.active().contains("mod.big") && CompatRuntime.isYielded("render.frame-probe"), "JSON yield survives oversize adapter rejection");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void lifecycle() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        String eventKey = "b7.life.event";
        String throwKey = "b7.life.throwUnregister";
        System.clearProperty(eventKey);
        System.clearProperty(throwKey);
        try {
            CompatTestSupport.writeMod(mods, "mod.life", "mod.life",
                    "{\"schemaVersion\":1,\"id\":\"mod.life\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\",\"yields\":[\"render.frame-probe\"]}");
            String body = "public Life() { event(\"construct\"); }\n"
                    + "private static synchronized void event(String value) {\n"
                    + "  String key = \"b7.life.event\";\n"
                    + "  String old = System.getProperty(key);\n"
                    + "  System.setProperty(key, old == null || old.isEmpty() ? value : old + \",\" + value);\n"
                    + "}\n"
                    + "public String id() { return \"mod.life\"; }\n"
                    + "public String version() { return \"1.0.0\"; }\n"
                    + "public String apiVersion() { return \"1.0\"; }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { event(\"register\"); host.hooks().parallel((phase, item, className) -> { throw new RuntimeException(\"hook boom\"); }); }\n"
                    + "public void onGameSessionStart(perf.galaxy.api.GalaxyHost host) { event(\"session\"); }\n"
                    + "public void onUnregister(perf.galaxy.api.GalaxyHost host) { event(\"unregister\"); if (Boolean.getBoolean(\"b7.life.throwUnregister\")) throw new IllegalStateException(\"unregister boom\"); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.life"), "adapter.jar", List.of("fixture.Life"),
                    List.of(CompatTestSupport.adapterSource("fixture", "Life", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.life");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatTestSupport.check("construct,register,session".equals(System.getProperty(eventKey)), "first lifecycle: " + System.getProperty(eventKey));
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatTestSupport.check("construct,register,session,unregister,construct,register,session".equals(System.getProperty(eventKey)), "reload lifecycle: " + System.getProperty(eventKey));
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_LIFECYCLE event=onUnregister id=mod.life reason=RELOAD"), "reload unregister logged");
            CompatRuntime.admitParallel("p", new Object(), "x.A");
            CompatRuntime.admitParallel("p", new Object(), "x.B");
            CompatRuntime.admitParallel("p", new Object(), "x.C");
            CompatTestSupport.check(System.getProperty(eventKey).endsWith(",unregister"), "threshold disable calls onUnregister: " + System.getProperty(eventKey));
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "ADAPTER_DISABLED_AFTER_ERRORS id=mod.life count=3"), "three hook faults disable");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_LIFECYCLE event=onUnregister id=mod.life reason=ADAPTER_DISABLED_AFTER_ERRORS"), "disable unregister logged");
            CompatTestSupport.check(CompatRuntime.currentReport().disabled().contains("mod.life:ADAPTER_DISABLED_AFTER_ERRORS"), "disabled report entry");
            CompatTestSupport.check(CompatRuntime.currentReport().active().contains("mod.life") && CompatRuntime.isYielded("render.frame-probe"), "JSON declaration survives disable");
            System.setProperty(throwKey, "true");
            logs.clear();
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatRuntime.resetForTests();
            CompatTestSupport.check(System.getProperty(eventKey).endsWith(",unregister"), "throwing unregister invoked");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER_ERROR id=mod.life method=onUnregister count=1 error=IllegalStateException:unregister boom"), "onUnregister exception isolated and logged");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            System.clearProperty(eventKey);
            System.clearProperty(throwKey);
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void hotPath() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatSnapshot snapshot = CompatRuntime.snapshot();
            CompatTestSupport.check(snapshot.hasHooks == false && snapshot.contributions.isEmpty(), "empty snapshot has no hooks/contributions");
            CompatTestSupport.check(CompatRuntime.currentReport().registered().isEmpty(), "no json headers loaded");
            List<Object> items = List.of("a", "b");
            for (int i = 0; i < 100_000; i++) {
                if (CompatRuntime.admitBatch("PEOPLE", "PEOPLE", items) != Verdict.DEFAULT) throw new AssertionError("empty batch admission");
            }
            long started = System.nanoTime();
            int loops = 1_000_000;
            for (int i = 0; i < loops; i++) {
                if (CompatRuntime.admitBatch("ECONOMY", "MARKET", items) != Verdict.DEFAULT) throw new AssertionError("batch admission");
                if (CompatRuntime.admitParallel("p", null, "x.Y") != Verdict.DEFAULT) throw new AssertionError("parallel admission");
                if (CompatRuntime.allowRenderCommand("x.Command") != Verdict.DEFAULT) throw new AssertionError("render admission");
                if (!CompatRuntime.isFeatureEnabled(FeatureIds.CAMPAIGN_PARALLEL)) throw new AssertionError("feature enabled");
            }
            double nsPerOp = (System.nanoTime() - started) / (double) (loops * 4L);
            System.out.println("COMPAT_T9_HOTPATH_NS_PER_OP=" + String.format("%.2f", nsPerOp));
            CompatTestSupport.check(nsPerOp < 500.0, "empty hot path too slow ns/op=" + nsPerOp);
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void emptyJar(Path jar) throws IOException {
        Files.createDirectories(jar.getParent());
        try (OutputStream raw = Files.newOutputStream(jar); JarOutputStream out = new JarOutputStream(raw)) {
            out.putNextEntry(new ZipEntry("META-INF/MANIFEST.MF"));
            out.write("Manifest-Version: 1.0\n".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
    }
}
