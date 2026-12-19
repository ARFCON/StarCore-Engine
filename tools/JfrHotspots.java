import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

/** Prints top self and inclusive CPU sample methods from a JFR recording. */
public final class JfrHotspots {
    private static final int LIMIT = 30;

    private JfrHotspots() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("usage: JfrHotspots <profile.jfr> [threadName]");
            System.exit(2);
        }
        String threadFilter = args.length > 1 ? args[1] : null;
        Map<String, Integer> self = new HashMap<String, Integer>();
        Map<String, Integer> inclusive = new HashMap<String, Integer>();
        int total = 0;
        try (RecordingFile file = new RecordingFile(Paths.get(args[0]))) {
            while (file.hasMoreEvents()) {
                RecordedEvent event = file.readEvent();
                if (!"jdk.ExecutionSample".equals(event.getEventType().getName())) {
                    continue;
                }
                if (!matchesThread(event, threadFilter)) {
                    continue;
                }
                RecordedStackTrace trace = event.getStackTrace();
                if (trace == null || trace.getFrames().isEmpty()) {
                    continue;
                }
                total++;
                List<RecordedFrame> frames = trace.getFrames();
                add(self, key(frames.get(0)));
                Set<String> seen = new HashSet<String>();
                for (RecordedFrame frame : frames) {
                    String name = key(frame);
                    if (seen.add(name)) {
                        add(inclusive, name);
                    }
                }
            }
        }
        System.out.println("samples=" + total + (threadFilter == null ? "" : " thread=" + threadFilter));
        print("SELF", self, total);
        print("INCLUSIVE", inclusive, total);
    }

    private static boolean matchesThread(RecordedEvent event, String filter) {
        if (filter == null) {
            return true;
        }
        RecordedThread thread = event.getThread("sampledThread");
        return thread != null && filter.equals(thread.getJavaName());
    }

    private static String key(RecordedFrame frame) {
        RecordedMethod method = frame.getMethod();
        if (method == null || method.getType() == null) {
            return "?";
        }
        return method.getType().getName() + "." + method.getName();
    }

    private static void add(Map<String, Integer> counts, String key) {
        Integer previous = counts.get(key);
        counts.put(key, previous == null ? 1 : previous + 1);
    }

    private static void print(String label, Map<String, Integer> counts, int total) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<Map.Entry<String, Integer>>(counts.entrySet());
        entries.sort((first, second) -> Integer.compare(second.getValue(), first.getValue()));
        System.out.println("--- " + label + " (top " + LIMIT + ") ---");
        int shown = 0;
        for (Map.Entry<String, Integer> entry : entries) {
            if (shown++ >= LIMIT) {
                break;
            }
            double pct = total == 0 ? 0.0 : entry.getValue() * 100.0 / total;
            System.out.printf("%6.2f%% %5d %s%n", pct, entry.getValue(), entry.getKey());
        }
    }
}
