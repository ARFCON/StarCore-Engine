package perf.galaxy.parallel;

import org.lwjgl.util.vector.ReadableVector2f;
import org.lwjgl.util.vector.Vector2f;

/** Main-thread ring of scratch vectors for ContrailEngineV2.render (avoids 5 Vector2f allocations per visible point). */
public final class ContrailScratch {
    private static final int RING = 16;
    private static final ThreadLocal<Bucket> THREAD = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };

    private ContrailScratch() { }

    private static final class Bucket {
        final Vector2f[] slots = new Vector2f[RING];
        int next;
        Bucket() { for (int i = 0; i < RING; i++) slots[i] = new Vector2f(); }
    }

    private static Vector2f take() {
        Bucket bucket = THREAD.get();
        Vector2f value = bucket.slots[bucket.next];
        bucket.next = (bucket.next + 1) % RING;
        return value;
    }

    public static Vector2f zero() {
        Vector2f value = take();
        value.set(0.0f, 0.0f);
        return value;
    }

    public static Vector2f copy(final ReadableVector2f source) {
        Vector2f value = take();
        value.set(source);
        return value;
    }
}
