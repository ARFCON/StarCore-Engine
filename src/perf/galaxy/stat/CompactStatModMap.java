package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */


import com.fs.starfarer.api.combat.MutableStat;

import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * 面向 {@code MutableStat} 与 {@code StatBonus} 的极紧凑有序映射，保留插入顺序并支持空键与空值。
 * 三态自适应存储：{@code size == 1} 内联在对象字段内（仅 24B），{@code 2..8} 使用交错扁平数组，
 * 超过 8 项时自动升级为 {@link LinkedHashMap}。
 */
public class CompactStatModMap implements Map<String, MutableStat.StatMod> {
    private static final Object NULL_KEY = new Object();
    private static final int MAX_ARRAY_ENTRIES = 8;

    Object primary;
    Object singleValue;
    int size;

    public CompactStatModMap() {
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return size == 0;
    }

    @Override
    public boolean containsKey(final Object key) {
        final int n = size;
        if (n == 0) {
            return false;
        }
        if (n == 1) {
            return keyEquals(unmaskNullKey(primary), key);
        }
        if (primary instanceof Object[] arr) {
            return indexOfKey(arr, n, key) >= 0;
        }
        return asOverflowMap().containsKey(key);
    }

    @Override
    public boolean containsValue(final Object value) {
        final int n = size;
        if (n == 0) {
            return false;
        }
        if (n == 1) {
            return Objects.equals(singleValue, value);
        }
        if (primary instanceof Object[] arr) {
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                if (Objects.equals(arr[i + 1], value)) {
                    return true;
                }
            }
            return false;
        }
        return asOverflowMap().containsValue(value);
    }

    @Override
    public MutableStat.StatMod get(final Object key) {
        final int n = size;
        if (n == 0) {
            return null;
        }
        if (n == 1) {
            return keyEquals(unmaskNullKey(primary), key) ? (MutableStat.StatMod) singleValue : null;
        }
        if (primary instanceof Object[] arr) {
            final int idx = indexOfKey(arr, n, key);
            return idx >= 0 ? (MutableStat.StatMod) arr[idx + 1] : null;
        }
        return asOverflowMap().get(key);
    }

    @Override
    public MutableStat.StatMod put(final String key, final MutableStat.StatMod value) {
        final int n = size;
        if (n == 0) {
            primary = maskNullKey(key);
            singleValue = value;
            size = 1;
            return null;
        }
        if (n == 1) {
            final String existingKey = unmaskNullKey(primary);
            if (keyEquals(existingKey, key)) {
                final MutableStat.StatMod prev = (MutableStat.StatMod) singleValue;
                singleValue = value;
                return prev;
            }
            final Object[] arr = new Object[4];
            arr[0] = existingKey;
            arr[1] = singleValue;
            arr[2] = key;
            arr[3] = value;
            primary = arr;
            singleValue = null;
            size = 2;
            return null;
        }
        if (primary instanceof Object[] arr) {
            final int idx = indexOfKey(arr, n, key);
            if (idx >= 0) {
                final MutableStat.StatMod prev = (MutableStat.StatMod) arr[idx + 1];
                arr[idx + 1] = value;
                return prev;
            }
            if (n < MAX_ARRAY_ENTRIES) {
                final int needed = (n + 1) << 1;
                Object[] target = arr;
                if (needed > arr.length) {
                    final int newLen = Math.min(arr.length << 1, MAX_ARRAY_ENTRIES << 1);
                    target = Arrays.copyOf(arr, newLen);
                    primary = target;
                }
                final int pos = n << 1;
                target[pos] = key;
                target[pos + 1] = value;
                size = n + 1;
                return null;
            }
            final LinkedHashMap<String, MutableStat.StatMod> map = new LinkedHashMap<>(16);
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                map.put((String) arr[i], (MutableStat.StatMod) arr[i + 1]);
            }
            map.put(key, value);
            primary = map;
            size = map.size();
            return null;
        }
        final LinkedHashMap<String, MutableStat.StatMod> map = asOverflowMap();
        final MutableStat.StatMod prev = map.put(key, value);
        size = map.size();
        return prev;
    }

    @Override
    public MutableStat.StatMod remove(final Object key) {
        final int n = size;
        if (n == 0) {
            return null;
        }
        if (n == 1) {
            if (keyEquals(unmaskNullKey(primary), key)) {
                final MutableStat.StatMod prev = (MutableStat.StatMod) singleValue;
                primary = null;
                singleValue = null;
                size = 0;
                return prev;
            }
            return null;
        }
        if (primary instanceof Object[] arr) {
            final int idx = indexOfKey(arr, n, key);
            if (idx < 0) {
                return null;
            }
            final MutableStat.StatMod prev = (MutableStat.StatMod) arr[idx + 1];
            removeArrayEntryAt(arr, n, idx);
            return prev;
        }
        final LinkedHashMap<String, MutableStat.StatMod> map = asOverflowMap();
        final MutableStat.StatMod prev = map.remove(key);
        syncAfterOverflowRemove(map);
        return prev;
    }

    @Override
    public void putAll(final Map<? extends String, ? extends MutableStat.StatMod> m) {
        if (m == null || m.isEmpty() || m == this) {
            return;
        }
        if (m instanceof CompactStatModMap compact) {
            compact.copyInto(this);
            return;
        }
        for (final Entry<? extends String, ? extends MutableStat.StatMod> entry : m.entrySet()) {
            put(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public void clear() {
        primary = null;
        singleValue = null;
        size = 0;
    }

    public float sumValues() {
        final int n = size;
        if (n == 0) {
            return 0.0F;
        }
        if (n == 1) {
            final MutableStat.StatMod mod = (MutableStat.StatMod) singleValue;
            return mod != null ? mod.value : 0.0F;
        }
        if (primary instanceof Object[] arr) {
            float sum = 0.0F;
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                final MutableStat.StatMod mod = (MutableStat.StatMod) arr[i + 1];
                if (mod != null) {
                    sum += mod.value;
                }
            }
            return sum;
        }
        float sum = 0.0F;
        for (final MutableStat.StatMod mod : asOverflowMap().values()) {
            if (mod != null) {
                sum += mod.value;
            }
        }
        return sum;
    }

    public float multiplyValues() {
        final int n = size;
        if (n == 0) {
            return 1.0F;
        }
        if (n == 1) {
            final MutableStat.StatMod mod = (MutableStat.StatMod) singleValue;
            return mod != null ? mod.value : 1.0F;
        }
        if (primary instanceof Object[] arr) {
            float mult = 1.0F;
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                final MutableStat.StatMod mod = (MutableStat.StatMod) arr[i + 1];
                if (mod != null) {
                    mult *= mod.value;
                }
            }
            return mult;
        }
        float mult = 1.0F;
        for (final MutableStat.StatMod mod : asOverflowMap().values()) {
            if (mod != null) {
                mult *= mod.value;
            }
        }
        return mult;
    }

    /** 将当前映射的全部条目按插入顺序写入目标映射；避免经 entrySet 分配中间集合。 */
    public void copyInto(final CompactStatModMap target) {
        if (target == this || size == 0) {
            return;
        }
        final int n = size;
        if (n == 1) {
            target.put(unmaskNullKey(primary), (MutableStat.StatMod) singleValue);
            return;
        }
        if (primary instanceof Object[] arr) {
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                target.put((String) arr[i], (MutableStat.StatMod) arr[i + 1]);
            }
            return;
        }
        for (final Entry<String, MutableStat.StatMod> entry : asOverflowMap().entrySet()) {
            target.put(entry.getKey(), entry.getValue());
        }
    }

    /**
     * 供 ASM 改写后的 {@code MutableStat.applyMods} 调用的拷贝辅助。
     * 源为空或 {@code null} 时不分配目标映射，直接返回原 {@code dest}。
     */
    public static CompactStatModMap copyIntoNullable(final CompactStatModMap dest, final CompactStatModMap src) {
        if (src == null || src.isEmpty()) {
            return dest;
        }
        final CompactStatModMap target = dest != null ? dest : new CompactStatModMap();
        src.copyInto(target);
        return target;
    }

    /**
     * 供 ASM 改写后的 {@code StatBonus.equals} 使用的内容比较辅助，保持原版比较 {@code source} 与 {@code value} 位模式的语义。
     */
    public static boolean statModsEqual(final CompactStatModMap a, final CompactStatModMap b) {
        return CompactStatModMapViews.statModsEqual(a, b);
    }

    protected final String singleKeyUnsafe() {
        return unmaskNullKey(primary);
    }

    protected final MutableStat.StatMod singleValueUnsafe() {
        return (MutableStat.StatMod) singleValue;
    }

    protected Object[] snapshotEntries() {
        final int n = size;
        if (n == 0) {
            return EMPTY_ARRAY;
        }
        if (n == 1) {
            return new Object[]{unmaskNullKey(primary), singleValue};
        }
        if (primary instanceof Object[] arr) {
            return Arrays.copyOf(arr, n << 1);
        }
        final LinkedHashMap<String, MutableStat.StatMod> map = asOverflowMap();
        final Object[] out = new Object[map.size() << 1];
        int i = 0;
        for (final Entry<String, MutableStat.StatMod> entry : map.entrySet()) {
            out[i++] = entry.getKey();
            out[i++] = entry.getValue();
        }
        return out;
    }

    @Override
    public void forEach(final BiConsumer<? super String, ? super MutableStat.StatMod> action) {
        CompactStatModMapViews.forEach(this, action);
    }

    @Override
    public Set<String> keySet() {
        return CompactStatModMapViews.keySet(this);
    }

    @Override
    public Collection<MutableStat.StatMod> values() {
        return CompactStatModMapViews.values(this);
    }

    @Override
    public Set<Entry<String, MutableStat.StatMod>> entrySet() {
        return CompactStatModMapViews.entrySet(this);
    }

    @Override
    public boolean equals(final Object obj) {
        return CompactStatModMapViews.equals(this, obj);
    }

    @Override
    public int hashCode() {
        return CompactStatModMapViews.hashCode(this);
    }

    @Override
    public String toString() {
        return CompactStatModMapViews.toString(this);
    }

    void removeArrayEntryAt(final Object[] arr, final int n, final int idx) {
        final int newSize = n - 1;
        final int tail = (newSize << 1) - idx;
        if (tail > 0) {
            System.arraycopy(arr, idx + 2, arr, idx, tail);
        }
        final int lastPos = newSize << 1;
        arr[lastPos] = null;
        arr[lastPos + 1] = null;
        size = newSize;
        if (newSize == 1) {
            primary = maskNullKey((String) arr[0]);
            singleValue = arr[1];
        }
    }

    void removeBySlotIndex(final int entryIndex) {
        final int n = size;
        if (n == 1) {
            primary = null;
            singleValue = null;
            size = 0;
            return;
        }
        if (primary instanceof Object[] arr) {
            removeArrayEntryAt(arr, n, entryIndex << 1);
        }
    }

    String keyAt(final int entryIndex) {
        if (size == 1) {
            return unmaskNullKey(primary);
        }
        return (String) ((Object[]) primary)[entryIndex << 1];
    }

    MutableStat.StatMod valueAt(final int entryIndex) {
        if (size == 1) {
            return (MutableStat.StatMod) singleValue;
        }
        return (MutableStat.StatMod) ((Object[]) primary)[(entryIndex << 1) + 1];
    }

    MutableStat.StatMod setValueAt(final int entryIndex, final MutableStat.StatMod newValue) {
        if (size == 1) {
            final MutableStat.StatMod prev = (MutableStat.StatMod) singleValue;
            singleValue = newValue;
            return prev;
        }
        final Object[] arr = (Object[]) primary;
        final int valPos = (entryIndex << 1) + 1;
        final MutableStat.StatMod prev = (MutableStat.StatMod) arr[valPos];
        arr[valPos] = newValue;
        return prev;
    }

    void syncAfterOverflowRemove(final LinkedHashMap<String, MutableStat.StatMod> map) {
        final int n = map.size();
        size = n;
        if (n == 0) {
            primary = null;
            singleValue = null;
        } else if (n == 1) {
            final Entry<String, MutableStat.StatMod> only = map.entrySet().iterator().next();
            primary = maskNullKey(only.getKey());
            singleValue = only.getValue();
        }
    }

    @SuppressWarnings("unchecked")
    LinkedHashMap<String, MutableStat.StatMod> asOverflowMap() {
        return (LinkedHashMap<String, MutableStat.StatMod>) primary;
    }

    private static final Object[] EMPTY_ARRAY = new Object[0];

    static Object maskNullKey(final String key) {
        return key == null ? NULL_KEY : key;
    }

    static String unmaskNullKey(final Object masked) {
        return masked == NULL_KEY ? null : (String) masked;
    }

    static boolean keyEquals(final String existing, final Object target) {
        return existing == target || (existing != null && existing.equals(target));
    }

    private static int indexOfKey(final Object[] arr, final int count, final Object key) {
        for (int i = 0, limit = count << 1; i < limit; i += 2) {
            if (keyEquals((String) arr[i], key)) {
                return i;
            }
        }
        return -1;
    }






}
