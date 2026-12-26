package perf.galaxy.render.fabric;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

/** Production RawGlSink that forwards the 31 facade operations to the live LWJGL 2 GL context. */
public final class LwjglRawGlSink implements RawGlSink {
    public static final LwjglRawGlSink INSTANCE = new LwjglRawGlSink();

    public LwjglRawGlSink() { }

    @Override public void rawBegin(int mode) { GL11.glBegin(mode); }
    @Override public void rawEnd() { GL11.glEnd(); }
    @Override public void rawVertex2f(float x, float y) { GL11.glVertex2f(x, y); }
    @Override public void rawVertex3f(float x, float y, float z) { GL11.glVertex3f(x, y, z); }
    @Override public void rawTexCoord2f(float s, float t) { GL11.glTexCoord2f(s, t); }
    @Override public void rawTexCoord4f(float s, float t, float p, float q) { GL11.glTexCoord4f(s, t, p, q); }
    @Override public void rawColor3f(float r, float g, float b) { GL11.glColor3f(r, g, b); }
    @Override public void rawColor4f(float r, float g, float b, float a) { GL11.glColor4f(r, g, b, a); }
    @Override public void rawEnable(int capability) { GL11.glEnable(capability); }
    @Override public void rawDisable(int capability) { GL11.glDisable(capability); }
    @Override public void rawBlendFunc(int source, int destination) { GL11.glBlendFunc(source, destination); }
    @Override public void rawBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }
    @Override public void rawDepthMask(boolean flag) { GL11.glDepthMask(flag); }
    @Override public void rawColorMask(boolean r, boolean g, boolean b, boolean a) { GL11.glColorMask(r, g, b, a); }
    @Override public void rawScissor(int x, int y, int width, int height) { GL11.glScissor(x, y, width, height); }
    @Override public void rawViewport(int x, int y, int width, int height) { GL11.glViewport(x, y, width, height); }
    @Override public void rawClearColor(float r, float g, float b, float a) { GL11.glClearColor(r, g, b, a); }
    @Override public void rawClear(int mask) { GL11.glClear(mask); }
    @Override public void rawMatrixMode(int mode) { GL11.glMatrixMode(mode); }
    @Override public void rawLoadIdentity() { GL11.glLoadIdentity(); }
    @Override public void rawPushMatrix() { GL11.glPushMatrix(); }
    @Override public void rawPopMatrix() { GL11.glPopMatrix(); }
    @Override public void rawTranslatef(float x, float y, float z) { GL11.glTranslatef(x, y, z); }
    @Override public void rawRotatef(float angle, float x, float y, float z) { GL11.glRotatef(angle, x, y, z); }
    @Override public void rawScalef(float x, float y, float z) { GL11.glScalef(x, y, z); }
    @Override public void rawOrtho(double left, double right, double bottom, double top, double near, double far) {
        GL11.glOrtho(left, right, bottom, top, near, far);
    }
    @Override public void rawBindTexture(int target, int texture) { GL11.glBindTexture(target, texture); }
    @Override public int rawGenTextures() { return GL11.glGenTextures(); }
    @Override public void rawDeleteTextures(int texture) { GL11.glDeleteTextures(texture); }
    @Override public void rawTexParameteri(int target, int name, int value) { GL11.glTexParameteri(target, name, value); }
    @Override public void rawTexEnvi(int target, int name, int value) { GL11.glTexEnvi(target, name, value); }
    @Override public void rawFlush() { GL11.glFlush(); }
}
