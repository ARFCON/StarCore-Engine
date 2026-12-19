package perf.galaxy.test;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.util.container.repo.ObjectRepository;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import perf.galaxy.index.EntityLookup;
import perf.galaxy.index.StarSystemIndex;
import perf.galaxy.index.TagIndex;

/** Runs the patched BaseLocation against real game classes under the game's verification flags. */
public final class LocationIndexBehaviorMain {
    private LocationIndexBehaviorMain() {
    }

    public static void main(String[] args) throws Exception {
        BaseLocation location = allocateLocation();
        SectorEntityToken alpha = entity("Alpha");
        SectorEntityToken beta = entity("Beta");
        location.addObject(alpha);
        check(location.getEntityById("Alpha") == alpha, "exact lookup after rebuild");
        check(location.getEntityById("ALPHA") == alpha, "folded lookup after rebuild");
        location.addObject(beta);
        check(location.getEntityById("Beta") == beta, "incremental add hook");
        location.removeObject(alpha);
        check(location.getEntityById("Alpha") == null, "remove hook clears exact/folded entry");
        check(location.getEntityById("Beta") == beta, "unrelated entity remains");
        location.removeObject(beta);
        check(location.getEntityById("Beta") == null, "all entities removed");
        fallbackPath();
        randomizedOperations();
        starSystemShadow();
        tagQuery();
        System.out.println("INDEX_BEHAVIOR_OK");
        System.out.println("INDEX_SHADOW_MISMATCHES=" + EntityLookup.shadowMismatches());
        System.out.println("STAR_SYSTEM_SHADOW_MISMATCHES=" + StarSystemIndex.shadowMismatches());
        System.out.println("TAG_SHADOW_MISMATCHES=" + TagIndex.shadowMismatches());
    }

    private static void tagQuery() throws Exception {
        TagIndex.invalidateAll();
        BaseLocation location = allocateLocation();
        SectorEntityToken alpha = entityWithTags("Alpha", "planet");
        SectorEntityToken beta = entityWithTags("Beta", "fleet", "derelict");
        SectorEntityToken gamma = entityWithTags("Gamma", "planet", "derelict");
        location.addObject(alpha);
        location.addObject(beta);
        location.addObject(gamma);
        check(EntityLookup.containsInLocation(location, alpha),
                "containsInLocation must use repository membership");
        check(!EntityLookup.containsInLocation(location, null),
                "containsInLocation null entity must be false");
        List<SectorEntityToken> planets = location.getEntitiesWithTag("planet");
        check(planets.size() == 2 && planets.get(0) == alpha && planets.get(1) == gamma,
                "tag query order/content");
        check(location.getEntitiesWithTag("missing").isEmpty(), "missing tag must be empty");
        planets.clear();
        check(location.getEntitiesWithTag("planet").size() == 2,
                "tag query result must be an independent list");
        location.removeObject(alpha);
        check(!EntityLookup.containsInLocation(location, alpha),
                "containsInLocation false after remove");
        List<SectorEntityToken> remaining = location.getEntitiesWithTag("planet");
        check(remaining.size() == 1 && remaining.get(0) == gamma,
                "tag cache must be invalidated on remove");
        TagIndex.invalidateAll();
    }

    private static void starSystemShadow() {
        StarSystemIndex.invalidate();
        StarSystemAPI alpha = system(null, "Alpha");
        StarSystemAPI beta = system("UniqueBeta", "Ignored");
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        systems.add(alpha);
        systems.add(beta);
        check(StarSystemIndex.getStarSystem(systems, "alpha") == alpha,
                "star system base-name shadow lookup");
        check(StarSystemIndex.getStarSystem(systems, "uniquebeta") == beta,
                "star system id shadow lookup");
        check(StarSystemIndex.getStarSystem(systems, "missing") == null,
                "star system missing shadow lookup");
    }

    private static void randomizedOperations() throws Exception {
        BaseLocation location = allocateLocation();
        int entityCount = 120;
        SectorEntityToken[] entities = new SectorEntityToken[entityCount];
        boolean[] present = new boolean[entityCount];
        for (int i = 0; i < entityCount; i++) {
            entities[i] = entity("Entity" + i);
        }
        Random random = new Random(0x5EEDL);
        for (int step = 0; step < 5000; step++) {
            int slot = random.nextInt(entityCount);
            if (random.nextBoolean()) {
                if (!present[slot]) {
                    location.addObject(entities[slot]);
                    present[slot] = true;
                }
            } else if (present[slot]) {
                location.removeObject(entities[slot]);
                present[slot] = false;
            }
            int lookup = random.nextInt(entityCount);
            String id = random.nextBoolean() ? "Entity" + lookup : "ENTITY" + lookup;
            SectorEntityToken expected = present[lookup] ? entities[lookup] : null;
            check(location.getEntityById(id) == expected, "random lookup at step " + step);
        }
    }

    private static void fallbackPath() throws Exception {
        BaseLocation location = allocateLocation();
        SectorEntityToken first = entity("Alpha");
        SectorEntityToken second = entity("alpha");
        location.addObject(first);
        location.addObject(second);
        check(location.getEntityById("Alpha") == first, "fallback finds first lowered match");
        check(location.getEntityById("missing") == null, "fallback returns null on miss");
    }

    private static BaseLocation allocateLocation() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        BaseLocation location = (BaseLocation) allocate.invoke(unsafe, BaseLocation.class);
        Field objectsField = BaseLocation.class.getDeclaredField("objects");
        objectsField.setAccessible(true);
        objectsField.set(location, new ObjectRepository());
        return location;
    }

    private static SectorEntityToken entity(String id) {
        return (SectorEntityToken) Proxy.newProxyInstance(
                SectorEntityToken.class.getClassLoader(),
                new Class<?>[]{SectorEntityToken.class},
                (proxy, method, args) -> {
                    if ("getId".equals(method.getName())) {
                        return id;
                    }
                    if ("toString".equals(method.getName())) {
                        return "Entity(" + id + ")";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                });
    }

    private static SectorEntityToken entityWithTags(String id, String... tags) {
        List<String> tagList = Arrays.asList(tags);
        return (SectorEntityToken) Proxy.newProxyInstance(
                SectorEntityToken.class.getClassLoader(),
                new Class<?>[]{SectorEntityToken.class},
                (proxy, method, args) -> {
                    if ("getId".equals(method.getName())) {
                        return id;
                    }
                    if ("getTags".equals(method.getName())) {
                        return new ArrayList<String>(tagList);
                    }
                    if ("hasTag".equals(method.getName())) {
                        return tagList.contains(args[0]);
                    }
                    if ("toString".equals(method.getName())) {
                        return "TaggedEntity(" + id + ")";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                });
    }

    private static StarSystemAPI system(String uniqueId, String baseName) {
        return (StarSystemAPI) Proxy.newProxyInstance(
                StarSystemAPI.class.getClassLoader(),
                new Class<?>[]{StarSystemAPI.class},
                (proxy, method, args) -> {
                    if ("getOptionalUniqueId".equals(method.getName())) {
                        return uniqueId;
                    }
                    if ("getBaseName".equals(method.getName())) {
                        return baseName;
                    }
                    if ("toString".equals(method.getName())) {
                        return "System(" + uniqueId + "/" + baseName + ")";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                });
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
