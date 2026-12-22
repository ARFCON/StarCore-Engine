/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.ai.ParallelAiRuntime;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

public final class TurboRuntime {
    private static final ConcurrentMap<String, Entry> status = new ConcurrentHashMap<String, Entry>();
    private static final LongAdder samples = new LongAdder();
    private static final LongAdder nanos = new LongAdder();
    private static volatile boolean timing = false;
    private static final Logger MOD_LOGGER = Logger.getLogger("starsector_combat_turbo");
    private static boolean handlerInstalled;
    private static Path file;
    private static Level level;
    public static final List<String> WAVE4_REQUIRED_IDS;
    private static final Map<String, Map<String, Entry>> outcomes;

    private TurboRuntime() {
    }

    static synchronized void configure(Path path, String string, boolean bl) {
        file = path;
        timing = bl;
        try {
            level = Level.parse(string.trim().toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException illegalArgumentException) {
            level = Level.INFO;
            TurboRuntime.log(Level.WARNING, "Invalid log.level=" + string + "; using INFO");
        }
        if (!handlerInstalled) {
            handlerInstalled = true;
            MOD_LOGGER.addHandler(new Handler(){

                @Override
                public void publish(LogRecord logRecord) {
                    if (logRecord == null || logRecord.getMessage() == null) {
                        return;
                    }
                    String string = logRecord.getMessage();
                    if (string.equals("Combat Turbo CMD: AI_PAUSE=true")) {
                        ParallelAiRuntime.setLivePaused(true);
                        return;
                    }
                    if (string.equals("Combat Turbo CMD: AI_PAUSE=false")) {
                        ParallelAiRuntime.setLivePaused(false);
                        return;
                    }
                    if (string.equals("Combat Turbo CMD: DUMP_DIAGNOSTICS")) {
                        String string2 = "DIAGNOSTICS version=" + System.getProperty("io.combatturbo.version", "") + " active=" + System.getProperty("io.combatturbo.active", "false") + " counts=" + System.getProperty("io.combatturbo.counts", "") + " userConfigLoaded=" + System.getProperty("io.combatturbo.userConfigLoaded", "false") + " userConfigPath=" + System.getProperty("io.combatturbo.userConfigPath", "") + " aiRequested=" + System.getProperty("io.combatturbo.ai.requested", "false") + " aiWorkers=" + System.getProperty("io.combatturbo.ai.workers", "0") + " aiPaused=" + System.getProperty("io.combatturbo.ai.paused", "false") + " aiTrippedCount=" + System.getProperty("io.combatturbo.ai.trippedCount", "0") + " aiLastTrip=" + System.getProperty("io.combatturbo.ai.lastTrip", "") + " snapshot=" + TurboRuntime.snapshot();
                        TurboRuntime.log(Level.INFO, string2);
                        return;
                    }
                    if (string.startsWith("Combat Turbo") || string.startsWith("Patch summary:")) {
                        TurboRuntime.log(logRecord.getLevel(), string);
                    }
                }

                @Override
                public void flush() {
                }

                @Override
                public void close() {
                }
            });
        }
    }

    public static boolean timingEnabled() {
        return timing;
    }

    public static void sample(long l) {
        if (timing) {
            samples.increment();
            nanos.add(System.nanoTime() - l);
        }
    }

    public static long samples() {
        return samples.sum();
    }

    public static long totalNanos() {
        return nanos.sum();
    }

    public static Entry entry(String string) {
        return (Entry)status.get(string);
    }

    public static synchronized int count(State state) {
        int n = 0;
        for (Entry entry : status.values()) {
            if (entry.state() != state) continue;
            ++n;
        }
        return n;
    }

    public static synchronized int wave4RequiredOk() {
        int n = 0;
        for (String string : WAVE4_REQUIRED_IDS) {
            Entry entry = (Entry)status.get(string);
            if (entry == null || entry.state() != State.APPLIED) continue;
            ++n;
        }
        return n;
    }

    public static synchronized boolean replaceWave4RequiredId(String oldId, String newId) {
        int index = WAVE4_REQUIRED_IDS.indexOf(oldId);
        if (index >= 0) {
            WAVE4_REQUIRED_IDS.set(index, newId);
            return true;
        }
        return WAVE4_REQUIRED_IDS.contains(newId);
    }

    public static synchronized String patchSummary() {
        return "Patch summary: applied=" + TurboRuntime.count(State.APPLIED) + " disabled=" + TurboRuntime.count(State.DISABLED) + " skipped_structural=" + TurboRuntime.count(State.SKIPPED_STRUCTURAL) + " failed_verify=" + TurboRuntime.count(State.FAILED_VERIFY) + " required_ok=" + TurboRuntime.wave4RequiredOk() + "/" + WAVE4_REQUIRED_IDS.size();
    }

    public static synchronized String snapshot() {
        return String.valueOf(new TreeMap<String, Entry>(status)) + " targets=" + String.valueOf(outcomes);
    }

    static synchronized void resetForTests() {
        status.clear();
        outcomes.clear();
        for (String string : List.of("counts", "snapshot", "patchSummary")) {
            System.clearProperty("io.combatturbo." + string);
        }
    }

    static synchronized void report(String string2, State state, String string3, String string4, long l) {
        Entry entry2 = new Entry(state, string3, string4, l);
        if (string4.isEmpty()) {
            outcomes.remove(string2);
            status.put(string2, entry2);
        } else {
            Map<String, Entry> map = outcomes.computeIfAbsent(string2, key -> new TreeMap<String, Entry>());
            map.put(string4, entry2);
            Entry entry3 = map.values().stream().filter(entry -> entry.state() == State.FAILED_VERIFY).findFirst().orElseGet(() -> map.values().stream().filter(entry -> entry.state() == State.SKIPPED_STRUCTURAL).findFirst().orElse(entry2));
            status.put(string2, entry3);
        }
        int n = 0;
        int n2 = 0;
        int n3 = 0;
        int n4 = 0;
        int n5 = 0;
        for (Entry entry4 : status.values()) {
            switch (entry4.state().ordinal()) {
                case 1: {
                    ++n;
                    break;
                }
                case 2: {
                    ++n2;
                    break;
                }
                case 0: {
                    ++n3;
                    break;
                }
                case 3: {
                    ++n4;
                    break;
                }
                case 4: {
                    ++n5;
                }
            }
        }
        System.setProperty("io.combatturbo.counts", "applied=" + n + ",disabled=" + n2 + ",waiting=" + n3 + ",skipped=" + n4 + ",failed=" + n5);
        System.setProperty("io.combatturbo.snapshot", TurboRuntime.snapshot());
        System.setProperty("io.combatturbo.patchSummary", TurboRuntime.patchSummary());
        TurboRuntime.log(state == State.SKIPPED_STRUCTURAL || state == State.FAILED_VERIFY ? Level.WARNING : Level.INFO, string2 + " " + String.valueOf(entry2));
    }

    public static synchronized void log(Level level, String string) {
        boolean bl;
        boolean bl2 = bl = string.startsWith("Patch summary:") || string.startsWith("Wave 4 Dual-Lane scheduler:") || string.startsWith("CflhNameVerifierProbe:");
        if (!bl && level.intValue() < TurboRuntime.level.intValue()) {
            return;
        }
        String string2 = string.startsWith("Startup summary:") ? string : String.valueOf(Instant.now()) + " [combat-turbo] " + (String)(bl ? "" : String.valueOf(level) + " ") + string;
        try {
            if (file != null) {
                Path path = file.getParent();
                if (path != null) {
                    Files.createDirectories(path, new FileAttribute[0]);
                }
                Files.writeString(file, (CharSequence)(string2 + System.lineSeparator()), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                return;
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        System.err.println(string2);
    }

    static synchronized void logAlways(String string) {
        String string2 = String.valueOf(Instant.now()) + " [combat-turbo] INFO " + string;
        try {
            if (file != null) {
                Path path = file.getParent();
                if (path != null) {
                    Files.createDirectories(path, new FileAttribute[0]);
                }
                Files.writeString(file, (CharSequence)(string2 + System.lineSeparator()), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                return;
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        System.err.println(string2);
    }

    static {
        level = Level.INFO;
        WAVE4_REQUIRED_IDS = new ArrayList<String>(List.of("wave4-ai-guard-profiler", "wave4-ai-guard-oo0o", "wave4-ai-guard-attack-flag", "wave4-ai-guard-bounds", "wave4-ai-guard-mutable-stat", "wave4-ai-guard-stat-bonus", "collision-grid", "fleet-manager-deployed-index", "repo-getlist-cache", "wave4-ai-guard-ai-flags", "wave4-ai-guard-ship-target", "wave4-ai-guard-custom-data", "wave4-ai-guard-timeout-map", "wave4-ai-guard-dynamic-stats", "wave4-ai-guard-behavior-commit", "wave4-ai-parallel-loop"));
        outcomes = new TreeMap<String, Map<String, Entry>>();
    }

    public record Entry(State state, String reason, String target, long durationNanos) {
    }

    public static enum State {
        WAITING,
        APPLIED,
        DISABLED,
        SKIPPED_STRUCTURAL,
        FAILED_VERIFY;

    }
}
