/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import perf.galaxy.render.fabric.LwjglRawGlSink;
import perf.galaxy.render.fabric.RenderFabric;

/**
 * Per-battle render mode coordinator. B uses Mesa Zink (OpenGL-on-Vulkan) staged by the launcher;
 * A enables the conservative RenderFabric batch only when FR is absent and not explicitly disabled;
 * when FR is present RenderFabric stays OFF to avoid double GL interception.
 */
public final class BattleRenderMode {
    public static final String MODE_PROPERTY = "starsector.galaxy.battle.renderMode";
    public static final String RESTART_REQUIRED_PREFIX = "restart-required:";
    public static final String FALLBACK_PREFIX = "fallback:";
    public static final String PROPERTY_RENDER_FABRIC_ENABLED = "starsector.galaxy.renderFabric.enabled";
    public static final String PROPERTY_RENDER_BACKEND = "starsector.galaxy.renderBackend";
    private static final String LOG_FILE = "galaxy-battle-mode.log";

    private BattleRenderMode() { }

    public static String apply(final String requested) {
        String mode = normalize(requested);
        try {
            if (RenderBackendState.MODE_VANILLA.equals(mode)) {
                return applyVanilla();
            }
            if (RenderBackendState.MODE_VULKAN.equals(mode)) {
                return applyVulkan();
            }
            return applyA();
        } catch (Throwable failure) {
            return fail(mode, "battle-mode-error", failure);
        }
    }

    /** Persisted/current selection: runtime property, then render-backend mode/backend, then safe default A. */
    public static String selectedMode() {
        String property = System.getProperty(MODE_PROPERTY, "").trim();
        if (!property.isEmpty()) return normalize(property);
        RenderBackendState.Entry state = RenderBackendState.read();
        if (state != null && !state.mode.isBlank()) return normalize(state.mode);
        if (state != null && RenderBackendState.BACKEND_VULKAN.equals(state.backend)) {
            return RenderBackendState.MODE_VULKAN;
        }
        return RenderBackendState.MODE_A;
    }

    /**
     * Applies the saved preset without re-triggering a Vulkan request after a recorded fallback.
     * Explicit selection in the in-game dialog uses applyPreset(mode, true) and may retry Vulkan.
     */
    public static String applyPreset(final String requested, final boolean explicitChoice) {
        String mode = normalize(requested);
        if (!explicitChoice && RenderBackendState.MODE_VULKAN.equals(mode)) {
            RenderBackendState.Entry state = RenderBackendState.read();
            if (state != null && RenderBackendState.STATUS_FALLBACK.equals(state.status)
                    && !RenderBackendState.BACKEND_VULKAN.equals(state.backend)) {
                disableFabric("vulkan-fallback-preserved");
                String result = FALLBACK_PREFIX + fallbackKey(state.reason);
                log("battle render mode preset=vulkan preserved fallback reason=" + safe(state.reason) + " result=" + result);
                return result;
            }
        }
        return apply(mode);
    }

