/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.MethodTimingProbe;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import java.util.List;

public final class DemoTimingPatch
extends MethodTimingProbe {
    @Override
    public String id() {
        return "method-timing";
    }

    @Override
    public String description() {
        return "Measure normal returns of the synthetic combat loop contract";
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return string.equals("fixture/CombatLoop");
    }

    private boolean contract(ClassNode classNode, MethodNode methodNode) {
        return (methodNode.access & 0x508) == 0 && StructuralMatcher.calls(methodNode, 184, "java/lang/Math", "abs", "(I)I") == 1L && StructuralMatcher.fields(methodNode, 180, classNode.name, "bias", "I") == 1L && StructuralMatcher.windows(methodNode, 21, 184, 25, 180, 96) == 1L && StructuralMatcher.windows(methodNode, 172) == 1L;
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        if (!"java/lang/Object".equals(classNode.superName)) {
            return MatchPlan.miss("superclass");
        }
        List<MethodNode> list = StructuralMatcher.methods(classNode, "(I)I").stream().filter(methodNode -> this.contract(classNode, (MethodNode)methodNode)).toList();
        return list.size() == 1 ? MatchPlan.hit(list.get((int)0).name, "(I)I") : MatchPlan.miss("expected one method, got " + list.size());
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        return StructuralMatcher.methods(classNode, "(I)I").stream().filter(methodNode -> this.contract(classNode, (MethodNode)methodNode) && StructuralMatcher.calls(methodNode, 184, "io/combatturbo/agent/TurboRuntime", "sample", "(J)V") == 1L && StructuralMatcher.calls(methodNode, 184, "java/lang/System", "nanoTime", "()J") == 1L).count() == 1L;
    }
}

