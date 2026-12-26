package perf.galaxy.mod;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignPlugin;
import io.combatturbo.mod.TurboModPlugin;
import java.awt.Color;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import java.util.logging.Logger;

/** Galaxy Kernel front-end: delegates upstream UI/hotkey and reports auto-core/JAR status. */
public final class GalaxyKernelModPlugin extends BaseModPlugin {
    private final TurboModPlugin upstream = new TurboModPlugin();

    @Override
    public void onApplicationLoad() throws Exception {
        try {
            upstream.onApplicationLoad();
        } catch (Throwable failure) {
            log("Combat Turbo upstream onApplicationLoad failed: " + failure, false);
        }
        String status = statusLine();
        log("Galaxy Kernel status: " + status, false);
        writeStatus(status);
    }

    @Override
    public void onGameLoad(boolean newGame) {
        try {
            upstream.onGameLoad(newGame);
        } catch (Throwable failure) {
            log("Combat Turbo upstream onGameLoad failed: " + failure, false);
        }
        String status = statusLine();
        log("Galaxy Kernel status: " + status, true);
        writeStatus(status);
        try {
            if (Global.getSector() != null) {
                CampaignPlugin prompt = loadBattleModePrompt();
                if (prompt != null) {
                    Global.getSector().registerPlugin(prompt);
                    log("battle mode prompt register=ok", false);
                } else {
                    log("battle mode prompt register skipped: class unavailable", false);
                }
            } else {
                log("battle mode prompt register skipped: no sector", false);
            }
        } catch (Throwable failure) {
            log("battle mode prompt register failed: " + failure, false);
        }
        try {
            if (Global.getSector() != null && Global.getSector().getCampaignUI() != null) {
                Global.getSector().getCampaignUI().addMessage(status, new Color(140, 220, 255));
            }
        } catch (Throwable failure) {
            log("Galaxy Kernel status message failed: " + failure, false);
        }
    }

    @SuppressWarnings("deprecation")
    private static CampaignPlugin loadBattleModePrompt() {
        try {
            Class<?> type = Class.forName("perf.galaxy.mod.BattleModePromptPlugin", true, ClassLoader.getSystemClassLoader());
            Object instance = type.newInstance();
            return instance instanceof CampaignPlugin ? (CampaignPlugin) instance : null;
        } catch (Throwable failure) {
            log("battle mode prompt class unavailable: " + failure, false);
            return null;
        }
    }

    private static String statusLine() {
        Properties marker = marker();
        boolean converted = marker.getProperty("profile") != null;
        int workers = converted ? workers() : -1;
        int logical = Runtime.getRuntime().availableProcessors();
        return "Galaxy Kernel 自动分核：" + (workers > 0 ? workers : "未加载") + "/" + logical
                + " workers；profile=" + marker.getProperty("profile", "未转换")
                + "；商品并行=" + marker.getProperty("marketCommodityParallel", "false")
                + "；星系调度=" + marker.getProperty("starSystemSchedule", "false")
                + "；eMod缓存=" + marker.getProperty("marketEventCache", "false");
    }

    private static Properties marker() {
        Properties properties = new Properties();
        try (InputStream input = markerStream()) {
            if (input != null) {
                properties.load(input);
            }
        } catch (Exception ignored) {
            // The status line still reports the defaults.
        }
        return properties;
    }

    private static InputStream markerStream() {
        InputStream input = GalaxyKernelModPlugin.class.getClassLoader()
                .getResourceAsStream("perf/galaxy/converter.info");
        if (input == null) {
            input = ClassLoader.getSystemResourceAsStream("perf/galaxy/converter.info");
        }
        return input;
    }

    private static int workers() {
        String name = "perf.galaxy.parallel.GalaxyParallel";
        ClassLoader sectorLoader = null;
        try {
            if (Global.getSector() != null) {
                sectorLoader = Global.getSector().getClass().getClassLoader();
            }
        } catch (Throwable ignored) {
            // Sector may not exist during application load.
        }
        ClassLoader[] loaders = {
                Thread.currentThread().getContextClassLoader(),
                sectorLoader,
                Global.class.getClassLoader(),
                GalaxyKernelModPlugin.class.getClassLoader(),
                ClassLoader.getSystemClassLoader()
        };
        for (ClassLoader loader : loaders) {
            if (loader == null) {
                continue;
            }
            try {
                Class<?> parallel = Class.forName(name, false, loader);
                Object value = parallel.getMethod("workers").invoke(null);
                if (value instanceof Integer) {
                    return ((Integer) value).intValue();
                }
            } catch (Throwable ignored) {
                // Try the next class loader; status front-end must stay non-fatal.
            }
        }
        int logical = Runtime.getRuntime().availableProcessors();
        int override = Integer.getInteger("starsector.galaxy.parallelThreads", 0);
        int maxWorkers = Integer.getInteger("starsector.galaxy.maxWorkers", 24);
        if (override > 0) {
            return Math.max(1, Math.min(Math.max(1, maxWorkers), override));
        }
        return Math.max(1, Math.min(Math.max(1, maxWorkers), logical - 1));
    }

    private static void writeStatus(String status) {
        try {
            String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
            Path path = Paths.get(logs, "galaxy-kernel-status.txt");
            Files.write(path, (status + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
            // Status file is best-effort; in-game message and log remain available.
        }
    }

    private static void log(String message, boolean warning) {
        try {
            if (warning) {
                Global.getLogger(GalaxyKernelModPlugin.class).warn(message);
            } else {
                Global.getLogger(GalaxyKernelModPlugin.class).info(message);
            }
        } catch (Throwable ignored) {
            // Never let the optional status front-end break game startup.
        }
        try {
            Logger.getLogger("galaxy_kernel").info(message);
        } catch (Throwable ignored) {
            // Console logging is best-effort too.
        }
    }
}
