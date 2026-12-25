package perf.galaxy.render;

/** Test-only Moci-shaped class (binary name ends with Moci_MeleeHitEffects$SparkRenderer). */
public final class Moci_MeleeHitEffects$SparkRenderer {
    public static int calls;
    public static int cleanups;

    public void render(final Object layers, final Object viewport) {
        calls++;
        if (calls == 1) throw new IllegalStateException("No OpenGL context found in current thread");
    }

    public void cleanup() {
        cleanups++;
        throw new IllegalStateException("cleanup without OpenGL context");
    }
}
