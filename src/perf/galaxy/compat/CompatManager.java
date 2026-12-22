package perf.galaxy.compat;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import perf.galaxy.api.BatchPolicy;
import perf.galaxy.api.CompatReport;
import perf.galaxy.api.Conflict;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.GalaxyApi;
import perf.galaxy.api.GalaxyCompatAdapter;
import perf.galaxy.api.GalaxyHost;
import perf.galaxy.api.ListenerPolicy;
import perf.galaxy.api.ModRef;
import perf.galaxy.api.ParallelPolicy;
import perf.galaxy.api.PatchPolicy;
import perf.galaxy.api.RenderPolicy;

/** Loads enabled-mod declarations and optional adapter services; never writes any mod/game file. */
final class CompatManager {
    private static final Pattern JSON_ID = Pattern.compile("\"id\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern JSON_VERSION = Pattern.compile("\"version\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final int MAX_MANIFESTS = 256;
    private static final int MAX_ADAPTERS = 64;
    private static final long MAX_ADAPTER_JAR_BYTES = 8L * 1024L * 1024L;

    private CompatManager() {
    }

    static CompatSnapshot load(CompatMode mode, Path modsDir, Consumer<String> log) {
        if (mode == CompatMode.OFF) {
            log.accept("COMPAT_SKIPPED mode=off");
            return CompatSnapshot.empty(mode.key);
        }
        if (modsDir == null || !Files.isDirectory(modsDir)) {
            log.accept("COMPAT_SKIPPED reason=MODS_DIR_NOT_FOUND mode=" + mode.key);
            return CompatSnapshot.empty(mode.key);
        }
        List<Path> dirs = listModDirectories(modsDir);
        Map<String, String> installed = new LinkedHashMap<String, String>();
        Map<Path, ModInfo> infos = new LinkedHashMap<Path, ModInfo>();
        for (Path dir : dirs) {
            ModInfo info = readModInfo(dir);
            infos.put(dir, info);
            if (info.id != null) installed.put(info.id, info.version);
        }
        Set<String> enabled = readEnabled(modsDir, log);
        if (enabled == null) {
            // Fail-open means host features keep their own defaults; no compat declaration is trusted.
            log.accept("COMPAT_SKIPPED reason=ENABLED_MODS_UNAVAILABLE mode=" + mode.key);
            return CompatSnapshot.empty(mode.key);
        }
        List<Pending> pending = new ArrayList<Pending>();
        Set<String> seen = new LinkedHashSet<String>();
        List<String> failed = new ArrayList<String>();
        List<String> disabledEntries = new ArrayList<String>();
        Set<String> disabledOwners = new LinkedHashSet<String>();
        List<String> conflicts = new ArrayList<String>();
        int manifestCount = 0;
        int adapterAttempts = 0;
        for (Path dir : dirs) {
            Path compat = dir.resolve("galaxy-compat.json");
            if (!Files.isRegularFile(compat)) continue;
            ModInfo info = infos.get(dir);
            String effectiveId = info.id;
            if (effectiveId == null) effectiveId = quickJsonId(compat);
            if (enabled != null) {
                if (effectiveId == null || !enabled.contains(effectiveId)) {
                    log.accept("COMPAT_SKIP id=" + (effectiveId == null ? dir.getFileName() : effectiveId)
                            + " reason=MOD_NOT_ENABLED");
                    continue;
                }
            }
            String label = info.id != null ? info.id : dir.getFileName().toString();
            if (manifestCount >= MAX_MANIFESTS) {
                failed.add(label + ":MANIFEST_LIMIT:exceeds 256 declarations");
                log.accept("COMPAT_LIMIT_REACHED kind=manifests limit=" + MAX_MANIFESTS + " id=" + label
                        + " action=skip");
                continue;
            }
            manifestCount++;
            byte[] bytes;
            try {
                long size = Files.size(compat);
                if (size > StrictJson.MAX_BYTES) {
                    failed.add(label + ":INVALID_DECLARATION:declaration exceeds 256 KiB");
                    log.accept("COMPAT_DECLARATION_ERROR id=" + label + " code=INVALID_DECLARATION message=size limit");
                    continue;
                }
                bytes = Files.readAllBytes(compat);
            } catch (IOException failure) {
                failed.add(label + ":INVALID_DECLARATION:read failed");
                log.accept("COMPAT_DECLARATION_ERROR id=" + label + " code=INVALID_DECLARATION message="
                        + safe(failure));
                continue;
            }
            Object root;
            try {
                root = StrictJson.parse(bytes);
            } catch (StrictJson.ParseException failure) {
                failed.add(label + ":INVALID_DECLARATION:" + failure.getMessage());
                log.accept("COMPAT_DECLARATION_ERROR id=" + label + " code=INVALID_DECLARATION message="
                        + failure.getMessage());
                continue;
            }
            CompatDeclaration decl;
            List<String> warnings = new ArrayList<String>();
            try {
                decl = CompatDeclaration.parse(root, info.id, warnings);
            } catch (CompatDeclaration.DeclarationError failure) {
                failed.add(label + ":" + failure.code + ":" + failure.getMessage());
                log.accept("COMPAT_DECLARATION_ERROR id=" + label + " code=" + failure.code + " message="
                        + failure.getMessage());
                continue;
            }
            if (seen.contains(decl.id)) {
                failed.add(decl.id + ":DUPLICATE_ID:later declaration skipped");
                log.accept("COMPAT_DUPLICATE_ID id=" + decl.id + " reason=DUPLICATE_ID");
                continue;
            }
            seen.add(decl.id);
            for (String warning : warnings) log.accept("COMPAT_WARN id=" + decl.id + " message=" + warning);
            if (mode == CompatMode.STRICT && !warnings.isEmpty()) {
                failed.add(decl.id + ":STRICT_WARNINGS:declaration disabled in strict mode");
                log.accept("COMPAT_SKIPPED id=" + decl.id + " code=STRICT_WARNINGS");
                continue;
            }
            if (!installed.containsKey(decl.id)) installed.put(decl.id, decl.version);
            pending.add(new Pending(dir, info.id, decl));
        }
        List<CompatContribution> contributions = new ArrayList<CompatContribution>();
        List<String> registered = new ArrayList<String>();
        for (Pending p : pending) {
            CompatDeclaration decl = p.decl;
            boolean requiresMet = true;
            String unmet = unmetRequirement(decl.requires, installed);
            if (unmet != null) {
                // requires gates the adapter only; JSON-only declarations still apply per docs.
                failed.add(decl.id + ":MISSING_REQUIRED_MOD:" + unmet);
                log.accept("COMPAT_REQUIRES_UNMET id=" + decl.id + " requires=" + unmet
                        + " code=MISSING_REQUIRED_MOD");
                requiresMet = false;
            }
            String selfDisable = conflict(decl.id, decl.conflicts, enabled, conflicts, log);
            if (selfDisable != null) {
                failed.add(decl.id + ":CONFLICT_DISABLE_SELF:" + selfDisable);
                log.accept("COMPAT_CONFLICT_DISABLE_SELF id=" + decl.id + " other=" + selfDisable);
                continue;
            }
            registered.add(decl.id);
            List<String> yields = new ArrayList<String>(decl.yields);
            for (String f : decl.render.yieldFeatures()) if (!yields.contains(f)) yields.add(f);
            PatchPolicy jsonPatch = new PatchPolicy(decl.patch.disablePatches(), List.of(),
                    decl.patch.disableTransforms(), "");
            contributions.add(new CompatContribution(decl.id, false, yields, decl.parallel, decl.batch,
                    decl.render, jsonPatch, decl.patchYields));
            if (decl.adapterJar != null) {
                if (mode == CompatMode.SAFE) {
                    log.accept("COMPAT_ADAPTER_SKIPPED id=" + decl.id + " reason=SAFE_MODE_NO_ADAPTER_CODE");
                } else if (!requiresMet) {
                    log.accept("COMPAT_ADAPTER_SKIPPED id=" + decl.id + " reason=MISSING_REQUIRED_MOD");
                } else if (adapterAttempts >= MAX_ADAPTERS) {
                    failed.add(decl.id + ":ADAPTER_LIMIT:exceeds 64 adapters");
                    log.accept("COMPAT_LIMIT_REACHED kind=adapters limit=" + MAX_ADAPTERS + " id=" + decl.id
                            + " action=skip");
                    log.accept("COMPAT_ADAPTER_REJECTED id=" + decl.id + " code=ADAPTER_LIMIT");
                } else {
                    adapterAttempts++;
                    CompatContribution adapter = loadAdapter(p, installed, enabled, failed, disabledEntries,
                            disabledOwners, conflicts, log);
                    if (adapter != null) contributions.add(adapter);
                }
            }
        }
        return CompatSnapshot.create(mode.key, registered, failed, conflicts, disabledOwners, disabledEntries,
                contributions);
    }

    private static List<Path> listModDirectories(Path modsDir) {
        List<Path> dirs = new ArrayList<Path>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDir)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry) && !entry.getFileName().toString().startsWith(".")) dirs.add(entry);
            }
        } catch (IOException | SecurityException ignored) {
            return dirs;
        }
        dirs.sort(Comparator.comparing(path -> path.getFileName().toString()));
        return dirs;
    }

    private static Set<String> readEnabled(Path modsDir, Consumer<String> log) {
        Path file = modsDir.resolve("enabled_mods.json");
        if (!Files.isRegularFile(file)) {
            log.accept("COMPAT_WARN enabled_mods.json missing; scanning all mod directories (fail-open)");
            return null;
        }
        try {
            Object root = StrictJson.parse(Files.readAllBytes(file));
            if (!(root instanceof Map)) throw new IOException("top-level value is not an object");
            Object raw = ((Map<?, ?>) root).get("enabledMods");
            if (!(raw instanceof List)) throw new IOException("enabledMods is not an array");
            Set<String> enabled = new LinkedHashSet<String>();
            for (Object item : (List<?>) raw) {
                if (!(item instanceof String)) throw new IOException("enabledMods contains a non-string");
                enabled.add((String) item);
            }
            return enabled;
        } catch (IOException | StrictJson.ParseException | SecurityException failure) {
            log.accept("COMPAT_WARN enabled_mods.json invalid; scanning all mod directories (fail-open) message="
                    + safe(failure));
            return null;
        }
    }

    private static String unmetRequirement(List<ModRef> requires, Map<String, String> installed) {
        for (ModRef ref : requires) {
            if (!installed.containsKey(ref.id())) return ref.id();
            if ((ref.minVersion() != null || ref.maxVersion() != null)
                    && !CompatVersion.inRange(installed.get(ref.id()), ref.minVersion(), ref.maxVersion())) {
                return ref.id();
            }
        }
        return null;
    }

    private static String conflict(String selfId, List<Conflict> conflicts, Set<String> enabled,
                                   List<String> conflictLog, Consumer<String> log) {
        for (Conflict c : conflicts) {
            String other = c.other().id();
            if (!enabled.contains(other)) continue;
            String line = selfId + " -> " + other + " action=" + c.action() + " reason=" + c.reason();
            if (c.action() == Conflict.Action.DISABLE_SELF) {
                conflictLog.add(line + " (enforced)");
                return other;
            }
            if (c.action() == Conflict.Action.WARN) {
                conflictLog.add(line);
                log.accept("COMPAT_CONFLICT id=" + selfId + " other=" + other + " action=WARN");
            } else {
                conflictLog.add(selfId + " -> " + other + " action=" + c.action() + " (downgraded_to_warn)");
                log.accept("COMPAT_CONFLICT_DOWNGRADED id=" + selfId + " other=" + other + " action=" + c.action());
            }
        }
        return null;
    }

    private static CompatContribution loadAdapter(Pending p, Map<String, String> installed, Set<String> enabled,
                                                  List<String> failed, List<String> disabledEntries,
                                                  Set<String> disabledOwners, List<String> conflicts,
                                                  Consumer<String> log) {
        final CompatDeclaration decl = p.decl;
        Path modDir = p.dir.toAbsolutePath().normalize();
        Path jar = modDir.resolve(decl.adapterJar).normalize();
        if (!jar.startsWith(modDir) || !Files.isRegularFile(jar)) {
            failed.add(decl.id + ":ADAPTER_MISSING:" + decl.adapterJar);
            log.accept("COMPAT_ADAPTER_MISSING id=" + decl.id + " jar=" + decl.adapterJar);
            return null;
        }
        try {
            if (Files.size(jar) > MAX_ADAPTER_JAR_BYTES) {
                failed.add(decl.id + ":ADAPTER_TOO_LARGE:jar exceeds 8 MiB");
                log.accept("COMPAT_LIMIT_REACHED kind=adapterJar limit=" + MAX_ADAPTER_JAR_BYTES
                        + " id=" + decl.id + " action=skip");
                log.accept("COMPAT_ADAPTER_REJECTED id=" + decl.id + " code=ADAPTER_TOO_LARGE");
                return null;
            }
        } catch (IOException failure) {
            failed.add(decl.id + ":ADAPTER_MISSING:" + decl.adapterJar);
            log.accept("COMPAT_ADAPTER_MISSING id=" + decl.id + " jar=" + decl.adapterJar);
            return null;
        }
        final Ctx ctx = new Ctx(decl.id, log, failed);
        URLClassLoader loader = null;
        List<GalaxyCompatAdapter> providers = new ArrayList<GalaxyCompatAdapter>();
        try {
            loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, GalaxyCompatAdapter.class.getClassLoader());
            Iterator<GalaxyCompatAdapter> iterator = ServiceLoader.load(GalaxyCompatAdapter.class, loader).iterator();
            while (true) {
                boolean hasNext;
                try {
                    hasNext = iterator.hasNext();
                } catch (ServiceConfigurationError | RuntimeException failure) {
                    ctx.fault("service-scan", failure);
                    break;
                }
                if (!hasNext) break;
                try {
                    GalaxyCompatAdapter candidate = iterator.next();
                    if (candidate != null) providers.add(candidate);
                } catch (ServiceConfigurationError | RuntimeException failure) {
                    ctx.fault("construct", failure);
                }
            }
        } catch (IOException | RuntimeException | ServiceConfigurationError failure) {
            ctx.fault("adapter-jar", failure);
        }
        if (providers.isEmpty()) {
            if (ctx.errors == 0) {
                failed.add(decl.id + ":SERVICE_NOT_FOUND:no GalaxyCompatAdapter provider");
                log.accept("COMPAT_ADAPTER_SERVICE_NOT_FOUND id=" + decl.id + " code=SERVICE_NOT_FOUND");
            } else if (ctx.errors >= 3) {
                failed.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS:load failed");
                disabledEntries.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS");
                log.accept("ADAPTER_DISABLED_AFTER_ERRORS id=" + decl.id + " reason=load");
            } else {
                failed.add(decl.id + ":ADAPTER_LOAD_ERROR:provider instantiation failed");
            }
            closeQuietly(loader);
            return null;
        }
        CompatContribution accepted = null;
        for (int index = 0; index < providers.size(); index++) {
            final GalaxyCompatAdapter a = providers.get(index);
            String providerName = a.getClass().getName();
            if (accepted != null) {
                Object duplicateId = ctx.call("id", a::id, decl.id);
                if (decl.id.equals(duplicateId)) {
                    failed.add(decl.id + ":DUPLICATE_ID:extra adapter provider " + providerName);
                    log.accept("COMPAT_DUPLICATE_ID id=" + decl.id + " provider=" + providerName);
                } else {
                    failed.add(decl.id + ":INVALID_DECLARATION:adapter id mismatch");
                    log.accept("COMPAT_ADAPTER_REJECTED id=" + decl.id
                            + " code=INVALID_DECLARATION reason=id-mismatch provider=" + providerName);
                }
                continue;
            }
            Object rawId = ctx.call("id", a::id, decl.id);
            if (!(rawId instanceof String) || !decl.id.equals(rawId)) {
                failed.add(decl.id + ":INVALID_DECLARATION:adapter id mismatch");
                log.accept("COMPAT_ADAPTER_REJECTED id=" + decl.id
                        + " code=INVALID_DECLARATION reason=id-mismatch provider=" + providerName);
                continue;
            }
            Object rawVersion = ctx.call("version", a::version, decl.version);
            if (rawVersion instanceof String && !decl.version.equals(rawVersion)) {
                log.accept("COMPAT_ADAPTER_WARNING id=" + decl.id + " adapter version differs from declaration");
            }
            Object rawApi = ctx.call("apiVersion", a::apiVersion, decl.apiVersion);
            if (!(rawApi instanceof String) || !GalaxyApi.supports((String) rawApi)
                    || !decl.apiVersion.equals(rawApi)) {
                failed.add(decl.id + ":UNSUPPORTED_API_VERSION:adapter/JSON apiVersion mismatch");
                log.accept("COMPAT_ADAPTER_REJECTED id=" + decl.id
                        + " code=UNSUPPORTED_API_VERSION provider=" + providerName);
                continue;
            }
            Object rawRequires = ctx.call("requires", a::requires, List.of());
            List<ModRef> adapterRequires = asModRefs(rawRequires, decl.id, ctx);
            String unmet = unmetRequirement(adapterRequires, installed);
            if (unmet != null) {
                failed.add(decl.id + ":MISSING_REQUIRED_MOD:" + unmet);
                log.accept("COMPAT_ADAPTER_SKIPPED id=" + decl.id + " requires=" + unmet
                        + " code=MISSING_REQUIRED_MOD");
                continue;
            }
            Object rawConflicts = ctx.call("conflicts", a::conflicts, List.of());
            List<Conflict> adapterConflicts = asConflicts(rawConflicts, decl.id, ctx);
            String self = conflict(decl.id + ":adapter", adapterConflicts, enabled, conflicts, log);
            if (self != null) {
                failed.add(decl.id + ":CONFLICT_DISABLE_SELF:" + self);
                log.accept("COMPAT_ADAPTER_SKIPPED id=" + decl.id + " other=" + self
                        + " code=CONFLICT_DISABLE_SELF");
                continue;
            }
            Object rawYields = ctx.call("yields", a::yields, List.of());
            List<String> adapterYields = asFeatureIds(rawYields, decl.id, ctx);
            ParallelPolicy parallelFallback = new ParallelPolicy(List.of(), List.of(), List.of("*"),
                    ListenerPolicy.DENY_UNKNOWN, 1);
            BatchPolicy batchFallback = new BatchPolicy(CompatSnapshot.allStages(), CompatSnapshot.allPhases(),
                    List.of("*"), null);
            RenderPolicy renderFallback = new RenderPolicy(List.of(FeatureIds.RENDER_GENIR_BATCH,
                    FeatureIds.RENDER_FRAME_PROBE), List.of("*"), List.of());
            PatchPolicy patchFallback = new PatchPolicy(List.of("*"), List.of(), List.of("*"), "");
            ParallelPolicy parallel = asParallel(ctx.call("parallelPolicy", a::parallelPolicy, parallelFallback),
                    decl.id, ctx);
            BatchPolicy batch = asBatch(ctx.call("batchPolicy", a::batchPolicy, batchFallback), decl.id, ctx);
            RenderPolicy render = asRender(ctx.call("renderPolicy", a::renderPolicy, renderFallback), decl.id, ctx);
            PatchPolicy patch = asPatch(ctx.call("patchPolicy", a::patchPolicy, patchFallback), decl.id, ctx);
            PatchPolicy sanitized = sanitizePatch(patch, ctx);
            CompatContribution draft = new CompatContribution(decl.id, true, adapterYields, parallel, batch, render,
                    sanitized, Map.of());
            GalaxyHost host = new Host(decl.id, draft, ctx);
            try {
                a.onRegister(host);
            } catch (Throwable failure) {
                ctx.fault("onRegister", failure);
            }
            if (ctx.errors >= 3) {
                failed.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS:" + ctx.lastMethod);
                disabledEntries.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS");
                log.accept("ADAPTER_DISABLED_AFTER_ERRORS id=" + decl.id + " reason=" + ctx.lastMethod);
                closeQuietly(loader);
                return null;
            }
            try {
                a.onGameSessionStart(host);
            } catch (Throwable failure) {
                ctx.fault("onGameSessionStart", failure);
            }
            if (ctx.errors >= 3) {
                failed.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS:" + ctx.lastMethod);
                disabledEntries.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS");
                log.accept("ADAPTER_DISABLED_AFTER_ERRORS id=" + decl.id + " reason=" + ctx.lastMethod);
                closeQuietly(loader);
                return null;
            }
            draft.adapterInstance = a;
            draft.host = host;
            accepted = draft;
        }
        if (accepted == null) {
            closeQuietly(loader);
            if (ctx.errors >= 3) {
                failed.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS:" + ctx.lastMethod);
                disabledEntries.add(decl.id + ":ADAPTER_DISABLED_AFTER_ERRORS");
                log.accept("ADAPTER_DISABLED_AFTER_ERRORS id=" + decl.id + " reason=" + ctx.lastMethod);
            }
            return null;
        }
        return accepted;
    }

    private static PatchPolicy sanitizePatch(PatchPolicy patch, Ctx ctx) {
        // Adapter-supplied patch lists are capped and validated like JSON rules; invalid entries are dropped.
        List<String> disable = new ArrayList<String>();
        for (String id : patch.disablePatches()) if (validAdapterPatchId(id)) disable.add(id);
        List<String> yields = new ArrayList<String>();
        for (String id : patch.yieldPatches()) if (validAdapterPatchId(id)) yields.add(id);
        List<String> transforms = new ArrayList<String>();
        for (String id : patch.disableTransforms()) if (validAdapterPatchId(id)) transforms.add(id);
        if (disable.size() != patch.disablePatches().size() || yields.size() != patch.yieldPatches().size()
                || transforms.size() != patch.disableTransforms().size()) {
            ctx.warn("invalid patch policy token ignored");
        }
        return new PatchPolicy(disable, yields, transforms, patch.verifiedBy());
    }

    private static boolean validAdapterPatchId(String id) {
        if (id == null || id.isEmpty() || id.length() > 256) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (c < 0x21 || c > 0x7e) return false;
        }
        return true;
    }

    private static final class Ctx {
        final String id;
        final Consumer<String> log;
        final List<String> failed;
        int errors;
        String lastMethod = "";

        Ctx(String id, Consumer<String> log, List<String> failed) {
            this.id = id;
            this.log = log;
            this.failed = failed;
        }

        interface Call {
            Object get() throws Throwable;
        }

        Object call(String method, Call call, Object fallback) {
            try {
                Object value = call.get();
                if (value == null) {
                    fault(method, new NullPointerException("null return"));
                    return fallback;
                }
                return value;
            } catch (Throwable failure) {
                fault(method, failure);
                return fallback;
            }
        }

        void fault(String method, Throwable failure) {
            errors++;
            lastMethod = method;
            log.accept("COMPAT_ADAPTER_ERROR id=" + id + " method=" + method + " count=" + errors + " error="
                    + safe(failure));
        }

        void warn(String message) {
            log.accept("COMPAT_ADAPTER_WARNING id=" + id + " message=" + message);
        }
    }

    private static List<String> asFeatureIds(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof List)) {
            ctx.warn("yields must be a list; ignored");
            return List.of();
        }
        List<String> result = new ArrayList<String>();
        int count = 0;
        for (Object item : (List<?>) raw) {
            if (++count > 4096) { ctx.warn("yields exceeds 4096 entries"); break; }
            if (!(item instanceof String) || !FeatureIds.isKnown((String) item)) {
                ctx.warn("unknown or invalid yielded feature id ignored");
                continue;
            }
            if (!result.contains(item)) result.add((String) item);
        }
        return result;
    }

    private static List<ModRef> asModRefs(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof List)) {
            ctx.warn("requires must be a list; ignored");
            return List.of();
        }
        List<ModRef> result = new ArrayList<ModRef>();
        int count = 0;
        for (Object item : (List<?>) raw) {
            if (++count > 4096) { ctx.warn("requires exceeds 4096 entries"); break; }
            if (!(item instanceof ModRef)) {
                ctx.warn("requires contains a non-ModRef entry; ignored");
                continue;
            }
            ModRef ref = (ModRef) item;
            if (!CompatVersion.validId(ref.id())) {
                ctx.warn("requires contains an invalid id; ignored");
                continue;
            }
            String min = ref.minVersion() != null && CompatVersion.validVersionText(ref.minVersion())
                    ? ref.minVersion() : null;
            String max = ref.maxVersion() != null && CompatVersion.validVersionText(ref.maxVersion())
                    ? ref.maxVersion() : null;
            result.add(new ModRef(ref.id(), min, max));
        }
        return result;
    }

    private static List<Conflict> asConflicts(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof List)) {
            ctx.warn("conflicts must be a list; ignored");
            return List.of();
        }
        List<Conflict> result = new ArrayList<Conflict>();
        int count = 0;
        for (Object item : (List<?>) raw) {
            if (++count > 4096) { ctx.warn("conflicts exceeds 4096 entries"); break; }
            if (!(item instanceof Conflict)) {
                ctx.warn("conflicts contains a non-Conflict entry; ignored");
                continue;
            }
            Conflict c = (Conflict) item;
            if (!CompatVersion.validId(c.other().id())) {
                ctx.warn("conflicts contains an invalid mod id; ignored");
                continue;
            }
            String reason = c.reason().length() <= 256 ? c.reason() : c.reason().substring(0, 256);
            result.add(new Conflict(c.other(), c.action(), reason));
        }
        return result;
    }

    private static void copyPatterns(List<String> in, List<String> out, String field, Ctx ctx) {
        int count = 0;
        for (String pattern : in) {
            if (++count > 4096) { ctx.warn(field + " exceeds 4096 entries"); break; }
            if (!"*".equals(pattern) && !CompatDeclaration.validPattern(pattern)) {
                ctx.warn(field + " has invalid class pattern; ignored");
                continue;
            }
            if (!out.contains(pattern)) out.add(pattern);
        }
    }

    private static void copyTokens(List<String> in, List<String> out, String field, Ctx ctx) {
        int count = 0;
        for (String token : in) {
            if (++count > 4096) { ctx.warn(field + " exceeds 4096 entries"); break; }
            if (!validAdapterPatchId(token)) {
                ctx.warn(field + " has invalid token; ignored");
                continue;
            }
            if (!out.contains(token)) out.add(token);
        }
    }

    private static List<String> featureList(List<String> in, boolean renderOnly, Ctx ctx) {
        List<String> out = new ArrayList<String>();
        int count = 0;
        for (String feature : in) {
            if (++count > 4096) { ctx.warn("yieldFeatures exceeds 4096 entries"); break; }
            boolean ok = renderOnly ? feature.startsWith("render.") && FeatureIds.isKnown(feature)
                    : FeatureIds.isKnown(feature);
            if (!ok) { ctx.warn("unknown yielded feature id ignored"); continue; }
            if (!out.contains(feature)) out.add(feature);
        }
        return out;
    }

    private static ParallelPolicy asParallel(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof ParallelPolicy)) {
            ctx.warn("parallelPolicy returned unexpected type; conservative main-thread fallback applied");
            return new ParallelPolicy(List.of(), List.of(), List.of("*"), ListenerPolicy.DENY_UNKNOWN, 1);
        }
        ParallelPolicy p = (ParallelPolicy) raw;
        List<String> allow = new ArrayList<String>();
        List<String> deny = new ArrayList<String>();
        List<String> main = new ArrayList<String>();
        copyPatterns(p.allowClasses(), allow, "parallel.allowClasses", ctx);
        copyPatterns(p.denyClasses(), deny, "parallel.denyClasses", ctx);
        copyPatterns(p.mainThreadOnly(), main, "parallel.mainThreadOnly", ctx);
        int lanes = Math.max(0, Math.min(64, p.maxLanes()));
        return new ParallelPolicy(allow, deny, main, p.listenerPolicy(), lanes);
    }

    private static BatchPolicy asBatch(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof BatchPolicy)) {
            ctx.warn("batchPolicy returned unexpected type; conservative vanilla fallback applied");
            return new BatchPolicy(CompatSnapshot.allStages(), CompatSnapshot.allPhases(), List.of("*"), null);
        }
        BatchPolicy p = (BatchPolicy) raw;
        List<String> stages = new ArrayList<String>();
        List<String> phases = new ArrayList<String>();
        List<String> main = new ArrayList<String>();
        copyEnum(p.denyStages(), Set.copyOf(CompatSnapshot.allStages()), stages, "batch.denyStages", ctx);
        copyEnum(p.denyPhases(), Set.copyOf(CompatSnapshot.allPhases()), phases, "batch.denyPhases", ctx);
        copyPatterns(p.mainThreadClasses(), main, "batch.mainThreadClasses", ctx);
        return new BatchPolicy(stages, phases, main, p.mergeMarketPhases());
    }

    private static void copyEnum(List<String> in, Set<String> allowed, List<String> out, String field, Ctx ctx) {
        int count = 0;
        for (String value : in) {
            if (++count > 4096) { ctx.warn(field + " exceeds 4096 entries"); break; }
            if (!allowed.contains(value)) { ctx.warn(field + " has unknown value; ignored"); continue; }
            if (!out.contains(value)) out.add(value);
        }
    }

    private static RenderPolicy asRender(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof RenderPolicy)) {
            ctx.warn("renderPolicy returned unexpected type; conservative no-batching fallback applied");
            return new RenderPolicy(List.of(FeatureIds.RENDER_GENIR_BATCH, FeatureIds.RENDER_FRAME_PROBE),
                    List.of("*"), List.of());
        }
        RenderPolicy p = (RenderPolicy) raw;
        List<String> deny = new ArrayList<String>();
        List<String> allow = new ArrayList<String>();
        copyPatterns(p.denyBatchClasses(), deny, "render.denyBatchClasses", ctx);
        copyPatterns(p.allowBatchClasses(), allow, "render.allowBatchClasses", ctx);
        if (!allow.isEmpty()) ctx.warn("render.allowBatchClasses is advisory in API 1.0 and does not widen whitelist");
        return new RenderPolicy(featureList(p.yieldFeatures(), true, ctx), deny, allow);
    }

    private static PatchPolicy asPatch(Object raw, String id, Ctx ctx) {
        if (!(raw instanceof PatchPolicy)) {
            ctx.warn("patchPolicy returned unexpected type; conservative skip-all fallback applied");
            return new PatchPolicy(List.of("*"), List.of(), List.of("*"), "");
        }
        return (PatchPolicy) raw;
    }

    private static final class Host implements GalaxyHost {
        private final String id;
        private final CompatContribution draft;
        private final Ctx ctx;

        Host(String id, CompatContribution draft, Ctx ctx) {
            this.id = id;
            this.draft = draft;
            this.ctx = ctx;
        }

        @Override
        public Features features() {
            return new Features() {
                @Override
                public boolean isEnabled(String featureId) {
                    return CompatRuntime.isFeatureEnabled(featureId);
                }
            };
        }

        @Override
        public Compat compat() {
            return new Compat() {
                @Override
                public CompatReport report() {
                    return CompatRuntime.currentReport();
                }
            };
        }

        @Override
        public Hooks hooks() {
            return new Hooks() {
                @Override
                public boolean parallel(perf.galaxy.api.ParallelAdmissionHook hook) {
                    return draft.hooks != null && draft.hooks.register(CompatHookSlot.PARALLEL, hook);
                }

                @Override
                public boolean batch(perf.galaxy.api.BatchAdmissionHook hook) {
                    return draft.hooks != null && draft.hooks.register(CompatHookSlot.BATCH, hook);
                }

                @Override
                public boolean render(perf.galaxy.api.RenderCommandHook hook) {
                    return draft.hooks != null && draft.hooks.register(CompatHookSlot.RENDER, hook);
                }

                @Override
                public boolean patch(perf.galaxy.api.PatchHook hook) {
                    return draft.hooks != null && draft.hooks.register(CompatHookSlot.PATCH, hook);
                }
            };
        }

        @Override
        public void log(String level, String message) {
            CompatRuntime.log("COMPAT_ADAPTER id=" + id + " level=" + level + " message=" + limited(message));
        }
    }

    private static final class Pending {
        final Path dir;
        final String modInfoId;
        final CompatDeclaration decl;

        Pending(Path dir, String modInfoId, CompatDeclaration decl) {
            this.dir = dir;
            this.modInfoId = modInfoId;
            this.decl = decl;
        }
    }

    private static final class ModInfo {
        final String id;
        final String version;

        ModInfo(String id, String version) {
            this.id = id;
            this.version = version;
        }
    }

    private static ModInfo readModInfo(Path dir) {
        Path file = dir.resolve("mod_info.json");
        if (!Files.isRegularFile(file)) return new ModInfo(null, null);
        String text;
        try {
            if (Files.size(file) > 4 * 1024 * 1024) return new ModInfo(null, null);
            text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException | SecurityException failure) {
            return new ModInfo(null, null);
        }
        return new ModInfo(match(JSON_ID, text), match(JSON_VERSION, text));
    }

    private static String quickJsonId(Path compat) {
        try {
            Object root = StrictJson.parse(Files.readAllBytes(compat));
            if (!(root instanceof Map)) return null;
            Object id = ((Map<?, ?>) root).get("id");
            return id instanceof String ? (String) id : null;
        } catch (IOException | StrictJson.ParseException | SecurityException failure) {
            return null;
        }
    }

    private static String match(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) return null;
        return m.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static String limited(String value) {
        if (value == null) return "";
        String clean = value.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        return clean.length() <= 256 ? clean : clean.substring(0, 256);
    }

    static String safe(Throwable failure) {
        String message = failure == null ? "" : failure.getMessage();
        if (message == null) message = "";
        message = message.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        if (message.length() > 200) message = message.substring(0, 200);
        String kind = failure == null ? "error" : failure.getClass().getSimpleName();
        return kind + (message.isEmpty() ? "" : ":" + message);
    }

    private static void closeQuietly(URLClassLoader loader) {
        if (loader == null) return;
        try {
            loader.close();
        } catch (IOException ignored) {
        }
    }
}
