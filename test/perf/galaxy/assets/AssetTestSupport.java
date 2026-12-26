package perf.galaxy.assets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.Objects;
import java.util.stream.Stream;

/** Shared helpers for offline assets tests; temporary directories are always removed. */
final class AssetTestSupport {
    private AssetTestSupport() {
    }

    interface Body {
        void run(Path dir) throws Exception;
    }

    static void inTemp(Body body) {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("starcore-assets-test-");
            body.run(dir);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            deleteTree(dir);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    static void checkEq(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }

    static byte[] bytes(int... values) {
        byte[] out = new byte[values.length];
        for (int index = 0; index < values.length; index++) {
            out[index] = (byte) values[index];
        }
        return out;
    }

    static void deleteTree(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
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

    /** Deterministic queue executor: tests choose exactly when worker tasks run. */
    static final class ManualExecutor implements AsyncAssetExecutor {
        private final Deque<Runnable> queue = new ArrayDeque<>();

        @Override
        public boolean submit(Runnable task) {
            if (task == null) {
                return false;
            }
            queue.add(task);
            return true;
        }

        @Override
        public void close() {
            queue.clear();
        }

        int pendingTasks() {
            return queue.size();
        }

        int runAll() {
            int count = 0;
            while (!queue.isEmpty()) {
                queue.poll().run();
                count++;
            }
            return count;
        }
    }
}
