package perf.galaxy.render.fabric;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** GL fixed-function shadow state used by the offline Fabric skeleton. */
public final class ShadowState {
    private final Set<Integer> enabled = new HashSet<>();
    private final Map<Integer, Deque<Matrix4>> matrices = new HashMap<>();
    private final Set<Integer> liveTextures = new HashSet<>();
    private final Map<Long, Integer> texParameters = new HashMap<>();
    private final Map<Long, Integer> texEnvModes = new HashMap<>();
    private final float[] currentColor = { 1f, 1f, 1f, 1f };
    private final float[] currentTexCoord = { 0f, 0f };
    private int matrixMode = GlConstants.GL_MODELVIEW;
    private int blendSrc;
    private int blendDst;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private boolean depthMask = true;
    private boolean[] colorMask = { true, true, true, true };
    private int scissorX;
    private int scissorY;
    private int scissorW;
    private int scissorH;
    private int viewportX;
    private int viewportY;
    private int viewportW;
    private int viewportH;
    private final float[] clearColor = { 0f, 0f, 0f, 0f };
    private int boundTexture;
    private int nextTextureId = 1;
    private int lastTexEnvMode;

    public ShadowState() {
        reset();
    }

    public void reset() {
        enabled.clear();
        matrices.clear();
        liveTextures.clear();
        texParameters.clear();
        texEnvModes.clear();
        matrixMode = GlConstants.GL_MODELVIEW;
        blendSrc = GlConstants.GL_ONE;
        blendDst = GlConstants.GL_ZERO;
        blendSrcAlpha = GlConstants.GL_ONE;
        blendDstAlpha = GlConstants.GL_ZERO;
        depthMask = true;
        colorMask = new boolean[] { true, true, true, true };
        scissorX = 0;
        scissorY = 0;
        scissorW = 0;
        scissorH = 0;
        viewportX = 0;
        viewportY = 0;
        viewportW = 0;
        viewportH = 0;
        clearColor[0] = 0f;
        clearColor[1] = 0f;
        clearColor[2] = 0f;
        clearColor[3] = 0f;
        boundTexture = 0;
        nextTextureId = 1;
        lastTexEnvMode = 0;
        currentColor[0] = 1f; currentColor[1] = 1f; currentColor[2] = 1f; currentColor[3] = 1f;
        currentTexCoord[0] = 0f; currentTexCoord[1] = 0f;
    }

    private Deque<Matrix4> stack(int mode) {
        Deque<Matrix4> s = matrices.get(mode);
        if (s == null) {
            s = new ArrayDeque<>();
            s.push(Matrix4.identity());
            matrices.put(mode, s);
        }
        return s;
    }

    public void enable(int capability) {
        enabled.add(capability);
    }

    public void disable(int capability) {
        enabled.remove(capability);
    }

    public boolean isEnabled(int capability) {
        return enabled.contains(capability);
    }

    public void blendFunc(int source, int destination) {
        blendSrc = source;
        blendDst = destination;
        blendSrcAlpha = source;
        blendDstAlpha = destination;
    }

