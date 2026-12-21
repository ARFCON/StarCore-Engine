package perf.galaxy.parallel;

import java.util.List;
import java.util.function.IntConsumer;

/** Lets campaign/schedule register commodity jobs with FrameBatch without parallel depending on batch. */
public interface CommoditySink {
    void accept(List<?> jobs, IntConsumer action);
}
