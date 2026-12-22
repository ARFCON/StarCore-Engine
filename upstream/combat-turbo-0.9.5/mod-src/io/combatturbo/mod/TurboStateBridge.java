/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.fs.starfarer.api.Global
 */
package io.combatturbo.mod;

import com.fs.starfarer.api.Global;
import java.io.IOException;
import java.io.StringReader;
import java.util.Properties;
import java.util.logging.Logger;

final class TurboStateBridge {
    static final String USER_CONFIG_COMMON_NAME = "combat_turbo_user.properties";
    static final String USER_CONFIG_DISPLAY_PATH = "saves/common/combat_turbo_user.properties.data";
    private static final String LOGGER_NAME = "starsector_combat_turbo";
    static final String[] COMBAT_CORE_LEGACY_KEYS = new String[]{"patch.collision-grid.enabled", "patch.listener-range-fastpath.enabled", "patch.ship-advance-empty-modules-guard.enabled", "patch.repo-getlist-cache.enabled"};
    static final String[] COMBAT_CORE_KEYS = new String[]{"patch.fow-reveal-zero-alloc", "patch.fow-engine-cache", "patch.ship-advance-commands-fastpath", "patch.ai-incoming-threat-nocopy", "patch.ai-threat-eval-fastloop", "patch.fleet-manager-deployed-index", "patch.attack-ai-fastpath", "patch.tesselator-bounds-cache", "patch.damage-color-cache", "patch.entities-a-no-boxing", "patch.task-manager-readonly-view"};
    static final String[] AI_KEYS = new String[]{"patch.wave4-ai-parallel-loop", "patch.wave4-ai-guard-profiler", "patch.wave4-ai-guard-oo0o", "patch.wave4-ai-guard-attack-flag", "patch.wave4-ai-guard-bounds", "patch.wave4-ai-guard-mutable-stat", "patch.wave4-ai-guard-stat-bonus", "patch.wave4-ai-guard-ai-flags", "patch.wave4-ai-guard-ship-target", "patch.wave4-ai-guard-custom-data", "patch.wave4-ai-guard-timeout-map", "patch.wave4-ai-guard-dynamic-stats", "patch.wave4-ai-guard-behavior-commit", "patch.fighter-ai-target-wing-fastpath", "patch.fighter-ai-returning-race-guard", "patch.fighter-ai-leader-threat-snapshot", "patch.fighter-ai-missile-squad-cache"};
    static final String[] CAMPAIGN_CORE_KEYS = new String[]{"patch.campaign-market-fastpath", "patch.campaign-entity-scripts-empty-guard", "patch.campaign-memory-empty-guard"};
    static final String MOD_PROFILER_KEY = "patch.mod-profiler";

    private TurboStateBridge() {
    }

    static Status readStatus() {
        boolean bl = TurboStateBridge.readBool("io.combatturbo.active", false);
        String string = TurboStateBridge.readStr("io.combatturbo.version", "");
        String string2 = TurboStateBridge.readStr("io.combatturbo.inactiveReason", "not loaded by launcher");
        String string3 = TurboStateBridge.readStr("io.combatturbo.configWarning", "");
        String string4 = TurboStateBridge.readStr("io.combatturbo.counts", "");
        int n = TurboStateBridge.parseCount(string4, "applied");
        int n2 = TurboStateBridge.parseCount(string4, "disabled");
        int n3 = TurboStateBridge.parseCount(string4, "waiting");
        int n4 = TurboStateBridge.parseCount(string4, "skipped");
        int n5 = TurboStateBridge.parseCount(string4, "failed");
        boolean bl2 = TurboStateBridge.readBool("io.combatturbo.userConfigLoaded", false);
        String string5 = TurboStateBridge.readStr("io.combatturbo.userConfigPath", USER_CONFIG_DISPLAY_PATH);
        boolean bl3 = TurboStateBridge.readBool("io.combatturbo.ai.requested", false);
        int n6 = TurboStateBridge.parseInt(TurboStateBridge.readStr("io.combatturbo.ai.workers", "0"), 0);
        boolean bl4 = TurboStateBridge.readBool("io.combatturbo.ai.paused", false);
        int n7 = TurboStateBridge.parseInt(TurboStateBridge.readStr("io.combatturbo.ai.trippedCount", "0"), 0);
        String string6 = TurboStateBridge.readStr("io.combatturbo.ai.lastTrip", "");
        String string7 = TurboStateBridge.readStr("io.combatturbo.snapshot", "{}");
        boolean bl5 = TurboStateBridge.readBool("io.combatturbo.cflhStrictDotted", false);
        return new Status(bl, string, string2, string3, n, n2, n3, n4, n5, bl2, string5, bl3, n6, bl4, n7, string6, string7, bl5);
    }

