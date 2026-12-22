package perf.galaxy.compat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import perf.galaxy.api.BatchPolicy;
import perf.galaxy.api.CompatReport;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.ListenerPolicy;
import perf.galaxy.api.ParallelPolicy;
import perf.galaxy.api.PatchPolicy;
import perf.galaxy.api.RenderPolicy;

/**
 * Immutable frozen policy snapshot. All hot-path queries are plain field reads over immutable sets.
 * Runtime adapter faults produce a new snapshot via {@link #withDisabled(String, String)}; the old one
 * is never mutated and remains safe for any reader.
 */
final class CompatSnapshot {
    static final String ALL = "*";
    private static final List<String> ALL_STAGES = List.of("PEOPLE", "ECONOMY", "FACTION", "DUE_LOCATIONS",
            "CURRENT_LOCATION");
    private static final List<String> ALL_PHASES = List.of("PEOPLE", "MARKET", "COMMODITY", "FLEET", "ENTITY",
            "FACTION");

    final String mode;
    final List<String> registered;
    final List<String> failed;
    final List<String> conflicts;
    final Set<String> disabledOwners;
    final List<String> disabledEntries;
    final List<CompatContribution> contributions;

    final Map<String, String> featureYields;
    final Map<String, String> patchYields;
    final Map<String, String> patchDisabledBy;
    final Set<String> disablePatches;
    final Set<String> disableTransforms;
    final Set<String> parallelAllow;
    final Set<String> parallelDeny;
    final Set<String> parallelMainThread;
    final Set<String> batchDenyStages;
    final Set<String> batchDenyPhases;
    final Set<String> batchMainThread;
    final Set<String> renderDeny;
    final Set<String> renderAllow;
    final ListenerPolicy listenerPolicy;
    final int maxLanes;
    final boolean mergeMarketSuggestion;
    final List<String> yieldsLog;
    final boolean hasHooks;

