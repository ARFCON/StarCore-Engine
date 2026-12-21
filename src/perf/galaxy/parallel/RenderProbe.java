package perf.galaxy.parallel;

/** Counts Genir frame.add commands (all GL bridge commands). */
public final class RenderProbe {
    private static long commands;
    private RenderProbe() { }
    public static void command() { commands++; }
    public static long drainCommands() { long value = commands; return value; }
}
