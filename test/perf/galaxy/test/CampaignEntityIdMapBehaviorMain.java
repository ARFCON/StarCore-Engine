package perf.galaxy.test;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignEngine;
import com.fs.util.container.repo.ObjectRepository;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import perf.galaxy.index.CampaignEntityIdMap;

/** Runs patched BaseLocation hooks under game flags and verifies CampaignEngine.idToEntity mirroring. */
public final class CampaignEntityIdMapBehaviorMain {
    private CampaignEntityIdMapBehaviorMain() {
    }

    public static void main(String[] args) throws Exception {
        Field instanceField = CampaignEngine.class.getDeclaredField("instance");
        instanceField.setAccessible(true);
        instanceField.set(null, null);
        CampaignEntityIdMap.onAdd(entity("Pre"));
        check(instanceField.get(null) == null, "id-map update must not lazily create CampaignEngine");

        CampaignEngine engine = allocateEngine();
        Field idMapField = CampaignEngine.class.getDeclaredField("idToEntity");
        idMapField.setAccessible(true);
        Map<String, SectorEntityToken> map = new HashMap<String, SectorEntityToken>();
        idMapField.set(engine, map);
        instanceField.set(null, engine);

        BaseLocation location = allocateLocation();
        SectorEntityToken alpha = entity("Alpha");
        location.addObject(alpha);
        check(map.get("Alpha") == alpha, "BaseLocation add hook must update CampaignEngine id map");
        location.removeObject(alpha);
        check(map.get("Alpha") == null, "BaseLocation remove hook must clear CampaignEngine id map");
        System.out.println("CAMPAIGN_ID_MAP_BEHAVIOR_OK");
    }

    private static CampaignEngine allocateEngine() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        return (CampaignEngine) allocate.invoke(unsafe, CampaignEngine.class);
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

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
