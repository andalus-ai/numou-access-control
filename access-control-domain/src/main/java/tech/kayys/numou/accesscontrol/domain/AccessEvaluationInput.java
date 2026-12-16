package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * Snapshot assembled by an authorized application service. The scope-match
 * flag must come from authoritative, tenant-scoped topology resolution; it
 * must never be supplied directly by an untrusted client.
 */
public record AccessEvaluationInput(
    TenantId tenantId,
    Instant evaluatedAt,
    AccessAssignment assignment,
    Credential credential,
    AccessPoint accessPoint,
    AccessDirection requestedDirection,
    boolean contextFresh,
    boolean assignmentScopeMatchesAccessPoint
) {
    public AccessEvaluationInput {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
    }
}
