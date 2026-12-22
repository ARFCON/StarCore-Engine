/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.Map;

public final class ModProfilerPatch
implements CombatPatch {
    static final String B = "com/fs/starfarer/";
    static final String C = "com/fs/starfarer/campaign/";
    static final String A = "com/fs/starfarer/api/";
    static final String R = "io/combatturbo/agent/campaign/ModProfilerRuntime";
    static final Map<String, Integer> EXPECT = Map.ofEntries(Map.entry("com/fs/starfarer/BaseGameState", 3), Map.entry("com/fs/starfarer/combat/CombatState", 2), Map.entry("com/fs/starfarer/campaign/CampaignEngine", 25), Map.entry("com/fs/starfarer/campaign/BaseLocation", 1), Map.entry("com/fs/starfarer/campaign/econ/Economy", 4), Map.entry("com/fs/starfarer/campaign/econ/Market", 3), Map.entry("com/fs/starfarer/campaign/econ/reach/ReachEconomyStepper", 1), Map.entry("com/fs/starfarer/api/campaign/listeners/ListenerUtil", 63), Map.entry("com/fs/starfarer/title/Object/L$Oo", 1), Map.entry("com/fs/starfarer/combat/entities/Ship", 1), Map.entry("com/fs/starfarer/campaign/fleet/CampaignFleet", 1));

    @Override
    public String id() {
        return "mod-profiler";
    }

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public String description() {
        return "Bounded frame, substep, economy and callback timing";
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return EXPECT.containsKey(string);
    }

    @Override
    public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        if (VersionProfile.current().isRc10()) {
            return MatchPlan.miss("RC10 opt-in not ported");
        }
        return classLoader == ClassLoader.getSystemClassLoader() ? matchPlan : MatchPlan.miss("system loader required");
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        int n = ModProfilerPatch.count(classNode, false);
        return n == EXPECT.getOrDefault(classNode.name, -9) ? MatchPlan.hit("RC8 dispatcher", "sites=" + n) : MatchPlan.miss("dispatcher sites " + n);
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        if (ModProfilerPatch.count(classNode, true) != EXPECT.get(classNode.name)) {
            throw new IllegalStateException("changed plan");
        }
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        int n = 0;
        int n2 = 0;
        int n3 = 0;
        int n4 = 0;
        int n5 = 0;
        int n6 = 0;
        for (MethodNode methodNode : classNode.methods) {
            n5 = (int)((long)n5 + StructuralMatcher.calls(methodNode, 184, R, "hotStart", "(Ljava/lang/Object;I)J"));
            n6 = (int)((long)n6 + StructuralMatcher.calls(methodNode, 184, R, "hotEnd", "(JLjava/lang/Object;I)V"));
            n = (int)((long)n + StructuralMatcher.calls(methodNode, 184, R, "begin", "(Ljava/lang/Object;I)I"));
            n4 = (int)((long)n4 + StructuralMatcher.calls(methodNode, 184, R, "end", "(IZ)V"));
            n2 = (int)((long)n2 + StructuralMatcher.calls(methodNode, 184, R, "frameStart", "(I)V"));
            n3 = (int)((long)n3 + StructuralMatcher.calls(methodNode, 184, R, "frameEnd", "()V"));
        }
        return n6 == n5 && n5 + n + n2 + n3 == EXPECT.get(classNode.name) && n4 == 2 * n && n2 == n3;
    }

    static int phase(String string, MethodNode methodNode, MethodInsnNode methodInsnNode) {
        boolean bl;
        String string2 = methodInsnNode.owner;
        String string3 = methodInsnNode.name;
        String string4 = methodInsnNode.desc;
        boolean bl2 = bl = string3.equals("advance") && string4.equals("(F)V");
        if (string.equals("com/fs/starfarer/BaseGameState") || string.equals("com/fs/starfarer/combat/CombatState")) {
            if (!methodNode.name.equals("traverse") || !methodNode.desc.equals("()Ljava/lang/String;")) {
                return -1;
            }
            if (string2.equals("com/fs/graphics/util/GLListManager") && string3.equals("nextFrame") && string4.equals("()V")) {
                return -2;
            }
            if (string2.equals("org/lwjgl/opengl/Display") && string3.equals("update") && string4.equals("(Z)V")) {
                return -3;
            }
            if (string.equals("com/fs/starfarer/BaseGameState") && string2.equals(string) && string3.equals("advance") && string4.equals("(FLcom/fs/starfarer/util/A/new;)V")) {
                return 0;
            }
        } else {
            if (string.equals("com/fs/starfarer/campaign/CampaignState") && methodNode.name.equals("advance") && string2.equals("com/fs/starfarer/campaign/CampaignEngine") && string3.equals("advance") && string4.equals("(FLcom/fs/starfarer/util/A/new;)V")) {
                return 1;
            }
            if (string.equals("com/fs/starfarer/campaign/CampaignEngine") || string.equals("com/fs/starfarer/campaign/BaseLocation")) {
                if (string2.equals("com/fs/starfarer/api/EveryFrameScript") && bl) {
                    return string.equals("com/fs/starfarer/campaign/BaseLocation") ? 13 : 6;
                }
                if (string2.equals("com/fs/starfarer/api/campaign/CampaignEventListener") && methodInsnNode.getOpcode() == 185) {
                    return 7;
                }
                if (string2.equals("com/fs/starfarer/campaign/econ/Economy") && bl) {
                    return 2;
                }
            } else if (string.equals("com/fs/starfarer/campaign/econ/Economy")) {
                if (string2.equals("com/fs/starfarer/campaign/econ/reach/ReachEconomy") && string3.equals("updateLocationMap") && string4.equals("()V")) {
                    return 3;
                }
                if (string2.equals("com/fs/starfarer/campaign/econ/reach/ReachEconomyStepper") && string3.equals("nextFrame") && string4.equals("(F)V")) {
                    return 4;
                }
                if (string2.equals("com/fs/starfarer/api/campaign/econ/MarketAPI") && bl) {
                    return 5;
                }
                if (string2.equals("com/fs/starfarer/api/campaign/econ/MarketConditionPlugin") && bl) {
                    return 9;
                }
            } else if (string.equals("com/fs/starfarer/campaign/econ/Market") && bl) {
                if (string2.equals("com/fs/starfarer/api/campaign/econ/Industry") || string2.equals("com/fs/starfarer/api/campaign/econ/MarketConditionPlugin") || string2.equals("com/fs/starfarer/api/campaign/SubmarketPlugin")) {
                    return 9;
                }
            } else {
                if (string.equals("com/fs/starfarer/campaign/econ/reach/ReachEconomyStepper") && string2.equals("com/fs/starfarer/campaign/econ/contract/iter/MultiFrameTask") && bl) {
                    return 10;
                }
                if (string.equals("com/fs/starfarer/api/campaign/listeners/ListenerUtil") && string2.startsWith("com/fs/starfarer/api/campaign/listeners/") && !string2.equals("com/fs/starfarer/api/campaign/listeners/ListenerManagerAPI") && methodInsnNode.getOpcode() == 185) {
                    return 7;
                }
                if (string.equals("com/fs/starfarer/title/Object/L$Oo") && string2.equals("com/fs/starfarer/api/combat/EveryFrameCombatPlugin") && string3.equals("advance") && string4.equals("(FLjava/util/List;)V")) {
                    return 8;
                }
                if (string.equals("com/fs/starfarer/combat/entities/Ship") && string2.equals("com/fs/starfarer/api/combat/HullModEffect") && string3.equals("advanceInCombat") && string4.equals("(Lcom/fs/starfarer/api/combat/ShipAPI;F)V")) {
                    return 11;
                }
                if (string.equals("com/fs/starfarer/campaign/fleet/CampaignFleet") && string2.equals("com/fs/starfarer/api/combat/HullModEffect") && string3.equals("advanceInCampaign") && string4.equals("(Lcom/fs/starfarer/api/fleet/FleetMemberAPI;F)V")) {
                    return 12;
                }
            }
        }
        return -1;
    }

    static MethodInsnNode rt(String string, String string2) {
        return new MethodInsnNode(184, R, string, string2, false);
    }

    static int count(ClassNode classNode, boolean bl) {
        int n = 0;
        for (MethodNode methodNode : classNode.methods) {
            int n2 = methodNode.maxLocals;
            for (AbstractInsnNode abstractInsnNode : methodNode.instructions.toArray()) {
                if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
                MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
                if (!bl && methodInsnNode.owner.equals(R)) {
                    return -99;
                }
                int n3 = ModProfilerPatch.phase(classNode.name, methodNode, methodInsnNode);
                if (n3 == -1) continue;
                ++n;
                if (!bl) continue;
                if (n3 == -2) {
                    InsnList insnList = new InsnList();
                    if (classNode.name.equals("com/fs/starfarer/BaseGameState")) {
                        insnList.add(new VarInsnNode(25, 0));
                        insnList.add(new TypeInsnNode(193, "com/fs/starfarer/campaign/CampaignState"));
                    } else {
                        insnList.add(new InsnNode(5));
                    }
                    insnList.add(ModProfilerPatch.rt("frameStart", "(I)V"));
                    methodNode.instructions.insertBefore(abstractInsnNode, insnList);
                    continue;
                }
                if (n3 == -3) {
                    methodNode.instructions.insert(abstractInsnNode, ModProfilerPatch.rt("frameEnd", "()V"));
                    continue;
                }
                if (n3 == 9 || n3 == 12 || n3 == 13) {
                    ModProfilerPatch.instrumentHot(methodNode, methodInsnNode, n3, n2);
                    continue;
                }
                ModProfilerPatch.instrument(methodNode, methodInsnNode, n3, n2);
            }
            if (classNode.name.equals("com/fs/starfarer/campaign/CampaignEngine") && methodNode.name.equals("advance") && methodNode.desc.equals("(FLcom/fs/starfarer/util/A/new;)V")) {
                ++n;
                if (bl) {
                    ModProfilerPatch.instrumentStep(methodNode);
                }
            }
            if (!bl || !classNode.name.equals("com/fs/starfarer/BaseGameState") && !classNode.name.equals("com/fs/starfarer/combat/CombatState") || !methodNode.name.equals("traverse")) continue;
            ModProfilerPatch.frameGuard(methodNode);
        }
        return n;
    }

    static void frameGuard(MethodNode methodNode) {
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions.toArray()) {
            if (abstractInsnNode.getOpcode() != 176) continue;
            methodNode.instructions.insertBefore(abstractInsnNode, ModProfilerPatch.rt("abortFrame", "()V"));
        }
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        methodNode.instructions.insert(labelNode);
        methodNode.instructions.add(labelNode2);
        methodNode.instructions.add(labelNode3);
        methodNode.instructions.add(ModProfilerPatch.rt("abortFrame", "()V"));
        methodNode.instructions.add(new InsnNode(191));
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(labelNode, labelNode2, labelNode3, null));
    }

    static void instrumentHot(MethodNode methodNode, MethodInsnNode methodInsnNode, int n, int n2) {
        int n3;
        Type[] typeArray = Type.getArgumentTypes(methodInsnNode.desc);
        int n4 = n2;
        int n5 = n4++;
        int n6 = n4;
        n4 += 2;
        int[] nArray = new int[typeArray.length];
        for (int i = 0; i < typeArray.length; ++i) {
            nArray[i] = n4;
            n4 += typeArray[i].getSize();
        }
        methodNode.maxLocals = Math.max(methodNode.maxLocals, n4);
        InsnList insnList = new InsnList();
        for (n3 = typeArray.length - 1; n3 >= 0; --n3) {
            insnList.add(new VarInsnNode(typeArray[n3].getOpcode(54), nArray[n3]));
        }
        insnList.add(new InsnNode(89));
        insnList.add(new VarInsnNode(58, n5));
        insnList.add(new InsnNode(89));
        insnList.add(new IntInsnNode(16, n));
        insnList.add(ModProfilerPatch.rt("hotStart", "(Ljava/lang/Object;I)J"));
        insnList.add(new VarInsnNode(55, n6));
        for (n3 = 0; n3 < typeArray.length; ++n3) {
            insnList.add(new VarInsnNode(typeArray[n3].getOpcode(21), nArray[n3]));
        }
        methodNode.instructions.insertBefore((AbstractInsnNode)methodInsnNode, insnList);
        InsnList insnList2 = new InsnList();
        insnList2.add(new VarInsnNode(22, n6));
        insnList2.add(new VarInsnNode(25, n5));
        insnList2.add(new IntInsnNode(16, n));
        insnList2.add(ModProfilerPatch.rt("hotEnd", "(JLjava/lang/Object;I)V"));
        methodNode.instructions.insert((AbstractInsnNode)methodInsnNode, insnList2);
    }

    static void instrumentStep(MethodNode methodNode) {
        int n = methodNode.maxLocals++;
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        InsnList insnList = new InsnList();
        insnList.add(new VarInsnNode(25, 0));
        insnList.add(new InsnNode(4));
        insnList.add(ModProfilerPatch.rt("begin", "(Ljava/lang/Object;I)I"));
        insnList.add(new VarInsnNode(54, n));
        insnList.add(labelNode);
        methodNode.instructions.insert(insnList);
        LabelNode labelNode4 = new LabelNode();
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions.toArray()) {
            if (abstractInsnNode.getOpcode() != 177) continue;
            methodNode.instructions.set(abstractInsnNode, new JumpInsnNode(167, labelNode4));
        }
        methodNode.instructions.add(labelNode2);
        methodNode.instructions.add(labelNode4);
        methodNode.instructions.add(new VarInsnNode(21, n));
        methodNode.instructions.add(new InsnNode(3));
        methodNode.instructions.add(ModProfilerPatch.rt("end", "(IZ)V"));
        methodNode.instructions.add(new InsnNode(177));
        methodNode.instructions.add(labelNode3);
        methodNode.instructions.add(new VarInsnNode(21, n));
        methodNode.instructions.add(new InsnNode(4));
        methodNode.instructions.add(ModProfilerPatch.rt("end", "(IZ)V"));
        methodNode.instructions.add(new InsnNode(191));
        methodNode.tryCatchBlocks.add(new TryCatchBlockNode(labelNode, labelNode2, labelNode3, null));
    }

    static void instrument(MethodNode methodNode, MethodInsnNode methodInsnNode, int n, int n2) {
        int n3;
        int n4;
        Type[] typeArray = Type.getArgumentTypes(methodInsnNode.desc);
        int[] nArray = new int[typeArray.length];
        int n5 = n2;
        for (n4 = 0; n4 < typeArray.length; ++n4) {
            nArray[n4] = n5;
            n5 += typeArray[n4].getSize();
        }
        n4 = n5++;
        methodNode.maxLocals = Math.max(methodNode.maxLocals, n5);
        InsnList insnList = new InsnList();
        for (n3 = typeArray.length - 1; n3 >= 0; --n3) {
            insnList.add(new VarInsnNode(typeArray[n3].getOpcode(54), nArray[n3]));
        }
        insnList.add(new InsnNode(89));
        insnList.add(new IntInsnNode(16, n));
        insnList.add(ModProfilerPatch.rt("begin", "(Ljava/lang/Object;I)I"));
        insnList.add(new VarInsnNode(54, n4));
        for (n3 = 0; n3 < typeArray.length; ++n3) {
            insnList.add(new VarInsnNode(typeArray[n3].getOpcode(21), nArray[n3]));
        }
        LabelNode labelNode = new LabelNode();
        LabelNode labelNode2 = new LabelNode();
        LabelNode labelNode3 = new LabelNode();
        LabelNode labelNode4 = new LabelNode();
        insnList.add(labelNode);
        methodNode.instructions.insertBefore((AbstractInsnNode)methodInsnNode, insnList);
        InsnList insnList2 = new InsnList();
        insnList2.add(labelNode2);
        insnList2.add(new VarInsnNode(21, n4));
        insnList2.add(new InsnNode(3));
        insnList2.add(ModProfilerPatch.rt("end", "(IZ)V"));
        insnList2.add(new JumpInsnNode(167, labelNode4));
        insnList2.add(labelNode3);
        insnList2.add(new VarInsnNode(21, n4));
        insnList2.add(new InsnNode(4));
        insnList2.add(ModProfilerPatch.rt("end", "(IZ)V"));
        insnList2.add(new InsnNode(191));
        insnList2.add(labelNode4);
        methodNode.instructions.insert((AbstractInsnNode)methodInsnNode, insnList2);
        methodNode.tryCatchBlocks.add(0, new TryCatchBlockNode(labelNode, labelNode2, labelNode3, null));
    }
}

