/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

public record MatchPlan(boolean matched, String method, String desc, String reason, Grid grid) {
    public MatchPlan(boolean bl, String string, String string2, String string3) {
        this(bl, string, string2, string3, null);
    }

    public static MatchPlan miss(String string) {
        return new MatchPlan(false, "", "", string);
    }

    public static MatchPlan hit(String string, String string2) {
        return new MatchPlan(true, string, string2, "unique contract");
    }

    public record Grid(String width, String height, String cells, String map, String add, String remove, int sx, int ex, int sy, int ey) {
    }
}

