package perf.galaxy.index;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * External reverse index from MutableStat-style mod keys to live stat objects.
 * <p>
 * Adapted from active-stats 1.0 StatIndex (its notice: free to use, modify and distribute
 * without warranty) to Java 17 / Galaxy Kernel layout. The original read enable/keys from
 * static AstatsConfig and kept global static state; here both are constructor arguments and
 * state is per-instance. The original transformer injected 17 hook sites into MutableStat
 * (modify* -&gt; touch, unmodify* -&gt; untouch, unmodify() -&gt; untouchAll, applyMods/readResolve
 * -&gt; reindex); that bytecode wiring is left to a future converter/agent patch, so this
 * class currently has no consumer. touch/untouch/untouchAll accept any Object; reindex
 * reflectively calls public no-arg getFlatMods/getPercentMods/getMultMods returning Map
 * and assumes identity-equality keys (WeakHashMap; MutableStat does not override equals).
 * <p>
 * Each (stat, key) relation has a table mask (flat=1, percent=2, mult=4) and a monotonic
 * token; a slot is live only while its weak referent exists, the held entry exists with
 * mask != 0, and the token matches. Stale slots are compacted when at least half of a list
 * of size &gt;= 8 are stale, or at the 64-slot cap on touch. Public operations swallow
 * Throwable into the err counter because hooks run on the game path and must never throw.
 */
public final class StatIndex {
    public static final int TABLE_FLAT = 1;
    public static final int TABLE_PERCENT = 2;
    public static final int TABLE_MULT = 4;
    public static final int TABLE_ALL = 7;
    private static final int COMPACT_MIN = 8;
    private static final int COMPACT_HARD = 64;
    private static final int C_TOUCH = 0, C_TOUCH_HIT = 1, C_UNTOUCH = 2, C_UNTOUCH_ALL = 3;
    private static final int C_REINDEX = 4, C_LIVE = 5, C_LIVE_COUNT = 6, C_COMPACT = 7, C_ERR = 8;
    private static final int C_N = 9;
    private final boolean enabled;
    private final Set<String> watched;
    private final String watchedText;
    private final Object lock = new Object();
    private final Object handlesLock = new Object();
    private final Object countersLock = new Object();
    private final HashMap<String, ArrayList<Slot>> byKey = new HashMap<String, ArrayList<Slot>>();
    private final WeakHashMap<Object, HashMap<String, Hold>> keysOfStat =
            new WeakHashMap<Object, HashMap<String, Hold>>();
    private final long[] counters = new long[C_N];
    private long nextToken = 1;
    private volatile Handles handles;
    private volatile String resolveNote = "not-tried";
    private static final class Slot {
        final WeakReference<Object> ref;
        final long token;
        Slot(final Object stat, final long token) { this.ref = new WeakReference<Object>(stat); this.token = token; }
    }
    private static final class Hold {
        int mask;
        final long token;
        Hold(final int mask, final long token) { this.mask = mask; this.token = token; }
    }
    private static final class Handles {
        final Class<?> type;
        final Method flat;
        final Method percent;
        final Method mult;
        Handles(final Class<?> type, final Method flat, final Method percent, final Method mult) {
            this.type = type; this.flat = flat; this.percent = percent; this.mult = mult;
        }
    }

    public StatIndex(final boolean enabled, final Collection<String> watchedKeys) {
        this.enabled = enabled;
        final LinkedHashSet<String> copy = new LinkedHashSet<String>();
        if (watchedKeys != null) {
            for (final String key : watchedKeys) {
                if (key != null && !key.trim().isEmpty()) {
                    copy.add(key.trim());
                }
            }
        }
        this.watched = Collections.unmodifiableSet(copy);
        this.watchedText = copy.isEmpty() ? "[]" : "[" + String.join(",", copy) + "]";
    }

    public StatIndex(final boolean enabled, final String watchedCsv) {
        this(enabled, parseKeys(watchedCsv));
    }

    /** Parses a comma-separated key whitelist; null or blank tokens are skipped. */
    public static Set<String> parseKeys(final String raw) {
        final LinkedHashSet<String> out = new LinkedHashSet<String>();
        if (raw != null) {
            for (final String piece : raw.split(",")) {
                final String key = piece.trim();
                if (!key.isEmpty()) {
                    out.add(key);
                }
            }
        }
        return out;
    }

