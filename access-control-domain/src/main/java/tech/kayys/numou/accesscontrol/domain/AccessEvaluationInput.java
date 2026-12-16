package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Trusted, tenant-scoped evaluation snapshot. Freshness and topology resolution
 * are explicit states so an unknown result cannot be accidentally treated as true.
 */
public record AccessEvaluationInput(
    TenantId tenantId,
    Instant evaluatedAt,
    AccessAssignment assignment,
    Credential credential,
    AccessPoint accessPoint,
    AccessDirection requestedDirection,
    EvaluationContextFreshness contextFreshness,
    AssignmentScopeResolution scopeResolution,
    FacilityTimeZone facilityTimeZone
) {
    public AccessEvaluationInput {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
        Objects.requireNonNull(contextFreshness, "Context freshness must not be null");
        Objects.requireNonNull(scopeResolution, "Scope resolution must not be null");
    }

    /** Convenience constructor for policies without a schedule. */
    public AccessEvaluationInput(TenantId tenantId, Instant evaluatedAt,
                                 AccessAssignment assignment, Credential credential,
                                 AccessPoint accessPoint, AccessDirection requestedDirection,
                                 EvaluationContextFreshness contextFreshness,
                                 AssignmentScopeResolution scopeResolution) {
        this(tenantId, evaluatedAt, assignment, credential, accessPoint, requestedDirection,
            contextFreshness, scopeResolution, null);
    }
}
