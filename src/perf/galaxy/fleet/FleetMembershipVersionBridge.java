package perf.galaxy.fleet;

/** Membership version exposed by patched FleetData. */
public interface FleetMembershipVersionBridge {
    int ssoptimizer$getMembershipVersion();
    void ssoptimizer$bumpMembershipVersion();
}
