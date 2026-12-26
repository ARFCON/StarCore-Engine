package perf.galaxy.convert;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import perf.galaxy.agent.BaseLocationBridgePatcher;
import perf.galaxy.agent.CollisionGridPatcher;
import perf.galaxy.agent.CombatEngineMembershipTransformer;
import perf.galaxy.agent.FastMathHypotPatcher;
import perf.galaxy.agent.FastXmlReaderPatcher;
import perf.galaxy.agent.FastXmlWriterPatcher;
import perf.galaxy.agent.FastMathNormalizeAnglePatcher;
import perf.galaxy.agent.CollisionImpulseClampPatcher;
import perf.galaxy.agent.CommodityDirtyPatcher;
import perf.galaxy.compat.CompatMode;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.config.GalaxySettings;
import perf.galaxy.agent.CommodityOnMarketPatcher;
import perf.galaxy.agent.LocationIndexPatcher;
import perf.galaxy.agent.MarketCommodityPatcher;
import perf.galaxy.agent.MarketSchedulePatcher;
import perf.galaxy.agent.StarSystemIndexPatcher;
import perf.galaxy.agent.StarSystemSchedulePatcher;

/** Local converter that embeds the verified runtime patches into a owned Starsector core jar. */
public final class GalaxyJarConverter {
    private static final String JAR_RELATIVE = "starsector-core/starfarer_obf.jar";
    private static final String BACKUP_SUFFIX = ".galaxy-kernel.bak";
    private static final String STATE_SUFFIX = ".galaxy-kernel.state";
    private static final String MARKER = "perf/galaxy/converter.info";
    private static final String CONVERTER_VERSION = "2026-12-26.1";
    private static final long FIXED_ENTRY_TIME = 1609459200000L;
    private static final Map<String, String> TARGETS = targets();

    private GalaxyJarConverter() {
    }

    public static void main(String[] args) {
        try {
            System.exit(run(args));
        } catch (Exception failure) {
            System.err.println("ERROR: " + failure.getMessage());
            System.exit(1);
        }
    }

