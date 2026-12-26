package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Array;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.test.TestRunner;

/** Regression guard for task-33: GalaxyAgent registers the sound.C guard by default and honors the -D switch. */
public final class SoundStoreGuardRegistrationTest {
    private SoundStoreGuardRegistrationTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("sound store guard: GalaxyAgent default on and -D switch off", SoundStoreGuardRegistrationTest::switchBehavior);
    }

    private static void switchBehavior() {
        String previousSwitch = System.getProperty("starsector.galaxy.soundStoreGuard");
        String previousMods = System.getProperty("starsector.galaxy.modsDir");
        String previousLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        Path temp = null;
        try {
            temp = Files.createTempDirectory("galaxy-sound-guard-test");
            Path emptyMods = Files.createDirectory(temp.resolve("mods"));
            Path logs = Files.createDirectory(temp.resolve("logs"));
            System.setProperty("starsector.galaxy.modsDir", emptyMods.toString());
            System.setProperty("com.fs.starfarer.settings.paths.logs", logs.toString());

            System.clearProperty("starsector.galaxy.soundStoreGuard");
            check(countGuard(registerAll()) == 1, "default must register exactly one SoundStoreGuardTransformer");

            System.setProperty("starsector.galaxy.soundStoreGuard", "false");
            check(countGuard(registerAll()) == 0, "-Dstarsector.galaxy.soundStoreGuard=false must skip SoundStoreGuardTransformer");

            System.setProperty("starsector.galaxy.soundStoreGuard", "true");
            check(countGuard(registerAll()) == 1, "-Dstarsector.galaxy.soundStoreGuard=true must register SoundStoreGuardTransformer");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            restore("starsector.galaxy.soundStoreGuard", previousSwitch);
            restore("starsector.galaxy.modsDir", previousMods);
            restore("com.fs.starfarer.settings.paths.logs", previousLogs);
            CompatRuntime.resetForTests();
            deleteTree(temp);
        }
    }

    private static List<ClassFileTransformer> registerAll() {
        List<ClassFileTransformer> registered = new ArrayList<ClassFileTransformer>();
        Instrumentation instrumentation = (Instrumentation) Proxy.newProxyInstance(
                SoundStoreGuardRegistrationTest.class.getClassLoader(),
                new Class<?>[] { Instrumentation.class },
                (proxy, method, args) -> {
                    if ("addTransformer".equals(method.getName())) {
                        registered.add((ClassFileTransformer) args[0]);
                        return null;
                    }
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) return Boolean.FALSE;
                    if (type == int.class) return Integer.valueOf(0);
                    if (type == long.class) return Long.valueOf(0L);
                    if (type.isArray()) return Array.newInstance(type.getComponentType(), 0);
                    return null;
                });
        GalaxyAgent.premain(null, instrumentation);
        return registered;
    }

    private static int countGuard(final List<ClassFileTransformer> transformers) {
        int count = 0;
        for (ClassFileTransformer transformer : transformers) {
            if (transformer instanceof SoundStoreGuardTransformer) count++;
        }
        return count;
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static void deleteTree(final Path root) {
        if (root == null) return;
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
