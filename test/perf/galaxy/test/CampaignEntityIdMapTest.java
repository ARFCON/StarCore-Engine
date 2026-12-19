package perf.galaxy.test;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import perf.galaxy.index.CampaignEntityIdMap;

public final class CampaignEntityIdMapTest {
    private CampaignEntityIdMapTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("campaign id map: add and remove", CampaignEntityIdMapTest::addRemove);
        runner.run("campaign id map: ignores non-entities and null", CampaignEntityIdMapTest::ignoresInvalid);
    }

    private static void addRemove() {
        Map<String, SectorEntityToken> map = new HashMap<String, SectorEntityToken>();
        SectorEntityToken first = entity("Alpha");
        SectorEntityToken replacement = entity("Alpha");
        SectorEntityToken beta = entity("Beta");
        CampaignEntityIdMap.apply(map, first, true);
        check(map.get("Alpha") == first, "add");
        CampaignEntityIdMap.apply(map, beta, true);
        check(map.get("Beta") == beta, "second add");
        CampaignEntityIdMap.apply(map, replacement, true);
        check(map.get("Alpha") == replacement, "same-id replacement");
        CampaignEntityIdMap.apply(map, first, false);
        check(map.get("Alpha") == replacement, "stale remove must not delete replacement");
        CampaignEntityIdMap.apply(map, replacement, false);
        check(!map.containsKey("Alpha"), "matching remove");
        check(map.get("Beta") == beta, "unrelated entry must stay");
    }

    private static void ignoresInvalid() {
        Map<String, SectorEntityToken> map = new HashMap<String, SectorEntityToken>();
        CampaignEntityIdMap.apply(null, entity("Alpha"), true);
        CampaignEntityIdMap.apply(map, "not-an-entity", true);
        CampaignEntityIdMap.apply(map, null, true);
        check(map.isEmpty(), "invalid updates must be ignored");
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
