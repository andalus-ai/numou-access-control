package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.sql.Connection;

/**
 * Host-owned handler for authenticated controller/sensor events.
 *
 * <p>The supplied connection belongs to the Access Control unit of work.
 * Implementations must perform all database effects using this connection;
 * they must not commit, roll back, close it, or perform non-transactional
 * external side effects. Authenticate source/device provenance before
 * applying the event and enforce source ordering in the same transaction.
 */
@FunctionalInterface
public interface JdbcAccessInboundEventHandler {
    void handle(TenantId tenantId, BusinessEvent event, Connection connection) throws Exception;
}
