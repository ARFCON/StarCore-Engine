package perf.galaxy.compat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import perf.galaxy.api.CompatReport;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.GalaxyApi;
import perf.galaxy.api.ListenerPolicy;
import perf.galaxy.api.Verdict;
import perf.galaxy.test.TestRunner;

/** T1/T2/T4 offline coverage for strict parsing, loading, negotiation, faults and frozen policy. */
public final class CompatCoreTest {
    private CompatCoreTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T1 strict JSON syntax limits", CompatCoreTest::strictJsonLimits);
        runner.run("compat T1 declaration required fields/schema", CompatCoreTest::declarationFields);
        runner.run("compat T1 apiVersion negotiation", CompatCoreTest::apiVersionNegotiation);
        runner.run("compat T1 adapter path restrictions", CompatCoreTest::adapterPathRestrictions);
        runner.run("compat T1 rule warnings and unknown fields", CompatCoreTest::ruleWarnings);
        runner.run("compat T1 enabled_mods filter", CompatCoreTest::enabledFilter);
        runner.run("compat T1 enabled_mods invalid fail-open", CompatCoreTest::enabledFailOpen);
        runner.run("compat T1 duplicate id later skipped", CompatCoreTest::duplicateId);
        runner.run("compat T1 adapter missing keeps JSON-only", CompatCoreTest::adapterMissing);
        runner.run("compat T1 strict mode disables warnings", CompatCoreTest::strictWarnings);
        runner.run("compat T2 JSON-only policy snapshot and report", CompatCoreTest::jsonOnlyPolicy);
        runner.run("compat T2 adapter ServiceLoader hooks and policy", CompatCoreTest::adapterLoads);
        runner.run("compat T2 adapter id mismatch rejected", CompatCoreTest::adapterIdMismatch);
        runner.run("compat T2 adapter apiVersion mismatch rejected", CompatCoreTest::adapterApiMismatch);
        runner.run("compat T2 service missing reported", CompatCoreTest::serviceNotFound);
        runner.run("compat T2 safe mode never loads adapter code", CompatCoreTest::safeMode);
        runner.run("compat T2 requires missing/version range", CompatCoreTest::requiresResolution);
        runner.run("compat T2 adapter requires missing skips only adapter", CompatCoreTest::adapterRequires);
        runner.run("compat T4 conservative policy union", CompatCoreTest::conservativeUnion);
        runner.run("compat T4 conflict DISABLE_SELF", CompatCoreTest::conflictSelf);
        runner.run("compat T4 DISABLE_OTHER/HALT downgraded", CompatCoreTest::conflictDowngraded);
        runner.run("compat T4 modes and OFF", CompatCoreTest::modes);
    }

    private static String declarationError(String json, String modInfoId) {
        List<String> warnings = new ArrayList<String>();
        try {
            Object root = StrictJson.parse(json);
            CompatDeclaration.parse(root, modInfoId, warnings);
            return "OK";
        } catch (StrictJson.ParseException failure) {
            return "PARSE";
        } catch (CompatDeclaration.DeclarationError failure) {
            return failure.code;
        }
    }

    private static CompatDeclaration parseDeclaration(String json, String modInfoId, List<String> warnings) {
        try {
            return CompatDeclaration.parse(StrictJson.parse(json), modInfoId, warnings);
        } catch (Exception failure) {
            throw new AssertionError("declaration unexpectedly failed: " + failure);
        }
    }

    private static boolean strictFails(String text) {
        try {
            StrictJson.parse(text);
            return false;
        } catch (StrictJson.ParseException expected) {
            return true;
        }
    }

    private static void strictJsonLimits() {
        CompatTestSupport.check(strictFails("{\"a\":1,\"a\":2}"), "duplicate key must fail");
        CompatTestSupport.check(strictFails("{\"x\":NaN}"), "NaN must fail");
        CompatTestSupport.check(strictFails("{\"x\":Infinity}"), "Infinity must fail");
        CompatTestSupport.check(strictFails("{} {}"), "trailing content must fail");
        CompatTestSupport.check(strictFails("[1,]"), "trailing comma must fail");
        CompatTestSupport.check(strictFails("{\"a\":1e999}"), "non-finite overflow must fail");
        String depth17 = "[".repeat(17) + "0" + "]".repeat(17);
        CompatTestSupport.check(strictFails(depth17), "depth 17 must fail");
        String depth16 = "[".repeat(16) + "0" + "]".repeat(16);
        try {
            StrictJson.parse(depth16);
        } catch (StrictJson.ParseException failure) {
            throw new AssertionError("depth 16 should be accepted: " + failure);
        }
        try {
            StrictJson.parse(new byte[StrictJson.MAX_BYTES + 1]);
            throw new AssertionError("oversized input must fail");
        } catch (StrictJson.ParseException expected) {
            CompatTestSupport.check(expected.getMessage().contains("exceeds"), "size error should mention limit");
        }
        try {
            String duplicate = "{\"a\":1,\"a\":2}";
            StrictJson.parse(duplicate);
        } catch (StrictJson.ParseException expected) {
            CompatTestSupport.check(expected.getMessage().contains("duplicate key"), "duplicate diagnostic");
        }
    }

    private static void declarationFields() {
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"version\":\"1.0\"}", null)), "missing id");
        CompatTestSupport.check("UNSUPPORTED_SCHEMA".equals(declarationError(
                "{\"schemaVersion\":2,\"id\":\"a\",\"version\":\"1.0\"}", null)), "schema 2");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"id\":\"a\",\"version\":\"1.0\"}", null)), "missing schema");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"bad id\",\"version\":\"1.0\"}", null)), "bad id");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"b\",\"version\":\"1.0\"}", "a")), "id mismatch");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\"}", null)), "missing version");
        CompatTestSupport.check("OK".equals(declarationError(
                "{\"schemaVersion\":1,\"version\":\"1.0\"}", "mod.from.info")), "id fallback to mod_info");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"adapterJar\":\"../escape.jar\",\"apiVersion\":\"1.0\"}", null)), "path escape");
    }

    private static void apiVersionNegotiation() {
        CompatTestSupport.check(GalaxyApi.supports("1.0"), "1.0 supported");
        CompatTestSupport.check(!GalaxyApi.supports("1.1"), "1.1 newer than host 1.0");
        CompatTestSupport.check(!GalaxyApi.supports("2.0"), "major 2 unsupported");
        CompatTestSupport.check(!GalaxyApi.supports("1"), "malformed version");
        CompatTestSupport.check("UNSUPPORTED_API_VERSION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"apiVersion\":\"2.0\"}", null)), "major 2");
        CompatTestSupport.check("UNSUPPORTED_API_VERSION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"apiVersion\":\"1.1\"}", null)), "minor too new");
        CompatTestSupport.check("UNSUPPORTED_API_VERSION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"apiVersion\":\"garbage\"}", null)), "garbage");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(
                "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"adapterJar\":\"lib/a.jar\"}", null)), "adapter requires apiVersion");
    }

    private static void adapterPathRestrictions() {
        String template = "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"%s\"}";
        CompatTestSupport.check("OK".equals(declarationError(String.format(template, "lib/a.jar"), null)), "relative ok");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(String.format(template, "../a.jar"), null)), "parent rejected");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(String.format(template, "/abs/a.jar"), null)), "absolute rejected");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(String.format(template, "C:/abs/a.jar"), null)), "drive rejected");
        CompatTestSupport.check("INVALID_DECLARATION".equals(declarationError(String.format(template, "lib/../../a.jar"), null)), "nested escape rejected");
    }

    private static void ruleWarnings() {
        String json = "{\"schemaVersion\":1,\"id\":\"a\",\"version\":\"1.0\",\"unknownTop\":1,"
                + "\"yields\":[\"nope\",\"render.frame-probe\"],"
                + "\"parallel\":{\"allowClasses\":[\"a.*.b\",\"ok.*\"],\"listenerPolicy\":\"BOGUS\",\"maxLanes\":999},"
                + "\"batch\":{\"denyStages\":[\"BOGUS\",\"PEOPLE\"],\"denyPhases\":[\"FLEET\"]},"
                + "\"conflicts\":[{\"id\":\"x\",\"action\":\"EXPLODE\"}]}";
        List<String> warnings = new ArrayList<String>();
        CompatDeclaration decl = parseDeclaration(json, null, warnings);
        CompatTestSupport.check(decl.yields.size() == 1 && decl.yields.contains(FeatureIds.RENDER_FRAME_PROBE), "known yield kept");
        CompatTestSupport.check(decl.parallel.allowClasses().size() == 1 && decl.parallel.allowClasses().contains("ok.*"), "bad pattern dropped");
        CompatTestSupport.check(decl.parallel.listenerPolicy() == ListenerPolicy.DEFAULT, "bad enum ignored");
        CompatTestSupport.check(decl.parallel.maxLanes() == 0, "out of range maxLanes ignored");
        CompatTestSupport.check(decl.batch.denyStages().size() == 1 && decl.batch.denyStages().contains("PEOPLE"), "known stage kept");
        CompatTestSupport.check(decl.conflicts.isEmpty(), "bad action dropped");
        CompatTestSupport.check(warnings.size() >= 6, "warnings recorded, got " + warnings.size());
    }

    private static void enabledFilter() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", CompatTestSupport.declaration("mod.a", "\"yields\":[\"render.frame-probe\"]"));
            CompatTestSupport.writeMod(mods, "mod.b", "mod.b", CompatTestSupport.declaration("mod.b", "\"yields\":[\"render.genir-batch\"]"));
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().contains("mod.a"), "enabled mod active");
            CompatTestSupport.check(!report.active().contains("mod.b"), "disabled mod not active");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "enabled mod yield applied");
            CompatTestSupport.check(!CompatRuntime.isYielded("render.genir-batch"), "disabled mod yield ignored");
            CompatTestSupport.check(CompatRuntime.isFeatureEnabled("render.genir-batch"), "disabled mod yield ignored");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
        CompatTestSupport.check(CompatTestSupport.anyContains(logs, "id=mod.b") && CompatTestSupport.anyContains(logs, "MOD_NOT_ENABLED"), "disabled mod log");
    }

    private static void enabledFailOpen() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", CompatTestSupport.declaration("mod.a", "\"yields\":[\"render.frame-probe\"]"));
            CompatTestSupport.writeMod(mods, "mod.b", "mod.b", CompatTestSupport.declaration("mod.b", "\"yields\":[\"render.genir-batch\"]"));
            try {
                CompatTestSupport.write(mods.resolve("enabled_mods.json"), "{not valid json");
            } catch (java.io.IOException failure) {
                throw new AssertionError(failure);
            }
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().isEmpty(), "invalid enabled_mods skips all declarations");
            CompatTestSupport.check(CompatRuntime.isFeatureEnabled("render.frame-probe") && CompatRuntime.isFeatureEnabled("render.genir-batch"), "host defaults continue fail-open");
            CompatTestSupport.check(anyLog(logs, "COMPAT_WARN") && anyLog(logs, "fail-open"), "fail-open warning logged");
            CompatTestSupport.check(anyLog(logs, "COMPAT_SKIPPED reason=ENABLED_MODS_UNAVAILABLE"), "unavailable enabled list logged");
            try {
                java.nio.file.Files.deleteIfExists(mods.resolve("enabled_mods.json"));
            } catch (java.io.IOException failure) {
                throw new AssertionError(failure);
            }
            List<String> missingLogs = new ArrayList<String>();
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, missingLogs::add);
            CompatTestSupport.check(CompatRuntime.currentReport().active().isEmpty(), "missing enabled_mods skips all declarations");
            CompatTestSupport.check(anyLog(missingLogs, "enabled_mods.json missing") && anyLog(missingLogs, "fail-open"), "missing enabled_mods warning");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void duplicateId() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = CompatTestSupport.declaration("dup", "\"yields\":[\"render.frame-probe\"]");
            CompatTestSupport.writeMod(mods, "mod.a", "dup", json);
            CompatTestSupport.writeMod(mods, "mod.b", "dup", json);
            CompatTestSupport.writeEnabled(mods, "dup");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().size() == 1 && report.active().contains("dup"), "first wins");
            CompatTestSupport.check(report.failed().contains("dup:DUPLICATE_ID:later declaration skipped"), "duplicate recorded");
            CompatTestSupport.check(anyLog(logs, "COMPAT_DUPLICATE_ID"), "duplicate logged");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterMissing() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\","
                    + "\"adapterJar\":\"lib/missing.jar\",\"yields\":[\"render.genir-batch\"]}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.a:ADAPTER_MISSING:lib/missing.jar"), "ADAPTER_MISSING recorded");
            CompatTestSupport.check(report.active().contains("mod.a"), "JSON-only contribution active");
            CompatTestSupport.check(CompatRuntime.isYielded("render.genir-batch") && "mod.a".equals(CompatRuntime.yieldedBy("render.genir-batch")), "JSON-only yield applies");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void strictWarnings() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.strict\",\"version\":\"1.0.0\",\"bogus\":true,"
                    + "\"yields\":[\"render.genir-batch\"]}";
            CompatTestSupport.writeMod(mods, "mod.strict", "mod.strict", json);
            CompatTestSupport.writeEnabled(mods, "mod.strict");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatTestSupport.check(CompatRuntime.currentReport().active().contains("mod.strict"), "default accepts with warning");
            CompatTestSupport.check(anyLog(logs, "COMPAT_WARN") && anyLog(logs, "unknown field"), "unknown field warning");
            CompatRuntime.initForDirectory(mods, CompatMode.STRICT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(!report.active().contains("mod.strict"), "strict skips warning declaration");
            CompatTestSupport.check(report.failed().contains("mod.strict:STRICT_WARNINGS:declaration disabled in strict mode"), "strict reason recorded");
            CompatTestSupport.check(CompatRuntime.isFeatureEnabled("render.genir-batch"), "strict skipped yields");
            CompatTestSupport.check(anyLog(logs, "COMPAT_SKIPPED id=mod.strict code=STRICT_WARNINGS"), "strict logged");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void jsonOnlyPolicy() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"yields\":[\"campaign.market.parallel\"],"
                    + "\"parallel\":{\"allowClasses\":[\"ok.*\"],\"denyClasses\":[\"bad.Class\",\"bad.pkg.*\"],\"mainThreadOnly\":[\"slow.*\"],\"listenerPolicy\":\"DENY_UNKNOWN\",\"maxLanes\":2},"
                    + "\"batch\":{\"denyStages\":[\"ECONOMY\"],\"denyPhases\":[\"MARKET\",\"COMMODITY\"],\"mainThreadClasses\":[\"batch.Main\"],\"mergeMarketPhases\":true},"
                    + "\"render\":{\"yieldFeatures\":[\"render.genir-batch\"],\"denyBatchClasses\":[\"cmd.Bad\"],\"allowBatchClasses\":[\"cmd.Allowed\"]},"
                    + "\"patches\":{\"disable\":[\"fastmath-normalize-angle\"],\"disableTransforms\":[\"SomeTransformer\"],\"yield\":[{\"feature\":\"fastxml-reader\",\"by\":\"m.one\"}]}";
            CompatTestSupport.writeMod(mods, "m.one", "m.one", CompatTestSupport.declaration("m.one", extra));
            CompatTestSupport.writeEnabled(mods, "m.one");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatSnapshot snapshot = CompatRuntime.snapshot();
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check("default".equals(report.mode()) && report.active().contains("m.one"), "report active/mode");
            CompatTestSupport.check("YIELDED_TO_MOD:m.one".equals(report.features().get("render.genir-batch")), "feature state");
            CompatTestSupport.check(report.yields().contains("campaign.market.parallel<-m.one"), "yield report line");
            CompatTestSupport.check(CompatRuntime.isParallelDenied("bad.Class") && CompatRuntime.isParallelDenied("bad.pkg.X"), "deny exact and wildcard");
            CompatTestSupport.check(!CompatRuntime.isParallelDenied("bad.pkg"), "wildcard needs package separator");
            CompatTestSupport.check(CompatRuntime.isParallelMainThreadOnly("slow.Thing"), "mainThreadOnly match");
            CompatTestSupport.check(CompatRuntime.isParallelAllowed("ok.Thing"), "allow list match");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed("other.Thing"), "allow list restricts");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed("bad.Class"), "deny overrides allow");
            CompatTestSupport.check(CompatRuntime.listenerPolicy() == ListenerPolicy.DENY_UNKNOWN, "listener policy");
            CompatTestSupport.check(CompatRuntime.maxLanes() == 2, "max lanes");
            CompatTestSupport.check(snapshot.mergeMarketSuggestion, "merge suggestion recorded only");
            CompatTestSupport.check(CompatRuntime.isBatchDenied("ECONOMY", "PEOPLE"), "deny stage");
            CompatTestSupport.check(CompatRuntime.isBatchDenied("PEOPLE", "MARKET"), "deny phase");
            CompatTestSupport.check(CompatRuntime.isBatchDenied("ECONOMY", "MARKET"), "campaign.market.parallel yield");
            CompatTestSupport.check(!CompatRuntime.isBatchDenied("PEOPLE", "FLEET"), "unrelated phase allowed");
            CompatTestSupport.check(CompatRuntime.isRenderClassDenied("cmd.Bad"), "render deny class");
            CompatTestSupport.check(!CompatRuntime.isRenderClassDenied("cmd.Other"), "render allow list not implicit");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("cmd.Bad") == Verdict.DENY, "render hook static deny");
            CompatTestSupport.check(CompatRuntime.isPatchDisabled("fastmath-normalize-angle"), "patch disabled");
            CompatTestSupport.check("m.one".equals(CompatRuntime.patchDisabledBy("fastmath-normalize-angle")), "disabled owner");
            CompatTestSupport.check("m.one".equals(CompatRuntime.patchYielder("fastxml-reader")), "yielded patch owner");
            CompatTestSupport.check(CompatRuntime.isTransformerDisabled("SomeTransformer"), "disableTransforms");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterLoads() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.adapter", "mod.adapter", "1.0.0",
                    "{\"schemaVersion\":1,\"id\":\"mod.adapter\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\"}");
            String body = "private final Thread mainThread = Thread.currentThread();\n"
                    + "public String id() { return \"mod.adapter\"; }\n"
                    + "public String version() { return \"1.0.0\"; }\n"
                    + "public String apiVersion() { return \"1.0\"; }\n"
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public perf.galaxy.api.ParallelPolicy parallelPolicy() { return new perf.galaxy.api.ParallelPolicy(java.util.List.of(), java.util.List.of(\"x.Deny\"), java.util.List.of(), perf.galaxy.api.ListenerPolicy.ALLOW_KNOWN, 3); }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { host.hooks().parallel((phase, item, className) -> className.endsWith(\"Blocked\") ? perf.galaxy.api.Verdict.DENY : (Thread.currentThread() == mainThread ? perf.galaxy.api.Verdict.ALLOW : perf.galaxy.api.Verdict.DENY)); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.adapter"), "adapter.jar",
                    List.of("fixture.AdapterOne"), List.of(CompatTestSupport.adapterSource("fixture", "AdapterOne", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.adapter");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().contains("mod.adapter"), "adapter mod active");
            CompatTestSupport.check(CompatRuntime.isYielded("campaign.parallel") && "mod.adapter".equals(CompatRuntime.yieldedBy("campaign.parallel")), "adapter yields merged");
            CompatTestSupport.check(CompatRuntime.isParallelDenied("x.Deny") && !CompatRuntime.isParallelAllowed("x.Deny"), "adapter policy merged");
            CompatTestSupport.check(CompatRuntime.listenerPolicy() == ListenerPolicy.ALLOW_KNOWN && CompatRuntime.maxLanes() == 3, "adapter listener/lanes");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "x.ItemBlocked") == Verdict.DENY, "hook DENY");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "x.ItemOk") == Verdict.DEFAULT, "hook ALLOW leaves default");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "x.Deny") == Verdict.DENY, "static deny before hook");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_ERROR") == false, "no adapter errors");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterIdMismatch() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"lib/a.jar\",\"yields\":[\"render.frame-probe\"]}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            String body = "public String id() { return \"mod.other\"; }\npublic String version() { return \"1.0.0\"; }\npublic String apiVersion() { return \"1.0\"; }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.a"), "lib/a.jar", List.of("fixture.AdapterTwo"),
                    List.of(CompatTestSupport.adapterSource("fixture", "AdapterTwo", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.a:INVALID_DECLARATION:adapter id mismatch"), "id mismatch recorded");
            CompatTestSupport.check(report.active().contains("mod.a"), "JSON contribution survives adapter rejection");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "JSON yield survives");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_REJECTED id=mod.a code=INVALID_DECLARATION"), "rejected logged");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterApiMismatch() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"lib/a.jar\"}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            String body = "public String id() { return \"mod.a\"; }\npublic String version() { return \"1.0.0\"; }\npublic String apiVersion() { return \"2.0\"; }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.a"), "lib/a.jar", List.of("fixture.AdapterThree"),
                    List.of(CompatTestSupport.adapterSource("fixture", "AdapterThree", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.a:UNSUPPORTED_API_VERSION:adapter/JSON apiVersion mismatch"), "api mismatch recorded");
            CompatTestSupport.check(report.active().contains("mod.a"), "JSON-only still active");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_REJECTED id=mod.a code=UNSUPPORTED_API_VERSION"), "api mismatch logged");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void serviceNotFound() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"lib/a.jar\",\"yields\":[\"render.frame-probe\"]}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            String body = "public String id() { return \"mod.a\"; }\npublic String version() { return \"1.0.0\"; }\npublic String apiVersion() { return \"1.0\"; }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.a"), "lib/a.jar", List.of("fixture.NoService"),
                    List.of(CompatTestSupport.adapterSource("fixture", "NoService", body)), false);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.a:SERVICE_NOT_FOUND:no GalaxyCompatAdapter provider"), "SERVICE_NOT_FOUND");
            CompatTestSupport.check(report.active().contains("mod.a") && CompatRuntime.isYielded("render.frame-probe"), "JSON still active");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_SERVICE_NOT_FOUND id=mod.a code=SERVICE_NOT_FOUND"), "service missing log");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void safeMode() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"lib/a.jar\",\"yields\":[\"render.frame-probe\"]}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            String body = "static { System.setProperty(\"galaxy.compat.test.safeLoaded\", \"yes\"); }\n"
                    + "public String id() { return \"mod.a\"; }\npublic String version() { return \"1.0.0\"; }\npublic String apiVersion() { return \"1.0\"; }\n"
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public perf.galaxy.api.ParallelPolicy parallelPolicy() { return new perf.galaxy.api.ParallelPolicy(java.util.List.of(), java.util.List.of(\"x.Deny\"), java.util.List.of(), perf.galaxy.api.ListenerPolicy.DEFAULT, 1); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.a"), "lib/a.jar", List.of("fixture.SafeAdapter"),
                    List.of(CompatTestSupport.adapterSource("fixture", "SafeAdapter", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            System.clearProperty("galaxy.compat.test.safeLoaded");
            CompatRuntime.initForDirectory(mods, CompatMode.SAFE, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().contains("mod.a"), "JSON active in safe mode");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "JSON yield applies in safe");
            CompatTestSupport.check(!CompatRuntime.isYielded("campaign.parallel") && !CompatRuntime.isParallelDenied("x.Deny"), "adapter code not loaded/merged");
            CompatTestSupport.check(System.getProperty("galaxy.compat.test.safeLoaded") == null, "safe mode must not initialize adapter class");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_SKIPPED id=mod.a reason=SAFE_MODE_NO_ADAPTER_CODE"), "safe skip logged");
        } finally {
            System.clearProperty("galaxy.compat.test.safeLoaded");
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void requiresResolution() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "dep", "dep", "1.2.0", null);
            CompatTestSupport.writeMod(mods, "needs.new", "needs.new", CompatTestSupport.declaration("needs.new",
                    "\"yields\":[\"render.genir-batch\"],\"requires\":[{\"id\":\"dep\",\"minVersion\":\"2.0.0\"}]"));
            CompatTestSupport.writeMod(mods, "needs.ok", "needs.ok", CompatTestSupport.declaration("needs.ok",
                    "\"yields\":[\"render.frame-probe\"],\"requires\":[{\"id\":\"dep\",\"minVersion\":\"1.0.0\",\"maxVersion\":\"1.5.0\"}]"));
            CompatTestSupport.writeEnabled(mods, "dep", "needs.new", "needs.ok");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("needs.new:MISSING_REQUIRED_MOD:dep"), "version range missing");
            CompatTestSupport.check(report.active().contains("needs.new"), "requires gates adapter only; JSON-only declaration remains active");
            CompatTestSupport.check(CompatRuntime.isYielded("render.genir-batch") && "needs.new".equals(CompatRuntime.yieldedBy("render.genir-batch")), "JSON-only yield still applies after unmet requires");
            CompatTestSupport.check(report.active().contains("needs.ok") && CompatRuntime.isYielded("render.frame-probe"), "satisfied requires active");
            CompatTestSupport.check(anyLog(logs, "COMPAT_REQUIRES_UNMET id=needs.new requires=dep code=MISSING_REQUIRED_MOD"), "requires log");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void adapterRequires() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String json = "{\"schemaVersion\":1,\"id\":\"mod.a\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"lib/a.jar\",\"yields\":[\"render.frame-probe\"]}";
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", json);
            String body = "public String id() { return \"mod.a\"; }\npublic String version() { return \"1.0.0\"; }\npublic String apiVersion() { return \"1.0\"; }\n"
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public java.util.List<perf.galaxy.api.ModRef> requires() { return java.util.List.of(new perf.galaxy.api.ModRef(\"missing.dep\")); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.a"), "lib/a.jar", List.of("fixture.NeedsAdapter"),
                    List.of(CompatTestSupport.adapterSource("fixture", "NeedsAdapter", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.a:MISSING_REQUIRED_MOD:missing.dep"), "adapter requires recorded");
            CompatTestSupport.check(report.active().contains("mod.a"), "JSON contribution remains");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe") && !CompatRuntime.isYielded("campaign.parallel"), "only adapter skipped");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_SKIPPED id=mod.a requires=missing.dep code=MISSING_REQUIRED_MOD"), "adapter requires log");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void conservativeUnion() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String a = "\"yields\":[\"render.frame-probe\"],"
                    + "\"parallel\":{\"denyClasses\":[\"p.Bad\"],\"listenerPolicy\":\"ALLOW_KNOWN\",\"maxLanes\":4},"
                    + "\"batch\":{\"denyStages\":[\"ECONOMY\"]},"
                    + "\"render\":{\"denyBatchClasses\":[\"c.Bad\"]},"
                    + "\"patches\":{\"disable\":[\"patch.a\"]}";
            String b = "\"yields\":[\"render.frame-probe\"],"
                    + "\"parallel\":{\"mainThreadOnly\":[\"p.Slow\"],\"listenerPolicy\":\"DENY_UNKNOWN\",\"maxLanes\":2},"
                    + "\"batch\":{\"denyPhases\":[\"MARKET\"]},"
                    + "\"render\":{\"denyBatchClasses\":[\"c.Other\"]},"
                    + "\"patches\":{\"yield\":[{\"feature\":\"patch.b\",\"by\":\"b\"}]}";
            CompatTestSupport.writeMod(mods, "a", "a", CompatTestSupport.declaration("a", a));
            CompatTestSupport.writeMod(mods, "b", "b", CompatTestSupport.declaration("b", b));
            CompatTestSupport.writeEnabled(mods, "a", "b");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.check("a".equals(CompatRuntime.yieldedBy("render.frame-probe")), "first deterministic yielder wins");
            CompatTestSupport.check(CompatRuntime.listenerPolicy() == ListenerPolicy.DENY_UNKNOWN, "most conservative listener policy");
            CompatTestSupport.check(CompatRuntime.maxLanes() == 2, "smallest positive lane cap");
            CompatTestSupport.check(CompatRuntime.isParallelDenied("p.Bad") && CompatRuntime.isParallelMainThreadOnly("p.Slow"), "parallel rules union");
            CompatTestSupport.check(CompatRuntime.isBatchDenied("ECONOMY", "PEOPLE") && CompatRuntime.isBatchDenied("PEOPLE", "MARKET"), "batch rules union");
            CompatTestSupport.check(CompatRuntime.isRenderClassDenied("c.Bad") && CompatRuntime.isRenderClassDenied("c.Other"), "render deny union");
            CompatTestSupport.check(CompatRuntime.isPatchDisabled("patch.a") && "b".equals(CompatRuntime.patchYielder("patch.b")), "patch rules union");
            CompatTestSupport.check(CompatRuntime.currentReport().active().size() == 2, "both declarations active");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void conflictSelf() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "other", "other.mod", "1.0.0", null);
            CompatTestSupport.writeMod(mods, "self", "self.mod", CompatTestSupport.declaration("self.mod",
                    "\"yields\":[\"render.genir-batch\"],\"conflicts\":[{\"id\":\"other.mod\",\"action\":\"DISABLE_SELF\",\"reason\":\"test\"}]"));
            CompatTestSupport.writeEnabled(mods, "other.mod", "self.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(!report.active().contains("self.mod"), "self-disabled mod inactive");
            CompatTestSupport.check(report.failed().contains("self.mod:CONFLICT_DISABLE_SELF:other.mod"), "self disable reason");
            CompatTestSupport.check(!CompatRuntime.isYielded("render.genir-batch"), "self-disabled yields not applied");
            CompatTestSupport.check(anyLog(logs, "COMPAT_CONFLICT_DISABLE_SELF id=self.mod other=other.mod"), "self disable logged");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.conflicts(), "self.mod -> other.mod action=DISABLE_SELF"), "conflict report entry");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void conflictDowngraded() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "other", "other.mod", CompatTestSupport.declaration("other.mod",
                    "\"yields\":[\"render.frame-probe\"]"));
            CompatTestSupport.writeMod(mods, "aggressor", "aggressor", CompatTestSupport.declaration("aggressor",
                    "\"yields\":[\"render.genir-batch\"],\"conflicts\":["
                    + "{\"id\":\"other.mod\",\"action\":\"DISABLE_OTHER\",\"reason\":\"a\"},"
                    + "{\"id\":\"other.mod\",\"action\":\"HALT\",\"reason\":\"b\"}]"));
            CompatTestSupport.writeEnabled(mods, "other.mod", "aggressor");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().contains("aggressor") && report.active().contains("other.mod"), "third-party cannot disable other");
            CompatTestSupport.check(CompatRuntime.isYielded("render.genir-batch") && CompatRuntime.isYielded("render.frame-probe"), "both yields applied");
            CompatTestSupport.check(anyLog(logs, "COMPAT_CONFLICT_DOWNGRADED id=aggressor other=other.mod action=DISABLE_OTHER"), "downgrade logged");
            CompatTestSupport.check(anyLog(logs, "action=HALT"), "HALT also downgraded");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.conflicts(), "downgraded_to_warn"), "downgrade report entry");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void modes() {
        CompatTestSupport.check(CompatMode.parse("off") == CompatMode.OFF, "off parse");
        CompatTestSupport.check(CompatMode.parse("SAFE") == CompatMode.SAFE, "case-insensitive safe");
        CompatTestSupport.check(CompatMode.parse("strict") == CompatMode.STRICT, "strict parse");
        CompatTestSupport.check(CompatMode.parse("unknown") == CompatMode.DEFAULT, "unknown defaults");
        CompatTestSupport.check(CompatMode.parse(null) == CompatMode.DEFAULT, "null defaults");
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.a", "mod.a", CompatTestSupport.declaration("mod.a",
                    "\"yields\":[\"render.frame-probe\",\"render.genir-batch\"]"));
            CompatTestSupport.writeEnabled(mods, "mod.a");
            CompatRuntime.initForDirectory(mods, CompatMode.OFF, logs::add);
            CompatTestSupport.check(CompatRuntime.currentReport().active().isEmpty(), "off reads nothing");
            CompatTestSupport.check(CompatRuntime.isFeatureEnabled("render.frame-probe") && CompatRuntime.isFeatureEnabled("render.genir-batch"), "off leaves features enabled");
            CompatTestSupport.check(anyLog(logs, "COMPAT_SKIPPED mode=off"), "off logged");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static boolean anyLog(List<String> logs, String needle) {
        return CompatTestSupport.anyContains(logs, needle);
    }
}
