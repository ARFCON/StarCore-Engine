package perf.galaxy.compat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import perf.galaxy.api.BatchPolicy;
import perf.galaxy.api.Conflict;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.GalaxyApi;
import perf.galaxy.api.ListenerPolicy;
import perf.galaxy.api.ModRef;
import perf.galaxy.api.ParallelPolicy;
import perf.galaxy.api.PatchPolicy;
import perf.galaxy.api.RenderPolicy;

/** Strictly validated, immutable view of one galaxy-compat.json declaration. */
final class CompatDeclaration {
    private static final int MAX_ENTRIES = 4096;
    private static final int MAX_TEXT = 256;

    final String id;
    final String version;
    final String apiVersion;
    final String adapterJar;
    final List<String> yields;
    final List<ModRef> requires;
    final List<Conflict> conflicts;
    final ParallelPolicy parallel;
    final BatchPolicy batch;
    final RenderPolicy render;
    final PatchPolicy patch;
    final List<String> patchYieldFeatures;
    final Map<String, String> patchYields;
    final List<String> warnings;

    private CompatDeclaration(Builder b) {
        id = b.id;
        version = b.version;
        apiVersion = b.apiVersion;
        adapterJar = b.adapterJar;
        yields = List.copyOf(b.yields);
        requires = List.copyOf(b.requires);
        conflicts = List.copyOf(b.conflicts);
        parallel = new ParallelPolicy(b.parallelAllow, b.parallelDeny, b.parallelMainThread, b.listenerPolicy,
                b.maxLanes);
        batch = new BatchPolicy(b.batchDenyStages, b.batchDenyPhases, b.batchMainThread, b.mergeMarketPhases);
        render = new RenderPolicy(b.renderYieldFeatures, b.renderDeny, b.renderAllow);
        patch = new PatchPolicy(b.patchDisable, b.patchYieldPatches, b.patchDisableTransforms, "");
        patchYieldFeatures = List.copyOf(b.patchYieldFeatures);
        patchYields = java.util.Collections.unmodifiableMap(new LinkedHashMap<String, String>(b.patchYields));
        warnings = List.copyOf(b.warnings);
    }

    static final class DeclarationError extends Exception {
        private static final long serialVersionUID = 1L;
        final String code;

        DeclarationError(String code, String message) {
            super(message);
            this.code = code;
        }
    }

    private static final class Builder {
        String id;
        String version;
        String apiVersion;
        String adapterJar;
        final List<String> warnings = new ArrayList<String>();
        final List<String> yields = new ArrayList<String>();
        final List<ModRef> requires = new ArrayList<ModRef>();
        final List<Conflict> conflicts = new ArrayList<Conflict>();
        final List<String> parallelAllow = new ArrayList<String>();
        final List<String> parallelDeny = new ArrayList<String>();
        final List<String> parallelMainThread = new ArrayList<String>();
        ListenerPolicy listenerPolicy = ListenerPolicy.DEFAULT;
        int maxLanes;
        final List<String> batchDenyStages = new ArrayList<String>();
        final List<String> batchDenyPhases = new ArrayList<String>();
        final List<String> batchMainThread = new ArrayList<String>();
        Boolean mergeMarketPhases;
        final List<String> renderYieldFeatures = new ArrayList<String>();
        final List<String> renderDeny = new ArrayList<String>();
        final List<String> renderAllow = new ArrayList<String>();
        final List<String> patchDisable = new ArrayList<String>();
        final List<String> patchYieldPatches = new ArrayList<String>();
        final List<String> patchYieldFeatures = new ArrayList<String>();
        final List<String> patchDisableTransforms = new ArrayList<String>();
        final Map<String, String> patchYields = new LinkedHashMap<String, String>();
    }

