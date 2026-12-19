package perf.galaxy.save;

/**
 * Implemented by XML writers that track the pre-order node id assigned by
 * XStream's reference-by-id marshaller. Ported from SSOptimizer sso-save
 * (MIT, Copyright (c) 2026 KasumiNova); the method name is kept for drop-in
 * compatibility with the reference marshaller patch.
 */
public interface NodeIdAwareWriter {
    /** Current node id, or 0 outside any open element. */
    int ssoptimizer$currentNodeId();
}
