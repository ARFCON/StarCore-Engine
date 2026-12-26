package perf.galaxy.render.fabric;

/**
 * State/matrix/texture/clear sink for RenderFabric. In OFF and OBSERVER modes every call is
 * forwarded to RawGlSink exactly once; in BATCH mode pending draws are flushed before the raw
 * state change so replay preserves native GL state and order.
 */
final class FabricGlState {
    private final RenderFabric fabric;

    FabricGlState(RenderFabric fabric) {
        this.fabric = fabric;
    }

    private boolean off() { return fabric.mode() == FabricMode.OFF; }
    private boolean observer() { return fabric.mode() == FabricMode.OBSERVER; }
    private RawGlSink raw() { return fabric.rawGl(); }
    private ShadowState shadow() { return fabric.state(); }

    void enable(int capability) {
        fabric.stats.call();
        if (off()) { raw().rawEnable(capability); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawEnable(capability);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().enable(capability);
            return;
        }
        fabric.beforeStateCall();
        raw().rawEnable(capability);
        fabric.stats.rawCall();
        shadow().enable(capability);
    }

    void disable(int capability) {
        fabric.stats.call();
        if (off()) { raw().rawDisable(capability); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawDisable(capability);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().disable(capability);
            return;
        }
        fabric.beforeStateCall();
        raw().rawDisable(capability);
        fabric.stats.rawCall();
        shadow().disable(capability);
    }

    void blendFunc(int source, int destination) {
        fabric.stats.call();
        if (off()) { raw().rawBlendFunc(source, destination); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawBlendFunc(source, destination);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().blendFunc(source, destination);
            return;
        }
        fabric.beforeStateCall();
        raw().rawBlendFunc(source, destination);
        fabric.stats.rawCall();
        shadow().blendFunc(source, destination);
    }

    void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        fabric.stats.call();
        if (off()) {
            raw().rawBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            fabric.stats.rawCall();
            return;
        }
        if (observer()) {
            raw().rawBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            return;
        }
        fabric.beforeStateCall();
        raw().rawBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
        fabric.stats.rawCall();
        shadow().blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    void depthMask(boolean flag) {
        fabric.stats.call();
        if (off()) { raw().rawDepthMask(flag); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawDepthMask(flag);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().depthMask(flag);
            return;
        }
        fabric.beforeStateCall();
        raw().rawDepthMask(flag);
        fabric.stats.rawCall();
        shadow().depthMask(flag);
    }

    void colorMask(boolean r, boolean g, boolean b, boolean a) {
        fabric.stats.call();
        if (off()) { raw().rawColorMask(r, g, b, a); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawColorMask(r, g, b, a);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().colorMask(r, g, b, a);
            return;
        }
        fabric.beforeStateCall();
        raw().rawColorMask(r, g, b, a);
        fabric.stats.rawCall();
        shadow().colorMask(r, g, b, a);
    }

    void scissor(int x, int y, int width, int height) {
        fabric.stats.call();
        if (off()) { raw().rawScissor(x, y, width, height); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawScissor(x, y, width, height);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().scissor(x, y, width, height);
            return;
        }
        fabric.beforeStateCall();
        raw().rawScissor(x, y, width, height);
        fabric.stats.rawCall();
        shadow().scissor(x, y, width, height);
    }

    void viewport(int x, int y, int width, int height) {
        fabric.stats.call();
        if (off()) { raw().rawViewport(x, y, width, height); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawViewport(x, y, width, height);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().viewport(x, y, width, height);
            return;
        }
        fabric.beforeStateCall();
        raw().rawViewport(x, y, width, height);
        fabric.stats.rawCall();
        shadow().viewport(x, y, width, height);
    }

    void clearColor(float r, float g, float b, float a) {
        fabric.stats.call();
        if (off()) { raw().rawClearColor(r, g, b, a); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawClearColor(r, g, b, a);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().clearColor(r, g, b, a);
            return;
        }
        fabric.beforeStateCall();
        raw().rawClearColor(r, g, b, a);
        fabric.stats.rawCall();
        shadow().clearColor(r, g, b, a);
    }

    void clear(int mask) {
        fabric.stats.call();
        if (off()) { raw().rawClear(mask); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawClear(mask);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            return;
        }
        fabric.graph().add(RenderCommand.clear(mask, shadow().getClearColor()));
    }

    void matrixMode(int mode) {
        fabric.stats.call();
        if (off()) { raw().rawMatrixMode(mode); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawMatrixMode(mode);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().matrixMode(mode);
            return;
        }
        fabric.beforeStateCall();
        raw().rawMatrixMode(mode);
        fabric.stats.rawCall();
        shadow().matrixMode(mode);
    }

