/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import java.util.regex.Pattern;

public final class PatternCacheRuntime {
    private static final Pattern OPEN = Pattern.compile("<highlight>");
    private static final Pattern CLOSE = Pattern.compile("</highlight>");

    private PatternCacheRuntime() {
    }

    public static String stripOpen(String string) {
        return OPEN.matcher(string).replaceAll("");
    }

    public static String stripClose(String string) {
        return CLOSE.matcher(string).replaceAll("");
    }
}