    private static String applyVanilla() {
        disableFabric("battle-vanilla");
        ZinkProbe.Result probe = ZinkProbe.probe();
        if (probe.zinkActive) {
            RenderBackendState.Entry state = entry(RenderBackendState.MODE_VANILLA,
                RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_RESTART_REQUIRED, "zink-active-restart-to-gl", probe);
            commit("vanilla", state);
            return RESTART_REQUIRED_PREFIX + RenderBackendState.BACKEND_GL;
        }
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_VANILLA,
            RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_APPLIED, "vanilla", probe);
        commit("vanilla", state);
        return RenderBackendState.MODE_VANILLA;
    }

    private static String applyA() {
        ZinkProbe.Result probe = ZinkProbe.probe();
        if (probe.zinkActive) {
            return restartFromZink(RenderBackendState.MODE_A, "battle-a-from-zink", probe);
        }
        if (FrPresence.isPresent()) {
            return aWithoutFabric("fr-present", "fr-present-render-fabric-off", probe);
        }
        if (fabricExplicitlyDisabled()) {
            return aWithoutFabric("render-fabric-disabled", "render-fabric-disabled", probe);
        }
        return aWithFabric(probe);
    }

    private static String aWithoutFabric(String disableReason, String stateReason, ZinkProbe.Result probe) {
        disableFabric(disableReason);
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_A,
            RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_APPLIED, stateReason, probe);
        commit("a", state);
        return RenderBackendState.MODE_A;
    }

    private static String aWithFabric(ZinkProbe.Result probe) {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        fabric.setRawSink(LwjglRawGlSink.INSTANCE);
        fabric.enableBatching();
        if (fabric.isEnabled()) {
            RenderBackendState.Entry state = entry(RenderBackendState.MODE_A,
                RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_APPLIED, "render-fabric-batch", probe);
            commit("a", state);
            return RenderBackendState.MODE_A;
        }
        String reason = "a-unavailable:" + fabric.disabledReason();
        disableFabric("a-unavailable");
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_A,
            RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_FALLBACK, reason, probe);
        commit("a", state);
        return FALLBACK_PREFIX + "a-unavailable";
    }

    private static String applyVulkan() {
        ZinkProbe.Result probe = ZinkProbe.probe();
        if (probe.zinkActive) {
            return vulkanApplied(probe);
        }
        if (launchedAsVulkan(probe)) {
            return vulkanNotActive(probe);
        }
        Path gameRoot = ZinkDriver.defaultGameRoot();
        ZinkDriver.Payload payload = ZinkDriver.locatePayload(gameRoot);
        if (payload == null) {
            return fallbackBeforeRestart(gameRoot, probe, "vulkan-payload-missing", "vulkan-payload-missing");
        }
        ZinkDriver.Validation validation = ZinkDriver.validate(payload.root);
        if (!validation.ok) {
            return fallbackBeforeRestart(gameRoot, probe, "vulkan-payload-invalid:" + validation.reason, "vulkan-payload-invalid");
        }
        if (!validation.vulkanLoaderPresent) {
            return fallbackBeforeRestart(gameRoot, probe, "vulkan-loader-missing", "vulkan-loader-missing");
        }
        return requestZinkRestart(gameRoot, validation, probe);
    }

    private static String vulkanApplied(ZinkProbe.Result probe) {
        disableFabric("battle-vulkan");
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_VULKAN,
            RenderBackendState.BACKEND_VULKAN, RenderBackendState.STATUS_APPLIED, "mesa-zink-verified", probe);
        commit("vulkan", state);
        return RenderBackendState.MODE_VULKAN;
    }

    private static String vulkanNotActive(ZinkProbe.Result probe) {
        disableFabric("battle-vulkan-fallback");
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_VULKAN,
            RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_FALLBACK, "zink-not-active:" + probe.reason, probe);
        commit("vulkan", state);
        return FALLBACK_PREFIX + "zink-not-active";
    }

    private static String requestZinkRestart(Path gameRoot, ZinkDriver.Validation validation, ZinkProbe.Result probe) {
        Path target = ZinkDriver.defaultTarget(gameRoot);
        disableFabric("battle-vulkan-restart");
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_VULKAN,
            RenderBackendState.BACKEND_VULKAN, RenderBackendState.STATUS_RESTART_REQUIRED, "restart-to-zink", probe);
        state.zinkDir = validation.dllDir.toString();
        state.targetDir = target.toString();
        commit("vulkan", state);
        return RESTART_REQUIRED_PREFIX + RenderBackendState.BACKEND_VULKAN;
    }

    private static String restartFromZink(String mode, String disableReason, ZinkProbe.Result probe) {
        disableFabric(disableReason);
        RenderBackendState.Entry state = entry(mode, RenderBackendState.BACKEND_GL,
            RenderBackendState.STATUS_RESTART_REQUIRED, "zink-active-restart-to-gl", probe);
        commit(mode, state);
        return RESTART_REQUIRED_PREFIX + RenderBackendState.BACKEND_GL;
    }

    private static String fallbackBeforeRestart(Path gameRoot, ZinkProbe.Result probe, String reason, String result) {
        disableFabric("battle-vulkan-fallback");
        RenderBackendState.Entry state = entry(RenderBackendState.MODE_VULKAN,
            RenderBackendState.BACKEND_GL, RenderBackendState.STATUS_FALLBACK, reason, probe);
        state.targetDir = ZinkDriver.defaultTarget(gameRoot).toString();
        commit("vulkan", state);
        return FALLBACK_PREFIX + result;
    }

    private static String fail(String mode, String reason, Throwable failure) {
        String detail = reason + ":" + failure.getClass().getSimpleName()
            + (failure.getMessage() == null ? "" : ":" + failure.getMessage());
        try {
            disableFabric("battle-mode-failed");
            RenderBackendState.Entry state = new RenderBackendState.Entry();
            state.mode = mode;
            state.backend = RenderBackendState.BACKEND_GL;
            state.status = RenderBackendState.STATUS_FALLBACK;
            state.reason = detail;
            commit(mode, state);
        } catch (Throwable ignored) {
            // Fallback reporting must never escape apply().
        }
        return FALLBACK_PREFIX + reason;
    }

    private static boolean launchedAsVulkan(ZinkProbe.Result probe) {
        String property = System.getProperty(PROPERTY_RENDER_BACKEND, "").trim();
        return "vulkan".equalsIgnoreCase(property) || probe.envZink;
    }

    private static boolean fabricExplicitlyDisabled() {
        String value = System.getProperty(PROPERTY_RENDER_FABRIC_ENABLED);
        return value != null && "false".equalsIgnoreCase(value.trim());
    }

    private static void disableFabric(String reason) {
        try {
            RenderFabric fabric = RenderFabric.get();
            if (fabric.isEnabled()) {
                fabric.disable(reason);
            }
        } catch (Throwable ignored) {
            // Fabric loading failure must not break mode selection.
        }
    }

    private static RenderBackendState.Entry entry(String mode, String backend, String status,
                                                  String reason, ZinkProbe.Result probe) {
        RenderBackendState.Entry state = new RenderBackendState.Entry();
        state.mode = mode;
        state.backend = backend;
        state.status = status;
        state.reason = reason;
        if (probe != null) {
            state.glVendor = safe(probe.vendor);
            state.glRenderer = safe(probe.renderer);
            state.glVersion = safe(probe.version);
        }
        return state;
    }

    private static void commit(String requested, RenderBackendState.Entry state) {
        boolean written = RenderBackendState.write(state);
        log("battle render mode=" + requested
            + " backend=" + state.backend
            + " status=" + state.status
            + " reason=" + state.reason
            + " mode=" + state.mode
            + " GL_VENDOR=" + text(state.glVendor)
            + " GL_RENDERER=" + text(state.glRenderer)
            + " GL_VERSION=" + text(state.glVersion)
            + " frPresent=" + FrPresence.isPresent()
            + " stateWritten=" + written);
    }

    public static String current() {
        try {
            if (ZinkProbe.isZinkActive()) {
                return RenderBackendState.MODE_VULKAN;
            }
            RenderFabric fabric = RenderFabric.get();
            if (fabric.isBatchMode()) {
                return RenderBackendState.MODE_A;
            }
            RenderBackendState.Entry state = RenderBackendState.read();
            return state != null && !state.mode.isEmpty() ? state.mode : RenderBackendState.MODE_VANILLA;
        } catch (Throwable failure) {
            return "unknown";
        }
    }

    public static String describeCurrent() {
        String fabricMode = "unknown";
        boolean fabricEnabled = false;
        try {
            RenderFabric fabric = RenderFabric.get();
            fabricMode = fabric.mode().name();
            fabricEnabled = fabric.isEnabled();
        } catch (Throwable ignored) {
            // Keep diagnostics usable even if Fabric initialization failed.
        }
        return ZinkProbe.describe()
            + " frPresent=" + FrPresence.isPresent()
            + " fabricMode=" + fabricMode
            + " fabricEnabled=" + fabricEnabled
            + " state=" + RenderBackendState.defaultPath();
    }

    public static boolean isFrPresent() {
        return FrPresence.isPresent();
    }

    private static String normalize(String requested) {
        String mode = requested == null ? "" : requested.trim().toLowerCase();
        if (mode.isEmpty() || "a".equals(mode) || "fabric".equals(mode) || "batch".equals(mode) || "gl".equals(mode)) {
            return RenderBackendState.MODE_A;
        }
        if ("vanilla".equals(mode) || "original".equals(mode) || "off".equals(mode)) {
            return RenderBackendState.MODE_VANILLA;
        }
        if ("vulkan".equals(mode) || "vulkan-zink".equals(mode) || "zink".equals(mode) || "b".equals(mode)) {
            return RenderBackendState.MODE_VULKAN;
        }
        return RenderBackendState.MODE_A;
    }

    private static String fallbackKey(String reason) {
        String value = reason == null ? "" : reason.trim();
        if (value.startsWith("zink-not-active")) return "zink-not-active";
        if (value.startsWith("vulkan-payload-invalid")) return "vulkan-payload-invalid";
        if (value.startsWith("vulkan-payload-missing")) return "vulkan-payload-missing";
        if (value.startsWith("vulkan-loader-missing")) return "vulkan-loader-missing";
        if (value.startsWith("a-unavailable")) return "a-unavailable";
        int colon = value.indexOf(':');
        return colon > 0 ? value.substring(0, colon) : value;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String text(String value) {
        return value == null || value.isEmpty() ? "unavailable" : value;
    }

    private static void log(String message) {
        try {
            String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
            Path directory = Paths.get(logs);
            if (!Files.isDirectory(directory)) {
                Files.createDirectories(directory);
            }
            String line = java.time.Instant.now() + " " + message + System.lineSeparator();
            Files.write(directory.resolve(LOG_FILE), line.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // Logging must never break battle start.
        }
    }
}