    public void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        blendSrc = srcRgb;
        blendDst = dstRgb;
        blendSrcAlpha = srcAlpha;
        blendDstAlpha = dstAlpha;
    }

    public void depthMask(boolean flag) {
        depthMask = flag;
    }

    public void colorMask(boolean r, boolean g, boolean b, boolean a) {
        colorMask = new boolean[] { r, g, b, a };
    }

    public void scissor(int x, int y, int width, int height) {
        scissorX = x;
        scissorY = y;
        scissorW = Math.max(0, width);
        scissorH = Math.max(0, height);
    }

    public void viewport(int x, int y, int width, int height) {
        viewportX = x;
        viewportY = y;
        viewportW = Math.max(0, width);
        viewportH = Math.max(0, height);
    }

    public void clearColor(float r, float g, float b, float a) {
        clearColor[0] = r;
        clearColor[1] = g;
        clearColor[2] = b;
        clearColor[3] = a;
    }

    public void bindTexture(int target, int texture) {
        boundTexture = texture;
        if (texture > 0) {
            liveTextures.add(texture);
            nextTextureId = Math.max(nextTextureId, texture + 1);
        }
    }

    public int genTexture() {
        int id = nextTextureId++;
        liveTextures.add(id);
        return id;
    }

    public void deleteTexture(int texture) {
        liveTextures.remove(texture);
        if (boundTexture == texture) {
            boundTexture = 0;
        }
    }

    private static long parameterKey(int target, int name) {
        return ((long) target << 32) | (name & 0xffffffffL);
    }

    public void texParameteri(int target, int name, int value) {
        texParameters.put(parameterKey(target, name), value);
    }

    public Integer getTexParameter(int target, int name) {
        return texParameters.get(parameterKey(target, name));
    }

    public void texEnvi(int target, int name, int value) {
        lastTexEnvMode = value;
        texEnvModes.put(parameterKey(target, name), value);
    }

    public Integer getTexEnvMode(int target, int name) {
        return texEnvModes.get(parameterKey(target, name));
    }

    public void noteExternalTexture(int texture) {
        if (texture > 0) {
            liveTextures.add(texture);
            nextTextureId = Math.max(nextTextureId, texture + 1);
        }
    }

    public void color3f(float r, float g, float b) {
        currentColor[0] = r;
        currentColor[1] = g;
        currentColor[2] = b;
    }

    public void color4f(float r, float g, float b, float a) {
        color3f(r, g, b);
        currentColor[3] = a;
    }

    public void texCoord2f(float s, float t) {
        currentTexCoord[0] = s;
        currentTexCoord[1] = t;
    }

    public void texCoord4f(float s, float t, float p, float q) {
        texCoord2f(s, t);
    }

    public float[] getCurrentColor() { return currentColor.clone(); }
    public float[] getCurrentTexCoord() { return currentTexCoord.clone(); }

    public void matrixMode(int mode) {
        matrixMode = mode;
        stack(mode);
    }

    public void loadIdentity() {
        Deque<Matrix4> s = stack(matrixMode);
        s.pop();
        s.push(Matrix4.identity());
    }

    public void pushMatrix() {
        Deque<Matrix4> s = stack(matrixMode);
        s.push(s.peek());
    }

    public void popMatrix() {
        Deque<Matrix4> s = stack(matrixMode);
        if (s.size() > 1) {
            s.pop();
        }
    }

    private void multiply(Matrix4 rhs) {
        Deque<Matrix4> s = stack(matrixMode);
        s.push(s.pop().multiply(rhs));
    }

    public void translatef(float x, float y, float z) {
        multiply(Matrix4.translate(x, y, z));
    }

    public void rotatef(float angle, float x, float y, float z) {
        multiply(Matrix4.rotate(angle, x, y, z));
    }

    public void scalef(float x, float y, float z) {
        multiply(Matrix4.scale(x, y, z));
    }

    public void ortho(double left, double right, double bottom, double top, double near, double far) {
        multiply(Matrix4.ortho(left, right, bottom, top, near, far));
    }

    public Matrix4 currentMatrix() {
        return stack(matrixMode).peek();
    }

    public int matrixStackDepth() {
        return stack(matrixMode).size();
    }

    public ShadowState copy() {
        ShadowState other = new ShadowState();
        other.enabled.addAll(enabled);
        for (Map.Entry<Integer, Deque<Matrix4>> entry : matrices.entrySet()) {
            Deque<Matrix4> copyStack = new ArrayDeque<>();
            List<Matrix4> ordered = new ArrayList<>(entry.getValue());
            for (int i = ordered.size() - 1; i >= 0; i--) {
                copyStack.push(ordered.get(i));
            }
            other.matrices.put(entry.getKey(), copyStack);
        }
        other.liveTextures.addAll(liveTextures);
        other.texParameters.putAll(texParameters);
        other.texEnvModes.putAll(texEnvModes);
        other.matrixMode = matrixMode;
        other.blendSrc = blendSrc;
        other.blendDst = blendDst;
        other.blendSrcAlpha = blendSrcAlpha;
        other.blendDstAlpha = blendDstAlpha;
        other.depthMask = depthMask;
        other.colorMask = colorMask.clone();
        other.scissorX = scissorX;
        other.scissorY = scissorY;
        other.scissorW = scissorW;
        other.scissorH = scissorH;
        other.viewportX = viewportX;
        other.viewportY = viewportY;
        other.viewportW = viewportW;
        other.viewportH = viewportH;
        System.arraycopy(clearColor, 0, other.clearColor, 0, clearColor.length);
        other.boundTexture = boundTexture;
        other.nextTextureId = nextTextureId;
        other.lastTexEnvMode = lastTexEnvMode;
        System.arraycopy(currentColor, 0, other.currentColor, 0, currentColor.length);
        System.arraycopy(currentTexCoord, 0, other.currentTexCoord, 0, currentTexCoord.length);
        return other;
    }

    public int getBlendSrc() { return blendSrc; }
    public int getBlendDst() { return blendDst; }
    public int getBlendSrcAlpha() { return blendSrcAlpha; }
    public int getBlendDstAlpha() { return blendDstAlpha; }
    public boolean isDepthMask() { return depthMask; }
    public boolean[] getColorMask() { return colorMask.clone(); }
    public int getScissorX() { return scissorX; }
    public int getScissorY() { return scissorY; }
    public int getScissorWidth() { return scissorW; }
    public int getScissorHeight() { return scissorH; }
    public int getViewportX() { return viewportX; }
    public int getViewportY() { return viewportY; }
    public int getViewportWidth() { return viewportW; }
    public int getViewportHeight() { return viewportH; }
    public float[] getClearColor() { return clearColor.clone(); }
    public int getBoundTexture() { return boundTexture; }
    public int getLastTexEnvMode() { return lastTexEnvMode; }
}