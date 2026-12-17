package tech.kayys.numou.accesscontrol.domain.event;

import tech.kayys.numou.accesscontrol.domain.AccessActuationRequest;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Public integration fact: an access actuation request was created, not delivered. */
public record AccessActuationRequested(
    UUID eventId, UUID tenantId, UUID requestId, UUID decisionAuditId,
    UUID accessPointId, UUID controllerDeviceId, String command,
    String correlationId, String idempotencyKey, Instant occurredAt
) implements BusinessEvent {
    public static final String TYPE = "access-control.actuation.requested";
    public AccessActuationRequested {
        Objects.requireNonNull(eventId); Objects.requireNonNull(tenantId);
        Objects.requireNonNull(requestId); Objects.requireNonNull(decisionAuditId);
        Objects.requireNonNull(accessPointId); Objects.requireNonNull(controllerDeviceId);
        requireText(command, "command"); requireText(correlationId, "correlationId");
        requireText(idempotencyKey, "idempotencyKey"); Objects.requireNonNull(occurredAt);
    }
    /** Stable event identity is the request identity, so retrying event construction cannot duplicate intent. */
    public static AccessActuationRequested from(AccessActuationRequest request) {
        Objects.requireNonNull(request);
        return new AccessActuationRequested(request.id().value(), request.tenantId().value(),
            request.id().value(), request.decisionAuditId().value(), request.accessPointId().value(),
            request.controllerDeviceId().value(), request.command().name(),
            request.correlationId(), request.idempotencyKey(), request.requestedAt());
    }
    @Override public String eventType() { return TYPE; }
    @Override public EventVersion eventVersion() { return EventVersion.V1; }
    private static void requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        if (value.isBlank() || value.length() > 256) throw new IllegalArgumentException(label + " is invalid");
    }
}
