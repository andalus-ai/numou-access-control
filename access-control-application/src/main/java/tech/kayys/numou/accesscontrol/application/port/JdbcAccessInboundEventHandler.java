package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Synchronous JDBC handler. Implementations must authenticate and validate
 * the device/source, tenant, access point and referenced actuation request,
 * then persist the business effect on the supplied connection.
 *
 * <p>Do not acquire another connection or commit/rollback. The caller
 * atomically records the domain receipt and marks the shared inbox handled.
 */
public interface JdbcAccessInboundEventHandler {
    void handleControllerAcknowledgement(Connection connection,
            ControllerAccessAcknowledged event) throws SQLException;

    void handleAccessPointObservation(Connection connection,
            AccessPointStateObserved event) throws SQLException;
}
