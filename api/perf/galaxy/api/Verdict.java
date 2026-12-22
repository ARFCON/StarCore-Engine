package perf.galaxy.api;

/** Result of an optional admission hook. DEFAULT leaves the host decision unchanged. */
public enum Verdict {
    ALLOW,
    DENY,
    DEFAULT
}
