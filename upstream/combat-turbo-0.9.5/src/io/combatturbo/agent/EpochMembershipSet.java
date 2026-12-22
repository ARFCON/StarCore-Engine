/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.util.AbstractSet;
import java.util.Arrays;
import java.util.Collection;
import java.util.ConcurrentModificationException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.RandomAccess;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EpochMembershipSet
extends AbstractSet<Object> {
    private final Thread owner = Thread.currentThread();
    private Object[] keys = new Object[16];
    private int[] stamp = new int[16];
    private int[] hash = new int[16];
    private int[] touched = new int[16];
    private int epoch = 1;
    private int mask = 15;
    private int used;
    private int version;
    private boolean busy;

    public Set<Object> acquire() {
        if (Thread.currentThread() != this.owner || this.busy || this.used != 0) {
            return new HashSet<Object>();
        }
        if (++this.epoch <= 0) {
            Arrays.fill(this.stamp, 0);
            this.epoch = 1;
        }
        this.busy = true;
        return this;
    }

    public static void release(Set<?> set) {
        if (set instanceof EpochMembershipSet) {
            EpochMembershipSet epochMembershipSet = (EpochMembershipSet)set;
            if (Thread.currentThread() == epochMembershipSet.owner && epochMembershipSet.busy) {
                epochMembershipSet.clear();
                epochMembershipSet.busy = false;
            }
        }
    }

    private static int spread(Object object) {
        int n = object == null ? 0 : object.hashCode();
        return n ^ n >>> 16;
    }

    private int probe(Object object, int n) {
        int n2 = n & this.mask;
        while (this.stamp[n2] == this.epoch) {
            Object object2 = this.keys[n2];
            if (this.hash[n2] == n && (object == object2 || object != null && object.equals(object2))) {
                return n2;
            }
            n2 = n2 + 1 & this.mask;
        }
        return n2;
    }

    @Override
    public boolean add(Object object) {
        int n = EpochMembershipSet.spread(object);
        int n2 = this.probe(object, n);
        if (this.stamp[n2] == this.epoch) {
            return false;
        }
        if (this.used >= this.keys.length >>> 1) {
            this.grow();
            n2 = n & this.mask;
            while (this.stamp[n2] == this.epoch) {
                n2 = n2 + 1 & this.mask;
            }
        }
        this.keys[n2] = object;
        this.hash[n2] = n;
        this.stamp[n2] = this.epoch;
        this.touched[this.used++] = n2;
        ++this.version;
        return true;
    }

    private void grow() {
        int n = Math.multiplyExact(this.keys.length, 2);
        int n2 = n - 1;
        Object[] objectArray = new Object[n];
        int[] nArray = new int[n];
        int[] nArray2 = new int[n];
        int[] nArray3 = new int[n];
        for (int i = 0; i < this.used; ++i) {
            int n3 = this.touched[i];
            int n4 = this.hash[n3];
            int n5 = n4 & n2;
            while (nArray[n5] == this.epoch) {
                n5 = n5 + 1 & n2;
            }
            objectArray[n5] = this.keys[n3];
            nArray2[n5] = n4;
            nArray[n5] = this.epoch;
            nArray3[i] = n5;
        }
        this.keys = objectArray;
        this.stamp = nArray;
        this.hash = nArray2;
        this.touched = nArray3;
        this.mask = n2;
    }

    @Override
    public boolean contains(Object object) {
        return this.stamp[this.probe(object, EpochMembershipSet.spread(object))] == this.epoch;
    }

    @Override
    public int size() {
        return this.used;
    }

    @Override
    public void clear() {
        for (int i = 0; i < this.used; ++i) {
            int n = this.touched[i];
            this.keys[n] = null;
            this.stamp[n] = 0;
        }
        if (this.used != 0) {
            ++this.version;
        }
        this.used = 0;
    }

    @Override
    public boolean addAll(Collection<?> collection) {
        List list;
        if (collection instanceof List && (list = (List)collection) instanceof RandomAccess && !(list instanceof CopyOnWriteArrayList)) {
            boolean bl = false;
            int n = list.size();
            for (int i = 0; i < n; ++i) {
                bl |= this.add(list.get(i));
            }
            return bl;
        }
        return super.addAll(collection);
    }

    @Override
    public Iterator<Object> iterator() {
        final int n = this.version;
        return new Iterator<Object>(){
            int i;

            @Override
            public boolean hasNext() {
                return this.i < EpochMembershipSet.this.used;
            }

            @Override
            public Object next() {
                if (n != EpochMembershipSet.this.version) {
                    throw new ConcurrentModificationException();
                }
                if (!this.hasNext()) {
                    throw new NoSuchElementException();
                }
                return EpochMembershipSet.this.keys[EpochMembershipSet.this.touched[this.i++]];
            }
        };
    }
}

