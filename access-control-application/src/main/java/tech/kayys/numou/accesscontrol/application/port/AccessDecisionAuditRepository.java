package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.AccessDecisionAudit;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.Optional;

/** Tenant-scoped append-only decision audit persistence port. */
public interface AccessDecisionAuditRepository {
    Optional<AccessDecisionAudit> findByIdempotencyKey(TenantId tenantId, String idempotencyKey);
    void append(AccessDecisionAudit audit);
}
