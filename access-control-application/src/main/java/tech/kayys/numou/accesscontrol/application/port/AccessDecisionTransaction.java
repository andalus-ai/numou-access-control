package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.function.Supplier;

/** Tenant-scoped transaction boundary for one decision use case. */
@FunctionalInterface
public interface AccessDecisionTransaction {
    <T> T execute(TenantId tenantId, Supplier<T> work);
}
