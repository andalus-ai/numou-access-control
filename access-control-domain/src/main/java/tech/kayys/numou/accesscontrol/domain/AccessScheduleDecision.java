package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/** Result of evaluating a schedule against a facility's authoritative zone. */
public record AccessScheduleDecision(boolean allowed, AccessScheduleReason reason) {
    public AccessScheduleDecision {
        Objects.requireNonNull(reason, "Schedule reason must not be null");
        if (allowed != (reason == AccessScheduleReason.ALLOWED)) {
            throw new IllegalArgumentException("Allowed flag and schedule reason are inconsistent");
        }
    }
}
