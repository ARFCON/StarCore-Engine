/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.MatchPlan;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;

public interface CombatPatch {
    public String id();

    public String description();

    public boolean defaultEnabled();

    public boolean targetCandidateFilter(String var1);

    public MatchPlan inspect(ClassNode var1);

    default public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        return matchPlan;
    }

    public void apply(ClassNode var1, MatchPlan var2);

    public boolean postVerify(ClassNode var1);

    default public boolean postVerify(ClassNode classNode, ClassNode classNode2) {
        return this.postVerify(classNode2);
    }

    default public void onCommit(ClassLoader classLoader, String string) {
    }

    default public void onReject(ClassLoader classLoader, String string) {
    }
}

