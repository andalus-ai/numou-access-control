package tech.kayys.numou.accesscontrol.application.usecase;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventHandler;
import tech.kayys.numou.accesscontrol.domain.event.AccessEventInboxKey;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

/**
 * Compatibility reactive inbound coordinator. New JDBC-backed host integrations
 * should use ProcessAccessInboundEventTransactionally so the domain effect and
 * shared inbox completion can commit in one transaction.
 */
@Deprecated(forRemoval = false, since = "M1.18")
public final class ProcessAccessInboundEvent {
    private final InboxStorePort inbox;
    private final AccessInboundEventHandler handler;
    private final Clock clock;
    private final Duration leaseDuration;

    public ProcessAccessInboundEvent(InboxStorePort inbox, AccessInboundEventHandler handler,
            Clock clock, Duration leaseDuration) {
        this.inbox = Objects.requireNonNull(inbox);
        this.handler = Objects.requireNonNull(handler);
        this.clock = Objects.requireNonNull(clock);
        this.leaseDuration = Objects.requireNonNull(leaseDuration);
        if (leaseDuration.isZero() || leaseDuration.isNegative())
            throw new IllegalArgumentException("Inbox lease duration must be positive");
    }

    public Uni<InboundEventProcessingResult> process(TenantId tenantId,
            EventEnvelope<? extends BusinessEvent> envelope) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(envelope);
        validateEnvelope(tenantId, envelope);
        String key = new AccessEventInboxKey(tenantId, envelope.metadata().eventId()).storageKey();
        UUID token = UUID.randomUUID();

        return inbox.recordArrival(key, envelope.eventType()).onItem().transformToUni(arrival -> {
            if (arrival.entry().handled())
                return Uni.createFrom().item(InboundEventProcessingResult.DUPLICATE);
            var now = clock.instant();
            return inbox.claim(key, token, now, now.plus(leaseDuration)).onItem().transformToUni(claimed -> {
                if (!claimed) return inbox.alreadyHandled(key).onItem().transform(handled ->
                        handled ? InboundEventProcessingResult.DUPLICATE : InboundEventProcessingResult.IN_PROGRESS);
                return dispatch(tenantId, envelope.payload())
                        .onItem().transformToUni(ignored -> inbox.markHandled(key, token)
                                .onItem().transform(marked -> {
                                    if (!marked) throw new IllegalStateException(
                                            "Inbox lease expired or was replaced before completion");
                                    return InboundEventProcessingResult.PROCESSED;
                                }))
                        .onFailure().call(failure -> inbox.releaseClaim(key, token));
            });
        });
    }

    private Uni<Void> dispatch(TenantId tenantId, BusinessEvent payload) {
        if (payload instanceof ControllerAccessAcknowledged event)
            return handler.handleControllerAcknowledgement(tenantId, event);
        if (payload instanceof AccessPointStateObserved event)
            return handler.handleAccessPointObservation(tenantId, event);
        return Uni.createFrom().failure(new IllegalArgumentException(
                "Unsupported Access Control inbound event type: " + payload.eventType()));
    }

    private static void validateEnvelope(TenantId tenantId, EventEnvelope<? extends BusinessEvent> envelope) {
        UUID metadataTenant = envelope.metadata().tenantId();
        if (metadataTenant == null || !tenantId.value().equals(metadataTenant))
            throw new SecurityException("Inbound event metadata tenant does not match trusted tenant context");
        UUID payloadTenant;
        UUID payloadEventId;
        if (envelope.payload() instanceof ControllerAccessAcknowledged event) {
            payloadTenant = event.tenantId();
            payloadEventId = event.eventId();
            if (!ControllerAccessAcknowledged.TYPE.equals(envelope.eventType()))
                throw new IllegalArgumentException("Controller acknowledgement event type mismatch");
        } else if (envelope.payload() instanceof AccessPointStateObserved event) {
            payloadTenant = event.tenantId();
            payloadEventId = event.eventId();
            if (!AccessPointStateObserved.TYPE.equals(envelope.eventType()))
                throw new IllegalArgumentException("Access point observation event type mismatch");
        } else {
            throw new IllegalArgumentException("Unsupported Access Control inbound event type: "
                    + envelope.eventType());
        }
        if (!tenantId.value().equals(payloadTenant))
            throw new SecurityException("Inbound event payload tenant does not match trusted tenant context");
        if (!envelope.metadata().eventId().value().equals(payloadEventId))
            throw new SecurityException("Inbound event metadata ID does not match payload event ID");
    }
}
