package perf.galaxy.compat;

/** Version and identifier helpers; intentionally independent from any external library. */
public final class CompatVersion {
    private CompatVersion() {
    }

    public static boolean validId(String id) {
        if (id == null || id.isEmpty() || id.length() > 64) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == '-';
            if (!ok) return false;
        }
        return true;
    }

    public static boolean validVersionText(String value) {
        if (value == null || value.isEmpty() || value.length() > 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == '-' || c == '+';
            if (!ok) return false;
        }
        return true;
    }

    /** Loose numeric-aware comparison for mod versions; missing trailing components are zero. */
    public static int compare(String left, String right) {
        String[] a = split(left);
        String[] b = split(right);
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            String x = i < a.length ? a[i] : "0";
            String y = i < b.length ? b[i] : "0";
            int cmp = comparePart(x, y);
            if (cmp != 0) return cmp;
        }
        return 0;
    }

    public static boolean inRange(String installed, String minVersion, String maxVersion) {
        if (installed == null || installed.isEmpty()) return false;
        if (minVersion != null && compare(installed, minVersion) < 0) return false;
        return maxVersion == null || compare(installed, maxVersion) <= 0;
    }

    private static String[] split(String value) {
        if (value == null) return new String[0];
        java.util.ArrayList<String> parts = new java.util.ArrayList<String>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean sep = c == '.' || c == '-' || c == '_' || c == '+';
            if (sep) {
                if (current.length() > 0) parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) parts.add(current.toString());
        return parts.toArray(new String[0]);
    }

    private static int comparePart(String x, String y) {
        int dx = digitPrefix(x);
        int dy = digitPrefix(y);
        if (dx > 0 && dy > 0) {
            String nx = stripZeros(x.substring(0, dx));
            String ny = stripZeros(y.substring(0, dy));
            if (nx.length() != ny.length()) return nx.length() < ny.length() ? -1 : 1;
            int cmp = nx.compareTo(ny);
            if (cmp != 0) return cmp < 0 ? -1 : 1;
            return compareText(x.substring(dx), y.substring(dy));
        }
        return compareText(x, y);
    }

    private static int compareText(String x, String y) {
        int cmp = x.compareTo(y);
        return cmp == 0 ? 0 : (cmp < 0 ? -1 : 1);
    }

    private static int digitPrefix(String text) {
        int i = 0;
        while (i < text.length() && text.charAt(i) >= '0' && text.charAt(i) <= '9') i++;
        return i;
    }

    private static String stripZeros(String digits) {
        int i = 0;
        while (i < digits.length() - 1 && digits.charAt(i) == '0') i++;
        return digits.substring(i);
    }
}
