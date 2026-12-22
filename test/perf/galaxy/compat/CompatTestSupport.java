package perf.galaxy.compat;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

/** Offline fixture helpers for compatibility tests. All files live under freshly created temp dirs. */
public final class CompatTestSupport {
    private CompatTestSupport() {
    }

    public static Path newModsDir() {
        try {
            Path root = Files.createTempDirectory("galaxy-compat-test-");
            Path mods = root.resolve("mods");
            Files.createDirectories(mods);
            return mods;
        } catch (IOException failure) {
            throw new AssertionError("cannot create temp mods dir: " + failure);
        }
    }

    public static void cleanup(Path modsDir) {
        if (modsDir == null) return;
        Path root = modsDir.getParent();
        if (root == null) return;
        try (Stream<Path> stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temp fixtures.
                }
            });
        } catch (IOException ignored) {
        }
    }

    public static void writeMod(Path modsDir, String folder, String id, String compatJson) {
        writeMod(modsDir, folder, id, "1.0.0", compatJson);
    }

    public static void writeMod(Path modsDir, String folder, String id, String version, String compatJson) {
        Path dir = modsDir.resolve(folder);
        try {
            Files.createDirectories(dir);
            if (id != null) {
                String info = "{\n  \"id\": \"" + escape(id) + "\",\n  \"version\": \"" + escape(version)
                        + "\",\n  \"name\": \"" + escape(id) + "\"\n}\n";
                write(dir.resolve("mod_info.json"), info);
            }
            if (compatJson != null) write(dir.resolve("galaxy-compat.json"), compatJson);
        } catch (IOException failure) {
            throw new AssertionError("cannot write fixture mod: " + failure);
        }
    }

    public static void writeEnabled(Path modsDir, String... ids) {
        StringBuilder json = new StringBuilder("{\"enabledMods\":[");
        for (int i = 0; i < ids.length; i++) {
            if (i > 0) json.append(',');
            json.append('"').append(escape(ids[i])).append('"');
        }
        json.append("]}");
        try {
            write(modsDir.resolve("enabled_mods.json"), json.toString());
        } catch (IOException failure) {
            throw new AssertionError("cannot write enabled_mods: " + failure);
        }
    }

    /**
     * Compiles one or more fixture sources and packages all produced classes plus an optional
     * META-INF/services descriptor into a jar below the mod directory.
     */
    public static void compileAdapterJar(Path modDir, String jarRelative, List<String> classNames,
                                  List<String> sources, boolean withService) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new AssertionError("system JavaCompiler unavailable");
        Path work = null;
        try {
            work = Files.createTempDirectory("galaxy-compat-adapter-");
            Path src = work.resolve("src");
            Path classes = work.resolve("classes");
            Files.createDirectories(src);
            Files.createDirectories(classes);
            List<String> args = new ArrayList<String>();
            args.add("-proc:none");
            args.add("-classpath");
            args.add(System.getProperty("java.class.path"));
            args.add("-d");
            args.add(classes.toString());
            for (int i = 0; i < sources.size(); i++) {
                String fqcn = classNames.get(i);
                Path file = src.resolve(fqcn.replace('.', '/') + ".java");
                Files.createDirectories(file.getParent());
                write(file, sources.get(i));
                args.add(file.toString());
            }
            int rc = compiler.run(null, null, null, args.toArray(new String[0]));
            if (rc != 0) throw new AssertionError("fixture adapter compile failed rc=" + rc);
            Path jar = modDir.resolve(jarRelative);
            if (jar.getParent() != null) Files.createDirectories(jar.getParent());
            try (OutputStream raw = Files.newOutputStream(jar); JarOutputStream out = new JarOutputStream(raw)) {
                try (Stream<Path> stream = Files.walk(classes)) {
                    for (Path path : (Iterable<Path>) stream.filter(Files::isRegularFile)::iterator) {
                        String entry = classes.relativize(path).toString().replace('\\', '/');
                        out.putNextEntry(new JarEntry(entry));
                        out.write(Files.readAllBytes(path));
                        out.closeEntry();
                    }
                }
                if (withService) {
                    StringBuilder service = new StringBuilder();
                    for (String fqcn : classNames) service.append(fqcn).append('\n');
                    out.putNextEntry(new JarEntry("META-INF/services/perf.galaxy.api.GalaxyCompatAdapter"));
                    out.write(service.toString().getBytes(StandardCharsets.UTF_8));
                    out.closeEntry();
                }
            }
        } catch (IOException failure) {
            throw new AssertionError("adapter jar fixture failed: " + failure);
        } finally {
            deleteTree(work);
        }
    }

    public static String adapterSource(String pkg, String className, String body) {
        return "package " + pkg + ";\n"
                + "public final class " + className + " implements perf.galaxy.api.GalaxyCompatAdapter {\n"
                + body + "\n}\n";
    }

    public static void write(Path path, String text) throws IOException {
        Files.write(path, text.getBytes(StandardCharsets.UTF_8));
    }

    public static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static void deleteTree(Path root) {
        if (root == null) return;
        try (Stream<Path> stream = Files.walk(root)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    public static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static boolean anyContains(List<String> lines, String needle) {
        for (String line : lines) if (line.contains(needle)) return true;
        return false;
    }

    public static String declaration(String id, String extraFields) {
        StringBuilder json = new StringBuilder();
        json.append("{\"schemaVersion\":1,\"id\":\"").append(escape(id))
                .append("\",\"version\":\"1.0.0\"");
        if (extraFields != null && !extraFields.isEmpty()) json.append(',').append(extraFields);
        json.append('}');
        return json.toString();
    }
}
