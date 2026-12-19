package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import perf.galaxy.agent.CommodityOnMarketPatcher;
import perf.galaxy.agent.LocationIndexPatcher;
import perf.galaxy.agent.StarSystemIndexPatcher;

/** Writes patched game classes for offline behavior harnesses. */
public final class PatchDumpMain {
    private PatchDumpMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            throw new IllegalArgumentException("usage: PatchDumpMain <outputDir>");
        }
        Path root = Paths.get(args[0]);
        byte[] location = writePatched(root, "com/fs/starfarer/campaign/BaseLocation",
                LocationIndexPatcher::patch);
        byte[] commodity = writePatched(root,
                "com/fs/starfarer/campaign/econ/CommodityOnMarket",
                CommodityOnMarketPatcher::patch);
        byte[] campaignEngine = writePatched(root,
                "com/fs/starfarer/campaign/CampaignEngine",
                StarSystemIndexPatcher::patchCampaignEngine);
        System.out.println("PATCH_DUMP_OK bytes=" + location.length
                + " commodityBytes=" + commodity.length
                + " campaignEngineBytes=" + campaignEngine.length);
    }

    private static byte[] writePatched(Path root, String internalName,
                                      Function<byte[], byte[]> patcher) throws IOException {
        byte[] original = readClass(internalName);
        byte[] patched = patcher.apply(original);
        if (patched == null) {
            throw new IllegalStateException(internalName + " patch did not apply");
        }
        Path target = root.resolve(internalName + ".class");
        Files.createDirectories(target.getParent());
        Files.write(target, patched);
        return patched;
    }

    private static byte[] readClass(String internalName) {
        String core = System.getProperty("starsector.core", "D:\\y\\E\\c\\Starsector\\starsector-core");
        Path jarPath = Paths.get(core, "starfarer_obf.jar");
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = Objects.requireNonNull(zip.getEntry(internalName + ".class"),
                    "missing class entry: " + internalName);
            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        } catch (IOException failure) {
            throw new IllegalStateException("cannot read " + internalName, failure);
        }
    }
}
