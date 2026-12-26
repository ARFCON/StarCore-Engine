package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.CampaignEngine;
import java.lang.reflect.Field;
import java.util.Map;

/**
 * Mirrors BaseLocation entity adds/removes into CampaignEngine.idToEntity, which is
 * otherwise rebuilt once and becomes stale for dynamically spawned entities.
 */
public final class CampaignEntityIdMap {
    private static final Field ID_TO_ENTITY = resolveField();
    private static final Field ENGINE_INSTANCE = resolveStaticField();

    private CampaignEntityIdMap() {
    }

    public static void onAdd(Object value) {
        update(value, true);
    }

    public static void onRemove(Object value) {
        update(value, false);
    }

    /** Directly applies the same update logic; used by tests. */
    public static void apply(Map<String, SectorEntityToken> map, Object value, boolean add) {
        if (map == null || !(value instanceof SectorEntityToken)) {
            return;
        }
        SectorEntityToken entity = (SectorEntityToken) value;
        synchronized (map) {
            if (add) {
                map.put(entity.getId(), entity);
            } else if (map.get(entity.getId()) == entity) {
                map.remove(entity.getId());
            }
        }
    }

    private static void update(Object value, boolean add) {
        if (!(value instanceof SectorEntityToken)) {
            return;
        }
        if (ID_TO_ENTITY == null) {
            return;
        }
        try {
            if (ENGINE_INSTANCE == null) {
                return;
            }
            Object engine = ENGINE_INSTANCE.get(null);
            if (engine == null) {
                return;
            }
            Object raw = ID_TO_ENTITY.get(engine);
            if (!(raw instanceof Map)) {
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, SectorEntityToken> map = (Map<String, SectorEntityToken>) raw;
            apply(map, value, add);
        } catch (Throwable ignored) {
            // Never let index maintenance break entity add/remove.
        }
    }

    private static Field resolveField() {
        try {
            Field field = CampaignEngine.class.getDeclaredField("idToEntity");
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field resolveStaticField() {
        try {
            Field field = CampaignEngine.class.getDeclaredField("instance");
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
