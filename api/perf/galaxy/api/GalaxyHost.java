package perf.galaxy.api;

/** Read-only host view handed to adapters. Policies are frozen before onRegister is called. */
public interface GalaxyHost {
    Features features();

    Compat compat();

    Hooks hooks();

    /** Diagnostic line, host-prefixed and bounded; adapters must not pass secrets. */
    void log(String level, String message);

    interface Features {
        /** True when the host feature is enabled and no active mod has yielded it. */
        boolean isEnabled(String featureId);
    }

    interface Compat {
        CompatReport report();
    }

    interface Hooks {
        /** Each hook slot is single-assignment per adapter; later registration attempts return false. */
        boolean parallel(ParallelAdmissionHook hook);

        boolean batch(BatchAdmissionHook hook);

        boolean render(RenderCommandHook hook);

        boolean patch(PatchHook hook);
    }
}
