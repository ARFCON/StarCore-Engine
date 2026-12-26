package perf.galaxy.render.fabric;

import java.util.Set;

/** Supported GL call-site subset; anything else is flushed and passed through unchanged. */
public final class GlSubset {
    private GlSubset() { }

    public static final String FACADE = "perf/galaxy/render/fabric/GLFacade";

    public static final Set<String> SUPPORTED = Set.of(
        "glBegin(I)V",
        "glEnd()V",
        "glVertex2f(FF)V",
        "glVertex3f(FFF)V",
        "glTexCoord2f(FF)V",
        "glTexCoord4f(FFFF)V",
        "glColor3f(FFF)V",
        "glColor4f(FFFF)V",
        "glEnable(I)V",
        "glDisable(I)V",
        "glBlendFunc(II)V",
        "glBlendFuncSeparate(IIII)V",
        "glDepthMask(Z)V",
        "glColorMask(ZZZZ)V",
        "glScissor(IIII)V",
        "glViewport(IIII)V",
        "glClearColor(FFFF)V",
        "glClear(I)V",
        "glMatrixMode(I)V",
        "glLoadIdentity()V",
        "glPushMatrix()V",
        "glPopMatrix()V",
        "glTranslatef(FFF)V",
        "glRotatef(FFFF)V",
        "glScalef(FFF)V",
        "glOrtho(DDDDDD)V",
        "glBindTexture(II)V",
        "glGenTextures()I",
        "glDeleteTextures(I)V",
        "glTexParameteri(III)V",
        "glTexEnvi(III)V"
    );

    public static boolean isSupported(String name, String descriptor) {
        return SUPPORTED.contains(name + descriptor);
    }

    public static boolean isGlOwner(String owner) {
        return owner != null
            && owner.startsWith("org/lwjgl/opengl/GL")
            && !"org/lwjgl/opengl/GLContext".equals(owner);
    }
}
