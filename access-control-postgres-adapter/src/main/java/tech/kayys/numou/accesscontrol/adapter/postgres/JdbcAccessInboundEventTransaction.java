package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction;
import tech.kayys.numou.accesscontrol.application.port.JdbcAccessInboundEventHandler;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
import tech.kayys.numou.accesscontrol.application.usecase.ExecuteAuthenticatedDeviceEvent;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.spi.port.JdbcInboxCompletionPort;

/**
 * Coordinates authoritative device-session validation, the host event effect
 * and shared inbox completion on one tenant-scoped JDBC transaction.
 */
public final class JdbcAccessInboundEventTransaction implements AccessInboundEventTransaction {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    private final JdbcAccessInboundEventHandler handler;
    private final JdbcInboxCompletionPort inboxCompletion;
    private final ExecuteAuthenticatedDeviceEvent authenticatedDeviceEvent;

    public JdbcAccessInboundEventTransaction(JdbcAccessControlUnitOfWork unitOfWork,
            JdbcAccessInboundEventHandler handler, JdbcInboxCompletionPort inboxCompletion,
            ExecuteAuthenticatedDeviceEvent authenticatedDeviceEvent) {
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.handler = Objects.requireNonNull(handler);
        this.inboxCompletion = Objects.requireNonNull(inboxCompletion);
        this.authenticatedDeviceEvent = Objects.requireNonNull(authenticatedDeviceEvent);
    }

    @Override
    public void applyAndComplete(TenantId tenantId, String eventKey, UUID claimToken,
            BusinessEvent event, VerifiedDeviceSession session, String currentChannelBindingReference) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(eventKey);
        Objects.requireNonNull(claimToken);
        Objects.requireNonNull(event);
        Objects.requireNonNull(session);
        if (!tenantId.equals(session.tenantId()))
            throw new SecurityException("Inbound transaction tenant does not match verified device session");

        authenticatedDeviceEvent.execute(session, currentChannelBindingReference, () -> {
            var connection = unitOfWork.currentConnection(tenantId);
            try {
                handler.handle(tenantId, event, connection);
                if (!inboxCompletion.markHandled(connection, eventKey, claimToken))
                    throw new InboxClaimLostException(
                            "Inbox claim was handled or superseded; domain transaction must roll back");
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
