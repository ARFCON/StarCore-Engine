package perf.galaxy.api;

/** A declared conflict with another mod. In API 1.0 DISABLE_OTHER/HALT are downgraded to warnings. */
public record Conflict(ModRef other, Action action, String reason) {
    public enum Action {
        WARN,
        DISABLE_SELF,
        DISABLE_OTHER,
        HALT
    }

    public Conflict {
        if (other == null) throw new IllegalArgumentException("conflict mod reference is required");
        action = action == null ? Action.WARN : action;
        reason = reason == null ? "" : reason;
    }
}
