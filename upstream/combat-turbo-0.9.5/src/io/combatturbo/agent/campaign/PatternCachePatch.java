/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.agent.campaign.MarketFastpathPatch;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;

public final class PatternCachePatch
implements CombatPatch {
    public static final String TARGET = "com/fs/graphics/A/oo" + "O".repeat(254);
    public static final String TARGET_RC10 = "com/fs/graphics/A/Object";
    static final String RUNTIME = "io/combatturbo/agent/campaign/PatternCacheRuntime";
    static final String STRING = "java/lang/String";
    static final String OPEN = "<highlight>";
    static final String CLOSE = "</highlight>";
    static final String ORIGINAL = "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;";
    static final String CACHED = "(Ljava/lang/String;)Ljava/lang/String;";

    @Override
    public String id() {
        return "campaign-pattern-cache";
    }

    @Override
    public String description() {
        return "Reuse fixed highlight regexes in campaign text layout";
    }

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return TARGET.equals(string) || TARGET_RC10.equals(string);
    }

    @Override
    public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        return classLoader == ClassLoader.getSystemClassLoader() ? matchPlan : MatchPlan.miss("system loader required");
    }

    private static MethodNode method(ClassNode classNode) {
        if (!TARGET.equals(classNode.name) && !TARGET_RC10.equals(classNode.name)) {
            throw new IllegalArgumentException("target");
        }
        return classNode.methods.stream().filter(methodNode -> methodNode.name.equals("o00000") && methodNode.desc.equals("(Ljava/lang/String;Z)V")).findFirst().orElseThrow();
    }

    private static Site[] sites(ClassNode classNode) {
        MethodNode methodNode = PatternCachePatch.method(classNode);
        if (methodNode.access != 1 || !methodNode.tryCatchBlocks.isEmpty()) {
            throw new IllegalArgumentException("method");
        }
        ArrayList<Site> arrayList = new ArrayList<Site>(2);
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            LdcInsnNode ldcInsnNode;
            LdcInsnNode ldcInsnNode2;
            MethodInsnNode methodInsnNode;
            block7: {
                block6: {
                    VarInsnNode varInsnNode;
                    VarInsnNode varInsnNode2;
                    if (!(abstractInsnNode instanceof MethodInsnNode) || !MarketFastpathPatch.call(methodInsnNode = (MethodInsnNode)abstractInsnNode, 182, STRING, "replaceAll", ORIGINAL)) continue;
                    AbstractInsnNode abstractInsnNode2 = methodInsnNode.getPrevious();
                    if (!(abstractInsnNode2 instanceof LdcInsnNode)) break block6;
                    ldcInsnNode2 = (LdcInsnNode)abstractInsnNode2;
                    if (!"".equals(ldcInsnNode2.cst) || !((abstractInsnNode2 = ldcInsnNode2.getPrevious()) instanceof LdcInsnNode)) break block6;
                    ldcInsnNode = (LdcInsnNode)abstractInsnNode2;
                    if ((OPEN.equals(ldcInsnNode.cst) || CLOSE.equals(ldcInsnNode.cst)) && (abstractInsnNode2 = ldcInsnNode.getPrevious()) instanceof VarInsnNode && (varInsnNode2 = (VarInsnNode)abstractInsnNode2).getOpcode() == 25 && varInsnNode2.var == 1 && (abstractInsnNode2 = methodInsnNode.getNext()) instanceof VarInsnNode && (varInsnNode = (VarInsnNode)abstractInsnNode2).getOpcode() == 58 && varInsnNode.var == 1) break block7;
                }
                throw new IllegalArgumentException("site");
            }
            arrayList.add(new Site(ldcInsnNode, ldcInsnNode2, methodInsnNode));
        }
        if (arrayList.size() != 2 || !OPEN.equals(((LdcInsnNode)((Site)arrayList.get((int)0)).regex()).cst) || !CLOSE.equals(((LdcInsnNode)((Site)arrayList.get((int)1)).regex()).cst)) {
            throw new IllegalArgumentException("regex anchors");
        }
        return (Site[])arrayList.toArray(Site[]::new);
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        try {
            PatternCachePatch.sites(classNode);
            return MatchPlan.hit(this.id(), "fixed highlight regex anchors");
        }
        catch (RuntimeException runtimeException) {
            return MatchPlan.miss("highlight regex shape changed");
        }
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        Site[] siteArray = PatternCachePatch.sites(classNode);
        InsnList insnList = PatternCachePatch.method((ClassNode)classNode).instructions;
        for (int i = 0; i < siteArray.length; ++i) {
            insnList.remove(siteArray[i].regex());
            insnList.remove(siteArray[i].replacement());
            insnList.set(siteArray[i].call(), new MethodInsnNode(184, RUNTIME, i == 0 ? "stripOpen" : "stripClose", CACHED, false));
        }
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        MethodNode methodNode = PatternCachePatch.method(classNode);
        return StructuralMatcher.calls(methodNode, 184, RUNTIME, "stripOpen", CACHED) == 1L && StructuralMatcher.calls(methodNode, 184, RUNTIME, "stripClose", CACHED) == 1L && StructuralMatcher.calls(methodNode, 182, STRING, "replaceAll", ORIGINAL) == 0L;
    }

    private record Site(AbstractInsnNode regex, AbstractInsnNode replacement, MethodInsnNode call) {
    }
}

