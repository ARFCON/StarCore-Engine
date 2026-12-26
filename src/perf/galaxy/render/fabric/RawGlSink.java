package perf.galaxy.render.fabric;

/** Fallback sink for GL calls that must be passed through unchanged. */
public interface RawGlSink {
    default void rawBegin(int mode) { }
    default void rawEnd() { }
    default void rawVertex2f(float x, float y) { }
    default void rawVertex3f(float x, float y, float z) { }
    default void rawTexCoord2f(float s, float t) { }
    default void rawTexCoord4f(float s, float t, float p, float q) { }
    default void rawColor3f(float r, float g, float b) { }
    default void rawColor4f(float r, float g, float b, float a) { }
    default void rawEnable(int capability) { }
    default void rawDisable(int capability) { }
    default void rawBlendFunc(int source, int destination) { }
    default void rawBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) { }
    default void rawDepthMask(boolean flag) { }
    default void rawColorMask(boolean r, boolean g, boolean b, boolean a) { }
    default void rawScissor(int x, int y, int width, int height) { }
    default void rawViewport(int x, int y, int width, int height) { }
    default void rawClearColor(float r, float g, float b, float a) { }
    default void rawClear(int mask) { }
    default void rawMatrixMode(int mode) { }
    default void rawLoadIdentity() { }
    default void rawPushMatrix() { }
    default void rawPopMatrix() { }
    default void rawTranslatef(float x, float y, float z) { }
    default void rawRotatef(float angle, float x, float y, float z) { }
    default void rawScalef(float x, float y, float z) { }
    default void rawOrtho(double left, double right, double bottom, double top, double near, double far) { }
    default void rawBindTexture(int target, int texture) { }
    default int rawGenTextures() { return 0; }
    default void rawDeleteTextures(int texture) { }
    default void rawTexParameteri(int target, int name, int value) { }
    default void rawTexEnvi(int target, int name, int value) { }
    default void rawFlush() { }

    RawGlSink NONE = new RawGlSink() { };
}
