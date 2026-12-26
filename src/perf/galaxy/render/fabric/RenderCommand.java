package perf.galaxy.render.fabric;

/** Command IR node: either a clipped draw or a clear barrier. */
public final class RenderCommand {
    public enum Kind { DRAW, CLEAR }

    private final Kind kind;
    private final Mesh mesh;
    private final BatchKey key;
    private final ClipRect clip;
    private final int clearMask;
    private final float[] clearColor;

    private RenderCommand(Kind kind, Mesh mesh, BatchKey key, ClipRect clip, int clearMask, float[] clearColor) {
        this.kind = kind;
        this.mesh = mesh;
        this.key = key;
        this.clip = clip;
        this.clearMask = clearMask;
        this.clearColor = clearColor;
    }

    public static RenderCommand draw(Mesh mesh, BatchKey key, ClipRect clip) {
        if (mesh == null || key == null || clip == null) {
            throw new IllegalArgumentException("draw command requires mesh, key and clip");
        }
        return new RenderCommand(Kind.DRAW, mesh, key, clip, 0, null);
    }

    public static RenderCommand clear(int mask, float[] color) {
        float[] copy = color == null ? new float[] { 0f, 0f, 0f, 0f } : color.clone();
        return new RenderCommand(Kind.CLEAR, null, null, null, mask, copy);
    }

    public Kind kind() { return kind; }
    public boolean isDraw() { return kind == Kind.DRAW; }
    public boolean isClear() { return kind == Kind.CLEAR; }
    public Mesh mesh() { return mesh; }
    public BatchKey key() { return key; }
    public ClipRect clip() { return clip; }
    public int clearMask() { return clearMask; }
    public float[] clearColor() { return clearColor == null ? null : clearColor.clone(); }
}
