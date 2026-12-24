package perf.galaxy.config;

import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.SettingsAPI;
import frfix.CsvFix;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONArray;
import org.json.JSONObject;
import perf.galaxy.test.TestRunner;

public final class FrfixCsvTest {
    private FrfixCsvTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("frfix: loadCsv parses BOM/quotes/newlines", FrfixCsvTest::loadCsv);
        runner.run("frfix: missing mod returns empty", FrfixCsvTest::missingMod);
    }

    private static void loadCsv() {
        Path temp = null;
        try {
            temp = Files.createTempDirectory("frfix-csv-test-");
            Path config = temp.resolve("data").resolve("config");
            Files.createDirectories(config);
            String csv = "\uFEFF\"id\",\"name\"\r\n\"a\",\"A \"\"quoted\"\" value\"\r\n\"b\",\"B\"\r\n";
            Files.write(config.resolve("LunaSettings.csv"), csv.getBytes(StandardCharsets.UTF_8));
            SettingsAPI settings = settingsFor(temp.toString());
            JSONArray rows = CsvFix.loadCsv(settings, "data/config/LunaSettings.csv", "testmod");
            check(rows.length() == 2, "expected 2 rows, got " + rows.length());
            JSONObject first = rows.getJSONObject(0);
            check("a".equals(first.getString("id")), "first id");
            check("A \"quoted\" value".equals(first.getString("name")), "quoted value: " + first.getString("name"));
            JSONObject second = rows.getJSONObject(1);
            check("b".equals(second.getString("id")), "second id");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            if (temp != null) {
                try {
                    Files.walk(temp).sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static void missingMod() {
        SettingsAPI settings = settingsFor("");
        JSONArray rows = CsvFix.loadCsv(settings, "data/config/LunaSettings.csv", "testmod");
        check(rows.length() == 0, "missing mod expected empty");
    }

    private static SettingsAPI settingsFor(String modPath) {
        ModSpecAPI spec = (ModSpecAPI) Proxy.newProxyInstance(ModSpecAPI.class.getClassLoader(),
            new Class<?>[] { ModSpecAPI.class },
            (proxy, method, args) -> "getPath".equals(method.getName()) ? modPath : null);
        ModManagerAPI manager = (ModManagerAPI) Proxy.newProxyInstance(ModManagerAPI.class.getClassLoader(),
            new Class<?>[] { ModManagerAPI.class },
            (proxy, method, args) -> "getModSpec".equals(method.getName()) ? spec : null);
        return (SettingsAPI) Proxy.newProxyInstance(SettingsAPI.class.getClassLoader(),
            new Class<?>[] { SettingsAPI.class },
            (proxy, method, args) -> {
                if ("getModManager".equals(method.getName())) {
                    return manager;
                }
                return null;
            });
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