    private CompatSnapshot(String mode, List<String> registered, List<String> failed, List<String> conflicts,
                           Set<String> disabledOwners, List<String> disabledEntries,
                           List<CompatContribution> contributions) {
        this.mode = mode;
        this.registered = List.copyOf(registered);
        this.failed = List.copyOf(failed);
        this.conflicts = List.copyOf(conflicts);
        this.disabledOwners = Collections.unmodifiableSet(new LinkedHashSet<String>(disabledOwners));
        this.disabledEntries = List.copyOf(disabledEntries);
        this.contributions = List.copyOf(contributions);

        Map<String, String> feat = new LinkedHashMap<String, String>();
        Map<String, String> patch = new LinkedHashMap<String, String>();
        Map<String, String> patchDisabled = new LinkedHashMap<String, String>();
        Set<String> pAllow = new LinkedHashSet<String>();
        Set<String> pDeny = new LinkedHashSet<String>();
        Set<String> pMain = new LinkedHashSet<String>();
        Set<String> bStages = new LinkedHashSet<String>();
        Set<String> bPhases = new LinkedHashSet<String>();
        Set<String> bMain = new LinkedHashSet<String>();
        Set<String> rDeny = new LinkedHashSet<String>();
        Set<String> rAllow = new LinkedHashSet<String>();
        Set<String> dPatch = new LinkedHashSet<String>();
        Set<String> dTrans = new LinkedHashSet<String>();
        ListenerPolicy lp = ListenerPolicy.DEFAULT;
        int lanes = 0;
        boolean merge = false;
        boolean hooks = false;
        for (CompatContribution c : contributions) {
            // JSON declarations and adapter policies share one conservative union.
            ParallelPolicy pp = c.parallel;
            if (pp != null) {
                pAllow.addAll(pp.allowClasses());
                pDeny.addAll(pp.denyClasses());
                pMain.addAll(pp.mainThreadOnly());
                if (severity(pp.listenerPolicy()) > severity(lp)) lp = pp.listenerPolicy();
                if (pp.maxLanes() > 0 && (lanes == 0 || pp.maxLanes() < lanes)) lanes = pp.maxLanes();
            }
            BatchPolicy bp = c.batch;
            if (bp != null) {
                bStages.addAll(bp.denyStages());
                bPhases.addAll(bp.denyPhases());
                bMain.addAll(bp.mainThreadClasses());
                if (Boolean.TRUE.equals(bp.mergeMarketPhases())) merge = true;
            }
            RenderPolicy rp = c.render;
            if (rp != null) {
                rDeny.addAll(rp.denyBatchClasses());
                rAllow.addAll(rp.allowBatchClasses());
                for (String feature : rp.yieldFeatures()) feat.putIfAbsent(feature, c.ownerId);
            }
            PatchPolicy xp = c.patch;
            if (xp != null) {
                dPatch.addAll(xp.disablePatches());
                for (String key : xp.disablePatches()) patchDisabled.putIfAbsent(key, c.ownerId);
                dTrans.addAll(xp.disableTransforms());
                for (String key : xp.yieldPatches()) patch.putIfAbsent(key, c.ownerId);
            }
            for (String feature : c.yields) feat.putIfAbsent(feature, c.ownerId);
            if (!c.adapter) {
                for (Map.Entry<String, String> e : c.patchYields.entrySet()) patch.putIfAbsent(e.getKey(), e.getValue());
            }
            if (c.adapter && c.hooks != null) {
                hooks |= c.hooks.parallel() != null || c.hooks.batch() != null
                        || c.hooks.render() != null || c.hooks.patch() != null;
            }
        }
        for (String key : dPatch) patch.remove(key);
        this.featureYields = Collections.unmodifiableMap(feat);
        this.patchYields = Collections.unmodifiableMap(patch);
        this.patchDisabledBy = Collections.unmodifiableMap(patchDisabled);
        this.disablePatches = Collections.unmodifiableSet(dPatch);
        this.disableTransforms = Collections.unmodifiableSet(dTrans);
        this.parallelAllow = Collections.unmodifiableSet(pAllow);
        this.parallelDeny = Collections.unmodifiableSet(pDeny);
        this.parallelMainThread = Collections.unmodifiableSet(pMain);
        this.batchDenyStages = Collections.unmodifiableSet(bStages);
        this.batchDenyPhases = Collections.unmodifiableSet(bPhases);
        this.batchMainThread = Collections.unmodifiableSet(bMain);
        this.renderDeny = Collections.unmodifiableSet(rDeny);
        this.renderAllow = Collections.unmodifiableSet(rAllow);
        this.listenerPolicy = lp;
        this.maxLanes = lanes;
        this.mergeMarketSuggestion = merge;
        this.hasHooks = hooks;
        List<String> ylog = new ArrayList<String>();
        for (Map.Entry<String, String> e : feat.entrySet()) ylog.add(e.getKey() + "<-" + e.getValue());
        for (Map.Entry<String, String> e : patch.entrySet()) ylog.add("patch:" + e.getKey() + "<-" + e.getValue());
        this.yieldsLog = Collections.unmodifiableList(ylog);
    }

    static CompatSnapshot empty(String mode) {
        return new CompatSnapshot(mode, List.of(), List.of(), List.of(), Set.of(), List.of(), List.of());
    }

    static CompatSnapshot create(String mode, List<String> registered, List<String> failed, List<String> conflicts,
                                 Set<String> disabledOwners, List<String> disabledEntries,
                                 List<CompatContribution> contributions) {
        return new CompatSnapshot(mode, registered, failed, conflicts, disabledOwners, disabledEntries,
                contributions);
    }

    CompatSnapshot withDisabled(String ownerId, String reason) {
        if (disabledOwners.contains(ownerId)) return this;
        List<CompatContribution> left = new ArrayList<CompatContribution>();
        for (CompatContribution c : contributions) {
            // Runtime adapter faults disable only the adapter contribution; JSON declarations stay active.
            if (!(c.adapter && c.ownerId.equals(ownerId))) left.add(c);
        }
        Set<String> disabled = new LinkedHashSet<String>(disabledOwners);
        disabled.add(ownerId);
        List<String> entries = new ArrayList<String>(disabledEntries);
        entries.add(ownerId + ":" + reason);
        return new CompatSnapshot(mode, registered, failed, conflicts, disabled, entries, left);
    }

