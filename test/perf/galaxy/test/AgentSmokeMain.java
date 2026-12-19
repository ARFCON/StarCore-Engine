package perf.galaxy.test;

/** Offline smoke entry: loads game classes under -javaagent to exercise the transformer. */
public final class AgentSmokeMain {
    private static final String DEFAULT_CLASS = "com.fs.starfarer.campaign.BaseLocation";

    private AgentSmokeMain() {
    }

    public static void main(String[] args) throws Exception {
        String[] names = args.length == 0 ? new String[]{DEFAULT_CLASS} : args;
        for (String name : names) {
            Class<?> loaded = Class.forName(name, false, AgentSmokeMain.class.getClassLoader());
            System.out.println("AGENT_CLASS_LOAD_OK=" + loaded.getName());
        }
    }
}
