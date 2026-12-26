package perf.galaxy.assets;

/** Adapter seam for Janino (or another compiler); production wraps the game's script evaluator. */
public interface ScriptCompiler {
    CompiledScript compile(String scriptName, String source, String classpathFingerprint) throws Exception;
}