    static CompatDeclaration parse(Object root, String modInfoId, List<String> sinkWarnings)
            throws DeclarationError {
        if (!(root instanceof Map)) throw invalid("top-level JSON value must be an object");
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) root;
        Builder b = new Builder();
        for (String key : map.keySet()) {
            if (!KNOWN_TOP.contains(key)) b.warnings.add("unknown field '" + key + "' ignored");
        }
        Object schema = map.get("schemaVersion");
        if (!(schema instanceof Long)) throw invalid("schemaVersion must be an integer");
        if (((Long) schema).longValue() != 1L) throw new DeclarationError("UNSUPPORTED_SCHEMA",
                "unsupported schemaVersion " + schema + " (host supports 1)");
        Object jsonId = map.get("id");
        if (jsonId != null) {
            if (!(jsonId instanceof String) || !CompatVersion.validId((String) jsonId)) {
                throw invalid("id must match [A-Za-z0-9_.-]{1,64}");
            }
            b.id = (String) jsonId;
            if (modInfoId != null && !modInfoId.equals(b.id)) {
                throw invalid("id does not match mod_info.json id");
            }
        } else if (modInfoId != null) {
            if (!CompatVersion.validId(modInfoId)) throw invalid("mod_info.json id has invalid characters or length");
            b.id = modInfoId;
        } else {
            throw invalid("id is required when mod_info.json is absent");
        }
        b.version = requiredString(map, "version", MAX_TEXT);
        if (!CompatVersion.validVersionText(b.version)) throw invalid("version is not a valid version literal");
        if (map.containsKey("apiVersion")) {
            Object rawApi = map.get("apiVersion");
            if (!(rawApi instanceof String)) throw new DeclarationError("UNSUPPORTED_API_VERSION",
                    "apiVersion must be a MAJOR.MINOR string");
            b.apiVersion = (String) rawApi;
            if (!GalaxyApi.supports(b.apiVersion)) throw new DeclarationError("UNSUPPORTED_API_VERSION",
                    "unsupported apiVersion " + b.apiVersion + " (host " + GalaxyApi.VERSION + ")");
        }
        if (map.containsKey("adapterJar")) {
            Object rawJar = map.get("adapterJar");
            if (!(rawJar instanceof String) || !validRelativeJar((String) rawJar)) {
                throw invalid("adapterJar must be a relative path inside the mod directory");
            }
            b.adapterJar = (String) rawJar;
            if (b.apiVersion == null) throw invalid("apiVersion is required when adapterJar is declared");
        }
        if (map.containsKey("name") && !(map.get("name") instanceof String)) throw invalid("name must be a string");
        parseYields(map, b);
        parseRequires(map, b);
        parseConflicts(map, b);
        parseParallel(map, b);
        parseBatch(map, b);
        parseRender(map, b);
        parsePatches(map, b);
        @SuppressWarnings("unchecked")
        List<String> warningView = b.warnings;
        sinkWarnings.addAll(warningView);
        return new CompatDeclaration(b);
    }

    private static final java.util.Set<String> KNOWN_TOP = java.util.Set.of("schemaVersion", "id", "name",
            "version", "apiVersion", "adapterJar", "yields", "requires", "conflicts", "parallel", "batch",
            "render", "patches");

    private static void parseYields(Map<String, Object> map, Builder b) throws DeclarationError {
        List<Object> list = optionalArray(map, "yields");
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof String) || ((String) item).length() > MAX_TEXT) {
                b.warnings.add("yields entry is not a bounded string; ignored");
                continue;
            }
            String feature = (String) item;
            if (!FeatureIds.isKnown(feature)) {
                b.warnings.add("unknown feature id '" + feature + "' ignored");
                continue;
            }
            if (!b.yields.contains(feature)) b.yields.add(feature);
        }
    }

    private static void parseRequires(Map<String, Object> map, Builder b) throws DeclarationError {
        List<Object> list = optionalArray(map, "requires");
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof Map)) {
                b.warnings.add("requires entry is not an object; ignored");
                continue;
            }
            Map<?, ?> entry = (Map<?, ?>) item;
            Object id = entry.get("id");
            if (!(id instanceof String) || !CompatVersion.validId((String) id)) {
                b.warnings.add("requires entry has invalid id; ignored");
                continue;
            }
            String min = optionalVersion(entry, "minVersion", b);
            String max = optionalVersion(entry, "maxVersion", b);
            b.requires.add(new ModRef((String) id, min, max));
        }
    }

    private static String optionalVersion(Map<?, ?> entry, String key, Builder b) {
        Object value = entry.get(key);
        if (value == null) return null;
        if (value instanceof String && CompatVersion.validVersionText((String) value)) return (String) value;
        b.warnings.add("requires " + key + " is invalid; bound ignored");
        return null;
    }

    private static void parseConflicts(Map<String, Object> map, Builder b) throws DeclarationError {
        List<Object> list = optionalArray(map, "conflicts");
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof Map)) {
                b.warnings.add("conflicts entry is not an object; ignored");
                continue;
            }
            Map<?, ?> entry = (Map<?, ?>) item;
            Object id = entry.get("id");
            if (!(id instanceof String) || !CompatVersion.validId((String) id)) {
                b.warnings.add("conflicts entry has invalid id; ignored");
                continue;
            }
            Object rawAction = entry.get("action");
            Conflict.Action action = Conflict.Action.WARN;
            if (rawAction != null) {
                if (!(rawAction instanceof String)) {
                    b.warnings.add("conflicts action is not a string; entry ignored");
                    continue;
                }
                try {
                    action = Conflict.Action.valueOf((String) rawAction);
                } catch (IllegalArgumentException unknown) {
                    b.warnings.add("unknown conflict action; entry ignored");
                    continue;
                }
            }
            String reason = "";
            if (entry.get("reason") instanceof String) {
                reason = limited((String) entry.get("reason"));
            }
            b.conflicts.add(new Conflict(new ModRef((String) id), action, reason));
        }
    }

    private static void parseParallel(Map<String, Object> map, Builder b) throws DeclarationError {
        Object raw = map.get("parallel");
        if (raw == null) return;
        if (!(raw instanceof Map)) throw invalid("parallel must be an object");
        Map<?, ?> p = (Map<?, ?>) raw;
        parsePatterns(p, "allowClasses", b.parallelAllow, b.warnings);
        parsePatterns(p, "denyClasses", b.parallelDeny, b.warnings);
        parsePatterns(p, "mainThreadOnly", b.parallelMainThread, b.warnings);
        Object lp = p.get("listenerPolicy");
        if (lp != null) {
            if (lp instanceof String) {
                try {
                    b.listenerPolicy = ListenerPolicy.valueOf((String) lp);
                } catch (IllegalArgumentException unknown) {
                    b.warnings.add("unknown listenerPolicy; DEFAULT kept");
                }
            } else {
                b.warnings.add("listenerPolicy is not a string; DEFAULT kept");
            }
        }
        Object lanes = p.get("maxLanes");
        if (lanes != null) {
            if (lanes instanceof Long) {
                long value = ((Long) lanes).longValue();
                if (value >= 0 && value <= 64) b.maxLanes = (int) value;
                else b.warnings.add("maxLanes outside 0..64; ignored");
            } else {
                b.warnings.add("maxLanes is not an integer; ignored");
            }
        }
    }

    private static void parseBatch(Map<String, Object> map, Builder b) throws DeclarationError {
        Object raw = map.get("batch");
        if (raw == null) return;
        if (!(raw instanceof Map)) throw invalid("batch must be an object");
        Map<?, ?> p = (Map<?, ?>) raw;
        parseEnumList(p, "denyStages", java.util.Set.of("PEOPLE", "ECONOMY", "FACTION", "DUE_LOCATIONS",
                "CURRENT_LOCATION"), b.batchDenyStages, b.warnings);
        parseEnumList(p, "denyPhases", java.util.Set.of("PEOPLE", "MARKET", "COMMODITY", "FLEET", "ENTITY",
                "FACTION"), b.batchDenyPhases, b.warnings);
        parsePatterns(p, "mainThreadClasses", b.batchMainThread, b.warnings);
        Object merge = p.get("mergeMarketPhases");
        if (merge != null) {
            if (merge instanceof Boolean) b.mergeMarketPhases = (Boolean) merge;
            else b.warnings.add("mergeMarketPhases is not a boolean; ignored");
        }
    }

    private static void parseRender(Map<String, Object> map, Builder b) throws DeclarationError {
        Object raw = map.get("render");
        if (raw == null) return;
        if (!(raw instanceof Map)) throw invalid("render must be an object");
        Map<?, ?> p = (Map<?, ?>) raw;
        List<Object> yields = optionalArray(p, "yieldFeatures");
        if (yields != null) {
            for (Object item : yields) {
                if (!(item instanceof String)) {
                    b.warnings.add("render.yieldFeatures entry is not a string; ignored");
                    continue;
                }
                String feature = (String) item;
                if (!feature.startsWith("render.") || !FeatureIds.isKnown(feature)) {
                    b.warnings.add("unknown render feature '" + feature + "' ignored");
                    continue;
                }
                if (!b.renderYieldFeatures.contains(feature)) b.renderYieldFeatures.add(feature);
            }
        }
        parsePatterns(p, "denyBatchClasses", b.renderDeny, b.warnings);
        parsePatterns(p, "allowBatchClasses", b.renderAllow, b.warnings);
    }

    private static void parsePatches(Map<String, Object> map, Builder b) throws DeclarationError {
        Object raw = map.get("patches");
        if (raw == null) return;
        if (!(raw instanceof Map)) throw invalid("patches must be an object");
        Map<?, ?> p = (Map<?, ?>) raw;
        parseTokens(p, "disable", b.patchDisable, b.warnings);
        parseTokens(p, "disableTransforms", b.patchDisableTransforms, b.warnings);
        List<Object> yields = optionalArray(p, "yield");
        if (yields != null) {
            for (Object item : yields) {
                if (!(item instanceof Map)) {
                    b.warnings.add("patches.yield entry is not an object; ignored");
                    continue;
                }
                Map<?, ?> entry = (Map<?, ?>) item;
                Object feature = entry.get("feature");
                Object by = entry.get("by");
                if (!(feature instanceof String) || !(by instanceof String)
                        || !validToken((String) feature) || !validToken((String) by)) {
                    b.warnings.add("patches.yield entry needs bounded feature and by strings; ignored");
                    continue;
                }
                String f = (String) feature;
                String mod = (String) by;
                if (!b.patchYieldFeatures.contains(f)) b.patchYieldFeatures.add(f);
                b.patchYields.put(f, mod);
                b.patchYieldPatches.add(f);
            }
        }
    }

    private static void parseTokens(Map<?, ?> map, String key, List<String> out, List<String> warnings)
            throws DeclarationError {
        List<Object> list = optionalArray(map, key);
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof String) || !validToken((String) item)) {
                warnings.add(key + " entry is not a bounded token; ignored");
                continue;
            }
            String value = (String) item;
            if (!out.contains(value)) out.add(value);
        }
    }

    private static void parseEnumList(Map<?, ?> map, String key, java.util.Set<String> allowed, List<String> out,
                                     List<String> warnings) throws DeclarationError {
        List<Object> list = optionalArray(map, key);
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof String) || !allowed.contains(item)) {
                warnings.add(key + " has unknown value; ignored");
                continue;
            }
            String value = (String) item;
            if (!out.contains(value)) out.add(value);
        }
    }

    private static void parsePatterns(Map<?, ?> map, String key, List<String> out, List<String> warnings)
            throws DeclarationError {
        List<Object> list = optionalArray(map, key);
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof String) || !validPattern((String) item)) {
                warnings.add(key + " has invalid class pattern; ignored");
                continue;
            }
            String value = (String) item;
            if (!out.contains(value)) out.add(value);
        }
    }

    static boolean validPattern(String pattern) {
        if (pattern == null || pattern.isEmpty() || pattern.length() > MAX_TEXT) return false;
        String body = pattern;
        if (pattern.endsWith(".*")) {
            body = pattern.substring(0, pattern.length() - 2);
            if (body.isEmpty() || body.endsWith(".")) return false;
        } else if (pattern.indexOf('*') >= 0) {
            return false;
        }
        if (body.startsWith(".") || body.endsWith(".")) return false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '_' || c == '.' || c == '$';
            if (!ok) return false;
        }
        return true;
    }

    private static boolean validToken(String value) {
        if (value == null || value.isEmpty() || value.length() > MAX_TEXT) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x21 || c > 0x7e) return false;
        }
        return true;
    }

    private static boolean validRelativeJar(String path) {
        if (path.isEmpty() || path.length() > MAX_TEXT || path.indexOf((char) 0) >= 0) return false;
        if (path.startsWith("/") || path.startsWith("\\") || path.indexOf(':') >= 0) return false;
        for (String part : path.replace((char) 92, '/').split("/")) {
            if (part.equals("..") || part.isEmpty()) return false;
        }
        return true;
    }

    private static String requiredString(Map<String, Object> map, String key, int max) throws DeclarationError {
        Object raw = map.get(key);
        if (!(raw instanceof String) || ((String) raw).isEmpty() || ((String) raw).length() > max) {
            throw invalid(key + " must be a non-empty bounded string");
        }
        return (String) raw;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> optionalArray(Map<?, ?> map, String key) throws DeclarationError {
        Object raw = map.get(key);
        if (raw == null) return null;
        if (!(raw instanceof List)) throw invalid(key + " must be an array");
        List<Object> list = (List<Object>) raw;
        if (list.size() > MAX_ENTRIES) throw invalid(key + " exceeds " + MAX_ENTRIES + " entries");
        return list;
    }

    private static String limited(String value) {
        String clean = value.replace('\n', ' ').replace('\r', ' ');
        return clean.length() <= MAX_TEXT ? clean : clean.substring(0, MAX_TEXT);
    }

    private static DeclarationError invalid(String message) {
        return new DeclarationError("INVALID_DECLARATION", message);
    }
}
