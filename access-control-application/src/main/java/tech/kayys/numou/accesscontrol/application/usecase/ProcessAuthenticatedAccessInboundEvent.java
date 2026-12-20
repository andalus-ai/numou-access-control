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
 * Authenticates the live device channel and binds each inbound event to the
 * authenticated device before the shared inbox or domain transaction is touched.
 *
 * Authentication is deliberately repeated for every event so device/key
 * suspension and revocation are observed on the next event, subject to the
 * authoritative repository's consistency guarantees.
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

        // Do not touch the inbox or invoke a domain handler until transport identity is verified.
        VerifiedDeviceSession session = authenticateSession.authenticate(trustedTenant, liveConnection);
        Instant now = clock.instant();
        if (!session.isBoundTo(liveConnection.channelBindingReference(), now)) {
            throw new SecurityException("Verified device session is expired or bound to another live channel");
        }
        UUID sourceDeviceId = sourceDeviceId(envelope.payload());
        if (!session.deviceId().value().equals(sourceDeviceId)) {
            throw new SecurityException("Inbound event source device does not match the authenticated transport peer");
        }
        if (!trustedTenant.value().equals(envelope.metadata().tenantId())) {
            throw new SecurityException("Inbound event tenant does not match the authenticated device tenant");
        }
        return processor.process(trustedTenant, envelope);
    }

    private static UUID sourceDeviceId(BusinessEvent event) {
        if (event instanceof ControllerAccessAcknowledged acknowledgement) {
            return acknowledgement.controllerDeviceId();
        }
        if (event instanceof AccessPointStateObserved observation) {
            return observation.sourceDeviceId();
        }
        throw new IllegalArgumentException("Unsupported Access Control inbound event type: " + event.eventType());
    }
}
