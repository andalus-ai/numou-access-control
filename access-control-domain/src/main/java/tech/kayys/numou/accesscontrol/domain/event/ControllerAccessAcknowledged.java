package tech.kayys.numou.accesscontrol.domain.event;

import tech.kayys.numou.accesscontrol.domain.ControllerAcknowledgement;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Public integration fact about a controller response; it is not sensor proof. */
public record ControllerAccessAcknowledged(
    UUID eventId, UUID tenantId, UUID requestId, UUID controllerDeviceId,
    String providerEventRef, String outcome, String correlationId,
    Instant occurredAt, Instant receivedAt
) implements BusinessEvent {
    public static final String TYPE = "access-control.controller.acknowledged";
    public ControllerAccessAcknowledged {
        Objects.requireNonNull(eventId); Objects.requireNonNull(tenantId);
        Objects.requireNonNull(requestId); Objects.requireNonNull(controllerDeviceId);
        requireText(providerEventRef, "providerEventRef"); requireText(outcome, "outcome");
        requireText(correlationId, "correlationId");
        Objects.requireNonNull(occurredAt); Objects.requireNonNull(receivedAt);
        if (receivedAt.isBefore(occurredAt)) throw new IllegalArgumentException("Receipt precedes event time");
    }
    /** Provider event identity is stable across redelivery of the same controller acknowledgement. */
    public static ControllerAccessAcknowledged from(ControllerAcknowledgement acknowledgement) {
        Objects.requireNonNull(acknowledgement);
        UUID id = UUID.nameUUIDFromBytes((TYPE + ":" + acknowledgement.tenantId() + ":"
            + acknowledgement.controllerDeviceId() + ":" + acknowledgement.providerEventRef())
            .getBytes(StandardCharsets.UTF_8));
        return new ControllerAccessAcknowledged(id, acknowledgement.tenantId().value(),
            acknowledgement.requestId().value(), acknowledgement.controllerDeviceId().value(),
            acknowledgement.providerEventRef(), acknowledgement.outcome().name(),
            acknowledgement.correlationId(), acknowledgement.occurredAt(), acknowledgement.receivedAt());
    }
    @Override public String eventType() { return TYPE; }
    @Override public EventVersion eventVersion() { return EventVersion.V1; }
    private static void requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        if (value.isBlank() || value.length() > 256) throw new IllegalArgumentException(label + " is invalid");
    }
}
