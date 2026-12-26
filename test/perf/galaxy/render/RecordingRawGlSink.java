package perf.galaxy.render;

import java.util.ArrayList;
import java.util.List;
import perf.galaxy.render.fabric.RawGlSink;

/** Test RawGlSink recording method names; optional shared log for backend/raw ordering checks. */
final class RecordingRawGlSink implements RawGlSink {
    private final List<String> events;
    int nextTextureId = 1;

    RecordingRawGlSink() {
        this(new ArrayList<>());
    }

    RecordingRawGlSink(List<String> sharedLog) {
        this.events = sharedLog;
    }

    List<String> events() {
        return events;
    }

    @Override public void rawBegin(int mode) { events.add("begin"); }
    @Override public void rawEnd() { events.add("end"); }
    @Override public void rawVertex2f(float x, float y) { events.add("vertex2f"); }
    @Override public void rawVertex3f(float x, float y, float z) { events.add("vertex3f"); }
    @Override public void rawTexCoord2f(float s, float t) { events.add("texCoord2f"); }
    @Override public void rawTexCoord4f(float s, float t, float p, float q) { events.add("texCoord4f"); }
    @Override public void rawColor3f(float r, float g, float b) { events.add("color3f"); }
    @Override public void rawColor4f(float r, float g, float b, float a) { events.add("color4f"); }
    @Override public void rawEnable(int capability) { events.add("enable"); }
    @Override public void rawDisable(int capability) { events.add("disable"); }
    @Override public void rawBlendFunc(int source, int destination) { events.add("blendFunc"); }
    @Override public void rawBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        events.add("blendFuncSeparate");
    }
    @Override public void rawDepthMask(boolean flag) { events.add("depthMask"); }
    @Override public void rawColorMask(boolean r, boolean g, boolean b, boolean a) { events.add("colorMask"); }
    @Override public void rawScissor(int x, int y, int width, int height) { events.add("scissor"); }
    @Override public void rawViewport(int x, int y, int width, int height) { events.add("viewport"); }
    @Override public void rawClearColor(float r, float g, float b, float a) { events.add("clearColor"); }
    @Override public void rawClear(int mask) { events.add("clear"); }
    @Override public void rawMatrixMode(int mode) { events.add("matrixMode"); }
    @Override public void rawLoadIdentity() { events.add("loadIdentity"); }
    @Override public void rawPushMatrix() { events.add("pushMatrix"); }
    @Override public void rawPopMatrix() { events.add("popMatrix"); }
    @Override public void rawTranslatef(float x, float y, float z) { events.add("translatef"); }
    @Override public void rawRotatef(float angle, float x, float y, float z) { events.add("rotatef"); }
    @Override public void rawScalef(float x, float y, float z) { events.add("scalef"); }
    @Override public void rawOrtho(double left, double right, double bottom, double top, double near, double far) {
        events.add("ortho");
    }
    @Override public void rawBindTexture(int target, int texture) { events.add("bindTexture"); }
    @Override public int rawGenTextures() {
        events.add("genTextures");
        return nextTextureId++;
    }
    @Override public void rawDeleteTextures(int texture) { events.add("deleteTextures"); }
    @Override public void rawTexParameteri(int target, int name, int value) { events.add("texParameteri"); }
    @Override public void rawTexEnvi(int target, int name, int value) { events.add("texEnvi"); }
    @Override public void rawFlush() { events.add("rawFlush"); }
}
