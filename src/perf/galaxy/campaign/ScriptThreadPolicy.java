package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.CodeSource;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps scripts that need OpenGL/UI/main-thread affinity out of the script worker batch.
 * Explicit marker: MainThreadScript. Automatic: direct class-file references to GL, renderer,
 * graphics, engine/API UI or input types (qolp_clock, BoxUtil campaign loop, Refit UI Plus
 * CampaignRefitObserver/CampaignProductionObserver, Hypernova display-thread prefetch, etc.);
 * script-list mutations (addScript/removeScript/transient variants) on the script class, its
 * superclass chain or interfaces; and direct referenced helper classes in the same code source
 * (a script can call a same-jar helper that uses UI). Per-class verdicts are cached, and a script
 * that still fails on a worker is quarantined by AggressiveScriptBatch so only that script falls
 * back to the vanilla main-thread loop for the rest of the run.
 */
public final class ScriptThreadPolicy {
    private static final String[] MAIN_THREAD_REFS = {
        "org/lwjgl/opengl/", "org/lwjgl/opengles/", "org/lwjgl/util/glu/",
        "org/lwjgl/input/", "org/lwjgl/Sys", "com/genir/renderer/",
        "org/boxutil/", "org/lazywizard/lazylib/ui/",
        "com/fs/starfarer/api/graphics/", "com/fs/starfarer/campaign/ui/",
        "com/fs/starfarer/ui/", "javax/swing/",
        "com/fs/starfarer/api/ui/", "com/fs/starfarer/api/input/",
        "com/fs/starfarer/api/campaign/CampaignUIAPI",
        "com/fs/starfarer/api/campaign/CoreUITab",
        "com/fs/starfarer/api/campaign/InteractionDialogAPI",
        "com/fs/starfarer/api/campaign/OptionPanelAPI",
        "com/fs/starfarer/api/campaign/listeners/CoreUITab",
        "com/fs/starfarer/api/combat/CombatUIAPI",
        "java/awt/Graphics", "java/awt/Robot", "java/awt/KeyboardFocusManager",
        "java/awt/KeyEventDispatcher", "java/awt/Window", "java/awt/Frame", "java/awt/Canvas"
    };
    private static final String[] SCRIPT_LIST_MUTATION_REFS = {
        "addScript", "removeScript", "addTransientScript", "removeTransientScript"
    };
    private static final byte[][] NEEDLES = buildNeedles(MAIN_THREAD_REFS);
    private static final byte[][] MUTATION_NEEDLES = buildNeedles(SCRIPT_LIST_MUTATION_REFS);
    private static final Set<Class<?>> QUARANTINED = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<Class<?>, Boolean> CACHE = new ConcurrentHashMap<Class<?>, Boolean>();
    private static final ConcurrentHashMap<Class<?>, Boolean> MAIN_CACHE = new ConcurrentHashMap<Class<?>, Boolean>();
    private static final ConcurrentHashMap<Class<?>, Boolean> MUTATION_CACHE = new ConcurrentHashMap<Class<?>, Boolean>();
    private static final ConcurrentHashMap<String, Boolean> HELPER_CACHE = new ConcurrentHashMap<String, Boolean>();

    private ScriptThreadPolicy() { }

    public static boolean requiresMainThread(final EveryFrameScript script) {
        if (script == null) return false;
        if (script instanceof MainThreadScript) return true;
        return requiresMainThread(script.getClass());
    }

    public static boolean requiresMainThread(final Class<?> type) {
        if (type == null) return false;
        if (MainThreadScript.class.isAssignableFrom(type)) return true;
        if (QUARANTINED.contains(type)) return true;
        Boolean cached = CACHE.get(type);
        if (cached != null) return cached.booleanValue();
        boolean required = scanClass(type);
        CACHE.putIfAbsent(type, Boolean.valueOf(required));
        return required;
    }

    static void quarantine(final Class<?> type) {
        if (type == null) return;
        QUARANTINED.add(type);
        CACHE.put(type, Boolean.TRUE);
    }

    /** Test isolation only; production verdicts/quarantine last for the process run. */
    public static void resetForTests() {
        QUARANTINED.clear();
        CACHE.clear();
        MAIN_CACHE.clear();
        MUTATION_CACHE.clear();
        HELPER_CACHE.clear();
    }

    private static boolean scanClass(final Class<?> type) {
        if (hasMainThreadReference(type)) return true;
        if (hasScriptListMutation(type)) return true;
        return callsMainThreadHelper(type);
    }

    private static byte[][] buildNeedles(final String[] refs) {
        byte[][] needles = new byte[refs.length][];
        for (int i = 0; i < refs.length; i++) {
            needles[i] = refs[i].getBytes(StandardCharsets.ISO_8859_1);
        }
        return needles;
    }

