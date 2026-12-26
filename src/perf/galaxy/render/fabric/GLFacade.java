package perf.galaxy.render.fabric;

/** Static GL facade target for ASM-rewritten call sites; forwards to RenderFabric. */
public final class GLFacade {
    private GLFacade() { }

    public static void glBegin(int mode) { RenderFabric.get().begin(mode); }
    public static void glEnd() { RenderFabric.get().end(); }
    public static void glVertex2f(float x, float y) { RenderFabric.get().vertex2f(x, y); }
    public static void glVertex3f(float x, float y, float z) { RenderFabric.get().vertex3f(x, y, z); }
    public static void glTexCoord2f(float s, float t) { RenderFabric.get().texCoord2f(s, t); }
    public static void glTexCoord4f(float s, float t, float p, float q) { RenderFabric.get().texCoord4f(s, t, p, q); }
    public static void glColor3f(float r, float g, float b) { RenderFabric.get().color3f(r, g, b); }
    public static void glColor4f(float r, float g, float b, float a) { RenderFabric.get().color4f(r, g, b, a); }

    public static void glEnable(int capability) { RenderFabric.get().enableCapability(capability); }
    public static void glDisable(int capability) { RenderFabric.get().disableCapability(capability); }
    public static void glBlendFunc(int source, int destination) { RenderFabric.get().blendFunc(source, destination); }
    public static void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        RenderFabric.get().blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }
    public static void glDepthMask(boolean flag) { RenderFabric.get().depthMask(flag); }
    public static void glColorMask(boolean r, boolean g, boolean b, boolean a) {
        RenderFabric.get().colorMask(r, g, b, a);
    }
    public static void glScissor(int x, int y, int width, int height) { RenderFabric.get().scissor(x, y, width, height); }
    public static void glViewport(int x, int y, int width, int height) { RenderFabric.get().viewport(x, y, width, height); }
    public static void glClearColor(float r, float g, float b, float a) { RenderFabric.get().clearColor(r, g, b, a); }
    public static void glClear(int mask) { RenderFabric.get().clear(mask); }

    public static void glMatrixMode(int mode) { RenderFabric.get().matrixMode(mode); }
    public static void glLoadIdentity() { RenderFabric.get().loadIdentity(); }
    public static void glPushMatrix() { RenderFabric.get().pushMatrix(); }
    public static void glPopMatrix() { RenderFabric.get().popMatrix(); }
    public static void glTranslatef(float x, float y, float z) { RenderFabric.get().translatef(x, y, z); }
    public static void glRotatef(float angle, float x, float y, float z) { RenderFabric.get().rotatef(angle, x, y, z); }
    public static void glScalef(float x, float y, float z) { RenderFabric.get().scalef(x, y, z); }
    public static void glOrtho(double left, double right, double bottom, double top, double near, double far) {
        RenderFabric.get().ortho(left, right, bottom, top, near, far);
    }

    public static void glBindTexture(int target, int texture) { RenderFabric.get().bindTexture(target, texture); }
    public static int glGenTextures() { return RenderFabric.get().genTextures(); }
    public static void glDeleteTextures(int texture) { RenderFabric.get().deleteTextures(texture); }
    public static void glTexParameteri(int target, int name, int value) {
        RenderFabric.get().texParameteri(target, name, value);
    }
    public static void glTexEnvi(int target, int name, int value) { RenderFabric.get().texEnvi(target, name, value); }

    /** Flush pending Fabric work before an untransformed native GL call executes. */
    public static void flushForRaw() { RenderFabric.get().flushForRaw(); }
}