    public boolean isEnabled() { return enabled; }

    public Set<String> watchedKeys() { return watched; }

    /** Call after a modify* put: stat's tableMask tables now hold key. */
    public void touch(final Object stat, final String key, final int tableMask) {
        if (!enabled || stat == null || key == null) {
            return;
        }
        try {
            if (!watched.contains(key)) {
                return;
            }
            final int want = tableMask & TABLE_ALL;
            if (want == 0) {
                return;
            }
            synchronized (lock) {
                touchLocked(stat, key, want);
            }
        } catch (final Throwable t) {
            bumpErr();
        }
    }
    private void touchLocked(final Object stat, final String key, final int want) {
        final HashMap<String, Hold> held = keysOfStat.get(stat);
        final Hold h = held == null ? null : held.get(key);
        if (h != null) {
            final int before = h.mask;
            final int after = before | want;
            if (after == before) {
                addCounter(C_TOUCH_HIT);
                return;
            }
            h.mask = after;
            addCounter(before != 0 ? C_TOUCH_HIT : C_TOUCH);
            return;
        }
        final HashMap<String, Hold> target = held != null ? held : heldFor(stat);
        addSlot(stat, target, key, want);
        addCounter(C_TOUCH);
    }

    /** Call after an unmodify* removal: only the bits in tableMask stop being held. */
    public void untouch(final Object stat, final String key, final int tableMask) {
        if (!enabled || stat == null || key == null) {
            return;
        }
        try {
            if (!watched.contains(key)) {
                return;
            }
            final int drop = tableMask & TABLE_ALL;
            if (drop == 0) {
                return;
            }
            synchronized (lock) {
                final HashMap<String, Hold> held = keysOfStat.get(stat);
                final Hold h = held == null ? null : held.get(key);
                if (h != null) {
                    h.mask = h.mask & ~drop;
                    addCounter(C_UNTOUCH);
                }
            }
        } catch (final Throwable t) {
            bumpErr();
        }
    }

    /** Call after unmodify(): removes the whole (stat, key) history entry. */
    public void untouchAll(final Object stat) {
        if (!enabled || stat == null) {
            return;
        }
        try {
            synchronized (lock) {
                keysOfStat.remove(stat);
                addCounter(C_UNTOUCH_ALL);
            }
        } catch (final Throwable t) {
            bumpErr();
        }
    }

    /** Call after applyMods/readResolve: recompute watched masks from the stat's tables. */
    public void reindex(final Object stat) {
        if (!enabled || stat == null) {
            return;
        }
        try {
            if (watched.isEmpty()) {
                return;
            }
            final Handles hd = handlesFor(stat);
            if (hd == null) {
                bumpErr();
                return;
            }
            final Map<?, ?> flat = mapOf(stat, hd.flat);
            final Map<?, ?> percent = mapOf(stat, hd.percent);
            final Map<?, ?> mult = mapOf(stat, hd.mult);
            synchronized (lock) {
                for (final String key : watched) {
                    reindexKeyLocked(stat, key, maskOf(flat, percent, mult, key));
                }
                addCounter(C_REINDEX);
            }
        } catch (final Throwable t) {
            bumpErr();
        }
    }
    private void reindexKeyLocked(final Object stat, final String key, final int mask) {
        final HashMap<String, Hold> held = mask == 0 ? keysOfStat.get(stat) : heldFor(stat);
        final Hold h = held == null ? null : held.get(key);
        final int before = h == null ? 0 : h.mask;
        if (mask == before) {
            return;
        }
        if (mask == 0) {
            h.mask = 0;
            addCounter(C_UNTOUCH);
            return;
        }
        if (h != null) {
            h.mask = mask;
            addCounter(before == 0 ? C_TOUCH : C_TOUCH_HIT);
            return;
        }
        addSlot(stat, held, key, mask);
        addCounter(C_TOUCH);
    }

