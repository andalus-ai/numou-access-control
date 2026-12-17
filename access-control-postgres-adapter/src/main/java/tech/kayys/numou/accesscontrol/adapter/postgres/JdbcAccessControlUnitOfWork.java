package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.AccessDecisionTransaction;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Synchronous JDBC transaction boundary. One thread owns one connection for
 * the complete application use case; tenant RLS context is transaction-local.
 * Do not use this adapter from reactive event-loop threads.
 */
public final class JdbcAccessControlUnitOfWork implements AccessDecisionTransaction, AccessInboundEventTransaction {
    private final DataSource dataSource;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();
    private final ThreadLocal<TenantId> tenant = new ThreadLocal<>();

    public JdbcAccessControlUnitOfWork(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public <T> T execute(TenantId tenantId, Supplier<T> work) {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(work, "Work must not be null");
        if (current.get() != null) throw new IllegalStateException("Nested access-control transactions are not supported");
        try (Connection connection = dataSource.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            current.set(connection);
            tenant.set(tenantId);
            try {
                try (var statement = connection.prepareStatement("select set_config('app.tenant_id', ?, true)")) {
                    statement.setString(1, tenantId.value().toString());
                    statement.execute();
                }
                T result = work.get();
                connection.commit();
                return result;
            } catch (SQLException failure) {
                rollback(connection, failure);
                throw new IllegalStateException("Access-control transaction failed", failure);
            } catch (RuntimeException | Error failure) {
                rollback(connection, failure);
                throw failure;
            } finally {
                current.remove();
                tenant.remove();
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // The connection is closed by try-with-resources; preserve the original outcome.
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Access-control transaction failed", failure);
        }
    }

    @Override
    public <T> T executeWithConnection(TenantId tenantId, java.util.function.Function<Connection, T> work) {
        Objects.requireNonNull(work, "Work must not be null");
        return execute(tenantId, () -> work.apply(currentConnection(tenantId)));
    }

    Connection currentConnection(TenantId expectedTenant) {
        Connection connection = current.get();
        TenantId activeTenant = tenant.get();
        if (connection == null || activeTenant == null) {
            throw new IllegalStateException("Repository access requires an active access-control transaction");
        }
        if (!activeTenant.equals(expectedTenant)) {
            throw new SecurityException("Repository tenant does not match the active transaction tenant");
        }
        return connection;
    }

    private static void rollback(Connection connection, Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }
}
