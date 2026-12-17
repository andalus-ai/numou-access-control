package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.sql.Connection;
import java.util.function.Function;

/**
 * Runs an inbound event's domain effect and shared inbox completion on the
 * same tenant-scoped JDBC transaction.
 */
@FunctionalInterface
public interface AccessInboundEventTransaction {
    <T> T executeWithConnection(TenantId tenantId, Function<Connection, T> work);
}
