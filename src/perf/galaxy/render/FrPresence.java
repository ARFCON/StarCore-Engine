package perf.galaxy.render;

/** Detects whether the restored FR renderer component is present in this process. */
public final class FrPresence {
    public static final String PROPERTY = "starsector.galaxy.frPresent";
    private static final String[] FR_CLASSES = {
        "com.genir.renderer.Version",
        "com.genir.renderer.bridge.context.Context"
    };

    private FrPresence() { }

    public static boolean isPresent() {
        String override = System.getProperty(PROPERTY);
        if (override != null && !override.trim().isEmpty()) {
            return Boolean.parseBoolean(override.trim());
        }
        for (String className : FR_CLASSES) {
            try {
                Class.forName(className, false, FrPresence.class.getClassLoader());
                return true;
            } catch (Throwable ignored) {
                // FR is not on the class path; try the next marker class.
            }
        }
        return false;
    }
}
