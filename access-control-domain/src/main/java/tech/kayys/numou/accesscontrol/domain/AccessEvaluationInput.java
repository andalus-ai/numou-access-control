package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/** Trusted, tenant-scoped snapshot assembled by the application boundary. */
public record AccessEvaluationInput(
    TenantId tenantId,
    Instant evaluatedAt,
    AccessAssignment assignment,
    Credential credential,
    AccessPoint accessPoint,
    AccessDirection requestedDirection,
    boolean contextFresh,
    boolean assignmentScopeMatchesAccessPoint,
    FacilityTimeZone facilityTimeZone
) {
    public AccessEvaluationInput {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
    }

    /** Compatibility constructor for policies without a schedule. */
    public AccessEvaluationInput(TenantId tenantId, Instant evaluatedAt,
                                 AccessAssignment assignment, Credential credential,
                                 AccessPoint accessPoint, AccessDirection requestedDirection,
                                 boolean contextFresh, boolean assignmentScopeMatchesAccessPoint) {
        this(tenantId, evaluatedAt, assignment, credential, accessPoint, requestedDirection,
            contextFresh, assignmentScopeMatchesAccessPoint, null);
    }
}
