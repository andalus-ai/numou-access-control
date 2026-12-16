package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;

/** Immutable, auditable result tied to the exact policy identifier and version. */
public record AccessDecision(
    AccessPolicyId policyId,
    int policyVersion,
    AccessDecisionOutcome outcome,
    AccessDecisionReasonCode reasonCode,
    Instant evaluatedAt
) {
    public AccessDecision {
        Objects.requireNonNull(policyId, "Policy id must not be null");
        if (policyVersion < 1) throw new IllegalArgumentException("Policy version must be positive");
        Objects.requireNonNull(outcome, "Decision outcome must not be null");
        Objects.requireNonNull(reasonCode, "Decision reason must not be null");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
    }
}