    private static int severity(ListenerPolicy policy) {
        if (policy == ListenerPolicy.DENY_UNKNOWN) return 2;
        if (policy == ListenerPolicy.ALLOW_KNOWN) return 1;
        return 0;
    }

    boolean isYielded(String featureId) {
        return featureYields.containsKey(featureId);
    }

    String yielder(String featureId) {
        return featureYields.get(featureId);
    }

    boolean isFeatureEnabled(String featureId) {
        if (featureId == null) return false;
        if (FeatureIds.isRetired(featureId)) return false;
        if (!FeatureIds.isKnown(featureId)) return true;
        return !featureYields.containsKey(featureId);
    }

    String featureState(String featureId) {
        if (!FeatureIds.isKnown(featureId)) return "UNKNOWN";
        if (FeatureIds.isRetired(featureId)) return "RETIRED";
        String y = featureYields.get(featureId);
        return y == null ? "ENABLED" : "YIELDED_TO_MOD:" + y;
    }

    boolean isParallelDenied(String className) {
        return matches(parallelDeny, className);
    }

    boolean isParallelMainThreadOnly(String className) {
        return matches(parallelMainThread, className);
    }

    boolean isParallelAllowed(String className) {
        if (matches(parallelDeny, className) || matches(parallelMainThread, className)) return false;
        return parallelAllow.isEmpty() || matches(parallelAllow, className);
    }

    boolean mergeMarketSuggestion() {
        return mergeMarketSuggestion;
    }

    boolean isBatchDenied(String stage, String phase) {
        return matches(batchDenyStages, stage) || matches(batchDenyPhases, phase)
                || featureYields.containsKey(FeatureIds.CAMPAIGN_PARALLEL)
                || (featureYields.containsKey(FeatureIds.CAMPAIGN_MARKET_PARALLEL)
                    && ("MARKET".equals(phase) || "COMMODITY".equals(phase)));
    }

    boolean isRenderClassDenied(String className) {
        return matches(renderDeny, className);
    }

    boolean isPatchDisabled(String id) {
        return matches(disablePatches, id);
    }

    boolean isTransformDisabled(String id) {
        return matches(disableTransforms, id) || matches(disablePatches, id);
    }

    String patchDisabledBy(String id) {
        String direct = patchDisabledBy.get(id);
        if (direct != null) return direct;
        if (id != null) {
            String simple = id.substring(id.lastIndexOf('/') + 1);
            direct = patchDisabledBy.get(simple);
            if (direct != null) return direct;
        }
        return patchDisabledBy.get(ALL);
    }

    String patchYielder(String id) {
        String direct = patchYields.get(id);
        if (direct != null) return direct;
        if (id != null && id.startsWith("com/fs/starfarer/") ) {
            // converter passes internal names; declarations may use the same or a simple name
            String simple = id.substring(id.lastIndexOf('/') + 1);
            return patchYields.get(simple);
        }
        return null;
    }

    private static boolean matches(Set<String> patterns, String value) {
        if (patterns.isEmpty() || value == null) return false;
        if (patterns.contains(ALL)) return true;
        if (patterns.contains(value)) return true;
        for (String pattern : patterns) {
            if (pattern.endsWith(".*") && value.startsWith(pattern.substring(0, pattern.length() - 1))) return true;
            if (pattern.indexOf('.') < 0 && value.endsWith("." + pattern)) return true;
        }
        return false;
    }

    CompatReport report() {
        List<String> active = new ArrayList<String>();
        for (String id : registered) {
            boolean present = false;
            for (CompatContribution c : contributions) {
                if (c.ownerId.equals(id)) {
                    present = true;
                    break;
                }
            }
            if (present) active.add(id);
        }
        Map<String, String> features = new LinkedHashMap<String, String>();
        for (String id : FeatureIds.all()) features.put(id, featureState(id));
        return new CompatReport(mode, registered, active, disabledEntries, failed, conflicts, yieldsLog, features);
    }

    static List<String> allStages() {
        return ALL_STAGES;
    }

    static List<String> allPhases() {
        return ALL_PHASES;
    }
}
