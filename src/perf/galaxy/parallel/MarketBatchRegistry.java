package perf.galaxy.parallel;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks Market classes whose advance(F) wrapper supports AggressiveMarketBatch skip. */
public final class MarketBatchRegistry {
    public static final String BASE = "com.fs.starfarer.campaign.econ.Market";
    private static final Set<String> WRAPPED = ConcurrentHashMap.newKeySet();

    private MarketBatchRegistry() { }

    public static void register(String className) {
        if (className != null) WRAPPED.add(className);
    }

    public static boolean isWrappedClass(String className) {
        return className != null && (BASE.equals(className) || WRAPPED.contains(className));
    }

    public static boolean isFullMarket(Class<?> type) {
        return type != null && isWrappedClass(type.getName());
    }
}
