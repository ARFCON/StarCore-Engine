package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps scripts that need OpenGL/UI/main-thread affinity out of the script worker batch.
 * Explicit marker: MainThreadScript. Automatic: direct class-file references to GL, renderer,
 * graphics or UI/Swing types (qolp_clock, BoxUtil campaign loop, etc.); plus script-list
 * mutations (addScript/removeScript/transient variants) on the script class, its superclass
 * chain or its interfaces, which would race vanilla script-list iteration (niko_MPC
 * subclasses inheriting startImpl/stopImpl, mission/intel scripts, etc.). Per-class verdicts are
 * cached, and a script that still fails on a worker is quarantined by AggressiveScriptBatch
 * so only that script falls back to the vanilla main-thread loop for the rest of the run.
 */
public final class ScriptThreadPolicy {
    private static final String[] MAIN_THREAD_REFS = {
        "org/lwjgl/opengl/", "org/lwjgl/opengles/", "org/lwjgl/util/glu/",
        "org/lwjgl/input/", "org/lwjgl/Sys", "com/genir/renderer/",
        "org/boxutil/", "org/lazywizard/lazylib/ui/",
        "com/fs/starfarer/api/graphics/", "com/fs/starfarer/campaign/ui/",
        "com/fs/starfarer/ui/", "javax/swing/",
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
    private static final ConcurrentHashMap<Class<?>, Boolean> MUTATION_CACHE = new ConcurrentHashMap<Class<?>, Boolean>();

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
        MUTATION_CACHE.clear();
    }

    private static byte[][] buildNeedles(final String[] refs) {
        byte[][] needles = new byte[refs.length][];
        for (int i = 0; i < refs.length; i++) {
            needles[i] = refs[i].getBytes(StandardCharsets.ISO_8859_1);
        }
        return needles;
    }

    private static boolean scanClass(final Class<?> type) {
        byte[] bytes = readClassBytes(type);
        if (bytes != null && containsReference(bytes, NEEDLES)) return true;
        return hasScriptListMutation(type);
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

    static boolean containsMainThreadReference(final byte[] bytes) {
        return containsReference(bytes, NEEDLES);
    }

    private static boolean containsReference(final byte[] bytes, final byte[][] needles) {
        if (bytes == null || bytes.length < 10) return false;
        if ((bytes[0] & 0xFF) != 0xCA || (bytes[1] & 0xFF) != 0xFE
                || (bytes[2] & 0xFF) != 0xBA || (bytes[3] & 0xFF) != 0xBE) return false;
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
