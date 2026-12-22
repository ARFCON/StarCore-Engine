/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.agent.campaign.FleetBroadphase;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FleetBroadphasePatch
implements CombatPatch {
    private static final String OWNER = "com/fs/starfarer/campaign/BaseLocation";
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String HOOK = "io/combatturbo/agent/campaign/FleetBroadphase";
    private static final String PLAN = "Lio/combatturbo/agent/campaign/FleetBroadphase;";
    private static final String DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String BUILD = "(Ljava/util/List;)Lio/combatturbo/agent/campaign/FleetBroadphase;";
    private static final String NEXT = "(Lio/combatturbo/agent/campaign/FleetBroadphase;II)I";
    private static final Map<String, String> RC8 = Map.of("com/fs/starfarer/campaign/BaseLocation", "63ec74432468ce2725a6734047dd1f6be5b29fe8231c2836156e772a8ae4ff47", "com/fs/starfarer/campaign/fleet/CampaignFleet", "0d16b1e23a321d0647c9fd4a7a010170894a09298c17385775c21f91b333a5a9", "com/fs/starfarer/campaign/BaseCampaignEntity", "ede78d287efcf5e7266f15ebf15f1c7ffe864b5da1a11984755e46702d532ed1", "com/fs/starfarer/campaign/rules/Memory", "bcfd3404067ce0a14e4ba3eb162b0c685be6b92e94e3b83bb880b9604f0cfb18", "com/fs/starfarer/campaign/CampaignEngine", "33f6b6b1f9fbaf5fd3056801ff9311a359915e8d6514e85daecd2d275a1ec23c", "com/fs/starfarer/prototype/Utils", "95658716ae8ee194c9700a2ffdf84f9af400dbc40614a47c2885ae4d755cf579", "com/fs/starfarer/settings/StarfarerSettings", "774cbd023c56f9469e7cac87d302c4850d7ac0e32808d3a702270418275f93a6");

    @Override
    public String id() {
        return "campaign-fleet-broadphase";
    }

    @Override
    public String description() {
        return "Ordered RC8 same-location fleet spatial broadphase";
    }

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return OWNER.equals(string);
    }

    private static AbstractInsnNode real(AbstractInsnNode abstractInsnNode) {
        while (abstractInsnNode != null && abstractInsnNode.getOpcode() < 0) {
            abstractInsnNode = abstractInsnNode.getNext();
        }
        return abstractInsnNode;
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static boolean v(AbstractInsnNode abstractInsnNode, int n, int n2) {
        if (!(abstractInsnNode instanceof VarInsnNode)) return false;
        VarInsnNode varInsnNode = (VarInsnNode)abstractInsnNode;
        if (abstractInsnNode.getOpcode() != n) return false;
        if (varInsnNode.var != n2) return false;
        return true;
    }

    /*
     * Enabled force condition propagation
     * Lifted jumps to return sites
     */
    private static boolean c(AbstractInsnNode abstractInsnNode, String string, String string2, String string3) {
        if (!(abstractInsnNode instanceof MethodInsnNode)) return false;
        MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
        if (!methodInsnNode.owner.equals(string)) return false;
        if (!methodInsnNode.name.equals(string2)) return false;
        if (!methodInsnNode.desc.equals(string3)) return false;
        return true;
    }

    private static boolean loadLeft(AbstractInsnNode abstractInsnNode) {
        VarInsnNode varInsnNode;
        AbstractInsnNode abstractInsnNode2;
        if (abstractInsnNode != null && abstractInsnNode.getOpcode() == 1 && (abstractInsnNode2 = FleetBroadphasePatch.real(abstractInsnNode.getNext())) instanceof VarInsnNode && (varInsnNode = (VarInsnNode)abstractInsnNode2).getOpcode() == 58) {
            abstractInsnNode = FleetBroadphasePatch.real(varInsnNode.getNext());
        }
        return FleetBroadphasePatch.v(abstractInsnNode, 25, 9);
    }

    private static Shape shape(ClassNode classNode) {
        if (!OWNER.equals(classNode.name)) {
            return null;
        }
        List<MethodNode> list = StructuralMatcher.methods(classNode, DESC).stream().filter(methodNode -> methodNode.name.equals("advance")).toList();
        if (list.size() != 1) {
            return null;
        }
        MethodNode methodNode2 = list.get(0);
        AbstractInsnNode abstractInsnNode = null;
        AbstractInsnNode abstractInsnNode2 = null;
        AbstractInsnNode abstractInsnNode3 = null;
        AbstractInsnNode abstractInsnNode4 = null;
        AbstractInsnNode abstractInsnNode5 = null;
        boolean bl = false;
        for (AbstractInsnNode abstractInsnNode6 : methodNode2.instructions) {
            AbstractInsnNode abstractInsnNode7;
            AbstractInsnNode abstractInsnNode8;
            AbstractInsnNode abstractInsnNode9;
            if (abstractInsnNode6 instanceof LdcInsnNode) {
                abstractInsnNode9 = (LdcInsnNode)abstractInsnNode6;
                if ("Checking combat initiation".equals(((LdcInsnNode)abstractInsnNode9).cst)) {
                    bl = true;
                }
            }
            if (abstractInsnNode6 instanceof LdcInsnNode) {
                abstractInsnNode9 = (LdcInsnNode)abstractInsnNode6;
                if ("Checking station interaction".equals(((LdcInsnNode)abstractInsnNode9).cst)) {
                    bl = false;
                }
            }
            if (!bl) continue;
            if (FleetBroadphasePatch.v(abstractInsnNode6, 58, 7)) {
                if (abstractInsnNode != null) {
                    return null;
                }
                abstractInsnNode = abstractInsnNode6;
            }
            if (FleetBroadphasePatch.v(abstractInsnNode6, 21, 10) && FleetBroadphasePatch.v(FleetBroadphasePatch.real(abstractInsnNode6.getNext()), 25, 7) && FleetBroadphasePatch.c(abstractInsnNode9 = FleetBroadphasePatch.real(FleetBroadphasePatch.real(abstractInsnNode6.getNext()).getNext()), "java/util/List", "size", "()I") && (abstractInsnNode8 = FleetBroadphasePatch.real(abstractInsnNode9.getNext())) instanceof JumpInsnNode && (abstractInsnNode7 = (JumpInsnNode)abstractInsnNode8).getOpcode() == 161 && FleetBroadphasePatch.v(FleetBroadphasePatch.real(((JumpInsnNode)abstractInsnNode7).label), 25, 7)) {
                if (abstractInsnNode2 != null) {
                    return null;
                }
                abstractInsnNode2 = abstractInsnNode6;
            }
            if (abstractInsnNode6.getOpcode() == 150 && (abstractInsnNode8 = FleetBroadphasePatch.real(abstractInsnNode6.getNext())) instanceof JumpInsnNode && (abstractInsnNode9 = (JumpInsnNode)abstractInsnNode8).getOpcode() == 156 && (abstractInsnNode8 = FleetBroadphasePatch.real(((JumpInsnNode)abstractInsnNode9).label)) instanceof IincInsnNode) {
                abstractInsnNode7 = (IincInsnNode)abstractInsnNode8;
                if (((IincInsnNode)abstractInsnNode7).var == 10 && ((IincInsnNode)abstractInsnNode7).incr == 1 && FleetBroadphasePatch.loadLeft(FleetBroadphasePatch.real(abstractInsnNode9.getNext()))) {
                    abstractInsnNode8 = FleetBroadphasePatch.real(abstractInsnNode9.getNext());
                    if (abstractInsnNode8.getOpcode() == 1) {
                        abstractInsnNode8 = FleetBroadphasePatch.real(FleetBroadphasePatch.real(abstractInsnNode8.getNext()).getNext());
                    }
                    if (FleetBroadphasePatch.c(FleetBroadphasePatch.real(abstractInsnNode8.getNext()), FLEET, "getFaction", "()Lcom/fs/starfarer/campaign/Faction;")) {
                        if (abstractInsnNode5 != null) {
                            return null;
                        }
                        abstractInsnNode5 = FleetBroadphasePatch.real(abstractInsnNode9.getNext());
                    }
                }
            }
            if (abstractInsnNode6.getOpcode() == 130 && (abstractInsnNode7 = FleetBroadphasePatch.real(abstractInsnNode6.getNext())) instanceof JumpInsnNode && (abstractInsnNode9 = (JumpInsnNode)abstractInsnNode7).getOpcode() == 153 && abstractInsnNode3 == null && FleetBroadphasePatch.loadLeft(FleetBroadphasePatch.real(abstractInsnNode9.getNext()))) {
                abstractInsnNode3 = FleetBroadphasePatch.real(abstractInsnNode9.getNext());
            }
            if (!FleetBroadphasePatch.c(abstractInsnNode6, FLEET, "getInteractionTarget", "()Lcom/fs/starfarer/api/campaign/SectorEntityToken;") || !((abstractInsnNode8 = FleetBroadphasePatch.real(abstractInsnNode6.getNext())) instanceof VarInsnNode)) continue;
            abstractInsnNode9 = (VarInsnNode)abstractInsnNode8;
            if (((VarInsnNode)abstractInsnNode9).var != 11 || !((abstractInsnNode8 = FleetBroadphasePatch.real(abstractInsnNode9.getNext())) instanceof JumpInsnNode) || (abstractInsnNode7 = (JumpInsnNode)abstractInsnNode8).getOpcode() != 165 || !FleetBroadphasePatch.loadLeft(FleetBroadphasePatch.real(((JumpInsnNode)abstractInsnNode7).label))) continue;
            if (abstractInsnNode4 != null) {
                return null;
            }
            abstractInsnNode4 = FleetBroadphasePatch.real(((JumpInsnNode)abstractInsnNode7).label);
        }
        return abstractInsnNode == null || abstractInsnNode2 == null || abstractInsnNode3 == null || abstractInsnNode4 == null || abstractInsnNode5 == null ? null : new Shape(methodNode2, abstractInsnNode, abstractInsnNode2, abstractInsnNode3, abstractInsnNode4, abstractInsnNode5);
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        return FleetBroadphasePatch.shape(classNode) == null ? MatchPlan.miss("RC8 combat loop anchors changed") : MatchPlan.hit("advance", DESC);
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    @Override
    public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        if (VersionProfile.current().isRc10()) {
            return MatchPlan.miss("RC10 opt-in not ported");
        }
        try {
            if (classLoader != ClassLoader.getSystemClassLoader()) return MatchPlan.miss("agent runtime not visible");
            if (Class.forName(FleetBroadphase.class.getName(), false, classLoader) != FleetBroadphase.class) {
                return MatchPlan.miss("agent runtime not visible");
            }
            Iterator<Map.Entry<String, String>> iterator = RC8.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<String, String> entry = iterator.next();
                InputStream inputStream = classLoader.getResourceAsStream(entry.getKey() + ".class");
                try {
                    if (inputStream != null && HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(inputStream.readAllBytes())).equals(entry.getValue())) continue;
                    MatchPlan matchPlan2 = MatchPlan.miss("RC8 dependency drift: " + entry.getKey());
                    return matchPlan2;
                }
                finally {
                    if (inputStream == null) continue;
                    inputStream.close();
                }
            }
            return matchPlan;
        }
        catch (Exception | LinkageError throwable) {
            return MatchPlan.miss("RC8 dependency check: " + throwable.getClass().getSimpleName());
        }
    }

    private static InsnList ins(AbstractInsnNode ... abstractInsnNodeArray) {
        InsnList insnList = new InsnList();
        for (AbstractInsnNode abstractInsnNode : abstractInsnNodeArray) {
            insnList.add(abstractInsnNode);
        }
        return insnList;
    }

    private static MethodInsnNode hook(String string, String string2) {
        return new MethodInsnNode(184, HOOK, string, string2, false);
    }

    private static InsnList invalidate(int n) {
        return FleetBroadphasePatch.ins(new InsnNode(1), new VarInsnNode(58, n));
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        Shape shape = Objects.requireNonNull(FleetBroadphasePatch.shape(classNode));
        MethodNode methodNode = shape.method;
        int n = methodNode.maxLocals++;
        methodNode.instructions.insert(shape.init, FleetBroadphasePatch.ins(new VarInsnNode(25, 7), FleetBroadphasePatch.hook("build", BUILD), new VarInsnNode(58, n)));
        methodNode.instructions.insertBefore(shape.guard, FleetBroadphasePatch.ins(new VarInsnNode(25, n), new VarInsnNode(21, 8), new VarInsnNode(21, 10), FleetBroadphasePatch.hook("next", NEXT), new VarInsnNode(54, 10)));
        methodNode.instructions.insertBefore(shape.xorBody, FleetBroadphasePatch.invalidate(n));
        methodNode.instructions.insertBefore(shape.targetBody, FleetBroadphasePatch.invalidate(n));
        methodNode.instructions.insertBefore(shape.nearBody, FleetBroadphasePatch.invalidate(n));
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        VarInsnNode varInsnNode;
        Shape shape = FleetBroadphasePatch.shape(classNode);
        if (shape == null) {
            return false;
        }
        AbstractInsnNode abstractInsnNode = FleetBroadphasePatch.real(FleetBroadphasePatch.real(shape.init.getNext()).getNext());
        AbstractInsnNode abstractInsnNode2 = FleetBroadphasePatch.real(abstractInsnNode.getNext());
        if (!(abstractInsnNode2 instanceof VarInsnNode) || (varInsnNode = (VarInsnNode)abstractInsnNode2).getOpcode() != 58) {
            return false;
        }
        for (AbstractInsnNode abstractInsnNode3 : List.of(shape.xorBody, shape.targetBody, shape.nearBody)) {
            if (abstractInsnNode3.getOpcode() == 1 && FleetBroadphasePatch.v(FleetBroadphasePatch.real(abstractInsnNode3.getNext()), 58, varInsnNode.var)) continue;
            return false;
        }
        return StructuralMatcher.calls(shape.method, 184, HOOK, "build", BUILD) == 1L && StructuralMatcher.calls(shape.method, 184, HOOK, "next", NEXT) == 1L;
    }

    private record Shape(MethodNode method, AbstractInsnNode init, AbstractInsnNode guard, AbstractInsnNode xorBody, AbstractInsnNode targetBody, AbstractInsnNode nearBody) {
    }
}

