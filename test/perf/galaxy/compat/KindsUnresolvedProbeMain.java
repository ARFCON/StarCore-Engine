package perf.galaxy.compat;

import perf.galaxy.render.GenirCommandBatcher;

/** Child-JVM probe: run with no Genir renderer classes on the classpath to exercise Kinds failure logging. */
public final class KindsUnresolvedProbeMain {
    private KindsUnresolvedProbeMain() {
    }

    public static void main(final String[] args) {
        GenirCommandBatcher.auditStartup();
        System.out.println("KINDS_PROBE_DONE");
    }
}
