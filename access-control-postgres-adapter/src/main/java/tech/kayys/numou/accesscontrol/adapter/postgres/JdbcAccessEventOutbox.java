package tech.kayys.numou.accesscontrol.adapter.postgres;
import tech.kayys.numou.accesscontrol.application.port.AccessEventOutbox;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import tech.kayys.numou.reliability.spi.port.JdbcOutboxAppendPort;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
/** Bridges Access Control events to Numou Core's canonical JDBC outbox. */
public final class JdbcAccessEventOutbox implements AccessEventOutbox {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    private final JdbcOutboxAppendPort outboxAppender;
    public JdbcAccessEventOutbox(JdbcAccessControlUnitOfWork unitOfWork, JdbcOutboxAppendPort outboxAppender) {
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.outboxAppender = Objects.requireNonNull(outboxAppender);
    }
    @Override public void append(TenantId tenantId, OutboxEntry entry) {
        Objects.requireNonNull(entry, "Outbox entry must not be null");
        try {
            outboxAppender.append(unitOfWork.currentConnection(tenantId), List.of(entry));
        } catch (SQLException failure) {
            throw new IllegalStateException("Could not append access-control event to shared outbox", failure);
        }
    }
}
