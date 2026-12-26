package io.combatturbo.agent;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import perf.galaxy.test.TestRunner;

/**
 * Fast Rendering compatibility regression tests for tesselator-bounds-cache.
 *
 * <p>FR registers non-retransformable transformers and rewrites o0OO/Tesselator/oo0O before CT
 * runs, so the old CT patch reported SKIPPED_STRUCTURAL. Unit tests cover the -javaagent-only
 * detector and the clean DISABLED policy; child-JVM probes run the real combined agent (a) with
 * FR launched as -javaagent and game tesselator classes loaded, and (b) without FR, where the
 * original tesselator patch must still reach APPLIED. Both log assertions require zero
 * skipped_structural and zero failed_verify.
 */
public final class FrTessGuardTest {
    private static final String TESS = FastRenderingCompat.TESSELATOR_ID;
    private static final String FR_ENTRY = FastRenderingCompat.FR_AGENT_ENTRY;
    private static final String LOGS_PROP = "com.fs.starfarer.settings.paths.logs";

    private FrTessGuardTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("fr guard: -javaagent detection ignores classpath-only fr.jar", FrTessGuardTest::detection);
        runner.run("fr guard: FR clean DISABLED policy keeps skipped_structural=0", FrTessGuardTest::policy);
        runner.run("fr guard: FR child logs DISABLED/no skip, non-FR child still APPLIED", FrTessGuardTest::childProcesses);
    }

    public static void main(final String[] args) {
        if (args.length > 0 && "probe".equals(args[0])) {
            probe(args);
            return;
        }
        TestRunner runner = new TestRunner();
        register(runner);
        if (runner.finish() != 0) System.exit(1);
    }

    private static void probe(final String[] args) {
        String mode = args.length > 2 ? args[2] : "nofr";
        if (args.length > 1 && "load".equals(args[1])) {
            String[] names = "fr".equals(mode)
                    ? new String[] {"com.fs.starfarer.combat.E.o0OO", "com.fs.starfarer.util.Tesselator", "com.fs.starfarer.util.oo0O"}
                    : new String[] {"com.fs.starfarer.combat.E.o0OO", "com.fs.starfarer.util.Tesselator"};
            for (String name : names) {
                try {
                    Class.forName(name, false, ClassLoader.getSystemClassLoader());
                    System.out.println("LOADED=" + name);
                } catch (Throwable failure) {
                    System.out.println("LOADFAIL=" + name + ":" + failure);
                }
            }
        }
        TurboRuntime.Entry entry = TurboRuntime.entry(TESS);
        System.out.println("TESS=" + (entry == null ? "null" : entry.state() + "|" + entry.reason() + "|" + entry.target()));
        System.out.println("SKIPPED=" + TurboRuntime.count(TurboRuntime.State.SKIPPED_STRUCTURAL));
        System.out.println("FAILED=" + TurboRuntime.count(TurboRuntime.State.FAILED_VERIFY));
        System.out.println("SUMMARY=" + TurboRuntime.patchSummary());
    }

    private static void detection() {
        Path temp = null;
        try {
            temp = Files.createTempDirectory("gk-fr-detect-");
            Path marker = temp.resolve("fr-marker.jar");
            writeJar(marker, FR_ENTRY);
            Path decoy = temp.resolve("decoy.jar");
            writeJar(decoy, "com/genir/renderer/other/Decoy.class");
            check(FastRenderingCompat.activeFromArguments(List.of("-javaagent:" + marker.toAbsolutePath())),
                    "javaagent FR jar was not detected");
            check(FastRenderingCompat.activeFromArguments(List.of("-javaagent:" + marker.toAbsolutePath() + "=opts")),
                    "javaagent FR jar with options was not detected");
            check(!FastRenderingCompat.activeFromArguments(List.of("-javaagent:" + decoy.toAbsolutePath())),
                    "non-FR javaagent jar was treated as FR");
            check(!FastRenderingCompat.activeFromArguments(List.of("-cp", marker.toAbsolutePath().toString())),
                    "classpath-only fr.jar must not disable tesselator patch");
            check(!FastRenderingCompat.activeFromArguments(List.of("-javaagent:" + temp.resolve("missing.jar"))),
                    "missing javaagent jar was treated as FR");
            check(!FastRenderingCompat.activeFromArguments(List.of()), "empty arguments detected FR");
            check(!FastRenderingCompat.activeFromArguments(null), "null arguments detected FR");
            check(!FastRenderingCompat.active(), "current non-FR test JVM detected FR");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        } finally {
            deleteTree(temp);
        }
    }

    private static void policy() {
        try {
            check(!TurboRuntime.WAVE4_REQUIRED_IDS.contains(TESS), "tesselator must not be a Wave4 required id");
            check(TurboRuntime.WAVE4_REQUIRED_IDS.size() == 16, "Wave4 required id count changed");
            TurboRuntime.resetForTests();
            List<CombatPatch> patches = new ArrayList<CombatPatch>();
            FastRenderingCompat.appendWave3TessPatches(patches, true);
            check(patches.isEmpty(), "FR must not register Wave3Tess patches");
            TurboRuntime.Entry entry = TurboRuntime.entry(TESS);
            check(entry != null && entry.state() == TurboRuntime.State.DISABLED,
                    "FR tesselator state must be DISABLED but was " + entry);
            check(FastRenderingCompat.DISABLED_REASON.equals(entry.reason()),
                    "FR DISABLED reason mismatch: " + entry.reason());
            check(entry.reason().contains("Fast Rendering") && entry.reason().contains("rewrites"),
                    "FR DISABLED reason must explain the FR rewrite: " + entry.reason());
            check(TurboRuntime.count(TurboRuntime.State.SKIPPED_STRUCTURAL) == 0, "FR policy produced skipped_structural");
            check(TurboRuntime.patchSummary().contains("skipped_structural=0 failed_verify=0 required_ok=0/16"),
                    "unexpected FR patch summary: " + TurboRuntime.patchSummary());
            TurboRuntime.resetForTests();
            List<CombatPatch> nonFr = new ArrayList<CombatPatch>();
            FastRenderingCompat.appendWave3TessPatches(nonFr, false);
            boolean hasTess = false;
            for (CombatPatch patch : nonFr) {
                if (TESS.equals(patch.id())) hasTess = true;
            }
            check(hasTess, "non-FR must keep the original tesselator patch registered");
        } finally {
            TurboRuntime.resetForTests();
        }
    }

    private static void childProcesses() {
        Path temp = null;
        try {
            Path agent = agentJar();
            check(Files.isRegularFile(agent), "combined agent jar unavailable for FR regression: " + agent);
            Path config = agentConfig(agent);
            check(Files.isRegularFile(config), "agent config unavailable: " + config);
            Path frJar = findFrJar();
            check(frJar != null, "fr.jar with " + FR_ENTRY + " not found on test classpath");
            Path coreJar = frJar.getParent().resolve("starfarer_obf.jar");
            check(Files.isRegularFile(coreJar), "core jar next to fr.jar unavailable: " + coreJar);
            temp = Files.createTempDirectory("gk-fr-child-");
            Path frCwd = Files.createDirectory(temp.resolve("fr-cwd"));
            Files.copy(coreJar, frCwd.resolve("starfarer_obf.jar"), StandardCopyOption.REPLACE_EXISTING);
            String frOutput = runProbe(temp, agent, config, frJar, true, frCwd);
            assertChild(frOutput, true, "FR");
            String nonFrOutput = runProbe(temp, agent, config, frJar, false, temp);
            assertChild(nonFrOutput, false, "non-FR");
        } catch (Exception failure) {
            throw new RuntimeException(failure);
        } finally {
            deleteTree(temp);
        }
    }

    private static String runProbe(final Path temp, final Path agent, final Path config, final Path frJar,
                                   final boolean withFr, final Path cwd) throws Exception {
        Path output = temp.resolve(withFr ? "fr-child.out" : "nofr-child.out");
        Path log = temp.resolve(withFr ? "fr-combat-turbo.log" : "nofr-combat-turbo.log");
        List<String> command = new ArrayList<String>();
        command.add(javaExecutable());
        command.add("-noverify");
        command.add("-Duser.language=en");
        command.add("-Dcombatturbo.log.path=" + log.toAbsolutePath());
        command.add("-D" + LOGS_PROP + "=" + temp.toAbsolutePath());
        command.add("-cp");
        command.add(childClassPath());
        command.add("-javaagent:" + agent.toAbsolutePath() + "=" + config.toAbsolutePath());
        if (withFr) command.add("-javaagent:" + frJar.toAbsolutePath());
        command.add("io.combatturbo.agent.FrTessGuardTest");
        command.add("probe");
        command.add("load");
        command.add(withFr ? "fr" : "nofr");
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(cwd.toFile());
        builder.redirectErrorStream(true);
        builder.redirectOutput(output.toFile());
        Process process = builder.start();
        boolean finished = process.waitFor(90, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            process.waitFor(10, TimeUnit.SECONDS);
            throw new AssertionError("child probe timed out for " + (withFr ? "FR" : "non-FR"));
        }
        String result = Files.readString(output, StandardCharsets.UTF_8);
        if (process.exitValue() != 0) {
            throw new AssertionError("child probe exit=" + process.exitValue() + " output=" + result);
        }
        check(Files.isRegularFile(log), "combat-turbo log missing: " + log);
        return result + System.lineSeparator() + Files.readString(log, StandardCharsets.UTF_8);
    }

    private static void assertChild(final String output, final boolean fr, final String label) {
        String state = field(output, "TESS=");
        String skipped = field(output, "SKIPPED=");
        String failed = field(output, "FAILED=");
        String summary = field(output, "SUMMARY=");
        if (fr) {
            check(state.startsWith("DISABLED|"), label + " tesselator state was " + state + " output=" + output);
            check(state.contains(FastRenderingCompat.DISABLED_REASON), label + " reason missing: " + state);
        } else {
            check(state.startsWith("APPLIED|"), label + " tesselator state was " + state + " output=" + output);
        }
        check("0".equals(skipped), label + " skipped_structural=" + skipped + " output=" + output);
        check("0".equals(failed), label + " failed_verify=" + failed + " output=" + output);
        check(summary.contains("skipped_structural=0") && summary.contains("failed_verify=0"),
                label + " summary regression: " + summary + " output=" + output);
        check(!output.contains("state=SKIPPED_STRUCTURAL"), label + " logged skipped_structural: " + output);
        check(!output.contains("state=FAILED_VERIFY"), label + " logged failed_verify: " + output);
        String expectedEntry = "tesselator-bounds-cache Entry[state=" + (fr ? "DISABLED" : "APPLIED");
        check(output.contains(expectedEntry), label + " combat log missing expected entry: " + output);
        if (fr) {
            check(output.contains("tesselator-bounds-cache Entry[state=DISABLED, reason=" + FastRenderingCompat.DISABLED_REASON),
                    label + " combat log missing explicit FR reason: " + output);
        }
    }

    private static String field(final String output, final String prefix) {
        for (String line : output.split("\\R")) {
            if (line.startsWith(prefix)) return line.substring(prefix.length()).trim();
        }
        return "";
    }

    private static Path agentJar() throws Exception {
        String override = System.getProperty("galaxy.test.agentJar");
        if (override != null && !override.isBlank()) return Path.of(override);
        Path location = Path.of(AgentMain.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (!Files.isRegularFile(location)) {
            throw new AssertionError("expected combined agent jar on test classpath, got " + location);
        }
        return location;
    }

    private static Path agentConfig(final Path agent) {
        String override = System.getProperty("galaxy.test.agentConfig");
        if (override != null && !override.isBlank()) return Path.of(override);
        return agent.toAbsolutePath().getParent().getParent().resolve("config").resolve("combat_turbo.properties");
    }

    private static Path findFrJar() {
        String classPath = System.getProperty("java.class.path", "");
        for (String entry : classPath.split(File.pathSeparator)) {
            if (entry.isBlank()) continue;
            Path path = Path.of(entry);
            if (entry.endsWith("*")) {
                Path dir = path.getParent();
                if (dir == null || !Files.isDirectory(dir)) continue;
                try (Stream<Path> listing = Files.list(dir)) {
                    List<Path> jars = listing.filter(p -> p.getFileName().toString().endsWith(".jar"))
                            .sorted().toList();
                    for (Path jar : jars) {
                        if (isFrJar(jar)) return jar;
                    }
                } catch (IOException ignored) {
                    // Try the next classpath entry.
                }
            } else if (Files.isRegularFile(path) && isFrJar(path)) {
                return path;
            }
        }
        return null;
    }

    private static boolean isFrJar(final Path path) {
        try (ZipFile zip = new ZipFile(path.toFile())) {
            return zip.getEntry(FR_ENTRY) != null;
        } catch (IOException failure) {
            return false;
        }
    }

    private static String javaExecutable() {
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        Path exe = bin.resolve(System.getProperty("os.name", "").toLowerCase().contains("win") ? "java.exe" : "java");
        return exe.toString();
    }

    private static String childClassPath() {
        StringBuilder classPath = new StringBuilder();
        for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            if (entry.isEmpty()) continue;
            Path absolute;
            if (entry.endsWith("*")) {
                Path parent = Path.of(entry).getParent();
                absolute = parent == null ? Path.of(entry) : parent.toAbsolutePath().resolve("*");
            } else {
                absolute = Path.of(entry).toAbsolutePath();
            }
            if (classPath.length() > 0) classPath.append(File.pathSeparator);
            classPath.append(absolute);
        }
        return classPath.toString();
    }


    private static void writeJar(final Path path, final String entryName) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
            zip.putNextEntry(new ZipEntry(entryName));
            zip.write(new byte[] {0});
            zip.closeEntry();
        }
    }

    private static void deleteTree(final Path root) {
        if (root == null) return;
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort temp cleanup.
                }
            });
        } catch (IOException ignored) {
            // Best-effort temp cleanup.
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
