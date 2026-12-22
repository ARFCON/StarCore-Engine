package perf.galaxy.api;

/** Stable entry point constants for the Galaxy Kernel compatibility API. */
public final class GalaxyApi {
    /** API version in MAJOR.MINOR form. PATCH releases never change negotiation. */
    public static final String VERSION = "1.0";
    public static final int MAJOR = 1;
    public static final int MINOR = 0;

    private GalaxyApi() {
    }

    /**
     * True when an adapter declaring {@code apiVersion} may run on a host at this API version.
     * Only MAJOR.MINOR is significant: same major and adapter minor not newer than host minor.
     */
    public static boolean supports(String apiVersion) {
        if (apiVersion == null) return false;
        int dot = apiVersion.indexOf('.');
        if (dot <= 0 || dot != apiVersion.lastIndexOf('.') || dot == apiVersion.length() - 1) return false;
        String majorText = apiVersion.substring(0, dot);
        String minorText = apiVersion.substring(dot + 1);
        if (!digits(majorText) || !digits(minorText)) return false;
        try {
            int major = Integer.parseInt(majorText);
            int minor = Integer.parseInt(minorText);
            return major == MAJOR && minor >= 0 && minor <= MINOR;
        } catch (NumberFormatException overflow) {
            return false;
        }
    }

    private static boolean digits(String text) {
        if (text.length() > 9) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }
}