    /** True when this class or any superclass/interface mentions a main-thread-only API. */
    private static boolean hasMainThreadReference(final Class<?> type) {
        if (type == null || type == Object.class) return false;
        Boolean cached = MAIN_CACHE.get(type);
        if (cached != null) return cached.booleanValue();
        byte[] bytes = readClassBytes(type);
        boolean found = containsReference(bytes, NEEDLES);
        if (!found) found = hasMainThreadReference(type.getSuperclass());
        if (!found) {
            for (Class<?> iface : type.getInterfaces()) {
                if (hasMainThreadReference(iface)) { found = true; break; }
            }
        }
        MAIN_CACHE.putIfAbsent(type, Boolean.valueOf(found));
        return found;
    }

    /** True when this class or any superclass/interface references script-list mutation APIs. */
    private static boolean hasScriptListMutation(final Class<?> type) {
        if (type == null || type == Object.class) return false;
        Boolean cached = MUTATION_CACHE.get(type);
        if (cached != null) return cached.booleanValue();
        byte[] bytes = readClassBytes(type);
        boolean found = bytes != null && containsReference(bytes, MUTATION_NEEDLES);
        if (!found) found = hasScriptListMutation(type.getSuperclass());
        if (!found) {
            for (Class<?> iface : type.getInterfaces()) {
                if (hasScriptListMutation(iface)) { found = true; break; }
            }
        }
        MUTATION_CACHE.putIfAbsent(type, Boolean.valueOf(found));
        return found;
    }

    /**
     * A script can call a helper in its own mod jar that touches UI. Scan direct same-origin
     * class references (field/method owners) without loading or initializing those classes.
     */
    private static boolean callsMainThreadHelper(final Class<?> type) {
        byte[] bytes = readClassBytes(type);
        String origin = originOf(type);
        if (bytes == null || origin == null) return false;
        ClassLoader loader = type.getClassLoader();
        for (String ref : referencedClasses(bytes)) {
            if (ref.equals(type.getName())) continue;
            String key = origin + "|" + ref;
            Boolean cached = HELPER_CACHE.get(key);
            boolean main = cached != null
                    ? cached.booleanValue()
                    : helperHasMainThreadRef(origin, loader, ref);
            if (cached == null) HELPER_CACHE.putIfAbsent(key, Boolean.valueOf(main));
            if (main) return true;
        }
        return false;
    }

    private static boolean helperHasMainThreadRef(final String origin, final ClassLoader loader,
                                                 final String className) {
        String resource = className + ".class";
        URL url = loader != null ? loader.getResource(resource) : ClassLoader.getSystemResource(resource);
        if (url == null || !url.toExternalForm().startsWith(origin)) return false;
        return containsReference(readResource(url), NEEDLES);
    }

    private static String originOf(final Class<?> type) {
        try {
            CodeSource source = type.getProtectionDomain().getCodeSource();
            if (source != null && source.getLocation() != null) {
                return originFromLocation(source.getLocation().toExternalForm());
            }
        } catch (RuntimeException ignored) { }
        URL resource = resourceOf(type);
        if (resource == null) return null;
        String external = resource.toExternalForm();
        int bang = external.indexOf("!/");
        if (external.startsWith("jar:") && bang >= 0) return external.substring(0, bang + 2);
        String suffix = type.getName().replace('.', '/') + ".class";
        return external.endsWith(suffix) ? external.substring(0, external.length() - suffix.length()) : null;
    }

    private static String originFromLocation(final String location) {
        int bang = location.indexOf("!/");
        if (location.startsWith("jar:") && bang >= 0) return location.substring(0, bang + 2);
        if (location.endsWith(".jar") || location.endsWith(".zip")) return "jar:" + location + "!/";
        return location.endsWith("/") ? location : location + "/";
    }

    private static URL resourceOf(final Class<?> type) {
        String resource = type.getName().replace('.', '/') + ".class";
        ClassLoader loader = type.getClassLoader();
        return loader != null ? loader.getResource(resource) : ClassLoader.getSystemResource(resource);
    }

    private static byte[] readResource(final URL url) {
        try (InputStream stream = url.openStream()) {
            return stream.readAllBytes();
        } catch (IOException | RuntimeException failure) {
            return null;
        }
    }

    private static byte[] readClassBytes(final Class<?> type) {
        String resource = type.getName().replace('.', '/') + ".class";
        try {
            ClassLoader loader = type.getClassLoader();
            InputStream input = loader != null
                    ? loader.getResourceAsStream(resource)
                    : ClassLoader.getSystemResourceAsStream(resource);
            if (input == null) input = type.getResourceAsStream("/" + resource);
            if (input == null) return null;
            try (InputStream stream = input) {
                return stream.readAllBytes();
            }
        } catch (IOException | RuntimeException failure) {
            return null;
        }
    }