    private static int run(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return 0;
        }
        String action = args[0];
        if (!"patch".equals(action) && !"check".equals(action) && !"restore".equals(action)) {
            usage();
            return 1;
        }
        Path jar = null;
        Path gameRootArg = null;
        String profile = GalaxySettings.get("profile");
        if (profile == null) {
            profile = "all";
        }
        boolean force = false;
        for (int i = 1; i < args.length; i++) {
            if ("--game-root".equals(args[i]) && i + 1 < args.length) {
                gameRootArg = Paths.get(args[++i]).toAbsolutePath().normalize();
                jar = gameRootArg.resolve(JAR_RELATIVE);
            } else if ("--jar".equals(args[i]) && i + 1 < args.length) {
                jar = Paths.get(args[++i]);
            } else if ("--profile".equals(args[i]) && i + 1 < args.length) {
                profile = args[++i];
            } else if ("--force".equals(args[i])) {
                force = true;
            } else {
                throw new IllegalArgumentException("unknown argument: " + args[i]);
            }
        }
        if (jar == null) {
            jar = Paths.get(JAR_RELATIVE);
        }
        jar = jar.toAbsolutePath().normalize();
        if (!Files.isRegularFile(jar)) {
            throw new IOException("jar not found: " + jar);
        }
        checkProfile(profile);
        if (!"restore".equals(action)) initCompat(gameRootArg, jar);
        if ("check".equals(action)) {
            return check(jar, profile);
        }
        if ("patch".equals(action)) {
            return patch(jar, profile);
        }
        return restore(jar, force);
    }

    private static void initCompat(Path gameRootArg, Path jar) {
        try {
            String explicit = System.getProperty("starsector.galaxy.modsDir");
            Path mods = null;
            if (explicit != null && !explicit.trim().isEmpty()) {
                mods = Paths.get(explicit.trim()).toAbsolutePath().normalize();
            } else {
                List<Path> candidates = new ArrayList<Path>();
                if (gameRootArg != null) candidates.add(gameRootArg.resolve("mods"));
                Path cwd = Paths.get("").toAbsolutePath().normalize();
                candidates.add(cwd.resolve("mods"));
                candidates.add(cwd.resolve("..").resolve("mods").normalize());
                Path parent = jar.getParent();
                if (parent != null && parent.getParent() != null) candidates.add(parent.getParent().resolve("mods"));
                for (Path candidate : candidates) {
                    if (Files.isDirectory(candidate)) {
                        mods = candidate;
                        break;
                    }
                }
            }
            CompatMode mode = CompatMode.parse(System.getProperty("starsector.galaxy.compat", "default"));
            java.util.function.Consumer<String> sink = mode == CompatMode.OFF ? line -> { } : line -> System.out.println(line);
            CompatRuntime.initForDirectory(mods, mode, sink);
        } catch (Throwable failure) {
            System.out.println("WARN compat init failed: " + failure);
        }
    }

    private static int check(Path jar, String profile) throws Exception {
        Map<String, byte[]> helpers = loadRuntimeHelpers();
        int requiredOk = 0;
        int requiredTotal = 0;
        try (JarFile input = new JarFile(jar.toFile())) {
            for (String name : TARGETS.keySet()) {
                if (!activeTarget(name, profile)) {
                    continue;
                }
                ConverterCompat.Skip skip = ConverterCompat.skipFor(name, TARGETS.get(name));
                if (skip != null) {
                    System.out.println(ConverterCompat.outputLine(name, skip));
                    continue;
                }
                if (required(name, profile)) {
                    requiredTotal++;
                }
                JarEntry entry = input.getJarEntry(name + ".class");
                if (entry == null) {
                    System.out.println("MISSING " + name);
                    continue;
                }
                byte[] patched = transform(name, readAll(input.getInputStream(entry)), profile);
                if (patched == null) {
                    System.out.println((required(name, profile) ? "MISMATCH " : "OPTIONAL_MISMATCH ") + name);
                } else {
                    System.out.println("PATCH_OK " + name);
                    if (required(name, profile)) {
                        requiredOk++;
                    }
                }
            }
        }
        System.out.println("CHECK requiredOk=" + requiredOk + "/" + requiredTotal
                + " runtimeHelpers=" + helpers.size());
        return requiredOk == requiredTotal ? 0 : 2;
    }

    private static int patch(Path jar, String profile) throws Exception {
        checkProfile(profile);
        Path backup = backupPath(jar);
        Path state = statePath(jar);
        if (Files.exists(backup) || Files.exists(state)) {
            throw new IOException("backup or state already exists; run restore first");
        }
        if (hasEntry(jar, MARKER)) {
            throw new IOException("jar already contains Galaxy Kernel marker; restore original jar first");
        }
        Map<String, byte[]> helpers = loadRuntimeHelpers();
        if (helpers.isEmpty()) {
            throw new IOException("runtime helper classes not found");
        }
        Path temp = Files.createTempFile(jar.getParent(), jar.getFileName().toString(), ".tmp");
        try {
            writePatchedJar(jar, temp, helpers, profile);
            String originalSha = sha256(jar);
            String patchedSha = sha256(temp);
            createBackup(jar, backup, originalSha);
            writeState(state, backup, originalSha, patchedSha, profile);
            replace(temp, jar);
        } finally {
            Files.deleteIfExists(temp);
        }
        System.out.println("PATCHED " + jar);
        System.out.println("BACKUP " + backup);
        System.out.println("STATE " + state);
        System.out.println("SHA256 in=" + sha256(backup) + " out=" + sha256(jar));
        return 0;
    }

    private static void writePatchedJar(Path source, Path target, Map<String, byte[]> helpers,
            String profile) throws Exception {
        int patched = 0;
        int seenTargets = 0;
        List<String> yieldMarkers = new ArrayList<String>();
        int activeTargets = 0;
        for (String name : TARGETS.keySet()) {
            if (activeTarget(name, profile)) {
                activeTargets++;
            }
        }
        try (JarFile input = new JarFile(source.toFile());
                JarOutputStream output = new JarOutputStream(Files.newOutputStream(target))) {
            Enumeration<JarEntry> entries = input.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || skipEntry(name, helpers)) {
                    continue;
                }
                byte[] data = readAll(input.getInputStream(entry));
                String className = className(name);
                if (className != null && TARGETS.containsKey(className)
                        && activeTarget(className, profile)) {
                    seenTargets++;
                    ConverterCompat.Skip skip = ConverterCompat.skipFor(className, TARGETS.get(className));
                    if (skip != null) {
                        System.out.println(ConverterCompat.outputLine(className, skip));
                        if (skip.markerLine() != null && !yieldMarkers.contains(skip.markerLine())) {
                            yieldMarkers.add(skip.markerLine());
                        }
                        writeEntry(output, name, data);
                        continue;
                    }
                    byte[] transformed = transform(className, data, profile);
                    if (transformed == null) {
                        if (required(className, profile)) {
                            throw new IOException("class shape not supported: " + className);
                        }
                        System.out.println("OPTIONAL_SKIP " + className);
                    } else {
                        data = transformed;
                        patched++;
                    }
                }
                if (GalaxySettings.getBoolean("fastMathHypot", true)) {
                    byte[] fast = FastMathHypotPatcher.patch(data);
                    if (fast != null) data = fast;
                }
                writeEntry(output, name, data);
            }
            if (seenTargets != activeTargets) {
                throw new IOException("target classes found " + seenTargets + "/" + activeTargets);
            }
            for (Map.Entry<String, byte[]> helper : helpers.entrySet()) {
                writeEntry(output, helper.getKey(), helper.getValue());
            }
            writeEntry(output, MARKER, marker(source, profile, yieldMarkers).getBytes("UTF-8"));
        }
    }

    private static String marker(Path source, String profile, List<String> yieldMarkers) throws Exception {
        boolean all = "all".equals(profile);
        boolean scheduled = all || "aggressive".equals(profile);
        return "version=" + CONVERTER_VERSION + System.lineSeparator()
                + "profile=" + profile + System.lineSeparator()
                + "marketDivisor=" + (scheduled ? GalaxySettings.get("marketDivisor") : "1") + System.lineSeparator()
                + "parallelThreads=" + GalaxySettings.get("parallelThreads") + System.lineSeparator()
                + "maxWorkers=" + GalaxySettings.get("maxWorkers") + System.lineSeparator()
                + "minParallelItems=" + GalaxySettings.get("minParallelItems") + System.lineSeparator()
                + "marketCommodityParallel=" + (all && GalaxySettings.getBoolean("marketCommodityParallel", false)) + System.lineSeparator()
                + "batchCommodityParallel=" + (all && GalaxySettings.getBoolean("batchCommodityParallel", false)) + System.lineSeparator()
                + "starSystemSchedule=" + (all && GalaxySettings.getBoolean("starSystemSchedule", false)) + System.lineSeparator()
                + "marketEventCache=" + (all && GalaxySettings.getBoolean("marketEventCache", false)) + System.lineSeparator()
                + "collisionGridBvh=" + (!"safe".equals(profile) && GalaxySettings.getBoolean("collisionGridBvh", true)) + System.lineSeparator()
                + "collisionImpulseClamp=" + (!"safe".equals(profile) && GalaxySettings.getBoolean("collisionImpulseClamp", true)) + System.lineSeparator()
                + "fastMathHypot=" + GalaxySettings.getBoolean("fastMathHypot", true) + System.lineSeparator()
                + "fastMathNormalizeAngle=" + GalaxySettings.getBoolean("fastMathNormalizeAngle", true) + System.lineSeparator()
                + "fastXmlReader=" + GalaxySettings.getBoolean("fastXmlReader", true) + System.lineSeparator()
                + "fastXmlWriter=" + GalaxySettings.getBoolean("fastXmlWriter", true) + System.lineSeparator()
                + "combatMembership=" + GalaxySettings.getBoolean("combatMembership", true) + System.lineSeparator()
                + yieldMarkerText(yieldMarkers)
                + "sourceSha256=" + sha256(source) + System.lineSeparator();
    }

    private static String yieldMarkerText(List<String> lines) {
        if (lines == null || lines.isEmpty()) return "";
        List<String> sorted = new ArrayList<String>(lines);
        java.util.Collections.sort(sorted);
        StringBuilder out = new StringBuilder();
        for (String line : sorted) {
            out.append(line).append(System.lineSeparator());
        }
        return out.toString();
    }

    private static boolean skipEntry(String name, Map<String, byte[]> helpers) {
        return helpers.containsKey(name) || MARKER.equals(name);
    }

    private static String className(String entryName) {
        return entryName.endsWith(".class") ? entryName.substring(0, entryName.length() - 6) : null;
    }

    private static byte[] transform(String name, byte[] data, String profile) {
        switch (name) {
            case "com/fs/starfarer/campaign/BaseLocation":
                byte[] indexedLocation = LocationIndexPatcher.patch(data);
                if (indexedLocation == null) {
                    return null;
                }
                return BaseLocationBridgePatcher.patch(indexedLocation);
            case "com/fs/starfarer/campaign/CampaignEngine":
                byte[] indexed = StarSystemIndexPatcher.patchCampaignEngine(data);
                if (indexed == null) {
                    return null;
                }
                return "all".equals(profile) ? StarSystemSchedulePatcher.patch(indexed) : indexed;
            case "com/fs/starfarer/campaign/StarSystem":
                return StarSystemIndexPatcher.patchStarSystem(data);
            case "com/fs/starfarer/campaign/econ/CommodityOnMarket":
                byte[] commodity = CommodityOnMarketPatcher.patch(data);
                if (commodity == null) {
                    return null;
                }
                return "all".equals(profile) ? CommodityDirtyPatcher.patch(commodity) : commodity;
            case "com/fs/starfarer/campaign/econ/Economy":
                return MarketSchedulePatcher.patch(data);
            case "com/fs/starfarer/campaign/econ/Market":
                return MarketCommodityPatcher.patch(data);
            case "com/fs/starfarer/combat/E/G":
                return CollisionGridPatcher.patch(data);
            case "com/fs/starfarer/combat/E/A/ooOO":
                return CollisionImpulseClampPatcher.patch(data);
            case "com/fs/starfarer/combat/CombatEngine":
                return CombatEngineMembershipTransformer.patch(data);
            case "com/fs/starfarer/prototype/Utils":
                return FastMathNormalizeAnglePatcher.patch(data);
            case "com/fs/starfarer/campaign/save/CampaignGameManager$5":
                byte[] saveDriver = data;
                if (GalaxySettings.getBoolean("fastXmlReader", true)) {
                    byte[] reader = FastXmlReaderPatcher.patch(saveDriver);
                    if (reader != null) saveDriver = reader;
                }
                if (GalaxySettings.getBoolean("fastXmlWriter", true)) {
                    byte[] writer = FastXmlWriterPatcher.patch(saveDriver);
                    if (writer != null) saveDriver = writer;
                }
                return saveDriver;
            default:
                return data;
        }
    }

    private static Map<String, String> targets() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        result.put("com/fs/starfarer/campaign/BaseLocation", "index");
        result.put("com/fs/starfarer/campaign/CampaignEngine", "index");
        result.put("com/fs/starfarer/campaign/StarSystem", "index");
        result.put("com/fs/starfarer/campaign/econ/CommodityOnMarket", "fastpath");
        result.put("com/fs/starfarer/campaign/econ/Economy", "schedule");
        result.put("com/fs/starfarer/campaign/econ/Market", "parallel");
        result.put("com/fs/starfarer/combat/E/G", "collision-bvh");
        result.put("com/fs/starfarer/combat/E/A/ooOO", "collision-impulse-clamp");
        result.put("com/fs/starfarer/combat/CombatEngine", "combat-membership");
        result.put("com/fs/starfarer/prototype/Utils", "fastmath-normalize-angle");
        result.put("com/fs/starfarer/campaign/save/CampaignGameManager$5", "fastxml-reader");
        return result;
    }

    private static boolean activeTarget(String name, String profile) {
        if ("com/fs/starfarer/campaign/econ/Economy".equals(name)) {
            return "aggressive".equals(profile) || "all".equals(profile);
        }
        if ("com/fs/starfarer/campaign/econ/Market".equals(name)) {
            return "all".equals(profile);
        }
        if ("com/fs/starfarer/combat/E/G".equals(name)) {
            return !"safe".equals(profile) && GalaxySettings.getBoolean("collisionGridBvh", true);
        }
        if ("com/fs/starfarer/combat/E/A/ooOO".equals(name)) {
            return !"safe".equals(profile) && GalaxySettings.getBoolean("collisionImpulseClamp", true);
        }
        if ("com/fs/starfarer/combat/CombatEngine".equals(name)) {
            return !"safe".equals(profile) && GalaxySettings.getBoolean("combatMembership", true);
        }
        if ("com/fs/starfarer/prototype/Utils".equals(name)) {
            return GalaxySettings.getBoolean("fastMathNormalizeAngle", true);
        }
        if ("com/fs/starfarer/campaign/save/CampaignGameManager$5".equals(name)) {
            return GalaxySettings.getBoolean("fastXmlReader", true) || GalaxySettings.getBoolean("fastXmlWriter", true);
        }
        return true;
    }

    private static boolean required(String name, String profile) {
        if ("com/fs/starfarer/campaign/econ/CommodityOnMarket".equals(name)) {
            return false;
        }
        if ("com/fs/starfarer/campaign/econ/Economy".equals(name)) {
            return "aggressive".equals(profile) || "all".equals(profile);
        }
        if ("com/fs/starfarer/campaign/econ/Market".equals(name)) {
            return "all".equals(profile);
        }
        if ("com/fs/starfarer/combat/E/G".equals(name)) {
            return false;
        }
        if ("com/fs/starfarer/combat/E/A/ooOO".equals(name)) {
            return false;
        }
        if ("com/fs/starfarer/combat/CombatEngine".equals(name)) {
            return false;
        }
        if ("com/fs/starfarer/prototype/Utils".equals(name)) {
            return false;
        }
        if ("com/fs/starfarer/campaign/save/CampaignGameManager$5".equals(name)) {
            return false;
        }
        return true;
    }

    private static void checkProfile(String profile) throws IOException {
        if (!"safe".equals(profile) && !"aggressive".equals(profile) && !"all".equals(profile)) {
            throw new IOException("unsupported profile: " + profile + " (safe|aggressive|all)");
        }
    }

    private static Map<String, byte[]> loadRuntimeHelpers() throws Exception {
        Map<String, byte[]> result = new TreeMap<String, byte[]>();
        URL location = GalaxyJarConverter.class.getProtectionDomain().getCodeSource().getLocation();
        Path source = Paths.get(location.toURI());
        if (Files.isDirectory(source)) {
            loadHelperDirectory(source, result);
        } else {
            loadHelperJar(source, result);
        }
        return result;
    }

    private static void loadHelperDirectory(Path root, Map<String, byte[]> result) throws IOException {
        Path base = root.resolve("perf/galaxy");
        if (!Files.exists(base)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(base)) {
            paths.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".class"))
                    .forEach(p -> {
                        String name = root.relativize(p).toString().replace('\\', '/');
                        if (includeHelper(name)) {
                            try {
                                result.put(name, Files.readAllBytes(p));
                            } catch (IOException failure) {
                                throw new IllegalStateException(failure);
                            }
                        }
                    });
        }
    }

    private static void loadHelperJar(Path source, Map<String, byte[]> result) throws IOException {
        try (JarFile file = new JarFile(source.toFile())) {
            Enumeration<JarEntry> entries = file.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (!entry.isDirectory() && includeHelper(entry.getName())) {
                    try (InputStream stream = file.getInputStream(entry)) {
                        result.put(entry.getName(), readAll(stream));
                    }
                }
            }
        }
    }

    private static boolean includeHelper(String name) {
        return name.startsWith("perf/galaxy/") && name.endsWith(".class")
                && !name.startsWith("perf/galaxy/agent/")
                && !name.startsWith("perf/galaxy/probe/")
                && !name.startsWith("perf/galaxy/convert/");
    }

    private static int restore(Path jar, boolean force) throws Exception {
        Path backup = backupPath(jar);
        Path state = statePath(jar);
        if (!Files.isRegularFile(backup)) {
            throw new IOException("backup not found: " + backup);
        }
        String originalSha = stateValue(state, "originalSha256");
        String patchedSha = stateValue(state, "patchedSha256");
        if (patchedSha == null) {
            patchedSha = stateValue(state, "jarSha256");
        }
        if (originalSha != null && !originalSha.equals(sha256(backup))) {
            throw new IOException("backup hash mismatch; backup retained for inspection");
        }
        if (patchedSha != null && !patchedSha.equals(sha256(jar)) && !force) {
            throw new IOException("current jar hash differs from converted state; use --force to restore backup anyway");
        }
        Path temp = Files.createTempFile(jar.getParent(), jar.getFileName().toString(), ".restore");
        try {
            Files.copy(backup, temp, StandardCopyOption.REPLACE_EXISTING);
            if (originalSha != null && !originalSha.equals(sha256(temp))) {
                throw new IOException("restore temp hash mismatch");
            }
            replace(temp, jar);
            Files.deleteIfExists(backup);
            Files.deleteIfExists(state);
        } finally {
            Files.deleteIfExists(temp);
        }
        System.out.println("RESTORED " + jar);
        System.out.println("SHA256 out=" + sha256(jar));
        return 0;
    }

    private static void createBackup(Path jar, Path backup, String originalSha) throws Exception {
        Path temp = Files.createTempFile(jar.getParent(), jar.getFileName().toString(), ".backup");
        try {
            Files.copy(jar, temp, StandardCopyOption.REPLACE_EXISTING);
            if (!originalSha.equals(sha256(temp))) {
                throw new IOException("backup verification failed");
            }
            replace(temp, backup);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void writeState(Path state, Path backup, String originalSha, String patchedSha,
            String profile) throws Exception {
        Properties properties = new Properties();
        properties.setProperty("format", "1");
        properties.setProperty("converterVersion", CONVERTER_VERSION);
        properties.setProperty("profile", profile);
        properties.setProperty("originalSha256", originalSha);
        properties.setProperty("patchedSha256", patchedSha);
        properties.setProperty("backupFile", backup.getFileName().toString());
        properties.setProperty("createdAtMillis", Long.toString(System.currentTimeMillis()));
        Path temp = Files.createTempFile(state.getParent(), state.getFileName().toString(), ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temp)) {
                properties.store(output, "Galaxy Kernel converter state");
            }
            replace(temp, state);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Properties readState(Path state) throws IOException {
        if (!Files.isRegularFile(state)) {
            return null;
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(state)) {
            properties.load(input);
        }
        return properties;
    }

    private static String stateValue(Path state, String key) throws IOException {
        if (!Files.isRegularFile(state)) {
            return null;
        }
        String text = new String(Files.readAllBytes(state), StandardCharsets.UTF_8);
        Properties properties = new Properties();
        try {
            properties.load(new StringReader(text));
        } catch (Exception ignored) {
        }
        String value = properties.getProperty(key);
        if (value != null) {
            return value;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\"" + java.util.regex.Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"")
                .matcher(text);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1).replace("\\/", "/");
    }

    private static boolean hasEntry(Path jar, String name) throws IOException {
        try (JarFile input = new JarFile(jar.toFile())) {
            return input.getJarEntry(name) != null;
        }
    }

    private static void replace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void writeEntry(JarOutputStream output, String name, byte[] data) throws IOException {
        JarEntry entry = new JarEntry(name);
        entry.setTime(FIXED_ENTRY_TIME);
        output.putNextEntry(entry);
        output.write(data);
        output.closeEntry();
    }

    private static byte[] readAll(InputStream stream) throws IOException {
        try (InputStream input = stream) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) >= 0) {
                buffer.write(chunk, 0, count);
            }
            return buffer.toByteArray();
        }
    }

    private static Path backupPath(Path jar) {
        return jar.resolveSibling(jar.getFileName().toString() + BACKUP_SUFFIX);
    }

    private static Path statePath(Path jar) {
        return jar.resolveSibling(jar.getFileName().toString() + STATE_SUFFIX);
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(path)) {
            byte[] chunk = new byte[8192];
            int count;
            while ((count = input.read(chunk)) >= 0) {
                digest.update(chunk, 0, count);
            }
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) {
            hex.append(String.format("%02X", b));
        }
        return hex.toString();
    }

    private static void usage() {
        System.out.println("Usage: GalaxyJarConverter <check|patch|restore> [--game-root <dir>] [--jar <path>] [--profile safe|aggressive|all] [--force]");
    }
}
