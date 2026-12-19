package perf.galaxy.combat;

/** Reusable traversal stack owner split from CollisionGridBvh. */
final class CollisionGridPrimaryStack {
    final Thread owner;
    int[] stack = new int[64];
    boolean inUse;

    CollisionGridPrimaryStack(final Thread owner) {
        this.owner = owner;
    }
}
