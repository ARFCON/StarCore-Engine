package perf.galaxy.combat;

/** Lazy holder bridge injected into the patched collision grid class. */
public final class CollisionGridBridge {
    private CollisionGridBridge() {
    }

    public static CollisionGridBvh ensure(final CollisionGridBvh current,
                                         final int baseX,
                                         final int baseY,
                                         final int gridWidth,
                                         final int gridHeight,
                                         final float cellSize) {
        if (current != null) {
            return current;
        }
        return new CollisionGridBvh(baseX, baseY, gridWidth, gridHeight, cellSize);
    }
}
