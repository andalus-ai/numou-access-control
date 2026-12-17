package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.AccessDecisionAudit;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.Objects;
import java.util.Optional;

/** Tenant-scoped append-only decision audit persistence and atomic idempotency claim port. */
public interface AccessDecisionAuditRepository {
    /** Atomically claims tenant + operation + key, or returns the original committed audit. */
    IdempotencyClaim claimOrFind(TenantId tenantId, String idempotencyKey);

    /** Persists the audit and completes the idempotency result in the same transaction. */
    void append(AccessDecisionAudit audit);

    record IdempotencyClaim(boolean claimed, Optional<AccessDecisionAudit> existing) {
        public IdempotencyClaim {
            Objects.requireNonNull(existing, "Existing audit optional must not be null");
            if (claimed == existing.isPresent()) {
                throw new IllegalArgumentException("A claim is either newly claimed or has an existing audit");
            }
        }
        public static IdempotencyClaim newClaim() {
            return new IdempotencyClaim(true, Optional.empty());
        }
        public static IdempotencyClaim replay(AccessDecisionAudit audit) {
            return new IdempotencyClaim(false, Optional.of(Objects.requireNonNull(audit)));
        }
    }
}
