package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.BaseLocation;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import perf.galaxy.diag.ShadowLog;

/**
 * Frame-scoped per-tag cache for BaseLocation.getEntitiesWithTag.
 * CampaignEngine.advance clears it at frame start; object add/remove hooks clear the location;
 * shadow mode still compares every result against a fresh scan.
 */
public final class TagIndex {
    private static final boolean SHADOW = Boolean.getBoolean("starsector.galaxy.index.shadow");
    private static final LongAdder SHADOW_MISMATCHES = new LongAdder();
    private static final Object LOCK = new Object();
    private static final Map<BaseLocation, Map<String, List<SectorEntityToken>>> CACHE =
            new IdentityHashMap<BaseLocation, Map<String, List<SectorEntityToken>>>();

    private TagIndex() {
    }

    public static List<SectorEntityToken> getEntitiesWithTag(BaseLocation location, String tag) {
        if (location == null || tag == null) {
            return new ArrayList<SectorEntityToken>();
        }
        List<SectorEntityToken> cached = cached(location, tag);
        List<SectorEntityToken> fast;
        if (cached != null) {
            fast = new ArrayList<SectorEntityToken>(cached);
        } else {
            fast = scan(location, tag);
            store(location, tag, fast);
        }
        if (!SHADOW) {
            return fast;
        }
        List<SectorEntityToken> reference = scan(location, tag);
        if (!sameEntities(fast, reference)) {
            SHADOW_MISMATCHES.increment();
            ShadowLog.mismatch("tag-query", "location=" + location + " tag=" + tag
                    + " fast=" + fast.size() + " reference=" + reference.size());
            invalidate(location);
            return reference;
        }
        return fast;
    }

    public static void beginFrame() {
        synchronized (LOCK) {
            CACHE.clear();
        }
    }

    public static void invalidate(BaseLocation location) {
        if (location == null) {
            return;
        }
        synchronized (LOCK) {
            CACHE.remove(location);
        }
    }

    public static void invalidateAll() {
        beginFrame();
    }

    public static long shadowMismatches() {
        return SHADOW_MISMATCHES.sum();
    }

    private static List<SectorEntityToken> cached(BaseLocation location, String tag) {
        synchronized (LOCK) {
            Map<String, List<SectorEntityToken>> byTag = CACHE.get(location);
            return byTag == null ? null : byTag.get(tag);
        }
    }

    private static void store(BaseLocation location, String tag, List<SectorEntityToken> value) {
        synchronized (LOCK) {
            Map<String, List<SectorEntityToken>> byTag = CACHE.get(location);
            if (byTag == null) {
                byTag = new HashMap<String, List<SectorEntityToken>>();
                CACHE.put(location, byTag);
            }
            byTag.put(tag, new ArrayList<SectorEntityToken>(value));
        }
    }

    static final int SCAN_ATTEMPTS = 6;

    private static List<SectorEntityToken> scan(BaseLocation location, String tag) {
        return scanWithRetry(() -> location.getAllEntities(), tag);
    }

    /** Bounded retry for parallel callers: getAllEntities() can be a live list mutated by another job. */
    static List<SectorEntityToken> scanWithRetry(final Supplier<List<SectorEntityToken>> source, final String tag) {
        for (int attempt = 0; attempt < SCAN_ATTEMPTS; attempt++) {
            try {
                return scanSnapshot(source == null ? null : source.get(), tag);
            } catch (ConcurrentModificationException | IndexOutOfBoundsException ignored) {
                Thread.yield();
            }
        }
        return new ArrayList<SectorEntityToken>();
    }

    static List<SectorEntityToken> scanSnapshot(final List<SectorEntityToken> source, final String tag) {
        List<SectorEntityToken> out = new ArrayList<SectorEntityToken>();
        if (source == null || source.isEmpty()) {
            return out;
        }
        List<SectorEntityToken> snapshot = new ArrayList<SectorEntityToken>(source);
        for (SectorEntityToken entity : snapshot) {
            if (entity != null && entity.hasTag(tag)) {
                out.add(entity);
            }
        }
        return out;
    }

    private static boolean sameEntities(List<SectorEntityToken> first, List<SectorEntityToken> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int i = 0; i < first.size(); i++) {
            if (first.get(i) != second.get(i)) {
                return false;
            }
        }
        return true;
    }
}
