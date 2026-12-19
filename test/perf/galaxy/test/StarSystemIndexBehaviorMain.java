package perf.galaxy.test;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.campaign.CampaignEngine;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.index.StarSystemIndex;

/** Exercises the patched CampaignEngine.getStarSystem method directly under game flags. */
public final class StarSystemIndexBehaviorMain {
    private StarSystemIndexBehaviorMain() {
    }

    public static void main(String[] args) throws Exception {
        StarSystemIndex.invalidate();
        CampaignEngine engine = allocateEngine();
        List<StarSystemAPI> systems = new ArrayList<StarSystemAPI>();
        StarSystemAPI alpha = system(null, "Alpha");
        StarSystemAPI beta = system("UniqueBeta", "Ignored");
        StarSystemAPI duplicate = system(null, "ALPHA");
        systems.add(alpha);
        systems.add(beta);
        systems.add(duplicate);
        Field field = CampaignEngine.class.getDeclaredField("starSystems");
        field.setAccessible(true);
        field.set(engine, systems);
        check(engine.getStarSystem("alpha") == alpha, "base name lookup must be case-insensitive and first-wins");
        check(engine.getStarSystem("uniquebeta") == beta, "optional unique id lookup");
        check(engine.getStarSystem("ignored") == null, "base name must be ignored when unique id exists");
        check(engine.getStarSystem("missing") == null, "missing id");
        check(engine.getStarSystem(null) == null, "null id");
        System.out.println("STAR_SYSTEM_BEHAVIOR_OK");
        System.out.println("STAR_SYSTEM_REAL_MISMATCHES=" + StarSystemIndex.shadowMismatches());
    }

    private static CampaignEngine allocateEngine() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        return (CampaignEngine) allocate.invoke(unsafe, CampaignEngine.class);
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
