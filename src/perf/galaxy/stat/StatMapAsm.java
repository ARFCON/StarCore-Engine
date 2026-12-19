package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

/** Shared ASM target/descriptor constants for the compact stat map transformer and its emitters. */
public final class StatMapAsm {
    public static final String MUTABLE_STAT = "com/fs/starfarer/api/combat/MutableStat";
    public static final String STAT_BONUS = "com/fs/starfarer/api/combat/StatBonus";
    public static final String MUTABLE_STAT_WITH_TEMP_MODS = "com/fs/starfarer/api/combat/MutableStatWithTempMods";
    public static final String STAT_MOD = "com/fs/starfarer/api/combat/MutableStat$StatMod";
    public static final String STAT_MOD_DESC = "L" + STAT_MOD + ";";
    public static final String STAT_MOD_TYPE = "com/fs/starfarer/api/combat/MutableStat$StatModType";
    public static final String STAT_MOD_TYPE_DESC = "L" + STAT_MOD_TYPE + ";";
    public static final String TEMP_STAT_MOD = "com/fs/starfarer/api/combat/MutableStatWithTempMods$TemporaryStatMod";
    public static final String OWNER_IFACE = "perf/galaxy/stat/CompactStatMapOwner";
    public static final String OWNER_DESC = "L" + OWNER_IFACE + ";";
    public static final String MUTATION_BRIDGE_IFACE = "perf/galaxy/stat/StatMutationBridge";
    public static final String COMPACT_MAP = "perf/galaxy/stat/CompactStatModMap";
    public static final String COMPACT_MAP_DESC = "L" + COMPACT_MAP + ";";
    public static final String SYNC_MAP = "perf/galaxy/stat/SyncCompactStatModMap";
    public static final String SYNC_MAP_DESC = "L" + SYNC_MAP + ";";
    public static final String VIEW_MAP = "perf/galaxy/stat/CompactStatModHashMapView";
    public static final String LINKED_HASH_MAP = "java/util/LinkedHashMap";
    public static final String LINKED_HASH_MAP_DESC = "L" + LINKED_HASH_MAP + ";";
    public static final String HASH_MAP_DESC = "Ljava/util/HashMap;";
    public static final String STRING_DESC = "Ljava/lang/String;";
    public static final String OBJECT_DESC = "Ljava/lang/Object;";

    private StatMapAsm() {
    }
}
