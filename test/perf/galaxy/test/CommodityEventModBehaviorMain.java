package perf.galaxy.test;

import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.campaign.econ.CommodityOnMarket;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Runs patched CommodityOnMarket.reapplyEventMod with minimal eMod state. */
public final class CommodityEventModBehaviorMain {
    private CommodityEventModBehaviorMain() {
    }

    public static void main(String[] args) throws Exception {
        CommodityOnMarket commodity = allocateCommodity();
        MutableStatWithTempMods available = new MutableStatWithTempMods(100f);
        available.modifyFlat("eMod", 5f, "test");
        setField(commodity, "available", available);
        setField(commodity, "tradeMod", new MutableStatWithTempMods(0f));
        setField(commodity, "tradeModPlus", new MutableStatWithTempMods(0f));
        setField(commodity, "tradeModMinus", new MutableStatWithTempMods(0f));
        check(available.getFlatMods().containsKey("eMod"), "setup eMod missing");
        commodity.reapplyEventMod();
        check(!available.getFlatMods().containsKey("eMod"), "eMod should be removed");
        check(!getBooleanField(commodity, "perfHasEMod"), "perfHasEMod should be false");
        commodity.reapplyEventMod();
        check(!available.getFlatMods().containsKey("eMod"), "second call changed eMod state");
        System.out.println("COMMODITY_BEHAVIOR_OK");
    }

    private static CommodityOnMarket allocateCommodity() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        Method allocate = unsafeClass.getMethod("allocateInstance", Class.class);
        return (CommodityOnMarket) allocate.invoke(unsafe, CommodityOnMarket.class);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static boolean getBooleanField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getBoolean(target);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
