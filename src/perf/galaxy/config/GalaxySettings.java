package perf.galaxy.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Loads bundled optimization defaults, then the runtime marker; system properties win. */
public final class GalaxySettings {
    private static final String MARKER = "perf/galaxy/converter.info";
    private static final String BUNDLED = "perf/galaxy/optimization.properties";
    private static final Properties VALUES = load();

    private GalaxySettings() {
    }

    public static String get(String key) {
        String override = System.getProperty("starsector.galaxy." + key);
        if (override != null) {
            return override;
        }
        return VALUES.getProperty(key);
    }

    public static int getInt(String key, int fallback) {
        String value = get(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException failure) {
            return fallback;
        }
    }

    public static boolean getBoolean(String key, boolean fallback) {
        String value = get(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static Properties load() {
        Properties properties = new Properties();
        String external = System.getProperty("starsector.galaxy.config");
        if (external == null || external.trim().isEmpty()) {
            external = System.getProperty("starsector.galaxy.modConfig");
        }
        if (external != null && !external.trim().isEmpty()) {
            loadFile(properties, external);
        }
        if (properties.isEmpty()) {
            loadResource(properties, BUNDLED);
        }
        if (properties.isEmpty()) {
            loadResource(properties, MARKER);
        }
        return properties;
    }

    private static void loadFile(Properties properties, String name) {
        Path path = Paths.get(name);
        if (!Files.isRegularFile(path)) {
            return;
        }
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
        } catch (IOException ignored) {
            properties.clear();
        }
    }

    private static void loadResource(Properties properties, String name) {
        InputStream input = GalaxySettings.class.getResourceAsStream("/" + name);
        if (input == null) {
            ClassLoader loader = Thread.currentThread().getContextClassLoader();
            if (loader != null) {
                input = loader.getResourceAsStream(name);
            }
        }
        if (input == null) {
            return;
        }
        try (InputStream stream = input) {
            properties.load(stream);
        } catch (IOException ignored) {
            properties.clear();
        }
    }
}