    static UserPrefs loadUserPrefs() {
        try {
            if (!Global.getSettings().fileExistsInCommon(USER_CONFIG_COMMON_NAME)) {
                return UserPrefs.defaults();
            }
            String string = Global.getSettings().readTextFileFromCommon(USER_CONFIG_COMMON_NAME);
            if (string == null || string.isBlank()) {
                return UserPrefs.defaults();
            }
            Properties properties = new Properties();
            properties.load(new StringReader(string));
            boolean bl = TurboStateBridge.getBool(properties, "enabled", true);
            boolean bl2 = TurboStateBridge.getBool(properties, "patch.wave4-ai-parallel-loop", true);
            boolean bl3 = TurboStateBridge.getBool(properties, "patch.collision-grid.enabled", true) || TurboStateBridge.getBool(properties, "patch.fow-reveal-zero-alloc", true) || TurboStateBridge.getBool(properties, "patch.tesselator-bounds-cache", true);
            boolean bl4 = TurboStateBridge.getBool(properties, "patch.campaign-market-fastpath", true) || TurboStateBridge.getBool(properties, "patch.campaign-entity-scripts-empty-guard", true) || TurboStateBridge.getBool(properties, "patch.campaign-memory-empty-guard", true);
            boolean bl5 = TurboStateBridge.getBool(properties, MOD_PROFILER_KEY, false);
            return new UserPrefs(bl, bl2, bl3, bl4, bl5);
        }
        catch (IOException | LinkageError | RuntimeException throwable) {
            try {
                Global.getLogger(TurboStateBridge.class).warn((Object)("Failed to read user prefs from common: " + String.valueOf(throwable)));
            }
            catch (LinkageError | RuntimeException throwable2) {
                // empty catch block
            }
            return UserPrefs.defaults();
        }
    }

    static boolean saveUserPrefs(UserPrefs userPrefs) {
        StringBuilder stringBuilder = new StringBuilder(1024);
        stringBuilder.append("# Starsector Combat Turbo user overrides (written by in-game hotkey panel)\n");
        stringBuilder.append("# Delete this file or click Reset in-game to restore built-in defaults.\n");
        stringBuilder.append("# Changes take effect after restarting Starsector.\n");
        stringBuilder.append("enabled=").append(userPrefs.masterEnabled).append('\n');
        stringBuilder.append('\n');
        stringBuilder.append("# Multi-core vanilla combat AI scheduler and required guards\n");
        for (String string : AI_KEYS) {
            stringBuilder.append(string).append('=').append(userPrefs.aiParallelEnabled).append('\n');
        }
        stringBuilder.append('\n');
        stringBuilder.append("# Core combat optimizations (15 default-on patches)\n");
        for (String string : COMBAT_CORE_LEGACY_KEYS) {
            stringBuilder.append(string).append('=').append(userPrefs.combatCoreEnabled).append('\n');
        }
        for (String string : COMBAT_CORE_KEYS) {
            stringBuilder.append(string).append('=').append(userPrefs.combatCoreEnabled).append('\n');
        }
        stringBuilder.append('\n');
        stringBuilder.append("# Core campaign allocation optimizations (3 default-on patches)\n");
        for (String string : CAMPAIGN_CORE_KEYS) {
            stringBuilder.append(string).append('=').append(userPrefs.campaignCoreEnabled).append('\n');
        }
        stringBuilder.append('\n');
        stringBuilder.append("# Mod profiler (0.98a-RC8 only; skipped on 0.98.5a-RC10; default off)\n");
        stringBuilder.append(MOD_PROFILER_KEY).append('=').append(userPrefs.diagnosticsEnabled).append('\n');
        try {
            Global.getSettings().writeTextFileToCommon(USER_CONFIG_COMMON_NAME, stringBuilder.toString());
            return true;
        }
        catch (IOException | LinkageError | RuntimeException throwable) {
            try {
                Global.getLogger(TurboStateBridge.class).warn((Object)("Failed to write user prefs to common: " + String.valueOf(throwable)));
            }
            catch (LinkageError | RuntimeException throwable2) {
                // empty catch block
            }
            return false;
        }
    }

    static UserPrefs resetUserPrefs() {
        try {
            if (Global.getSettings().fileExistsInCommon(USER_CONFIG_COMMON_NAME)) {
                Global.getSettings().deleteTextFileFromCommon(USER_CONFIG_COMMON_NAME);
            }
        }
        catch (LinkageError | RuntimeException throwable) {
            try {
                Global.getLogger(TurboStateBridge.class).warn((Object)("Failed to delete user prefs from common: " + String.valueOf(throwable)));
            }
            catch (LinkageError | RuntimeException throwable2) {
                // empty catch block
            }
        }
        return UserPrefs.defaults();
    }

