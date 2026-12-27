package tech.kayys.numou.accesscontrol.application.usecase;

import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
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
 * Authenticated JDBC inbound path. The verified live session is passed through
 * to the transaction adapter, which must revalidate exact device/key trust and
 * hold the trust-row locks until both domain effects and inbox completion commit.
 */
public final class ProcessAccessInboundEventTransactionally {
    private final InboxStorePort inbox;
    private final AccessInboundEventTransaction transaction;
    private final Clock clock;
    private final Duration leaseDuration;

    public ProcessAccessInboundEventTransactionally(InboxStorePort inbox,
            AccessInboundEventTransaction transaction, Clock clock, Duration leaseDuration) {
        this.inbox = Objects.requireNonNull(inbox);
        this.transaction = Objects.requireNonNull(transaction);
        this.clock = Objects.requireNonNull(clock);
        this.leaseDuration = Objects.requireNonNull(leaseDuration);
        if (leaseDuration.isZero() || leaseDuration.isNegative())
            throw new IllegalArgumentException("Inbox lease duration must be positive");
    }

    public Uni<InboundEventProcessingResult> process(TenantId tenantId,
            EventEnvelope<? extends BusinessEvent> envelope,
            VerifiedDeviceSession session, String currentChannelBindingReference) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(envelope);
        Objects.requireNonNull(session);
        Objects.requireNonNull(currentChannelBindingReference);
        if (!tenantId.equals(session.tenantId()))
            throw new SecurityException("Verified device session tenant does not match inbound tenant");
        validateEnvelope(tenantId, envelope);
        UUID sourceDeviceId = sourceDeviceId(envelope.payload());
        if (!session.deviceId().value().equals(sourceDeviceId))
            throw new SecurityException("Inbound event source does not match authenticated device session");

        String key = new AccessEventInboxKey(tenantId, envelope.metadata().eventId()).storageKey();
        UUID token = UUID.randomUUID();
        return inbox.recordArrival(key, envelope.eventType()).onItem().transformToUni(arrival -> {
            if (arrival.entry().handled())
                return Uni.createFrom().item(InboundEventProcessingResult.DUPLICATE);
            var now = clock.instant();
            return inbox.claim(key, token, now, now.plus(leaseDuration)).onItem().transformToUni(claimed -> {
                if (!claimed) return inbox.alreadyHandled(key).onItem().transform(handled ->
                        handled ? InboundEventProcessingResult.DUPLICATE : InboundEventProcessingResult.IN_PROGRESS);
                return Uni.createFrom().item(() -> {
                    transaction.applyAndComplete(tenantId, key, token, envelope.payload(),
                            session, currentChannelBindingReference);
                    return InboundEventProcessingResult.PROCESSED;
                }).runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                  .onFailure().call(failure -> inbox.releaseClaim(key, token));
            });
        });
    }

    private static UUID sourceDeviceId(BusinessEvent event) {
        if (event instanceof ControllerAccessAcknowledged acknowledgement)
            return acknowledgement.controllerDeviceId();
        if (event instanceof AccessPointStateObserved observation)
            return observation.sourceDeviceId();
        throw new IllegalArgumentException("Unsupported Access Control inbound event type: " + event.eventType());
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
            throw new IllegalArgumentException("Unsupported Access Control inbound event type: " + envelope.eventType());
        }
        if (!tenantId.value().equals(payloadTenant))
            throw new SecurityException("Inbound event payload tenant does not match trusted tenant context");
        if (!envelope.metadata().eventId().value().equals(payloadEventId))
            throw new SecurityException("Inbound event metadata ID does not match payload event ID");
    }
}
