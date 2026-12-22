/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.AgentMain;
import io.combatturbo.agent.Config;
import io.combatturbo.agent.TurboRuntime;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.security.CodeSource;
import java.time.Instant;
import java.util.AbstractCollection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.logging.Level;
import java.util.regex.Pattern;

public final class CombatTurboPremain {
    static final String LOADED_PROPERTY = "io.combatturbo.agent.loaded";
    private static final String CONFLICT_PROPERTY = "io.combatturbo.conflictDisabled";
    private static final String CODE_PROPERTY = "io.combatturbo.conflictCode";
    private static final String DETAIL_PROPERTY = "io.combatturbo.conflictDetail";
    private static final AtomicBoolean LOADED = new AtomicBoolean();
    private static volatile boolean conflictDisabled;
    private static final String[] STARCORE_TOKENS;
    private static final String[] SSOPTIMIZER_TOKENS;
    private static final Map<String, String[]> KNOWN_CLUES;

    private CombatTurboPremain() {
    }

    public static void premain(String string, Instrumentation instrumentation) {
        try {
            if (!CombatTurboPremain.guardPremain(string, instrumentation)) {
                return;
            }
        }
        catch (Throwable throwable) {
            CombatTurboPremain.reportGuardFailure(string, throwable);
            return;
        }
        AgentMain.runPremain(string, instrumentation);
    }

    static boolean guardPremain(String string, Instrumentation instrumentation) {
        if (conflictDisabled || Boolean.getBoolean(CONFLICT_PROPERTY)) {
            String string2 = System.getProperty(CODE_PROPERTY, "conflict");
            String string3 = System.getProperty(DETAIL_PROPERTY, "Combat Turbo disabled after an earlier startup conflict");
            CombatTurboPremain.writeError(string, string2, string3);
            System.setProperty("io.combatturbo.inactiveReason", string2 + ": " + string3);
            return false;
        }
        if (Boolean.getBoolean(LOADED_PROPERTY) || !LOADED.compareAndSet(false, true)) {
            CombatTurboPremain.latchConflict(string, "duplicate", "Combat Turbo agent is already loaded in this JVM");
            return false;
        }
        System.setProperty(LOADED_PROPERTY, "true");
        String[] stringArray = CombatTurboPremain.detectConflict();
        if (stringArray != null) {
            CombatTurboPremain.latchConflict(string, stringArray[0], stringArray[1]);
            return false;
        }
        return true;
    }

    private static void latchConflict(String string, String string2, String string3) {
        conflictDisabled = true;
        System.setProperty(CONFLICT_PROPERTY, "true");
        System.setProperty(CODE_PROPERTY, string2);
        System.setProperty(DETAIL_PROPERTY, string3);
        System.setProperty("io.combatturbo.inactiveReason", string2 + ": " + string3);
        CombatTurboPremain.writeError(string, string2, string3);
    }

    static void resetForTests() {
        LOADED.set(false);
        conflictDisabled = false;
        System.clearProperty(LOADED_PROPERTY);
        System.clearProperty(CONFLICT_PROPERTY);
        System.clearProperty(CODE_PROPERTY);
        System.clearProperty(DETAIL_PROPERTY);
        System.clearProperty("io.combatturbo.inactiveReason");
    }

    static boolean ownBundle() {
        ClassLoader classLoader = CombatTurboPremain.class.getClassLoader();
        return classLoader != null && classLoader.getResource("perf/galaxy/agent/GalaxyCombinedAgent.class") != null;
    }

    static void reportGuardFailure(String string, Throwable throwable) {
        String string2 = "premain guard failed before installation: " + String.valueOf(throwable);
        System.setProperty("io.combatturbo.inactiveReason", "AGENT_GUARD_FAILURE: " + string2);
        CombatTurboPremain.writeError(string, "AGENT_GUARD_FAILURE", string2);
    }