    /** Immutable snapshot of live stats holding key, in registration order. */
    public List<Object> live(final String key) {
        if (!enabled || key == null) {
            return Collections.emptyList();
        }
        try {
            final ArrayList<Object> out = new ArrayList<Object>(8);
            synchronized (lock) {
                final ArrayList<Slot> list = byKey.get(key);
                if (list == null || list.isEmpty()) {
                    return Collections.emptyList();
                }
                compactIfWorth(list, key, scanLive(list, key, out));
            }
            addCounter(C_LIVE);
            return out.isEmpty() ? Collections.<Object>emptyList() : Collections.unmodifiableList(out);
        } catch (final Throwable t) {
            bumpErr();
            return Collections.emptyList();
        }
    }

    public int liveCount(final String key) {
        if (!enabled || key == null) {
            return 0;
        }
        try {
            final int count;
            synchronized (lock) {
                final ArrayList<Slot> list = byKey.get(key);
                if (list == null || list.isEmpty()) {
                    return 0;
                }
                final int total = list.size();
                final int stale = scanLive(list, key, null);
                compactIfWorth(list, key, stale);
                count = total - stale;
            }
            addCounter(C_LIVE_COUNT);
            return count;
        } catch (final Throwable t) {
            bumpErr();
            return 0;
        }
    }

    /** Raw slot count for key, including stale slots (diagnostics/tests). */
    public int slotCount(final String key) {
        if (key == null) {
            return 0;
        }
        try {
            synchronized (lock) {
                final ArrayList<Slot> list = byKey.get(key);
                return list == null ? 0 : list.size();
            }
        } catch (final Throwable t) {
            return -1;
        }
    }

    public String startupLine() {
        try {
            final StringBuilder sb = new StringBuilder(160);
            sb.append("[statindex] enabled=").append(enabled)
                    .append(" watched=").append(watchedText)
                    .append(" (hooks=17 built-in, mask+token, wiring=")
                    .append(enabled ? "live" : "gated-off").append(')');
            if (enabled && watched.isEmpty()) {
                sb.append("  WARN enabled=true but watched keys empty");
            }
            sb.append(" ").append(equalsProbe()).append(" reflect=").append(resolveNote);
            return sb.toString();
        } catch (final Throwable t) {
            return "[statindex] startupLine failed: " + t;
        }
    }

    /** Returns a copy of the counters and clears them (take semantics). */
    public long[] takeCounters() {
        final long[] copy = new long[C_N];
        synchronized (countersLock) {
            System.arraycopy(counters, 0, copy, 0, C_N);
            Arrays.fill(counters, 0L);
        }
        return copy;
    }

    public String takeCountersLine() {
        final long[] c = takeCounters();
        return "index.touch=" + c[C_TOUCH] + " index.hit=" + c[C_TOUCH_HIT]
                + " index.untouch=" + c[C_UNTOUCH] + " index.untouchAll=" + c[C_UNTOUCH_ALL]
                + " index.reindex=" + c[C_REINDEX] + " index.liveQ=" + c[C_LIVE]
                + " index.liveCountQ=" + c[C_LIVE_COUNT] + " index.compact=" + c[C_COMPACT]
                + " index.err=" + c[C_ERR];
    }

