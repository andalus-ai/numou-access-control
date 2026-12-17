package tech.kayys.numou.accesscontrol.application.usecase;

import tech.kayys.numou.accesscontrol.domain.AccessAttemptId;
import tech.kayys.numou.accesscontrol.domain.AccessPolicyId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/** Caller intent and idempotency metadata; trusted policy inputs are resolved server-side. */
public record EvaluateAccessCommand(
    TenantId tenantId,
    AccessPolicyId policyId,
    AccessAttemptId accessAttemptId,
    String correlationId,
    String idempotencyKey,
    Instant evaluatedAt
) {
    public EvaluateAccessCommand {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(policyId, "Policy id must not be null");
        Objects.requireNonNull(accessAttemptId, "Access attempt id must not be null");
        correlationId = requireToken(correlationId, "Correlation id");
        idempotencyKey = requireToken(idempotencyKey, "Idempotency key");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
    }
    private static String requireToken(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 256) {
            throw new IllegalArgumentException(label + " must contain 1 to 256 characters");
        }
        return normalized;
    }
}