    private static void writeError(String string, String string2, String string3) {
        String string4 = String.valueOf(Instant.now()) + " [combat-turbo] ERROR code=" + string2 + " " + string3;
        System.err.println(string4);
        try {
            Path path = CombatTurboPremain.resolveLogPath(string);
            if (path != null) {
                Path path2 = path.getParent();
                if (path2 != null) {
                    Files.createDirectories(path2, new FileAttribute[0]);
                }
                Files.writeString(path, (CharSequence)(string4 + System.lineSeparator()), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static String[] detectConflict() {
        AgentHit agentHit;
        List<String> list;
        try {
            list = ManagementFactory.getRuntimeMXBean().getInputArguments();
        }
        catch (Throwable throwable) {
            list = List.of();
        }
        String string = System.getProperty("sun.java.command", "");
        String string2 = System.getProperty("java.class.path", "");
        String string3 = CombatTurboPremain.codeSourcePath(CombatTurboPremain.class);
        if (string3 == null) {
            string3 = CombatTurboPremain.codeSourcePath(AgentMain.class);
        }
        if (!CombatTurboPremain.ownBundle()) {
            if ((agentHit = CombatTurboPremain.findAgentHit(list, STARCORE_TOKENS, false, string3)) == null) {
                agentHit = CombatTurboPremain.findCommandHit(string, STARCORE_TOKENS);
            }
            if (agentHit != null) {
                return new String[]{"CONFLICT_STARCORE_DETECTED", "token '" + agentHit.token() + "' detected via " + agentHit.source()};
            }
        }
        agentHit = CombatTurboPremain.findAgentHit(list, SSOPTIMIZER_TOKENS, true, string3);
        if (agentHit == null) {
            agentHit = CombatTurboPremain.findCommandHit(string, SSOPTIMIZER_TOKENS);
        }
        if (agentHit != null) {
            return new String[]{"CONFLICT_SSOPTIMIZER_DETECTED", "token '" + agentHit.token() + "' detected via " + agentHit.source()};
        }
        String[] stringArray;
        if (!CombatTurboPremain.ownBundle()) {
            stringArray = CombatTurboPremain.findPropertyToken(STARCORE_TOKENS);
            if (stringArray != null) {
                return new String[]{"CONFLICT_STARCORE_DETECTED", "token '" + stringArray[0] + "' detected via system property " + stringArray[1]};
            }
        }
        stringArray = CombatTurboPremain.findPropertyToken(SSOPTIMIZER_TOKENS);
        if (stringArray != null) {
            return new String[]{"CONFLICT_SSOPTIMIZER_DETECTED", "token '" + stringArray[0] + "' detected via system property " + stringArray[1]};
        }
        String string4 = CombatTurboPremain.codeSourcePath(AgentMain.class);
        if (string3 != null && string4 != null && !string3.equalsIgnoreCase(string4)) {
            return new String[]{"CONFLICT_AGENTMAIN_SHADOWED", "AgentMain CodeSource " + string4 + " differs from Combat Turbo CodeSource " + string3};
        }
        String string5 = CombatTurboPremain.externalCtSource(list, string, string2, string3);
        if (string5 != null) {
            return new String[]{"CONFLICT_EXTERNAL_CT_SOURCE", "external Combat Turbo class source " + string5};
        }
        return null;
    }

    private static String lower(String string) {
        return string == null ? "" : string.toLowerCase(Locale.ROOT);
    }

    private static String agentTarget(String string) {
        int n;
        int n2;
        if (string == null || !string.startsWith("-javaagent:")) {
            return "";
        }
        String string2 = string.substring("-javaagent:".length()).trim();
        if (string2.length() >= 2 && (string2.charAt(0) == '\"' || string2.charAt(0) == '\'') && (n2 = string2.indexOf(n = (int)string2.charAt(0), 1)) > 0) {
            return string2.substring(1, n2).trim();
        }
        n = string2.indexOf(61);
        if (n >= 0) {
            string2 = string2.substring(0, n).trim();
        }
        if (string2.length() >= 2 && (string2.charAt(0) == '\"' && string2.charAt(string2.length() - 1) == '\"' || string2.charAt(0) == '\'' && string2.charAt(string2.length() - 1) == '\'')) {
            string2 = string2.substring(1, string2.length() - 1).trim();
        }
        return string2;
    }

    private static String baseName(String string) {
        String string2 = string == null ? "" : string.trim();
        int n = Math.max(string2.lastIndexOf(47), string2.lastIndexOf(92));
        if (n >= 0 && n + 1 < string2.length()) {
            return string2.substring(n + 1);
        }
        return string2;
    }

    private static String normalizedPath(String string) {
        try {
            return Path.of(string, new String[0]).toAbsolutePath().normalize().toString();
        }
        catch (RuntimeException runtimeException) {
            return string;
        }
    }

    private static boolean isOwnJar(String string, String string2) {
        if (string2 == null || string == null) {
            return false;
        }
        try {
            Path path = Path.of(string, new String[0]);
            String string3 = path.toAbsolutePath().normalize().toString();
            if (string3.equalsIgnoreCase(string2)) {
                return true;
            }
            try {
                if (path.toRealPath(new LinkOption[0]).toString().equalsIgnoreCase(string2)) {
                    return true;
                }
            }
            catch (Exception exception) {
                // empty catch block
            }
            return false;
        }
        catch (RuntimeException runtimeException) {
            return CombatTurboPremain.normalizedPath(string).equalsIgnoreCase(string2);
        }
    }

    private static List<String> pathSegments(String string) {
        ArrayList<String> arrayList = new ArrayList<String>();
        if (string == null) {
            return arrayList;
        }
        for (String string2 : string.split("[\\\\/]+")) {
            if (string2.isEmpty()) continue;
            arrayList.add(string2);
        }
        return arrayList;
    }

    private static String[] manifestStrings(Manifest manifest) {
        Object object;
        if (manifest == null) {
            return new String[0];
        }
        ArrayList<String> arrayList = new ArrayList<String>();
        Attributes attributes = manifest.getMainAttributes();
        if (attributes != null) {
            for (Map.Entry<Object, Object> entry : attributes.entrySet()) {
                object = entry.getKey();
                if (object != null) {
                    arrayList.add(CombatTurboPremain.lower(object.toString()));
                }
                if (entry.getValue() == null) continue;
                arrayList.add(CombatTurboPremain.lower(entry.getValue().toString()));
            }
        }
        for (Map.Entry<String, Attributes> entry : manifest.getEntries().entrySet()) {
            if (entry.getKey() != null) {
                arrayList.add(CombatTurboPremain.lower(entry.getKey()));
            }
            Attributes attributes2 = entry.getValue();
            if (attributes2 == null) continue;
            for (Map.Entry<Object, Object> entry2 : attributes2.entrySet()) {
                Object object2 = entry2.getKey();
                if (object2 != null) {
                    arrayList.add(CombatTurboPremain.lower(object2.toString()));
                }
                if (entry2.getValue() == null) continue;
                arrayList.add(CombatTurboPremain.lower(entry2.getValue().toString()));
            }
        }
        return arrayList.toArray(new String[0]);
    }

    /*
     * Enabled aggressive exception aggregation
     */
    private static AgentHit inspectJar(String string, String[] stringArray) {
        Path path;
        try {
            path = Path.of(string, new String[0]);
        }
        catch (RuntimeException runtimeException) {
            return null;
        }
        if (!Files.isRegularFile(path, new LinkOption[0])) {
            return null;
        }
        try (JarFile jarFile = new JarFile(path.toFile());){
            Manifest manifest = jarFile.getManifest();
            String[] stringArray2 = CombatTurboPremain.manifestStrings(manifest);
            for (String string2 : stringArray) {
                for (String string3 : stringArray2) {
                    if (!string3.contains(string2)) continue;
                    AgentHit agentHit = new AgentHit(string2, "agent jar manifest");
                    return agentHit;
                }
            }
            Enumeration<JarEntry> enumeration = jarFile.entries();
            while (enumeration.hasMoreElements()) {
                String string4 = CombatTurboPremain.lower(((JarEntry)enumeration.nextElement()).getName());
                for (String string5 : stringArray) {
                    if (!string4.contains(string5)) continue;
                    AgentHit agentHit = new AgentHit(string5, "agent jar entry");
                    return agentHit;
                }
            }
            AgentHit agentHit = null;
            return agentHit;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static AgentHit findAgentHit(List<String> list, String[] stringArray, boolean bl, String string) {
        for (String string2 : list) {
            String string3;
            if (string2 == null || !string2.startsWith("-javaagent:") || (string3 = CombatTurboPremain.agentTarget(string2)).isEmpty() || CombatTurboPremain.isOwnJar(string3, string)) continue;
            String string4 = CombatTurboPremain.lower(CombatTurboPremain.baseName(string3));
            for (int i = 0; i < stringArray.length; ++i) {
                String string5 = stringArray[i];
                if (!string4.contains(string5)) continue;
                return new AgentHit(string5, "agent jar name");
            }
            if (bl) {
                for (String string6 : CombatTurboPremain.pathSegments(string3)) {
                    for (String string7 : stringArray) {
                        if (!string6.equalsIgnoreCase(string7)) continue;
                        return new AgentHit(string7, "agent jar name");
                    }
                }
            }
            AgentHit agentHit = CombatTurboPremain.inspectJar(string3, stringArray);
            if (agentHit == null) continue;
            return agentHit;
        }
        return null;
    }

    private static List<String> commandTokens(String string) {
        ArrayList<String> arrayList = new ArrayList<String>();
        if (string == null || string.isEmpty()) {
            return arrayList;
        }
        StringBuilder stringBuilder = new StringBuilder();
        char c = '\u0000';
        for (int i = 0; i < string.length(); ++i) {
            char c2 = string.charAt(i);
            if (c != '\u0000') {
                if (c2 == c) {
                    c = '\u0000';
                    continue;
                }
                stringBuilder.append(c2);
                continue;
            }
            if (c2 == '\"' || c2 == '\'') {
                c = c2;
                continue;
            }
            if (Character.isWhitespace(c2)) {
                if (stringBuilder.length() <= 0) continue;
                arrayList.add(stringBuilder.toString());
                stringBuilder.setLength(0);
                continue;
            }
            stringBuilder.append(c2);
        }
        if (stringBuilder.length() > 0) {
            arrayList.add(stringBuilder.toString());
        }
        return arrayList;
    }

    private static String commandIdentityName(String string) {
        List<String> list = CombatTurboPremain.commandTokens(string);
        if (list.isEmpty()) {
            return "";
        }
        String string2 = list.get(0);
        if ("-jar".equalsIgnoreCase(string2) && list.size() > 1) {
            return CombatTurboPremain.baseName(list.get(1));
        }
        String string3 = CombatTurboPremain.baseName(string2);
        return CombatTurboPremain.lower(string3).endsWith(".jar") ? string3 : string2;
    }

    private static AgentHit findCommandHit(String string, String[] stringArray) {
        String string2 = CombatTurboPremain.lower(CombatTurboPremain.commandIdentityName(string));
        if (string2.isEmpty()) {
            return null;
        }
        for (String string3 : stringArray) {
            if (!string2.contains(string3)) continue;
            return new AgentHit(string3, "sun.java.command");
        }
        return null;
    }

    private static boolean pathLikeProperty(String string, String string2) {
        String string3 = CombatTurboPremain.lower(string);
        if (string3.equals("java.class.path") || string3.equals("java.library.path") || string3.equals("java.io.tmpdir") || string3.equals("java.home") || string3.equals("user.dir") || string3.equals("user.home") || string3.equals("sun.boot.library.path") || string3.equals("sun.java.command") || string3.equals("jdk.module.path") || string3.equals("jdk.module.upgrade.path")) {
            return true;
        }
        if (string2.indexOf(47) >= 0 || string2.indexOf(92) >= 0) {
            return true;
        }
        return string2.length() >= 2 && string2.charAt(1) == ':';
    }

    static String[] findPropertyToken(String[] stringArray) {
        Properties properties = System.getProperties();
        for (String string : properties.stringPropertyNames()) {
            String string2;
            String string3 = CombatTurboPremain.lower(string);
            if (string3.startsWith("io.combatturbo.") || string3.startsWith("combatturbo.") || CombatTurboPremain.pathLikeProperty(string, string2 = CombatTurboPremain.lower(properties.getProperty(string, "")))) continue;
            if (string3.startsWith("starsector.galaxy.") || string3.startsWith("starsector.starcore.")) continue;
            for (String string4 : stringArray) {
                if (!string3.contains(string4) && !string2.contains(string4)) continue;
                return new String[]{string4, string};
            }
        }
        return null;
    }

    private static String externalCtSource(List<String> list, String string, String string2, String string3) {
        String string4;
        String[] stringArray;
        for (String string5 : stringArray = string2.split(Pattern.quote(File.pathSeparator))) {
            string4 = CombatTurboPremain.foreignJar(string5, string3);
            if (string4 == null) continue;
            return string4 + " (from java.class.path)";
        }
        for (String string5 : string.split("[\\s\\\"']+")) {
            string4 = CombatTurboPremain.foreignJar(string5, string3);
            if (string4 == null) continue;
            return string4 + " (from sun.java.command)";
        }
        return null;
    }

    private static String foreignJar(String string, String string2) {
        String string3;
        if (string == null) {
            return null;
        }
        String string4 = string.trim();
        if (string4.length() >= 2 && string4.startsWith("\"") && string4.endsWith("\"")) {
            string4 = string4.substring(1, string4.length() - 1);
        }
        if (!CombatTurboPremain.lower(string4).endsWith(".jar")) {
            return null;
        }
        try {
            string3 = CombatTurboPremain.lower(Path.of(string4, new String[0]).getFileName().toString());
        }
        catch (RuntimeException runtimeException) {
            return null;
        }
        if (!(string3.contains("combat-turbo-agent") || string3.contains("combatturbo-agent") || string3.contains("combat_turbo-agent"))) {
            return null;
        }
        if (CombatTurboPremain.isOwnJar(string4, string2)) {
            return null;
        }
        try {
            String string5 = Path.of(string4, new String[0]).toAbsolutePath().normalize().toString();
            return string5;
        }
        catch (RuntimeException runtimeException) {
            return null;
        }
    }

    private static String codeSourcePath(Class<?> clazz) {
        try {
            CodeSource codeSource = clazz.getProtectionDomain().getCodeSource();
            if (codeSource == null) {
                return null;
            }
            URL uRL = codeSource.getLocation();
            if (uRL == null) {
                return null;
            }
            URI uRI = uRL.toURI();
            if (uRI == null) {
                return null;
            }
            if ("file".equalsIgnoreCase(uRI.getScheme())) {
                return Path.of(uRI).toAbsolutePath().normalize().toString();
            }
            String string = uRI.toString();
            if (string.startsWith("jar:file:")) {
                int n = string.indexOf("!/");
                string = n > 0 ? string.substring(4, n) : string.substring(4);
                try {
                    return Path.of(URI.create(string)).toAbsolutePath().normalize().toString();
                }
                catch (RuntimeException runtimeException) {
                    // empty catch block
                }
            }
            return null;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static Path agentRoot(Class<?> clazz) {
        try {
            String string = CombatTurboPremain.codeSourcePath(clazz);
            if (string == null) {
                return null;
            }
            Path path = Path.of(string, new String[0]).getParent();
            if (path == null) {
                return null;
            }
            return path.getParent();
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static Path resolveLogPath(String string) {
        try {
            Object object;
            Path path = CombatTurboPremain.agentRoot(CombatTurboPremain.class);
            if (path == null) {
                path = CombatTurboPremain.agentRoot(AgentMain.class);
            }
            boolean bl = string != null && !string.isBlank();
            Properties properties = new Properties();
            if (bl) {
                CombatTurboPremain.loadProperties(properties, Path.of(string, new String[0]).toAbsolutePath());
            } else if (path != null) {
                CombatTurboPremain.loadProperties(properties, path.resolve("config/combat_turbo.properties"));
                try {
                    object = Config.resolveUserOverridePath(path);
                    if (object != null) {
                        CombatTurboPremain.loadProperties(properties, (Path)object);
                    }
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
            }
            object = System.getProperty("combatturbo.log.path");
            if (object == null) {
                object = properties.getProperty("log.path");
            }
            if (object == null) {
                object = "logs/combat-turbo.log";
            }
            if (((String)(object = ((String)object).trim())).isEmpty()) {
                return null;
            }
            Path path2 = Path.of((String)object, new String[0]);
            if (path2.isAbsolute()) {
                return path2.normalize();
            }
            Path path3 = path != null ? path : Path.of("", new String[0]).toAbsolutePath();
            return path3.resolve(path2).normalize();
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private static void loadProperties(Properties properties, Path path) {
        if (path == null || !Files.isRegularFile(path, new LinkOption[0])) {
            return;
        }
        try (InputStream inputStream = Files.newInputStream(path, new OpenOption[0]);){
            properties.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static Map<String, String[]> createKnownClues() {
        LinkedHashMap<String, String[]> linkedHashMap = new LinkedHashMap<String, String[]>();
        linkedHashMap.put("galaxy-kernel", new String[]{"galaxy-kernel", "galaxy_kernel"});
        linkedHashMap.put("starcore", new String[]{"starcore", "star-core", "star_core"});
        linkedHashMap.put("ssoptimizer", new String[]{"ssoptimizer", "ss-optimizer", "ss_optimizer"});
        linkedHashMap.put("mixinlib", new String[]{"mixinlib", "mixin-lib"});
        linkedHashMap.put("patchlib", new String[]{"patchlib", "patch-lib"});
        linkedHashMap.put("starfg", new String[]{"starfg"});
        linkedHashMap.put("fast-rendering", new String[]{"fast-rendering", "fast_rendering"});
        linkedHashMap.put("hypernova", new String[]{"hypernova"});
        linkedHashMap.put("vram-optimizer", new String[]{"vram-optimizer", "vram_optimizer"});
        linkedHashMap.put("clean-sector", new String[]{"clean-sector", "clean_sector"});
        linkedHashMap.put("speedup", new String[]{"speedup"});
        linkedHashMap.put("fr.jar", new String[]{"fr.jar"});
        return Collections.unmodifiableMap(linkedHashMap);
    }

    private static void addCluesFromIdentity(String string, LinkedHashSet<String> linkedHashSet) {
        if (string == null || string.isEmpty()) {
            return;
        }
        String string2 = CombatTurboPremain.lower(string);
        block0: for (Map.Entry<String, String[]> entry : KNOWN_CLUES.entrySet()) {
            for (String string3 : entry.getValue()) {
                if (!string2.contains(string3)) continue;
                linkedHashSet.add(entry.getKey());
                continue block0;
            }
        }
    }

    static void logStartupSummary(Path path2) {
        try {
            String string2 = "unknown";
            try {
                Package packageInfo = AgentMain.class.getPackage();
                String version = packageInfo == null ? null : packageInfo.getImplementationVersion();
                if (version != null && !version.isBlank()) {
                    string2 = version;
                }
            }
            catch (Throwable throwable) {
                // empty catch block
            }
            List<String> list;
            try {
                list = ManagementFactory.getRuntimeMXBean().getInputArguments();
            }
            catch (Throwable throwable) {
                list = List.of();
            }
            String command = System.getProperty("sun.java.command", "");
            String string4 = CombatTurboPremain.codeSourcePath(CombatTurboPremain.class);
            if (string4 == null) {
                string4 = CombatTurboPremain.codeSourcePath(AgentMain.class);
            }
            ArrayList<String> coLoadedAgents = new ArrayList<String>();
            LinkedHashSet<String> clues = new LinkedHashSet<String>();
            for (String argument : list) {
                if (argument == null || !argument.startsWith("-javaagent:")) continue;
                String target = CombatTurboPremain.agentTarget(argument);
                if (target.isEmpty() || CombatTurboPremain.isOwnJar(target, string4)) continue;
                try {
                    String name = CombatTurboPremain.baseName(target);
                    if (name.isEmpty()) continue;
                    coLoadedAgents.add(name);
                    CombatTurboPremain.addCluesFromIdentity(name, clues);
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
            }
            CombatTurboPremain.addCluesFromIdentity(CombatTurboPremain.commandIdentityName(command), clues);
            String mods = "not-located";
            Path modsPath = null;
            if (path2 != null) {
                Path fileName = path2.getFileName();
                Path parent = path2.getParent();
                if (fileName != null && "mods".equalsIgnoreCase(fileName.toString())) {
                    modsPath = path2;
                } else if (parent != null && parent.getFileName() != null && "mods".equalsIgnoreCase(parent.getFileName().toString())) {
                    modsPath = parent;
                }
            }
            if (modsPath == null) {
                Path candidate = Path.of("", new String[0]).toAbsolutePath().resolve("mods");
                if (Files.isDirectory(candidate, new LinkOption[0])) {
                    modsPath = candidate;
                }
            }
            if (modsPath != null) {
                try (java.util.stream.Stream<Path> stream = Files.list(modsPath)) {
                    TreeSet<String> directories = new TreeSet<String>();
                    Path normalizedLogPath = path2 == null ? null : path2.toAbsolutePath().normalize();
                    stream.filter(path -> Files.isDirectory(path, new LinkOption[0])).forEach(path -> CombatTurboPremain.addModDirectory(normalizedLogPath, directories, path));
                    mods = directories.toString();
                }
                catch (Throwable throwable) {
                    mods = "not-located";
                }
            }
            String summary = "Startup summary: Combat Turbo " + string2 + " java=" + Runtime.version().feature() + " vendor=" + System.getProperty("java.vendor", "unknown") + " | co-loaded agents=" + coLoadedAgents + " mods=" + mods + " clues=" + clues;
            TurboRuntime.log(Level.INFO, summary);
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static void addModDirectory(Path normalizedLogPath, TreeSet<String> directories, Path directory) {
        Path normalized = directory.toAbsolutePath().normalize();
        if (normalizedLogPath != null && normalized.equals(normalizedLogPath)) {
            return;
        }
        Path fileName = directory.getFileName();
        if (fileName != null) {
            directories.add(fileName.toString());
        }
    }


    static {
        STARCORE_TOKENS = new String[]{"galaxy-kernel", "galaxy_kernel", "starcore", "star-core", "star_core"};
        SSOPTIMIZER_TOKENS = new String[]{"ssoptimizer", "ss-optimizer", "ss_optimizer"};
        KNOWN_CLUES = CombatTurboPremain.createKnownClues();
    }

    private record AgentHit(String token, String source) {
    }
}
