/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class DeployedMemberIndexSet
extends LinkedHashSet<Object> {
    private static final long serialVersionUID = 1L;
    private transient IdentityHashMap<Object, Object> byShip;
    private transient IdentityHashMap<Object, Object> byWing;
    private transient int modVersion;
    private transient int indexedVersion = -1;
    private transient int indexedSize;
    private transient Object monitor = this;

    public static Set<Object> newSet() {
        return new DeployedMemberIndexSet();
    }

    public static Set<Object> newSet(Object object) {
        DeployedMemberIndexSet deployedMemberIndexSet = new DeployedMemberIndexSet();
        deployedMemberIndexSet.monitor = Objects.requireNonNull(object);
        return deployedMemberIndexSet;
    }

    public void addFirst(Object object) {
        this.sequencedAdd(true, object);
    }

    public void addLast(Object object) {
        this.sequencedAdd(false, object);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void sequencedAdd(boolean bl, Object object) {
        Object object2 = this.monitor;
        synchronized (object2) {
            try {
                (bl ? Sequenced.FIRST_ADD : Sequenced.LAST_ADD).invokeExact(this, object);
            }
            catch (Error | RuntimeException throwable) {
                throw throwable;
            }
            catch (Throwable throwable) {
                throw new AssertionError((Object)throwable);
            }
            this.invalidate();
        }
    }

    public Object removeFirst() {
        return this.sequencedRemove(true);
    }

    public Object removeLast() {
        return this.sequencedRemove(false);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private Object sequencedRemove(boolean bl) {
        Object object = this.monitor;
        synchronized (object) {
            Object object2;
            try {
                object2 = (bl ? Sequenced.FIRST_REMOVE : Sequenced.LAST_REMOVE).invokeExact(this);
            }
            catch (Error | RuntimeException throwable) {
                throw throwable;
            }
            catch (Throwable throwable) {
                throw new AssertionError((Object)throwable);
            }
            this.invalidate();
            return object2;
        }
    }

    private void invalidate() {
        ++this.modVersion;
        this.discardIndex();
    }

    private void discardIndex() {
        this.indexedVersion = ~this.modVersion;
        if (this.byShip != null && !this.byShip.isEmpty()) {
            this.byShip.clear();
        }
        if (this.byWing != null && !this.byWing.isEmpty()) {
            this.byWing.clear();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean add(Object object) {
        Object object2 = this.monitor;
        synchronized (object2) {
            boolean bl = super.add(object);
            if (bl) {
                this.invalidate();
            }
            return bl;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean remove(Object object) {
        Object object2 = this.monitor;
        synchronized (object2) {
            boolean bl = super.remove(object);
            if (bl) {
                this.invalidate();
            }
            return bl;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void clear() {
        Object object = this.monitor;
        synchronized (object) {
            if (!this.isEmpty()) {
                super.clear();
                this.invalidate();
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean removeIf(Predicate<? super Object> predicate) {
        Object object = this.monitor;
        synchronized (object) {
            return super.removeIf(predicate);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean addAll(Collection<?> collection) {
        Object object = this.monitor;
        synchronized (object) {
            return super.addAll(collection);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean removeAll(Collection<?> collection) {
        Object object = this.monitor;
        synchronized (object) {
            return super.removeAll(collection);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean retainAll(Collection<?> collection) {
        Object object = this.monitor;
        synchronized (object) {
            return super.retainAll(collection);
        }
    }

    @Override
    public Iterator<Object> iterator() {
        final Iterator iterator = super.iterator();
        return new Iterator<Object>(){

            @Override
            public boolean hasNext() {
                return iterator.hasNext();
            }

            @Override
            public Object next() {
                return iterator.next();
            }

            /*
             * WARNING - Removed try catching itself - possible behaviour change.
             */
            @Override
            public void remove() {
                Object object = DeployedMemberIndexSet.this.monitor;
                synchronized (object) {
                    iterator.remove();
                    DeployedMemberIndexSet.this.invalidate();
                }
            }

            @Override
            public void forEachRemaining(Consumer<? super Object> consumer) {
                iterator.forEachRemaining(consumer);
            }
        };
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public Object clone() {
        Object object = this.monitor;
        synchronized (object) {
            DeployedMemberIndexSet deployedMemberIndexSet = (DeployedMemberIndexSet)super.clone();
            deployedMemberIndexSet.indexedVersion = ~deployedMemberIndexSet.modVersion;
            deployedMemberIndexSet.monitor = deployedMemberIndexSet;
            deployedMemberIndexSet.byShip = null;
            deployedMemberIndexSet.byWing = null;
            return deployedMemberIndexSet;
        }
    }

    private Object writeReplace() {
        return new LinkedHashSet<Object>(this);
    }

    public boolean needsRebuild() {
        return this.indexedVersion != this.modVersion || this.indexedSize != this.size();
    }

    public void beginRebuild() {
        this.discardIndex();
        if (this.byShip == null) {
            this.byShip = new IdentityHashMap();
        }
        if (this.byWing == null) {
            this.byWing = new IdentityHashMap();
        }
    }

    public void indexEntry(Object object, Object object2, Object object3) {
        if (object2 != null) {
            this.byShip.putIfAbsent(object2, object);
        }
        this.byWing.putIfAbsent(object3, object);
    }

    public void finishRebuild() {
        this.indexedSize = this.size();
        this.indexedVersion = this.modVersion;
    }

    public Object lookupShip(Object object) {
        return this.byShip.get(object);
    }

    public Object lookupWing(Object object) {
        return this.byWing.get(object);
    }

    private static final class Sequenced {
        static final MethodHandle FIRST_ADD = Sequenced.method("addFirst", Void.TYPE, Object.class);
        static final MethodHandle LAST_ADD = Sequenced.method("addLast", Void.TYPE, Object.class);
        static final MethodHandle FIRST_REMOVE = Sequenced.method("removeFirst", Object.class, new Class[0]);
        static final MethodHandle LAST_REMOVE = Sequenced.method("removeLast", Object.class, new Class[0]);

        private Sequenced() {
        }

        private static MethodHandle method(String string, Class<?> clazz, Class<?> ... classArray) {
            try {
                return MethodHandles.privateLookupIn(DeployedMemberIndexSet.class, MethodHandles.lookup()).findSpecial(LinkedHashSet.class, string, MethodType.methodType(clazz, classArray), DeployedMemberIndexSet.class);
            }
            catch (ReflectiveOperationException reflectiveOperationException) {
                throw new ExceptionInInitializerError(reflectiveOperationException);
            }
        }
    }
}