    static void setAiLivePaused(boolean bl) {
        Logger.getLogger(LOGGER_NAME).info("Combat Turbo CMD: AI_PAUSE=" + bl);
    }

    static void dumpDiagnostics() {
        Logger.getLogger(LOGGER_NAME).info("Combat Turbo CMD: DUMP_DIAGNOSTICS");
        try {
            Status status = TurboStateBridge.readStatus();
            String string = "Combat Turbo diagnostics: active=" + status.active + " version=" + status.version + " applied=" + status.applied + " disabled=" + status.disabled + " skipped=" + status.skipped + " failed=" + status.failed + " aiRequested=" + status.aiRequested + " aiWorkers=" + status.aiWorkers + " aiPaused=" + status.aiPaused + " aiTripped=" + status.aiTrippedCount + " userConfigLoaded=" + status.userConfigLoaded;
            Global.getLogger(TurboStateBridge.class).info((Object)string);
        }
        catch (LinkageError | RuntimeException throwable) {
            // empty catch block
        }
    }

    static boolean isCjk() {
        try {
            return Global.getSettings().getBoolean("cjkMode");
        }
        catch (LinkageError | RuntimeException throwable) {
            return false;
        }
    }

    private static String readStr(String string, String string2) {
        try {
            String string3 = System.getProperty(string);
            return string3 == null ? string2 : string3;
        }
        catch (LinkageError | RuntimeException throwable) {
            return string2;
        }
    }

    private static boolean readBool(String string, boolean bl) {
        String string2 = TurboStateBridge.readStr(string, null);
        if (string2 == null) {
            return bl;
        }
        if (string2.equalsIgnoreCase("true")) {
            return true;
        }
        if (string2.equalsIgnoreCase("false")) {
            return false;
        }
        return bl;
    }

    private static boolean getBool(Properties properties, String string, boolean bl) {
        String string2 = properties.getProperty(string);
        if (string2 == null) {
            return bl;
        }
        String string3 = string2.trim();
        if (string3.equalsIgnoreCase("true")) {
            return true;
        }
        if (string3.equalsIgnoreCase("false")) {
            return false;
        }
        return bl;
    }

    private static int parseInt(String string, int n) {
        if (string == null || string.isBlank()) {
            return n;
        }
        try {
            return Integer.parseInt(string.trim());
        }
        catch (NumberFormatException numberFormatException) {
            return n;
        }
    }

    private static int parseCount(String string, String string2) {
        if (string == null || string.isBlank()) {
            return 0;
        }
        String string3 = string2 + "=";
        for (String string4 : string.split(",")) {
            String string5 = string4.trim();
            if (!string5.startsWith(string3)) continue;
            return TurboStateBridge.parseInt(string5.substring(string3.length()), 0);
        }
        return 0;
    }

    static final class Status {
        final boolean active;
        final String version;
        final String inactiveReason;
        final String configWarning;
        final int applied;
        final int disabled;
        final int waiting;
        final int skipped;
        final int failed;
        final boolean userConfigLoaded;
        final String userConfigPath;
        final boolean aiRequested;
        final int aiWorkers;
        final boolean aiPaused;
        final int aiTrippedCount;
        final String aiLastTrip;
        final String snapshot;
        final boolean cflhStrictDotted;

        Status(boolean bl, String string, String string2, String string3, int n, int n2, int n3, int n4, int n5, boolean bl2, String string4, boolean bl3, int n6, boolean bl4, int n7, String string5, String string6, boolean bl5) {
            this.active = bl;
            this.version = string;
            this.inactiveReason = string2;
            this.configWarning = string3;
            this.applied = n;
            this.disabled = n2;
            this.waiting = n3;
            this.skipped = n4;
            this.failed = n5;
            this.userConfigLoaded = bl2;
            this.userConfigPath = string4;
            this.aiRequested = bl3;
            this.aiWorkers = n6;
            this.aiPaused = bl4;
            this.aiTrippedCount = n7;
            this.aiLastTrip = string5;
            this.snapshot = string6;
            this.cflhStrictDotted = bl5;
        }
    }

    static final class UserPrefs {
        final boolean masterEnabled;
        final boolean aiParallelEnabled;
        final boolean combatCoreEnabled;
        final boolean campaignCoreEnabled;
        final boolean diagnosticsEnabled;

        UserPrefs(boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5) {
            this.masterEnabled = bl;
            this.aiParallelEnabled = bl2;
            this.combatCoreEnabled = bl3;
            this.campaignCoreEnabled = bl4;
            this.diagnosticsEnabled = bl5;
        }

        static UserPrefs defaults() {
            return new UserPrefs(true, true, true, true, false);
        }
    }
}

