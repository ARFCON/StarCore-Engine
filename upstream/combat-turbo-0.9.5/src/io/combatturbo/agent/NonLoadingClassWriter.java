/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.agent.Hierarchy;
import io.combatturbo.shaded.org.objectweb.asm.ClassWriter;

final class NonLoadingClassWriter
extends ClassWriter {
    private final Hierarchy h;

    NonLoadingClassWriter(Hierarchy hierarchy) {
        super(3);
        this.h = hierarchy;
    }

    @Override
    protected String getCommonSuperClass(String string, String string2) {
        return this.h.common(string, string2);
    }
}