    public String countersLine() {
        try {
            final long[] c = snapshotCounters();
            return "[statindex] touch=" + c[C_TOUCH] + " hit=" + c[C_TOUCH_HIT]
                    + " untouch=" + c[C_UNTOUCH] + " untouchAll=" + c[C_UNTOUCH_ALL]
                    + " reindex=" + c[C_REINDEX] + " live=" + c[C_LIVE] + "/" + c[C_LIVE_COUNT]
                    + " compact=" + c[C_COMPACT] + " err=" + c[C_ERR];
        } catch (final Throwable t) {
            return "[statindex] countersLine failed: " + t;
        }
    }
    private boolean isLive(final Object stat, final String key, final long slotToken) {
        final HashMap<String, Hold> held = keysOfStat.get(stat);
        if (held == null) {
            return false;
        }
        final Hold h = held.get(key);
        return h != null && h.mask != 0 && h.token == slotToken;
    }
    private HashMap<String, Hold> heldFor(final Object stat) {
        HashMap<String, Hold> held = keysOfStat.get(stat);
        if (held == null) {
            held = new HashMap<String, Hold>(4);
            keysOfStat.put(stat, held);
        }
        return held;
    }
    private void addSlot(final Object stat, final HashMap<String, Hold> held, final String key,
                         final int mask) {
        final long token = nextToken++;
        held.put(key, new Hold(mask, token));
        ArrayList<Slot> list = byKey.get(key);
        if (list == null) {
            list = new ArrayList<Slot>(8);
            byKey.put(key, list);
        }
        list.add(new Slot(stat, token));
        final int n = list.size();
        if (n >= COMPACT_HARD && (n & (COMPACT_HARD - 1)) == 0 && staleAtLeastHalf(list, key)) {
            compact(list, key);
        }
    }
    private Handles handlesFor(final Object stat) {
        final Class<?> type = stat.getClass();
        final Handles cached = handles;
        if (cached != null && cached.type == type) {
            return cached;
        }
        synchronized (handlesLock) {
            final Handles again = handles;
            if (again != null && again.type == type) {
                return again;
            }
            try {
                final Handles resolved = new Handles(type,
                        type.getMethod("getFlatMods"),
                        type.getMethod("getPercentMods"),
                        type.getMethod("getMultMods"));
                handles = resolved;
                resolveNote = "ok(" + type.getName() + ")";
                return resolved;
            } catch (final Throwable t) {
                resolveNote = "FAILED:" + t.getClass().getSimpleName() + ":" + t.getMessage();
                return null;
            }
        }
    }
    private static Map<?, ?> mapOf(final Object stat, final Method method) throws Exception {
        final Object value = method.invoke(stat);
        return value instanceof Map ? (Map<?, ?>) value : null;
    }
    private static int maskOf(final Map<?, ?> flat, final Map<?, ?> percent, final Map<?, ?> mult,
                              final String key) {
        int mask = 0;
        if (flat != null && flat.containsKey(key)) {
            mask |= TABLE_FLAT;
        }
        if (percent != null && percent.containsKey(key)) {
            mask |= TABLE_PERCENT;
        }
        if (mult != null && mult.containsKey(key)) {
            mask |= TABLE_MULT;
        }
        return mask;
    }
    private int scanLive(final ArrayList<Slot> list, final String key,
                         final ArrayList<Object> out) {
        int stale = 0;
        for (int i = 0, n = list.size(); i < n; i++) {
            final Slot slot = list.get(i);
            final Object stat = slot.ref.get();
            if (stat == null || !isLive(stat, key, slot.token)) {
                stale++;
                continue;
            }
            if (out != null) {
                out.add(stat);
            }
        }
        return stale;
    }
    private void compactIfWorth(final ArrayList<Slot> list, final String key, final int stale) {
        if (stale > 0 && list.size() >= COMPACT_MIN && stale * 2 >= list.size()) {
            compact(list, key);
        }
    }
    private boolean staleAtLeastHalf(final ArrayList<Slot> list, final String key) {
        final int n = list.size();
        return scanLive(list, key, null) * 2 >= n;
    }
    private void compact(final ArrayList<Slot> list, final String key) {
        final ArrayList<Slot> kept = new ArrayList<Slot>(list.size());
        for (int i = 0, n = list.size(); i < n; i++) {
            final Slot slot = list.get(i);
            final Object stat = slot.ref.get();
            if (stat != null && isLive(stat, key, slot.token)) {
                kept.add(slot);
            }
        }
        if (kept.isEmpty()) {
            byKey.remove(key);
        } else {
            list.clear();
            list.addAll(kept);
        }
        addCounter(C_COMPACT);
    }
    private void addCounter(final int index) {
        synchronized (countersLock) {
            counters[index]++;
        }
    }
    private long[] snapshotCounters() {
        final long[] copy = new long[C_N];
        synchronized (countersLock) {
            System.arraycopy(counters, 0, copy, 0, C_N);
        }
        return copy;
    }
    private void bumpErr() {
        try {
            addCounter(C_ERR);
        } catch (final Throwable ignored) {
            // accounting must never throw
        }
    }
    private String equalsProbe() {
        try {
            final Handles h = handles;
            if (h == null) {
                return "equals=pending(no stat seen yet)";
            }
            final Method eq = h.type.getMethod("equals", Object.class);
            return eq.getDeclaringClass() == Object.class
                    ? "equals=identity-ok" : "equals=OVERRIDDEN-by-" + eq.getDeclaringClass().getName();
        } catch (final Throwable t) {
            return "equals=unknown";
        }
    }
}
