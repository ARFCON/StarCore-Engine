package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.FleetCountsTransformer;
import perf.galaxy.agent.FleetStrengthTransformer;
import perf.galaxy.fleet.FleetStrengthCacheBridge;
import perf.galaxy.fleet.FleetTtlCache;

public final class FleetCacheTransformerTest {
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String VIEW = "com/fs/starfarer/campaign/fleet/CampaignFleetView";
    private static final String MEMBER_VIEW = "com/fs/starfarer/campaign/fleet/CampaignFleetMemberView";
    private static final String SUPPORT = "perf/galaxy/fleet/FleetCountsCacheSupport";
    private static final String TRAVEL = "perf/galaxy/fleet/FleetTravelSpeedCacheSupport";
    private static final String STRENGTH_SUPPORT = "perf/galaxy/fleet/FleetStrengthCacheSupport";
    private static final String STRENGTH_BRIDGE = "perf/galaxy/fleet/FleetStrengthCacheBridge";

    private FleetCacheTransformerTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fleet cache: TTL and version freshness boundaries", FleetCacheTransformerTest::ttl);
        runner.run("fleet counts: CampaignFleet updateCounts and invalidation hooks", FleetCacheTransformerTest::countsFleetShape);
        runner.run("fleet counts: view travel-speed begin/end and member view call site", FleetCacheTransformerTest::travelSpeedShape);
        runner.run("fleet strength: bridge and invalidation hooks", FleetCacheTransformerTest::strengthShape);
        runner.run("fleet strength: combined counts then strength patching", FleetCacheTransformerTest::combinedPatch);
    }

    private static void ttl() {
        final FleetTtlCache cache = new FleetTtlCache();
        check(!cache.hasValue() && !cache.isFresh(0L, 0, true), "fresh cache never hit");
        cache.record(100L, 5);
        check(cache.hasValue() && cache.lastFrame() == 100L && cache.lastVersion() == 5, "recorded state");
        check(cache.isFresh(100L, 5, true), "same frame hit");
        check(cache.isFresh(111L, 5, true), "frame delta 11 hit (TTL=12)");
        check(!cache.isFresh(112L, 5, true), "frame delta 12 expired");
        check(!cache.isFresh(99L, 5, true), "frame moving backwards misses");
        check(!cache.isFresh(101L, 4, true), "version change misses");
        check(!cache.isFresh(101L, 5, false), "non-cacheable misses");
        cache.record(200L, 6);
        check(cache.isFresh(205L, 6, true) && !cache.isFresh(205L, 5, true), "re-recorded version");
        cache.invalidate();
        check(!cache.hasValue() && !cache.isFresh(200L, 6, true), "invalidate clears");
        final FleetTtlCache second = new FleetTtlCache();
        second.record(1_000_000_000L, 1);
        check(second.isFresh(1_000_000_011L, 1, true) && !second.isFresh(1_000_000_012L, 1, true), "large frame values");
    }

    private static void countsFleetShape() {
        final byte[] original = readClassBytes(FLEET);
        final byte[] patched = FleetCountsTransformer.patchCampaignFleet(original);
        check(patched != null, "CampaignFleet counts patch returned null");
        final ClassNode node = parse(patched);
        final MethodNode updateCounts = method(node, "updateCounts", "()V");
        check(updateCounts != null, "updateCounts missing");
        int tryReuse = 0;
        int computeProfile = 0;
        int computeStrength = 0;
        int endHook = 0;
        boolean headShape = false;
        final AbstractInsnNode[] instructions = updateCounts.instructions.toArray();
        for (int i = 0; i < instructions.length; i++) {
            final AbstractInsnNode insn = instructions[i];
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (SUPPORT.equals(call.owner) && "tryReuseCounts".equals(call.name)) {
                    tryReuse++;
                    if (i + 4 < instructions.length
                            && instructions[i + 1].getOpcode() == Opcodes.IFEQ
                            && instructions[i + 2].getOpcode() == Opcodes.RETURN
                            && instructions[i + 3] instanceof org.objectweb.asm.tree.LabelNode
                            && instructions[i + 4] instanceof FrameNode) {
                        headShape = true;
                    }
                } else if (SUPPORT.equals(call.owner) && "computeProfile".equals(call.name)) {
                    computeProfile++;
                } else if (SUPPORT.equals(call.owner) && "computeStrength".equals(call.name)) {
                    computeStrength++;
                } else if (SUPPORT.equals(call.owner) && "endUpdateCounts".equals(call.name)) {
                    endHook++;
                }
            }
        }
        check(tryReuse == 1, "expected one tryReuseCounts call, got " + tryReuse);
        check(computeProfile == 1 && computeStrength == 1, "compute redirects=" + computeProfile + "/" + computeStrength);
        check(endHook == 1, "expected one endUpdateCounts hook, got " + endHook);
        check(headShape, "head branch/frame shape");
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        check(countInvocations(readResolve, SUPPORT, "invalidate") == 1, "readResolve invalidate hook");
        final MethodNode clone = method(node, "clone", "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;");
        check(countInvocations(clone, SUPPORT, "invalidate") == 2, "clone invalidate hooks (normal + null catch return)");
        check(FleetCountsTransformer.patchCampaignFleet(viewBytes()) == null, "wrong class rejected for fleet patch");
    }

    private static void travelSpeedShape() {
        final byte[] viewPatched = FleetCountsTransformer.patchCampaignFleetView(readClassBytes(VIEW));
        check(viewPatched != null, "CampaignFleetView patch returned null");
        final ClassNode viewNode = parse(viewPatched);
        final MethodNode advance = method(viewNode, "advance", "(F)V");
        check(advance != null, "view advance missing");
        int begin = 0;
        int end = 0;
        for (AbstractInsnNode insn : advance.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (TRAVEL.equals(call.owner) && "beginAdvance".equals(call.name)) {
                    begin++;
                } else if (TRAVEL.equals(call.owner) && "endAdvance".equals(call.name)) {
                    end++;
                }
            }
        }
        check(begin == 1 && end == 1, "view advance hooks begin=" + begin + " end=" + end);
        final byte[] memberPatched = FleetCountsTransformer.patchCampaignFleetMemberView(readClassBytes(MEMBER_VIEW));
        check(memberPatched != null, "CampaignFleetMemberView patch returned null");
        final ClassNode memberNode = parse(memberPatched);
        final MethodNode memberAdvance = method(memberNode, "advance",
                "(FLcom/fs/starfarer/campaign/fleet/CampaignFleetView;)V");
        check(memberAdvance != null, "member view advance missing");
        int replaced = 0;
        int leftover = 0;
        boolean precededByViewLoad = false;
        AbstractInsnNode previous = null;
        for (AbstractInsnNode insn : memberAdvance.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (TRAVEL.equals(call.owner) && "getFrameTravelSpeed".equals(call.name)) {
                    replaced++;
                    precededByViewLoad = previous != null && previous.getOpcode() == Opcodes.ALOAD && ((org.objectweb.asm.tree.VarInsnNode) previous).var == 2;
                    check("(Lcom/fs/starfarer/campaign/fleet/CampaignFleet;Lcom/fs/starfarer/campaign/fleet/CampaignFleetView;)F".equals(call.desc), "helper descriptor");
                } else if (FLEET.equals(call.owner) && "getTravelSpeed".equals(call.name)) {
                    leftover++;
                }
            }
            previous = insn;
        }
        check(replaced == 1 && leftover == 0 && precededByViewLoad, "member view call site replaced=" + replaced + " leftover=" + leftover);
    }

    private static void strengthShape() {
        final byte[] patched = FleetStrengthTransformer.patchCampaignFleet(readClassBytes(FLEET));
        check(patched != null, "CampaignFleet strength patch returned null");
        final ClassNode node = parse(patched);
        check(node.interfaces.contains(STRENGTH_BRIDGE), "strength bridge interface missing");
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        check(countInvocations(readResolve, STRENGTH_SUPPORT, "invalidate") == 1, "strength readResolve invalidate");
        final MethodNode clone = method(node, "clone", "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;");
        check(countInvocations(clone, STRENGTH_SUPPORT, "invalidate") == 2, "strength clone invalidate hooks");
        check(FleetStrengthTransformer.patchCampaignFleet(readClassBytes(VIEW)) == null, "wrong class rejected for strength patch");
        try {
            check(FleetStrengthCacheBridge.class.getDeclaredMethod("ssoptimizer$refreshOwnStrength", long.class).isDefault(), "default refreshOwnStrength");
            check(FleetStrengthCacheBridge.class.getDeclaredMethod("ssoptimizer$getCachedOwnStrength").isDefault(), "default getCachedOwnStrength");
            check(FleetStrengthCacheBridge.class.getDeclaredMethod("ssoptimizer$invalidateStrengthCache").isDefault(), "default invalidateStrengthCache");
        } catch (NoSuchMethodException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void combinedPatch() {
        final byte[] original = readClassBytes(FLEET);
        final byte[] counts = FleetCountsTransformer.patchCampaignFleet(original);
        final byte[] both = FleetStrengthTransformer.patchCampaignFleet(counts);
        check(both != null, "combined patch returned null");
        final ClassNode node = parse(both);
        check(node.interfaces.contains(STRENGTH_BRIDGE), "combined bridge interface");
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        check(countInvocations(readResolve, SUPPORT, "invalidate") == 1, "combined counts invalidate");
        check(countInvocations(readResolve, STRENGTH_SUPPORT, "invalidate") == 1, "combined strength invalidate");
        final MethodNode updateCounts = method(node, "updateCounts", "()V");
        check(countInvocations(updateCounts, SUPPORT, "tryReuseCounts") == 1, "combined updateCounts head");
        check(countInvocations(updateCounts, SUPPORT, "computeProfile") == 1, "combined profile redirect");
        check(countInvocations(updateCounts, SUPPORT, "computeStrength") == 1, "combined strength redirect");
        check(countInvocations(updateCounts, SUPPORT, "endUpdateCounts") == 1, "combined updateCounts return hook");
        final byte[] countsAgain = FleetCountsTransformer.patchCampaignFleet(both);
        check(countsAgain != null, "counts patch accepts already strength-patched bytes");
    }

    private static int countInvocations(final MethodNode method, final String owner, final String name) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (owner.equals(call.owner) && name.equals(call.name)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static ClassNode parse(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static byte[] viewBytes() {
        return readClassBytes(VIEW);
    }

    private static byte[] readClassBytes(final String internalName) {
        try (InputStream in = FleetCacheTransformerTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            if (in == null) {
                throw new IllegalStateException("missing class resource: " + internalName);
            }
            return in.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
