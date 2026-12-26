/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/** Small launcher-facing CLI wrapper around ZinkDriver; pure JDK, no LWJGL dependency. */
public final class ZinkDriverCli {
    private ZinkDriverCli() { }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    public static int run(String[] args) {
        try {
            if (args == null || args.length == 0) {
                usage();
                return 2;
            }
            String command = args[0];
            Map<String, String> options = parse(args);
            if ("locate".equals(command)) {
                return locate(options);
            }
            if ("validate".equals(command)) {
                return validate(options);
            }
            if ("stage".equals(command)) {
                return stage(options);
            }
            if ("restore".equals(command)) {
                return restore(options);
            }
            if ("status".equals(command)) {
                return status(options);
            }
            usage();
            return 2;
        } catch (Throwable failure) {
            System.out.println("ok=false");
            System.out.println("error=" + oneLine(failure));
            return 3;
        }
    }

    private static int locate(Map<String, String> options) {
        Path root = gameRoot(options);
        ZinkDriver.Payload payload = ZinkDriver.locatePayload(root);
        if (payload == null) {
            System.out.println("payload=false");
            System.out.println("reason=payload-not-found");
            return 2;
        }
        System.out.println("payload=true");
        System.out.println("root=" + payload.root);
        System.out.println("dllDir=" + payload.dllDir);
        return 0;
    }

    private static int validate(Map<String, String> options) {
        Path payload = path(options, "payload", null);
        if (payload == null) {
            ZinkDriver.Payload found = ZinkDriver.locatePayload(gameRoot(options));
            payload = found == null ? null : found.root;
        }
        ZinkDriver.Validation result = ZinkDriver.validate(payload);
        System.out.println("ok=" + result.ok);
        System.out.println("reason=" + result.reason);
        System.out.println("dllDir=" + result.dllDir);
        System.out.println("vulkanLoader=" + result.vulkanLoaderPresent);
        System.out.println("files=" + String.join(",", result.files));
        return result.ok ? 0 : 2;
    }

    private static int stage(Map<String, String> options) {
        Path root = gameRoot(options);
        Path payload = path(options, "payload", null);
        if (payload == null) {
            ZinkDriver.Payload found = ZinkDriver.locatePayload(root);
            payload = found == null ? null : found.root;
        }
        Path target = path(options, "target", ZinkDriver.defaultTarget(root));
        Path backup = path(options, "backup", ZinkDriver.defaultBackupDir(root));
        Path manifest = path(options, "manifest", ZinkDriver.defaultManifest(root));
        ZinkDriver.StageResult result = ZinkDriver.stage(payload, target, backup, manifest);
        System.out.println("ok=" + result.ok);
        System.out.println("alreadyStaged=" + result.alreadyStaged);
        System.out.println("reason=" + result.reason);
        System.out.println("staged=" + String.join(",", result.staged));
        System.out.println("backedUp=" + String.join(",", result.backedUp));
        if (result.ok) {
            return 0;
        }
        return result.reason.startsWith("missing") || result.reason.startsWith("payload") ? 2 : 3;
    }

    private static int restore(Map<String, String> options) {
        Path manifest = path(options, "manifest", ZinkDriver.defaultManifest(gameRoot(options)));
        ZinkDriver.RestoreResult result = ZinkDriver.restore(manifest);
        System.out.println("ok=" + result.ok);
        System.out.println("alreadyClean=" + result.alreadyClean);
        System.out.println("reason=" + result.reason);
        System.out.println("restored=" + String.join(",", result.restored));
        System.out.println("removed=" + result.removed);
        return result.ok ? 0 : 3;
    }

    private static int status(Map<String, String> options) {
        Path manifest = path(options, "manifest", ZinkDriver.defaultManifest(gameRoot(options)));
        boolean staged = ZinkDriver.isStaged(manifest);
        System.out.println("staged=" + staged);
        System.out.println("manifest=" + manifest);
        return 0;
    }

    private static Path gameRoot(Map<String, String> options) {
        return path(options, "game-root", ZinkDriver.defaultGameRoot());
    }

    private static Path path(Map<String, String> options, String key, Path fallback) {
        String value = options.get(key);
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return Paths.get(value.trim());
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 1; i < args.length; i++) {
            String token = args[i];
            if (!token.startsWith("--")) {
                throw new IllegalArgumentException("unexpected argument: " + token);
            }
            String key = token.substring(2);
            if (i + 1 >= args.length) {
                throw new IllegalArgumentException("missing value for --" + key);
            }
            options.put(key, args[++i]);
        }
        return options;
    }

    private static String oneLine(Throwable failure) {
        String message = failure.getMessage();
        return failure.getClass().getSimpleName() + (message == null ? "" : ":" + message);
    }

    private static void usage() {
        System.out.println("usage: ZinkDriverCli locate|validate|stage|restore|status [--game-root dir] [--payload dir] [--target dir] [--backup dir] [--manifest file]");
    }
}