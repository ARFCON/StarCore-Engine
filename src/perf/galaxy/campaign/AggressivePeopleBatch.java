package perf.galaxy.campaign;

import com.fs.starfarer.campaign.CampaignEngine;
import com.fs.starfarer.rpg.ImportantPeople;
import com.fs.starfarer.rpg.Person;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.batch.FrameBatch;
import perf.galaxy.batch.FrameStage;
import perf.galaxy.config.GalaxySettings;

/** Parallelizes ImportantPeople.advance Person.advance callbacks on workers; main keeps setAdvanced(false) order. */
public final class AggressivePeopleBatch {
    private static final Field PEOPLE = field(ImportantPeople.class, "people");
    private static final Field PERSON = personField();
    private static final ThreadLocal<PeopleScratch> SCRATCH = ThreadLocal.withInitial(PeopleScratch::new);

    private static final class PeopleScratch {
        final ArrayList<Person> jobs = new ArrayList<Person>(32);
        final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    }

    private static volatile boolean cachedEnabled;
    private static volatile long cachedAt;

    private AggressivePeopleBatch() { }

    public static boolean enabled() {
        if (!AggressiveFleetBatch.enabled() || BatchDiagnostics.isTripped(BatchPhase.PEOPLE)) {
            cachedEnabled = false;
            cachedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveManagerParallel");
        if (override != null) {
            cachedEnabled = Boolean.parseBoolean(override.trim());
            cachedAt = System.currentTimeMillis();
            return cachedEnabled;
        }
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        cachedEnabled = GalaxySettings.getBoolean("aggressiveManagerParallel", true);
        return cachedEnabled;
    }

    public static boolean skipIfPreAdvanced(final Object person) {
        return FrameBatch.skipPreAdvanced(BatchPhase.PEOPLE, person);
    }

    public static void preAdvance(final ImportantPeople people, final float dt) {
        FrameBatch.clearGate(BatchPhase.PEOPLE);
        if (!enabled() || people == null || PEOPLE == null || PERSON == null) return;
        CampaignEngine engine = CampaignEngine.getInstance();
        if (engine == null || engine.isPaused()) return;
        float days = engine.getClock().convertToDays(dt);
        PeopleScratch scratch = SCRATCH.get();
        scratch.jobs.clear(); scratch.seen.clear();
        List<Person> jobs = scratch.jobs;
        Set<Object> seen = scratch.seen;
        try {
            List<?> data = (List<?>) PEOPLE.get(people);
            if (data == null) return;
            for (Object item : data) {
                Object person = PERSON.get(item);
                if (person instanceof Person && !((Person) person).isAdvanced()
                        && CompatRuntime.isParallelItemAllowed("campaign.people", person, person.getClass().getName())
                        && seen.add(person)) jobs.add((Person) person);
            }
        } catch (Throwable ignored) { return; }
        if (!jobs.isEmpty()) {
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.PEOPLE, jobs, index -> jobs.get(index).advance(days));
            FrameBatch.commitPeople();
        }
    }

    private static Field personField() {
        try { return field(Class.forName("com.fs.starfarer.rpg.ImportantPeople$PersonData"), "person"); }
        catch (Throwable failure) { return null; }
    }

    private static Field field(final Class<?> type, final String name) {
        try { Field field = type.getDeclaredField(name); field.setAccessible(true); return field; }
        catch (Throwable failure) { return null; }
    }
}
