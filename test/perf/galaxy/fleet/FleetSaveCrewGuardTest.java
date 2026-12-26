package perf.galaxy.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.FleetCountsTransformer;
import perf.galaxy.stat.StatMutationBridge;
import perf.galaxy.test.TestRunner;

/**
 * Regression fixture for the encounter temp-save crew loss. Battle.genCombined shares player fleet
 * members with an AI-mode combined fleet; FleetMember.writeReplace used to clear their live crew
 * composition, so the ship became non-deployable. The fixture checks the real transformed bytecode
 * calls the guard and models the live crewFraction/canBeDeployedForCombat outcome; it also guards
 * the fleet cache package against deploy/CR/mothball writes.
 */
public final class FleetSaveCrewGuardTest {
    private static final String MEMBER_RESOURCE = "com/fs/starfarer/campaign/fleet/FleetMember.class";
    private static final String MEMBER_NAME = "com.fs.starfarer.campaign.fleet.FleetMember";
    private static final String SAVE_SUPPORT = "perf/galaxy/fleet/FleetSaveCrewSupport";
    private static final String SAVE_GUARD = "shouldClearCrewOnSave";
    private static final String MEMBER_API_DESC = "Lcom/fs/starfarer/api/fleet/FleetMemberAPI;";
    private static final float MIN_CREW = 6.0f;
    private static final float LIVE_CR = 0.7f;
    private static final float NO_DEPLOY_CREW = 0.05f;
    private static final Set<String> BANNED_MUTATORS = new HashSet<String>(Arrays.asList(
            "setMothballed", "setCR", "setCrewComposition", "setCrew", "setMarines",
            "setVariant", "setFleetData", "setFleetCommanderForStats",
            "addFleetMember", "removeFleetMember"));

    private FleetSaveCrewGuardTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("fleet save guard: temp save keeps player crew deployable", FleetSaveCrewGuardTest::tempSaveKeepsPlayerCrew);
        runner.run("fleet save guard: non-player AI crew clearing is unchanged", FleetSaveCrewGuardTest::npcAiClearingUnchanged);
        runner.run("fleet save guard: non-AI fleet and null inputs stay safe", FleetSaveCrewGuardTest::nonAiAndNullInputsSafe);
        runner.run("fleet cache: deploy/CR/mothball fields are never written", FleetSaveCrewGuardTest::cachesNeverWriteDeployState);
        runner.run("fleet save guard: transformed FleetMember class verifies", FleetSaveCrewGuardTest::patchedClassVerifies);
    }

    private static void tempSaveKeepsPlayerCrew() {
        final byte[] original;
        try {
            original = classBytes(MEMBER_RESOURCE);
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
        byte[] patched = FleetCountsTransformer.patchFleetMember(original);
        if (patched == null) {
            patched = original;
        }
        final MethodNode writeReplace = writeReplace(patched);
        check(writeReplace != null, "FleetMember.writeReplace present");
        check(callsGuard(writeReplace), "FleetMember.writeReplace must call " + SAVE_SUPPORT + "." + SAVE_GUARD
                + " before clearing AI-mode crew");
        check(fieldWrites(writeReplace, "crewComposition") == 2,
                "writeReplace keeps both crew clearing sites, got " + fieldWrites(writeReplace, "crewComposition"));
        final Class<?> patchedClass = definePatched(patched);
        try {
            check(patchedClass.getDeclaredMethod("writeReplace") != null, "patched writeReplace is visible");
        } catch (NoSuchMethodException failure) {
            throw new AssertionError(failure);
        }

        final CampaignFleetAPI ai = fleet(true, false);
        final FleetMemberAPI playerShip = member(data(ai), person(true), null);
        final float before = modeledCrewFraction(MIN_CREW, true, true);
        final boolean deployableBefore = canBeDeployed(before);
        final boolean clearsOnSave = FleetSaveCrewSupport.shouldClearCrewOnSave(playerShip);
        final float after = modeledCrewFraction(clearsOnSave ? 0.0f : MIN_CREW, true, true);
        final boolean deployableAfter = canBeDeployed(after);
        check(!clearsOnSave, "player member in AI combined fleet must not clear crew on save");
        check(before > 0.0f && deployableBefore, "player ship starts deployable");
        check(after > 0.0f, "temp save keeps player crewFraction > 0, got " + after);
        check(deployableAfter, "temp save keeps canBeDeployedForCombat true");
    }

    private static void npcAiClearingUnchanged() {
        final CampaignFleetAPI ai = fleet(true, false);
        final FleetMemberAPI npcShip = member(data(ai), person(false), null);
        final boolean clearsOnSave = FleetSaveCrewSupport.shouldClearCrewOnSave(npcShip);
        check(clearsOnSave, "NPC AI member still clears crew on save");
        check(modeledCrewFraction(clearsOnSave ? 0.0f : MIN_CREW, false, true) == 1.0f,
                "NPC AI fleet keeps the vanilla AI crewFraction=1.0 bypass");
    }

    private static void patchedClassVerifies() {
        final byte[] original;
        try {
            original = classBytes(MEMBER_RESOURCE);
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
        final byte[] patched = FleetCountsTransformer.patchFleetMember(original);
        check(patched != null, "FleetMember bytes are transformed");
        final Class<?> patchedClass = definePatched(patched);
        check(patchedClass.getName().equals(MEMBER_NAME), "patched class name is " + patchedClass.getName());
    }

    private static Class<?> definePatched(final byte[] bytes) {
        try {
            return new PatchedLoader(FleetSaveCrewGuardTest.class.getClassLoader()).define(MEMBER_NAME, bytes);
        } catch (ClassFormatError | VerifyError | ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void nonAiAndNullInputsSafe() {
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(null), "null member never clears");
        final CampaignFleetAPI ai = fleet(true, false);
        final PersonAPI player = person(true);
        final PersonAPI npc = person(false);
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(ai), player, null)),
                "AI fleet with player commander keeps crew");
        check(FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(ai), npc, null)),
                "AI fleet with NPC commander clears crew");
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(fleet(false, false)), player, null)),
                "non-AI fleet never clears crew");
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(member(null, player, null)),
                "null fleetData never clears crew");
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(null), player, null)),
                "null fleet never clears crew");
        check(!FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(ai), null, data(fleet(true, true)))),
                "player stats fleet fallback keeps crew");
        check(FleetSaveCrewSupport.shouldClearCrewOnSave(member(data(ai), null, data(fleet(true, false)))),
                "non-player stats fleet fallback still clears crew");
    }

    private static void cachesNeverWriteDeployState() {
        final List<String> offenders = scanFleetPackageMutators();
        check(offenders.isEmpty(), "fleet package calls deploy-state mutators: " + offenders);
        final DeployState state = new DeployState();
        final FleetMemberAPI member = state.memberProxy();
        final boolean beforeDeployable = state.deployable();
        final float beforeCrew = state.crewFraction;
        final float beforeCr = state.cr;
        final boolean beforeMothball = state.mothballed;
        final FleetCountsCacheSupport.Signature signature = FleetCountsCacheSupport.scanSafely(
                Collections.singletonList(member), false);
        check(!signature.unavailable && signature.count == 1, "cache scan reads the fixture member");
        check(state.crewFraction == beforeCrew && state.cr == beforeCr && state.mothballed == beforeMothball,
                "cache scan leaves crew/CR/mothball untouched");
        check(state.mutatorCalls == 0, "cache scan never invokes deploy-state setters");
        check(state.deployable() == beforeDeployable && state.deployable(),
                "canBeDeployedForCombat remains true after cache scan");
    }

    private static List<String> scanFleetPackageMutators() {
        final URL root = FleetSaveCrewGuardTest.class.getClassLoader().getResource("perf/galaxy/fleet");
        check(root != null && "file".equals(root.getProtocol()), "fleet package directory available: " + root);
        final List<String> offenders = new ArrayList<String>();
        try {
            final Path dir = Paths.get(root.toURI());
            final List<Path> files = new ArrayList<Path>();
            try (Stream<Path> stream = Files.walk(dir)) {
                stream.filter(path -> path.toString().endsWith(".class")).forEach(files::add);
            }
            check(!files.isEmpty(), "fleet class files found");
            for (final Path file : files) {
                final ClassNode node = parse(Files.readAllBytes(file));
                for (final MethodNode method : node.methods) {
                    for (final AbstractInsnNode insn : method.instructions.toArray()) {
                        if (!(insn instanceof MethodInsnNode)) {
                            continue;
                        }
                        final MethodInsnNode call = (MethodInsnNode) insn;
                        if (BANNED_MUTATORS.contains(call.name)) {
                            offenders.add(node.name + "." + method.name + " -> " + call.owner + "." + call.name);
                        }
                    }
                }
            }
        } catch (IOException | URISyntaxException failure) {
            throw new AssertionError(failure);
        }
        return offenders;
    }

    private static MethodNode writeReplace(final byte[] classBytes) {
        final ClassNode node = parse(classBytes);
        for (final MethodNode method : node.methods) {
            if ("writeReplace".equals(method.name) && "()Ljava/lang/Object;".equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static boolean callsGuard(final MethodNode method) {
        boolean sawGuard = false;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                final MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKESTATIC && SAVE_SUPPORT.equals(call.owner)
                        && SAVE_GUARD.equals(call.name)
                        && ("(" + MEMBER_API_DESC + ")Z").equals(call.desc)) {
                    sawGuard = true;
                }
            }
            if (sawGuard && insn.getOpcode() == Opcodes.IFEQ) {
                return true;
            }
        }
        return false;
    }

    private static int fieldWrites(final MethodNode method, final String fieldName) {
        int writes = 0;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof FieldInsnNode && insn.getOpcode() == Opcodes.PUTFIELD
                    && fieldName.equals(((FieldInsnNode) insn).name)) {
                writes++;
            }
        }
        return writes;
    }

    /** Mirrors FleetMember.getCrewFraction: player commander disables the AI-fleet bypass. */
    private static float modeledCrewFraction(final float crew, final boolean playerCommander,
                                             final boolean aiFleet) {
        if (MIN_CREW <= 0.0f || (!playerCommander && aiFleet)) {
            return 1.0f;
        }
        return Math.min(1.0f, crew / MIN_CREW);
    }

    private static boolean canBeDeployed(final float crewFraction) {
        return LIVE_CR >= 0.0f && crewFraction >= NO_DEPLOY_CREW;
    }

    private static final class DeployState {
        float crewFraction = 1.0f;
        float cr = LIVE_CR;
        boolean mothballed;
        int mutatorCalls;

        boolean deployable() {
            return !mothballed && cr >= 0.0f && crewFraction >= NO_DEPLOY_CREW;
        }

        FleetMemberAPI memberProxy() {
            final GenStat profile = new GenStat();
            final GenStat strength = new GenStat();
            final MutableShipStatsAPI stats = (MutableShipStatsAPI) Proxy.newProxyInstance(
                    FleetSaveCrewGuardTest.class.getClassLoader(), new Class<?>[] { MutableShipStatsAPI.class },
                    (proxy, method, args) -> {
                        if ("getSensorProfile".equals(method.getName())) {
                            return profile;
                        }
                        if ("getSensorStrength".equals(method.getName())) {
                            return strength;
                        }
                        return defaultValue(method.getReturnType());
                    });
            return (FleetMemberAPI) Proxy.newProxyInstance(
                    FleetSaveCrewGuardTest.class.getClassLoader(), new Class<?>[] { FleetMemberAPI.class },
                    (proxy, method, args) -> {
                        final String name = method.getName();
                        if ("getStats".equals(name)) {
                            return stats;
                        }
                        if ("isMothballed".equals(name)) {
                            return Boolean.valueOf(mothballed);
                        }
                        if ("canBeDeployedForCombat".equals(name)) {
                            return Boolean.valueOf(deployable());
                        }
                        if (BANNED_MUTATORS.contains(name)) {
                            mutatorCalls++;
                            throw new AssertionError("unexpected deploy-state mutation: " + name);
                        }
                        if ("toString".equals(name)) {
                            return "DeployStateMember";
                        }
                        return defaultValue(method.getReturnType());
                    });
        }
    }

    private static final class GenStat extends MutableStat implements StatMutationBridge {
        GenStat() {
            super(0.0f);
        }

        @Override
        public int ssoptimizer$getMutationGeneration() {
            return 1;
        }
    }

    private static final class PatchedLoader extends ClassLoader {
        PatchedLoader(final ClassLoader parent) {
            super(parent);
        }

        Class<?> define(final String name, final byte[] bytes) throws ClassNotFoundException {
            final Class<?> type = defineClass(name, bytes, 0, bytes.length);
            resolveClass(type);
            return type;
        }
    }

    private static byte[] classBytes(final String resource) throws IOException {
        try (InputStream in = FleetSaveCrewGuardTest.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing class resource: " + resource);
            }
            return in.readAllBytes();
        }
    }

    private static ClassNode parse(final byte[] bytes) {
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return node;
    }

    private static CampaignFleetAPI fleet(final boolean ai, final boolean player) {
        return (CampaignFleetAPI) Proxy.newProxyInstance(FleetSaveCrewGuardTest.class.getClassLoader(),
                new Class<?>[] { CampaignFleetAPI.class }, (proxy, method, args) -> {
                    if ("isAIMode".equals(method.getName())) {
                        return Boolean.valueOf(ai);
                    }
                    if ("isPlayerFleet".equals(method.getName())) {
                        return Boolean.valueOf(player);
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static FleetDataAPI data(final CampaignFleetAPI fleet) {
        return (FleetDataAPI) Proxy.newProxyInstance(FleetSaveCrewGuardTest.class.getClassLoader(),
                new Class<?>[] { FleetDataAPI.class }, (proxy, method, args) -> {
                    if ("getFleet".equals(method.getName())) {
                        return fleet;
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static PersonAPI person(final boolean player) {
        return (PersonAPI) Proxy.newProxyInstance(FleetSaveCrewGuardTest.class.getClassLoader(),
                new Class<?>[] { PersonAPI.class }, (proxy, method, args) -> {
                    if ("isPlayer".equals(method.getName())) {
                        return Boolean.valueOf(player);
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static FleetMemberAPI member(final FleetDataAPI data, final PersonAPI commander,
                                         final FleetDataAPI statsData) {
        return (FleetMemberAPI) Proxy.newProxyInstance(FleetSaveCrewGuardTest.class.getClassLoader(),
                new Class<?>[] { FleetMemberAPI.class }, (proxy, method, args) -> {
                    if ("getFleetData".equals(method.getName())) {
                        return data;
                    }
                    if ("getFleetCommanderForStats".equals(method.getName())) {
                        return commander;
                    }
                    if ("getFleetDataForStats".equals(method.getName())) {
                        return statsData;
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static Object defaultValue(final Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        if (type == float.class) {
            return Float.valueOf(0.0F);
        }
        if (type == double.class) {
            return Double.valueOf(0.0D);
        }
        if (type == long.class) {
            return Long.valueOf(0L);
        }
        if (type == int.class) {
            return Integer.valueOf(0);
        }
        if (type == short.class) {
            return Short.valueOf((short) 0);
        }
        if (type == byte.class) {
            return Byte.valueOf((byte) 0);
        }
        if (type == char.class) {
            return Character.valueOf('\0');
        }
        return null;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
