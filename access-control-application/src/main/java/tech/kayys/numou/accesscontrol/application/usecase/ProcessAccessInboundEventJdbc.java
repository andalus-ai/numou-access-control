package tech.kayys.numou.accesscontrol.application.usecase;

import io.smallrye.mutiny.Infrastructure;
import io.smallrye.mutiny.Uni;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction;
import tech.kayys.numou.accesscontrol.application.port.JdbcAccessInboundEventHandler;
import tech.kayys.numou.accesscontrol.domain.event.AccessEventInboxKey;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import tech.kayys.numou.reliability.spi.port.JdbcInboxCompletionPort;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * JDBC processing path for inbound physical-device events.
 *
 * <p>Arrival and lease acquisition use the shared reactive inbox API. Once a
 * lease is acquired, the domain receipt/effect and inbox handled transition
 * run together on one tenant-scoped JDBC transaction. The blocking section
 * is shifted to Mutiny's worker pool; never execute it on an event loop.
 */
public final class ProcessAccessInboundEventJdbc {
    private final InboxStorePort inbox;
    private final JdbcInboxCompletionPort inboxCompletion;
    private final AccessInboundEventTransaction transaction;
    private final JdbcAccessInboundEventHandler handler;
    private final Clock clock;
    private final Duration leaseDuration;

    public ProcessAccessInboundEventJdbc(InboxStorePort inbox,
            JdbcInboxCompletionPort inboxCompletion,
            AccessInboundEventTransaction transaction,
            JdbcAccessInboundEventHandler handler,
            Clock clock,
            Duration leaseDuration) {
        this.inbox = Objects.requireNonNull(inbox);
        this.inboxCompletion = Objects.requireNonNull(inboxCompletion);
        this.transaction = Objects.requireNonNull(transaction);
        this.handler = Objects.requireNonNull(handler);
        this.clock = Objects.requireNonNull(clock);
        this.leaseDuration = Objects.requireNonNull(leaseDuration);
        if (leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw new IllegalArgumentException("Inbox lease duration must be positive");
        }
    }

    public Uni<InboundEventProcessingResult> process(TenantId tenantId,
            EventEnvelope<? extends BusinessEvent> envelope) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(envelope);
        validateEnvelope(tenantId, envelope);
        String key = new AccessEventInboxKey(tenantId, envelope.metadata().eventId()).storageKey();
        UUID token = UUID.randomUUID();

        return inbox.recordArrival(key, envelope.eventType()).onItem().transformToUni(arrival -> {
            if (arrival.entry().handled()) {
                return Uni.createFrom().item(InboundEventProcessingResult.DUPLICATE);
            }
            var now = clock.instant();
            return inbox.claim(key, token, now, now.plus(leaseDuration)).onItem().transformToUni(claimed -> {
                if (!claimed) {
                    return inbox.alreadyHandled(key).onItem().transform(handled ->
                            handled ? InboundEventProcessingResult.DUPLICATE
                                    : InboundEventProcessingResult.IN_PROGRESS);
                }
                return Uni.createFrom().item(() -> processClaimed(tenantId, key, token, envelope.payload()))
                        .runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                        .onFailure().call(failure -> inbox.releaseClaim(key, token));
            });
        });
    }

    private InboundEventProcessingResult processClaimed(TenantId tenantId, String key,
            UUID token, BusinessEvent payload) {
        return transaction.executeWithConnection(tenantId, connection -> {
            try {
                if (payload instanceof ControllerAccessAcknowledged event) {
                    handler.handleControllerAcknowledgement(connection, event);
                } else if (payload instanceof AccessPointStateObserved event) {
                    handler.handleAccessPointObservation(connection, event);
                } else {
                    throw new IllegalArgumentException("Unsupported Access Control inbound event type: "
                            + payload.eventType());
                }
                boolean completed = inboxCompletion.markHandled(connection, key, token);
                if (!completed) {
                    throw new IllegalStateException(
                            "Inbox lease was superseded or event was already handled; transaction must roll back");
                }
                return InboundEventProcessingResult.PROCESSED;
            } catch (SQLException failure) {
                throw new IllegalStateException("Inbound Access Control event transaction failed", failure);
            }
        });
    }

    private static void validateEnvelope(TenantId tenantId, EventEnvelope<? extends BusinessEvent> envelope) {
        UUID metadataTenant = envelope.metadata().tenantId();
        if (metadataTenant == null || !tenantId.value().equals(metadataTenant)) {
            throw new SecurityException("Inbound event metadata tenant does not match trusted tenant context");
        }
        UUID payloadTenant;
        UUID payloadEventId;
        if (envelope.payload() instanceof ControllerAccessAcknowledged event) {
            payloadTenant = event.tenantId();
            payloadEventId = event.eventId();
            if (!ControllerAccessAcknowledged.TYPE.equals(envelope.eventType())) {
                throw new IllegalArgumentException("Controller acknowledgement event type mismatch");
            }
        } else if (envelope.payload() instanceof AccessPointStateObserved event) {
            payloadTenant = event.tenantId();
            payloadEventId = event.eventId();
            if (!AccessPointStateObserved.TYPE.equals(envelope.eventType())) {
                throw new IllegalArgumentException("Access point observation event type mismatch");
            }
        } else {
            throw new IllegalArgumentException("Unsupported Access Control inbound event type: "
                    + envelope.eventType());
        }
        if (!tenantId.value().equals(payloadTenant)) {
            throw new SecurityException("Inbound event payload tenant does not match trusted tenant context");
        }
        if (!envelope.metadata().eventId().value().equals(payloadEventId)) {
            throw new SecurityException("Inbound event metadata ID does not match payload event ID");
        }
    }
}
