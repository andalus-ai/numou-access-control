package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction;
import tech.kayys.numou.accesscontrol.application.port.JdbcAccessInboundEventHandler;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.reliability.spi.port.JdbcInboxCompletionPort;

import java.util.Objects;
import java.util.UUID;

/**
 * Coordinates the host's event effect and shared inbox completion using the
 * active Access Control JDBC unit-of-work connection.
 */
public final class JdbcAccessInboundEventTransaction implements AccessInboundEventTransaction {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    private final JdbcAccessInboundEventHandler handler;
    private final JdbcInboxCompletionPort inboxCompletion;

    public JdbcAccessInboundEventTransaction(JdbcAccessControlUnitOfWork unitOfWork,
            JdbcAccessInboundEventHandler handler, JdbcInboxCompletionPort inboxCompletion) {
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.handler = Objects.requireNonNull(handler);
        this.inboxCompletion = Objects.requireNonNull(inboxCompletion);
    }

    @Override
    public void applyAndComplete(TenantId tenantId, String eventKey, UUID claimToken, BusinessEvent event) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(eventKey);
        Objects.requireNonNull(claimToken);
        Objects.requireNonNull(event);

        unitOfWork.execute(tenantId, () -> {
            try {
                var connection = unitOfWork.currentConnection(tenantId);
                handler.handle(tenantId, event, connection);
                if (!inboxCompletion.markHandled(connection, eventKey, claimToken)) {
                    throw new InboxClaimLostException("Inbox claim was handled or superseded; domain transaction must roll back");
                }
                return null;
            } catch (RuntimeException | Error failure) {
                throw failure;
            } catch (Exception failure) {
                throw new IllegalStateException("Inbound access event handler failed", failure);
            }
        });
    }

    public static final class InboxClaimLostException extends IllegalStateException {
        public InboxClaimLostException(String message) { super(message); }
    }
}
