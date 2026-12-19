package perf.galaxy.perf;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.reflect.Method;

/** All-core idle percentage from the platform MXBean, cached to avoid per-frame probes. */
public final class AllCoreLoad {
    private static final long REFRESH_NANOS = 500_000_000L;
    private static final Method SYSTEM_LOAD = find();
    private static volatile int cached;
    private static volatile long lastNanos;

    private AllCoreLoad() {
    }

    public static int remainingPercent() {
        long now = System.nanoTime();
        if (now - lastNanos < REFRESH_NANOS) {
            return cached;
        }
        cached = read();
        lastNanos = now;
        return cached;
    }

    private static int read() {
        if (SYSTEM_LOAD == null) {
            return cached;
        }
        try {
            OperatingSystemMXBean bean = ManagementFactory.getOperatingSystemMXBean();
            double load = ((Number) SYSTEM_LOAD.invoke(bean)).doubleValue();
            if (load < 0.0 || Double.isNaN(load)) {
                return cached;
            }
            return Math.max(0, Math.min(100, (int) Math.round((1.0 - load) * 100.0)));
        } catch (Throwable ignored) {
            return cached;
        }
    }

    private static Method find() {
        for (String name : new String[]{"getSystemCpuLoad", "getCpuLoad"}) {
            try {
                Class<?> type = Class.forName("com.sun.management.OperatingSystemMXBean");
                return type.getMethod(name);
            } catch (Throwable ignored) {
                // try the next API name
            }
        }
        return null;
    }
}