    private static Set<String> referencedClasses(final byte[] bytes) {
        Set<String> names = new LinkedHashSet<String>();
        if (!isClassFile(bytes)) return names;
        int count = u2(bytes, 8);
        String[] utf8 = new String[count];
        int[] classNames = new int[count];
        int index = 10;
        for (int i = 1; i < count; i++) {
            if (index >= bytes.length) return names;
            int tag = bytes[index++] & 0xFF;
            if (tag == 1) {
                if (index + 2 > bytes.length) return names;
                int length = u2(bytes, index);
                index += 2;
                if (index + length > bytes.length) return names;
                utf8[i] = new String(bytes, index, length, StandardCharsets.ISO_8859_1);
                index += length;
            } else if (tag == 7) {
                if (index + 2 > bytes.length) return names;
                classNames[i] = u2(bytes, index);
                index += 2;
            } else if (tag == 3 || tag == 4 || tag == 9 || tag == 10 || tag == 11 || tag == 12
                    || tag == 17 || tag == 18) {
                index += 4;
            } else if (tag == 5 || tag == 6) {
                index += 8;
                i++;
            } else if (tag == 8 || tag == 16 || tag == 19 || tag == 20) {
                index += 2;
            } else if (tag == 15) {
                index += 3;
            } else {
                return names;
            }
            if (index > bytes.length) return names;
        }
        for (int i = 1; i < count; i++) {
            int nameIndex = classNames[i];
            if (nameIndex <= 0 || nameIndex >= utf8.length) continue;
            String name = normalizeClassName(utf8[nameIndex]);
            if (name != null) names.add(name);
        }
        return names;
    }

    private static String normalizeClassName(final String raw) {
        if (raw == null) return null;
        String name = raw;
        if (name.startsWith("[")) {
            int start = name.indexOf('L');
            int end = start < 0 ? -1 : name.indexOf(';', start + 1);
            if (start < 0 || end < 0) return null;
            name = name.substring(start + 1, end);
        } else if (name.startsWith("L") && name.endsWith(";")) {
            name = name.substring(1, name.length() - 1);
        }
        return name.indexOf('/') > 0 ? name : null;
    }

    private static int u2(final byte[] bytes, final int offset) {
        return ((bytes[offset] & 0xFF) << 8) | (bytes[offset + 1] & 0xFF);
    }

    static boolean containsMainThreadReference(final byte[] bytes) {
        return containsReference(bytes, NEEDLES);
    }

    private static boolean isClassFile(final byte[] bytes) {
        return bytes != null && bytes.length >= 10
                && (bytes[0] & 0xFF) == 0xCA && (bytes[1] & 0xFF) == 0xFE
                && (bytes[2] & 0xFF) == 0xBA && (bytes[3] & 0xFF) == 0xBE;
    }

    private static boolean containsReference(final byte[] bytes, final byte[][] needles) {
        if (!isClassFile(bytes)) return false;
        int cpCount = ((bytes[8] & 0xFF) << 8) | (bytes[9] & 0xFF);
        int index = 10;
        for (int i = 1; i < cpCount; i++) {
            if (index >= bytes.length) return false;
            int tag = bytes[index++] & 0xFF;
            if (tag == 1) {
                if (index + 2 > bytes.length) return false;
                int length = ((bytes[index] & 0xFF) << 8) | (bytes[index + 1] & 0xFF);
                index += 2;
                if (index + length > bytes.length) return false;
                if (utf8Contains(bytes, index, length, needles)) return true;
                index += length;
            } else if (tag == 3 || tag == 4 || tag == 9 || tag == 10 || tag == 11 || tag == 12
                    || tag == 17 || tag == 18) {
                index += 4;
            } else if (tag == 5 || tag == 6) {
                index += 8;
                i++;
            } else if (tag == 7 || tag == 8 || tag == 16 || tag == 19 || tag == 20) {
                index += 2;
            } else if (tag == 15) {
                index += 3;
            } else {
                return false;
            }
            if (index > bytes.length) return false;
        }
        return false;
    }

    private static boolean utf8Contains(final byte[] bytes, final int offset, final int length,
                                        final byte[][] needles) {
        for (byte[] needle : needles) {
            if (contains(bytes, offset, length, needle)) return true;
        }
        return false;
    }

    private static boolean contains(final byte[] haystack, final int offset, final int length,
                                    final byte[] needle) {
        int last = offset + length - needle.length;
        for (int i = offset; i <= last; i++) {
            int matched = 0;
            while (matched < needle.length && haystack[i + matched] == needle[matched]) matched++;
            if (matched == needle.length) return true;
        }
        return false;
    }
}
