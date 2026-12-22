/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CommittedLoaders {
    private static final Object NULL_LOADER = new Object();
    private volatile List<Entry> entries = List.of();

    public void add(ClassLoader classLoader, String string) {
        this.update(classLoader, string, true);
    }

    public void remove(ClassLoader classLoader, String string) {
        this.update(classLoader, string, false);
    }

    private synchronized void update(ClassLoader classLoader, String string, boolean bl) {
        Object object = classLoader == null ? NULL_LOADER : classLoader;
        String string2 = string == null ? "" : string;
        ArrayList<Entry> arrayList = new ArrayList<Entry>(this.entries.size() + 1);
        boolean bl2 = false;
        for (Entry entry : this.entries) {
            Object t = entry.loader.get();
            if (t == null) continue;
            if (t != object) {
                arrayList.add(entry);
                continue;
            }
            bl2 = true;
            HashSet<String> hashSet = new HashSet<String>(entry.carriers);
            if (bl) {
                hashSet.add(string2);
            } else {
                hashSet.remove(string2);
            }
            if (hashSet.isEmpty()) continue;
            arrayList.add(new Entry(entry.loader, Set.copyOf(hashSet)));
        }
        if (bl && !bl2) {
            arrayList.add(new Entry(new WeakReference<Object>(object), Set.of(string2)));
        }
        this.entries = List.copyOf(arrayList);
    }

    public boolean contains(ClassLoader classLoader) {
        Object object = classLoader == null ? NULL_LOADER : classLoader;
        List<Entry> list = this.entries;
        for (int i = 0; i < list.size(); ++i) {
            if (list.get((int)i).loader.get() != object) continue;
            return true;
        }
        return false;
    }

    public boolean contains(ClassLoader classLoader, String string) {
        Object object = classLoader == null ? NULL_LOADER : classLoader;
        List<Entry> list = this.entries;
        for (int i = 0; i < list.size(); ++i) {
            Entry entry = list.get(i);
            if (entry.loader.get() != object) continue;
            return entry.carriers.contains(string == null ? "" : string);
        }
        return false;
    }

    public boolean any() {
        List<Entry> list = this.entries;
        for (int i = 0; i < list.size(); ++i) {
            if (list.get((int)i).loader.get() == null) continue;
            return true;
        }
        return false;
    }

    public synchronized void clearForTest() {
        this.entries = List.of();
    }

    private record Entry(WeakReference<Object> loader, Set<String> carriers) {
    }
}

