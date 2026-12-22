package io.combatturbo.agent;

import io.combatturbo.agent.ai.Wave4Ai;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import perf.galaxy.test.TestRunner;

/** CT 0.9.5 integration tests: own-bundle guard, external conflict rejection, BVH seam, combined entry. */
public final class Ct095GuardTest {
    private static final String MARKER = "galaxy-bvh-ai-readonly";
    private static final String LOGS_KEY = "com.fs.starfarer.settings.paths.logs";
    private static final String CT_LOG_KEY = "combatturbo.log.path";

    private Ct095GuardTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("ct095 guard: own-bundle skips StarCore tokens and property whitelist", Ct095GuardTest::ownBundleGuard);
        runner.run("ct095 guard: external CT jar and SSOptimizer remain rejected", Ct095GuardTest::externalConflictStillRejected);
        runner.run("ct095 guard: duplicate load latch remains active", Ct095GuardTest::duplicateLatch);
        runner.run("ct095 bvh guard: replaces collision-grid and certifies 16/16", Ct095GuardTest::bvhGuardCertifies);
        runner.run("ct095 bvh guard: disabled certification stays fail-closed", Ct095GuardTest::bvhGuardDisabledFailClosed);
        runner.run("ct095 entry: combined agent logs CT 0.9.5 entry and starts active", Ct095GuardTest::combinedEntry);
    }

    private static void ownBundleGuard() {
        String galaxyKey = "starsector.galaxy.ct095.test";
        String starKey = "starsector.starcore.ct095.test";
        String otherKey = "ct095.other.token";
        String prevGalaxy = System.getProperty(galaxyKey);
        String prevStar = System.getProperty(starKey);
        String prevOther = System.getProperty(otherKey);
        try {
            check(CombatTurboPremain.ownBundle(), "combined bundle marker present");
            System.setProperty(galaxyKey, "starcore galaxy-kernel");
            System.setProperty(starKey, "ssoptimizer");
            System.setProperty(otherKey, "galaxy-kernel");
            String[] tokens = new String[] {"galaxy-kernel", "starcore"};
            check(CombatTurboPremain.findPropertyToken(tokens) != null, "non-whitelisted property stays detectable");
            System.clearProperty(otherKey);
            check(CombatTurboPremain.findPropertyToken(tokens) == null, "starsector.galaxy/starcore properties are whitelisted");
            System.setProperty(otherKey, "galaxy-kernel");
            CombatTurboPremain.resetForTests();
            check(CombatTurboPremain.guardPremain(null, null), "own bundle ignores StarCore-token properties");
            check("true".equals(System.getProperty(CombatTurboPremain.LOADED_PROPERTY)), "loaded property set");
        } finally {
            restore(galaxyKey, prevGalaxy);
            restore(starKey, prevStar);
            restore(otherKey, prevOther);
            CombatTurboPremain.resetForTests();
        }
    }

    private static void externalConflictStillRejected() {
        String prevClassPath = System.getProperty("java.class.path", "");
        String otherKey = "ct095.other.token";
        String prevOther = System.getProperty(otherKey);
        String prevCtLog = System.getProperty(CT_LOG_KEY);
        Path logDir = null;
        try {
            logDir = Files.createTempDirectory("ct095-conflict-");
            System.setProperty(CT_LOG_KEY, logDir.resolve("combat-turbo.log").toString());
            CombatTurboPremain.resetForTests();
            System.setProperty("java.class.path", "C:/tmp/external/combat-turbo-agent.jar");
            check(!CombatTurboPremain.guardPremain(null, null), "external CT jar rejected with own bundle");
            check("CONFLICT_EXTERNAL_CT_SOURCE".equals(System.getProperty("io.combatturbo.conflictCode", "")), "external conflict code recorded");
            CombatTurboPremain.resetForTests();
            System.setProperty("java.class.path", prevClassPath);
            System.setProperty(otherKey, "ssoptimizer");
            check(!CombatTurboPremain.guardPremain(null, null), "SSOptimizer token rejected with own bundle");
            check("CONFLICT_SSOPTIMIZER_DETECTED".equals(System.getProperty("io.combatturbo.conflictCode", "")), "SSOptimizer conflict code recorded");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } finally {
            System.setProperty("java.class.path", prevClassPath);
            restore(otherKey, prevOther);
            restore(CT_LOG_KEY, prevCtLog);
            CombatTurboPremain.resetForTests();
            deleteQuietly(logDir);
        }
    }

    private static void duplicateLatch() {
        String prevCtLog = System.getProperty(CT_LOG_KEY);
        Path logDir = null;
        try {
            logDir = Files.createTempDirectory("ct095-dup-");
            System.setProperty(CT_LOG_KEY, logDir.resolve("combat-turbo.log").toString());
            CombatTurboPremain.resetForTests();
            check(CombatTurboPremain.guardPremain(null, null), "first guard passes");
            check(!CombatTurboPremain.guardPremain(null, null), "second guard rejected");
            check("duplicate".equals(System.getProperty("io.combatturbo.conflictCode", "")), "duplicate conflict code recorded");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } finally {
            restore(CT_LOG_KEY, prevCtLog);
            CombatTurboPremain.resetForTests();
            deleteQuietly(logDir);
        }
    }

    private static void bvhGuardCertifies() {
        String prevLogs = System.getProperty(LOGS_KEY);
        String prevCtLog = System.getProperty(CT_LOG_KEY);
        Path logDir = null;
        try {
            logDir = Files.createTempDirectory("ct095-bvh-");
            restoreRequiredList();
            AgentMain.resetForTests();
            System.setProperty(LOGS_KEY, logDir.toString());
            System.setProperty(CT_LOG_KEY, logDir.resolve("combat-turbo.log").toString());
            TurboRuntime.configure(logDir.resolve("ct-runtime.log"), "INFO", false);
            List<String> before = new ArrayList<String>(TurboRuntime.WAVE4_REQUIRED_IDS);
            check(before.contains("collision-grid"), "initial required list contains collision-grid");
            for (String id : before) {
                if (!"collision-grid".equals(id)) {
                    TurboRuntime.report(id, TurboRuntime.State.APPLIED, "Ct095Test", "", 0L);
                }
            }
            check(TurboRuntime.wave4RequiredOk() == 15, "15/16 before BVH certification");
            GalaxyBvhGuard.install();
            check(!TurboRuntime.WAVE4_REQUIRED_IDS.contains("collision-grid"), "collision-grid removed from Wave4 required list");
            check(TurboRuntime.WAVE4_REQUIRED_IDS.contains(MARKER), "readonly BVH marker present in Wave4 required list");
            check(TurboRuntime.wave4RequiredOk() == 16, "16/16 required after BVH certification");
            TurboRuntime.Entry markerEntry = TurboRuntime.entry(MARKER);
            check(markerEntry != null && markerEntry.state() == TurboRuntime.State.APPLIED, "BVH marker reported APPLIED");
            check(!Wave4Ai.certified(null), "no engine means scheduler admission still false");
            check(TurboRuntime.patchSummary().contains("required_ok=16/16"), "patch summary reports required_ok=16/16");
            String ctLog = Files.readString(logDir.resolve("ct-runtime.log"), StandardCharsets.UTF_8);
            check(ctLog.contains("required_ok=16/16"), "Wave4 admission log reports required_ok=16/16");
            String agentLog = Files.readString(logDir.resolve("galaxy-agent.log"), StandardCharsets.UTF_8);
            check(agentLog.contains("BVH_GUARD certified marker=" + MARKER), "BVH guard writes certification log");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } finally {
            restoreRequiredList();
            AgentMain.resetForTests();
            restore(LOGS_KEY, prevLogs);
            restore(CT_LOG_KEY, prevCtLog);
            deleteQuietly(logDir);
        }
    }

    private static void bvhGuardDisabledFailClosed() {
        String prevLogs = System.getProperty(LOGS_KEY);
        Path logDir = null;
        try {
            logDir = Files.createTempDirectory("ct095-bvh-off-");
            restoreRequiredList();
            AgentMain.resetForTests();
            System.setProperty(LOGS_KEY, logDir.toString());
            System.setProperty("starsector.galaxy.wave4BvhCertified", "false");
            GalaxyBvhGuard.install();
            check(TurboRuntime.WAVE4_REQUIRED_IDS.contains("collision-grid"), "disabled guard keeps collision-grid required");
            check(!TurboRuntime.WAVE4_REQUIRED_IDS.contains(MARKER), "disabled guard does not insert marker");
            check(TurboRuntime.entry(MARKER) == null, "disabled guard does not report marker status");
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } finally {
            System.clearProperty("starsector.galaxy.wave4BvhCertified");
            restoreRequiredList();
            AgentMain.resetForTests();
            restore(LOGS_KEY, prevLogs);
            deleteQuietly(logDir);
        }
    }

    private static void combinedEntry() {
        Path logDir = null;
        try {
            logDir = Files.createTempDirectory("ct095-entry-");
            Path combinedJar = Paths.get("mod", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar").toAbsolutePath();
            check(Files.isRegularFile(combinedJar), "combined agent jar exists: " + combinedJar);
            String javaName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java";
            String javaExe = Paths.get(System.getProperty("java.home"), "bin", javaName).toString();
            List<String> command = new ArrayList<String>();
            command.add(javaExe);
            command.add("-Dstarsector.galaxy.kernel=shadow");
            command.add("-D" + LOGS_KEY + "=" + logDir);
            command.add("-D" + CT_LOG_KEY + "=" + logDir.resolve("combat-turbo.log"));
            command.add("-javaagent:" + combinedJar);
            command.add("-cp");
            command.add(System.getProperty("java.class.path"));
            command.add("perf.galaxy.test.AgentSmokeMain");
            command.add("com.fs.starfarer.campaign.BaseLocation");
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            if (!process.waitFor(120, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                fail("combined entry child JVM timed out");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            check(process.exitValue() == 0, "combined entry child exit=" + process.exitValue() + " output=" + output);
            check(output.contains("AGENT_CLASS_LOAD_OK=com.fs.starfarer.campaign.BaseLocation"), "child loads BaseLocation: " + output);
            String agentLog = Files.readString(logDir.resolve("galaxy-agent.log"), StandardCharsets.UTF_8);
            check(agentLog.contains("combat-turbo entry active=true"), "CT entry active logged: " + agentLog);
            check(agentLog.contains("loaded=true"), "CT loaded=true logged: " + agentLog);
            check(agentLog.contains("conflictDisabled=false"), "no conflict logged: " + agentLog);
            check(agentLog.contains("version=0.9.5"), "CT version 0.9.5 logged: " + agentLog);
            check(agentLog.contains("BVH_GUARD certified marker=" + MARKER), "BVH guard certified logged: " + agentLog);
            String ctLog = Files.readString(logDir.resolve("combat-turbo.log"), StandardCharsets.UTF_8);
            check(ctLog.contains("Startup summary: Combat Turbo 0.9.5"), "CT startup summary 0.9.5 logged: " + ctLog);
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(failure);
        } finally {
            deleteQuietly(logDir);
        }
    }

    private static void restoreRequiredList() {
        if (TurboRuntime.WAVE4_REQUIRED_IDS.contains(MARKER) || !TurboRuntime.WAVE4_REQUIRED_IDS.contains("collision-grid")) {
            TurboRuntime.replaceWave4RequiredId(MARKER, "collision-grid");
        }
    }

    private static void restore(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // best-effort temp cleanup
                }
            });
        } catch (IOException ignored) {
            // best-effort temp cleanup
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void fail(String message) {
        throw new AssertionError(message);
    }
}
