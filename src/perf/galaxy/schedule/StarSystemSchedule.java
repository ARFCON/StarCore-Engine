package perf.galaxy.schedule;

import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignEngine;
import com.fs.starfarer.campaign.StarSystem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import perf.galaxy.campaign.AggressiveFleetBatch;
import perf.galaxy.campaign.AggressiveMarketBatch;
import perf.galaxy.campaign.AggressiveEntityBatch;
import perf.galaxy.batch.FrameBatch;

/** Replaces the normal-path full star-system scan with a 60-slot due scheduler. */
public final class StarSystemSchedule {
    private static final int PERIOD = 60;
    private static final WeakHashMap<CampaignEngine, State> STATES = new WeakHashMap<CampaignEngine, State>();
    private static Field starSystemsField;
    private static Field frameField;
    private static MethodHandle advanceEvenIfPausedMethod;
    private static MethodHandle advanceMethod;
    private static boolean initialized;

    private StarSystemSchedule() {
    }

    public static void advance(CampaignEngine engine, float frameTime, Object newArg) {
        ensureInitialized();
        try {
            List<StarSystem> systems = starSystems(engine);
            long frame = frameField.getLong(engine);
            BaseLocation current = engine.getCurrentLocation();
            State state = state(engine);
            clearPrevious(state, current, systems);
            List<BaseLocation> due = state.due;
            due.clear();
            int start = startIndex(frame);
            for (int index = start; index < systems.size(); index += PERIOD) {
                BaseLocation location = systems.get(index);
                if (location == current) continue;
                location.setActiveThisFrame(true);
                due.add(location);
            }
            for (BaseLocation location : due) invoke(advanceEvenIfPausedMethod, location, frameTime * PERIOD, newArg);
            boolean unpaused = !engine.isPaused();
            if (unpaused) AggressiveFleetBatch.preAdvanceDue(due, frameTime * PERIOD);
            if (unpaused) AggressiveMarketBatch.preAdvanceDueLocationsAuto(due, frameTime * PERIOD);
            if (unpaused) AggressiveEntityBatch.preAdvanceDueLocations(due, frameTime * PERIOD);
            if (unpaused) FrameBatch.commitDueLocations();
            try {
                if (unpaused) for (BaseLocation location : due) invoke(advanceMethod, location, frameTime * PERIOD, null);
            } finally {
                if (unpaused) { AggressiveFleetBatch.finishDue(); AggressiveMarketBatch.finishDueAuto(); AggressiveEntityBatch.finishDueLocations(); }
            }
            state.due = due;
            state.current = current instanceof StarSystem ? current : null;
        } catch (Throwable failure) {
            if (failure instanceof RuntimeException) {
                throw (RuntimeException) failure;
            }
            if (failure instanceof Error) {
                throw (Error) failure;
            }
            throw new IllegalStateException("star system schedule failed", failure);
        }
    }

    public static int startIndex(long frame) {
        int slot = (int) Math.floorMod(frame, (long) PERIOD);
        return (slot + PERIOD - 1) % PERIOD;
    }

    private static void clearPrevious(State state, BaseLocation current, List<StarSystem> systems) {
        if (!state.initialized) {
            for (StarSystem system : systems) {
                if (system != current) {
                    system.setActiveThisFrame(false);
                }
            }
            state.initialized = true;
            return;
        }
        for (BaseLocation location : state.due) {
            location.setActiveThisFrame(false);
        }
        state.due.clear();
        if (state.current != null && state.current != current) {
            state.current.setActiveThisFrame(false);
        }
    }

    private static List<StarSystem> starSystems(CampaignEngine engine) throws IllegalAccessException {
        @SuppressWarnings("unchecked")
        List<StarSystem> systems = (List<StarSystem>) starSystemsField.get(engine);
        return systems;
    }

    private static State state(CampaignEngine engine) {
        State state = STATES.get(engine);
        if (state == null) {
            state = new State();
            STATES.put(engine, state);
        }
        return state;
    }

    private static void invoke(MethodHandle method, BaseLocation location, float amount, Object arg) throws Throwable {
        method.invokeExact(location, amount, arg);
    }

    private static void ensureInitialized() {
        if (initialized) {
            return;
        }
        try {
            starSystemsField = accessibleField("starSystems");
            frameField = accessibleField("frame");
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            MethodType bridgeType = MethodType.methodType(void.class, float.class, Object.class);
            advanceEvenIfPausedMethod = lookup.findVirtual(BaseLocation.class, "perfAdvanceEvenIfPaused", bridgeType);
            advanceMethod = lookup.findVirtual(BaseLocation.class, "perfAdvance", bridgeType);
            initialized = true;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("star system schedule handle initialization failed", failure);
        }
    }

    private static Field accessibleField(String name) throws NoSuchFieldException {
        Field field = CampaignEngine.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static final class State {
        private boolean initialized;
        private List<BaseLocation> due = new ArrayList<BaseLocation>();
        private BaseLocation current;
    }
}
