/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public enum VersionProfile {
    RC8,
    RC10,
    UNKNOWN;

    private static final Map<ClassLoader, VersionProfile> CACHE;
    private static final ThreadLocal<VersionProfile> ACTIVE;
    private static final String ROOT = "com/fs/starfarer/combat/";

    private static boolean has(ClassLoader classLoader, String string) {
        return classLoader.getResource(ROOT + string + ".class") != null;
    }

    public static VersionProfile detect(ClassLoader classLoader) {
        if (classLoader == null) {
            return UNKNOWN;
        }
        VersionProfile versionProfile = CACHE.get(classLoader);
        if (versionProfile != null) {
            return versionProfile;
        }
        try {
            boolean bl;
            boolean bl2 = VersionProfile.has(classLoader, "new/T") && VersionProfile.has(classLoader, "O") && VersionProfile.has(classLoader, "ai/OO0O");
            boolean bl3 = bl = VersionProfile.has(classLoader, "new/S") && VersionProfile.has(classLoader, "while") && VersionProfile.has(classLoader, "ai/N");
            VersionProfile versionProfile2 = bl2 == bl ? UNKNOWN : (bl2 ? RC8 : RC10);
            CACHE.put(classLoader, versionProfile2);
            return versionProfile2;
        }
        catch (RuntimeException runtimeException) {
            return UNKNOWN;
        }
    }

    public boolean isRc10() {
        return this == RC10;
    }

    public static VersionProfile current() {
        VersionProfile versionProfile = ACTIVE.get();
        return versionProfile != null ? versionProfile : VersionProfile.detect(Thread.currentThread().getContextClassLoader());
    }

    public Scope enter() {
        VersionProfile versionProfile = ACTIVE.get();
        ACTIVE.set(this);
        return () -> {
            if (versionProfile == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(versionProfile);
            }
        };
    }

    static boolean sensitive(String string) {
        boolean bl;
        block23: {
            block22: {
                block21: {
                    if (string.startsWith("wave4-ai-") || string.startsWith("fighter-ai-")) break block21;
                    switch (string) {
                        case "ai-incoming-threat-nocopy": 
                        case "ai-threat-eval-fastloop": 
                        case "attack-ai-fastpath": 
                        case "fow-reveal-zero-alloc": 
                        case "fow-engine-cache": 
                        case "entities-a-no-boxing": 
                        case "task-manager-readonly-view": 
                        case "tesselator-bounds-cache": 
                        case "damage-color-cache": 
                        case "campaign-memory-empty-guard": 
                        case "campaign-pattern-cache": 
                        case "render-sprite-batch": 
                        case "render-engine-flame-batch": 
                        case "mod-profiler": 
                        case "campaign-reach-economy-cache": 
                        case "campaign-fleet-broadphase": {
                            break;
                        }
                        default: {
                            break block22;
                        }
                    }
                }
                bl = true;
                break block23;
            }
            bl = false;
        }
        return bl;
    }

    static {
        CACHE = Collections.synchronizedMap(new WeakHashMap());
        ACTIVE = new ThreadLocal();
    }

    public static interface Scope
    extends AutoCloseable {
        @Override
        public void close();
    }
}

