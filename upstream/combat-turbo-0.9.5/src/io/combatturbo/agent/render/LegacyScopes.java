/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.render.RenderBatch;

public final class LegacyScopes {
    private static final boolean FLAMES = LegacyScopes.enabled("combatturbo.render.legacyScopes");
    private static final boolean SPRITES = LegacyScopes.enabled("combatturbo.render.legacySpriteScopes");
    private static final ThreadLocal<Frame> LOCAL = ThreadLocal.withInitial(Frame::new);

    private LegacyScopes() {
    }

    private static boolean enabled(String string) {
        return Boolean.parseBoolean(System.getProperty(string, "true"));
    }

    public static int enterFlameScope(int n) {
        return LegacyScopes.enter(FLAMES, n);
    }

    static boolean enterFlameScope() {
        return LegacyScopes.enterFlameScope(-1) == 2;
    }

    public static void exitFlameScope() {
        LegacyScopes.exit(FLAMES);
    }

    public static void enterScope() {
        LegacyScopes.enter(SPRITES, -1);
    }

    public static void exitScope() {
        LegacyScopes.exit(SPRITES);
    }

    private static int enter(boolean bl, int n) {
        int n2;
        int n3 = n2 = n == 2 ? 1 : n;
        if (!bl) {
            RenderBatch.barrierBeforeOpaque();
            return n2;
        }
        Frame frame = LOCAL.get();
        if (frame.depth++ != 0) {
            LegacyScopes.block(frame);
            return n2;
        }
        RenderBatch.State state = RenderBatch.state();
        frame.opened = false;
        if (state.pass != 1 || !state.world || state.scope != 0 || state.opaque != state.layerDepth) {
            LegacyScopes.block(frame);
            return n2;
        }
        try {
            if (n2 < 0) {
                int n4 = n2 = LegacyScopes.trusted(state) ? 1 : 0;
            }
            if (n2 == 0) {
                RenderBatch.barrierBeforeOpaque();
                return n2;
            }
            RenderBatch.flush();
            frame.opaque = state.opaque;
            frame.layerDepth = state.layerDepth;
            LegacyScopes.invalidate(state);
            state.layerDepth = 0;
            state.opaque = 0;
            frame.opened = true;
            state.legacyCheck = true;
            try {
                RenderBatch.enterScope();
            }
            catch (Error | RuntimeException throwable) {
                LegacyScopes.restore(state, frame);
                throw throwable;
            }
            finally {
                state.legacyCheck = false;
            }
            return RenderBatch.active() ? 2 : 1;
        }
        catch (Error | RuntimeException throwable) {
            --frame.depth;
            throw throwable;
        }
    }

    private static void block(Frame frame) {
        try {
            RenderBatch.barrierBeforeOpaque();
        }
        catch (Error | RuntimeException throwable) {
            --frame.depth;
            throw throwable;
        }
    }

    private static void exit(boolean bl) {
        if (!bl) {
            RenderBatch.barrierAfterOpaque();
            return;
        }
        Frame frame = LOCAL.get();
        if (--frame.depth != 0 || !frame.opened) {
            RenderBatch.barrierAfterOpaque();
            return;
        }
        RenderBatch.State state = RenderBatch.state();
        try {
            RenderBatch.exitScope();
        }
        finally {
            LegacyScopes.restore(state, frame);
        }
    }

    private static boolean trusted(RenderBatch.State state) {
        try {
            RenderBatch.noteLegacyWorldCheck();
            return state.driver.worldPass();
        }
        catch (LinkageError | RuntimeException throwable) {
            return false;
        }
    }

    private static void invalidate(RenderBatch.State state) {
        state.admitted = false;
        state.checked = false;
        state.context = null;
    }

    private static void restore(RenderBatch.State state, Frame frame) {
        LegacyScopes.invalidate(state);
        state.scope = 0;
        state.opaque = frame.opaque;
        state.layerDepth = frame.layerDepth;
        frame.opened = false;
    }

    private static final class Frame {
        int depth;
        int opaque;
        int layerDepth;
        boolean opened;

        private Frame() {
        }
    }
}

