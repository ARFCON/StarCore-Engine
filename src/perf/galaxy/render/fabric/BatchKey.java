package perf.galaxy.render.fabric;

/** Immutable batch key covering the 2D fixed-function state captured in the skeleton. */
public record BatchKey(
    int textureId,
    int blendSrc,
    int blendDst,
    int blendSrcAlpha,
    int blendDstAlpha,
    boolean depthMask,
    float clipX,
    float clipY,
    float clipWidth,
    float clipHeight
) {
    public static BatchKey from(ShadowState state, ClipRect clip) {
        return new BatchKey(
            state.getBoundTexture(),
            state.getBlendSrc(),
            state.getBlendDst(),
            state.getBlendSrcAlpha(),
            state.getBlendDstAlpha(),
            state.isDepthMask(),
            clip.x,
            clip.y,
            clip.width,
            clip.height
        );
    }
}