    void loadIdentity() {
        fabric.stats.call();
        if (off()) { raw().rawLoadIdentity(); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawLoadIdentity();
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().loadIdentity();
            return;
        }
        fabric.beforeStateCall();
        raw().rawLoadIdentity();
        fabric.stats.rawCall();
        shadow().loadIdentity();
    }

    void pushMatrix() {
        fabric.stats.call();
        if (off()) { raw().rawPushMatrix(); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawPushMatrix();
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().pushMatrix();
            return;
        }
        fabric.beforeStateCall();
        raw().rawPushMatrix();
        fabric.stats.rawCall();
        shadow().pushMatrix();
    }

    void popMatrix() {
        fabric.stats.call();
        if (off()) { raw().rawPopMatrix(); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawPopMatrix();
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().popMatrix();
            return;
        }
        fabric.beforeStateCall();
        raw().rawPopMatrix();
        fabric.stats.rawCall();
        shadow().popMatrix();
    }

    void translatef(float x, float y, float z) {
        fabric.stats.call();
        if (off()) { raw().rawTranslatef(x, y, z); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawTranslatef(x, y, z);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().translatef(x, y, z);
            return;
        }
        fabric.beforeStateCall();
        raw().rawTranslatef(x, y, z);
        fabric.stats.rawCall();
        shadow().translatef(x, y, z);
    }

    void rotatef(float angle, float x, float y, float z) {
        fabric.stats.call();
        if (off()) { raw().rawRotatef(angle, x, y, z); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawRotatef(angle, x, y, z);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().rotatef(angle, x, y, z);
            return;
        }
        fabric.beforeStateCall();
        raw().rawRotatef(angle, x, y, z);
        fabric.stats.rawCall();
        shadow().rotatef(angle, x, y, z);
    }

    void scalef(float x, float y, float z) {
        fabric.stats.call();
        if (off()) { raw().rawScalef(x, y, z); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawScalef(x, y, z);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().scalef(x, y, z);
            return;
        }
        fabric.beforeStateCall();
        raw().rawScalef(x, y, z);
        fabric.stats.rawCall();
        shadow().scalef(x, y, z);
    }

    void ortho(double left, double right, double bottom, double top, double near, double far) {
        fabric.stats.call();
        if (off()) { raw().rawOrtho(left, right, bottom, top, near, far); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawOrtho(left, right, bottom, top, near, far);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().ortho(left, right, bottom, top, near, far);
            return;
        }
        fabric.beforeStateCall();
        raw().rawOrtho(left, right, bottom, top, near, far);
        fabric.stats.rawCall();
        shadow().ortho(left, right, bottom, top, near, far);
    }

    void bindTexture(int target, int texture) {
        fabric.stats.call();
        if (off()) { raw().rawBindTexture(target, texture); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawBindTexture(target, texture);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().bindTexture(target, texture);
            return;
        }
        fabric.beforeStateCall();
        raw().rawBindTexture(target, texture);
        fabric.stats.rawCall();
        shadow().bindTexture(target, texture);
    }

    int genTextures() {
        fabric.stats.call();
        if (off()) {
            int id = raw().rawGenTextures();
            fabric.stats.rawCall();
            return id;
        }
        if (observer()) {
            int id = raw().rawGenTextures();
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().noteExternalTexture(id);
            return id;
        }
        fabric.beforeStateCall();
        int id = raw().rawGenTextures();
        fabric.stats.rawCall();
        shadow().noteExternalTexture(id);
        return id;
    }

    void deleteTextures(int texture) {
        fabric.stats.call();
        if (off()) { raw().rawDeleteTextures(texture); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawDeleteTextures(texture);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().deleteTexture(texture);
            return;
        }
        fabric.beforeStateCall();
        raw().rawDeleteTextures(texture);
        fabric.stats.rawCall();
        shadow().deleteTexture(texture);
    }

    void texParameteri(int target, int name, int value) {
        fabric.stats.call();
        if (off()) { raw().rawTexParameteri(target, name, value); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawTexParameteri(target, name, value);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().texParameteri(target, name, value);
            return;
        }
        fabric.beforeStateCall();
        raw().rawTexParameteri(target, name, value);
        fabric.stats.rawCall();
        shadow().texParameteri(target, name, value);
    }

    void texEnvi(int target, int name, int value) {
        fabric.stats.call();
        if (off()) { raw().rawTexEnvi(target, name, value); fabric.stats.rawCall(); return; }
        if (observer()) {
            raw().rawTexEnvi(target, name, value);
            fabric.stats.rawCall();
            fabric.afterObserverState();
            shadow().texEnvi(target, name, value);
            return;
        }
        fabric.beforeStateCall();
        raw().rawTexEnvi(target, name, value);
        fabric.stats.rawCall();
        shadow().texEnvi(target, name, value);
    }
}
