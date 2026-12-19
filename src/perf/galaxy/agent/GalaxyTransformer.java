package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** ASM transformer: probe counters and opt-in campaign runtime index patches. */
public final class GalaxyTransformer implements ClassFileTransformer {
    private static final String PROBE_OWNER = "perf/galaxy/probe/ProbeHooks";
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String BASE_LOCATION = "com/fs/starfarer/campaign/BaseLocation";
    private static final String CAMPAIGN_ENGINE = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String STAR_SYSTEM = "com/fs/starfarer/campaign/StarSystem";
    private static final String COMMODITY_ON_MARKET =
            "com/fs/starfarer/campaign/econ/CommodityOnMarket";
    private static final String ECONOMY = "com/fs/starfarer/campaign/econ/Economy";

    private final boolean probe;
    private final boolean index;
    private final boolean fastpath;
    private final boolean schedule;

    public GalaxyTransformer(boolean probe) {
        this(probe, false, false, false);
    }

    public GalaxyTransformer(boolean probe, boolean index) {
        this(probe, index, false, false);
    }

    public GalaxyTransformer(boolean probe, boolean index, boolean fastpath) {
        this(probe, index, fastpath, false);
    }

    public GalaxyTransformer(boolean probe, boolean index, boolean fastpath, boolean schedule) {
        this.probe = probe;
        this.index = index;
        this.fastpath = fastpath;
        this.schedule = schedule;
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if ((!probe && !index && !fastpath && !schedule) || className == null) {
            return null;
        }
        boolean baseLocation = BASE_LOCATION.equals(className);
        boolean campaignEngine = CAMPAIGN_ENGINE.equals(className);
        boolean starSystem = STAR_SYSTEM.equals(className);
        boolean commodity = COMMODITY_ON_MARKET.equals(className);
        boolean economy = ECONOMY.equals(className);
        if (!baseLocation && !campaignEngine && !starSystem && !commodity && !economy) {
            return null;
        }
        try {
            byte[] patched = classfileBuffer;
            boolean changed = false;
            if (index) {
                byte[] indexed = null;
                if (baseLocation) {
                    indexed = LocationIndexPatcher.patch(patched);
                } else if (campaignEngine) {
                    indexed = StarSystemIndexPatcher.patchCampaignEngine(patched);
                } else if (starSystem) {
                    indexed = StarSystemIndexPatcher.patchStarSystem(patched);
                }
                if (indexed != null) {
                    patched = indexed;
                    changed = true;
                    GalaxyAgent.log("index patch installed on " + className);
                } else {
                    GalaxyAgent.log("index patch shape not matched on " + className);
                }
            }
            if (fastpath && commodity) {
                byte[] patchedCommodity = CommodityOnMarketPatcher.patch(patched);
                if (patchedCommodity != null) {
                    patched = patchedCommodity;
                    changed = true;
                    GalaxyAgent.log("fastpath patch installed on " + className);
                } else {
                    GalaxyAgent.log("fastpath patch shape not matched on " + className);
                }
            }
            if (schedule && economy) {
                byte[] scheduled = MarketSchedulePatcher.patch(patched);
                if (scheduled != null) {
                    patched = scheduled;
                    changed = true;
                    GalaxyAgent.log("schedule patch installed on " + className);
                } else {
                    GalaxyAgent.log("schedule patch shape not matched on " + className);
                }
            }
            if (probe) {
                byte[] probed = patchForProbe(className, patched);
                if (probed != null) {
                    patched = probed;
                    changed = true;
                    GalaxyAgent.log("probe installed on " + className);
                }
            }
            return changed ? patched : null;
        } catch (Throwable failure) {
            GalaxyAgent.log("transform failed for " + className + ": " + failure);
            return null;
        }
    }

    /** Inserts a no-argument probe call at the start of the known advance(float, A.new) method. */
    public static byte[] patchForProbe(String internalName, byte[] classfileBuffer) {
        ClassNode classNode = new ClassNode();
        new ClassReader(classfileBuffer).accept(classNode, 0);
        boolean patched = false;
        for (MethodNode method : classNode.methods) {
            if (!"advance".equals(method.name) || !ADVANCE_DESC.equals(method.desc)) {
                continue;
            }
            InsnList prefix = new InsnList();
            prefix.add(new LdcInsnNode(internalName + "." + method.name + method.desc));
            prefix.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE_OWNER, "enter",
                    "(Ljava/lang/String;)V", false));
            method.instructions.insert(prefix);
            patched = true;
        }
        if (!patched) {
            return null;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        classNode.accept(writer);
        return writer.toByteArray();
    }
}
