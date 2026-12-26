/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Keeps a Mesa Zink (GL-on-Vulkan) window opaque: before each buffer swap, force the
 * default framebuffer alpha channel to 1.0 while preserving RGB and GL state.
 * Only registered for Vulkan B / Zink launches by GalaxyAgent.
 */
public final class OpaqueSwapGuard {
    private static final int GL_FRAMEBUFFER = 0x8D40;
    private static final int GL_FRAMEBUFFER_BINDING = 0x8CA6;
    private static volatile boolean enabled = true;
    private static boolean failed;

    private OpaqueSwapGuard() { }

    public static void setEnabled(final boolean value) {
        enabled = value;
    }

    public static void forceOpaque() {
        ZinkProbe.captureRenderThreadGl();
        if (!enabled || failed) return;
        try {
            int previousFramebuffer = GL11.glGetInteger(GL_FRAMEBUFFER_BINDING);
            if (previousFramebuffer != 0) GL30.glBindFramebuffer(GL_FRAMEBUFFER, 0);
            GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_ENABLE_BIT);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(false, false, false, true);
            GL11.glClearColor(0F, 0F, 0F, 1F);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GL11.glPopAttrib();
            if (previousFramebuffer != 0) GL30.glBindFramebuffer(GL_FRAMEBUFFER, previousFramebuffer);
        } catch (Throwable failure) {
            failed = true;
            try { perf.galaxy.agent.GalaxyAgent.log("OPAQUE_PRESENT disabled reason=" + failure); } catch (Throwable ignored) { }
        }
    }
}
