package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import io.smallrye.mutiny.Uni;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * Authenticates the live device channel, binds the event to that peer, and
 * passes the verified session to the transactional processor for authoritative
 * trust revalidation under row locks through the event effect and inbox commit.
 */
public final class ProcessAuthenticatedAccessInboundEvent {
    private final AuthenticateDeviceSession authenticateSession;
    private final ProcessAccessInboundEventTransactionally processor;
    private final Clock clock;

    public ProcessAuthenticatedAccessInboundEvent(AuthenticateDeviceSession authenticateSession,
            ProcessAccessInboundEventTransactionally processor, Clock clock) {
        this.authenticateSession = Objects.requireNonNull(authenticateSession);
        this.processor = Objects.requireNonNull(processor);
        this.clock = Objects.requireNonNull(clock);
    }

    public Uni<InboundEventProcessingResult> process(TenantId trustedTenant,
            TransportConnectionContext liveConnection,
            EventEnvelope<? extends BusinessEvent> envelope) {
        Objects.requireNonNull(trustedTenant);
        Objects.requireNonNull(liveConnection);
        Objects.requireNonNull(envelope);

        VerifiedDeviceSession session = authenticateSession.authenticate(trustedTenant, liveConnection);
        if (liveConnection.hasEventBinding()
                && (!liveConnection.eventId().equals(envelope.metadata().eventId().value())
                    || !liveConnection.eventType().equals(envelope.eventType()))) {
            throw new SecurityException("Gateway transport proof is bound to a different inbound event");
        }
        Instant now = clock.instant();
        if (!session.isBoundTo(liveConnection.channelBindingReference(), now))
            throw new SecurityException("Verified device session is expired or bound to another live channel");
        UUID sourceDeviceId = sourceDeviceId(envelope.payload());
        if (!session.deviceId().value().equals(sourceDeviceId))
            throw new SecurityException("Inbound event source device does not match the authenticated transport peer");
        if (!trustedTenant.equals(session.tenantId())
                || !trustedTenant.value().equals(envelope.metadata().tenantId()))
            throw new SecurityException("Inbound event tenant does not match the authenticated device tenant");

        // The transaction adapter rechecks this session against locked authoritative rows.
        return processor.process(trustedTenant, envelope, session, liveConnection.channelBindingReference());
    }

    private static UUID sourceDeviceId(BusinessEvent event) {
        if (event instanceof ControllerAccessAcknowledged acknowledgement)
            return acknowledgement.controllerDeviceId();
        if (event instanceof AccessPointStateObserved observation)
            return observation.sourceDeviceId();
        throw new IllegalArgumentException("Unsupported Access Control inbound event type: " + event.eventType());
    }
}
