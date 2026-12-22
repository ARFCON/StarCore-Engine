package perf.galaxy.api;

/** Suggested policy for untrusted parallel listeners. The host may choose the conservative merge. */
public enum ListenerPolicy {
    ALLOW_KNOWN,
    DENY_UNKNOWN,
    DEFAULT
}
