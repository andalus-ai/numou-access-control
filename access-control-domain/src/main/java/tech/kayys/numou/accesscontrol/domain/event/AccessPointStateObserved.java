package tech.kayys.numou.accesscontrol.domain.event;

import tech.kayys.numou.accesscontrol.domain.AccessPointObservation;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Public integration fact for sensor state; it does not assert person passage. */
public record AccessPointStateObserved(
    UUID eventId, UUID tenantId, UUID accessPointId, UUID sourceDeviceId,
    String providerEventRef, String lockState, String doorState,
    Instant occurredAt, Instant receivedAt
) implements BusinessEvent {
    public static final String TYPE = "access-control.access-point.state-observed";
    public AccessPointStateObserved {
        Objects.requireNonNull(eventId); Objects.requireNonNull(tenantId);
        Objects.requireNonNull(accessPointId); Objects.requireNonNull(sourceDeviceId);
        requireText(providerEventRef, "providerEventRef"); requireText(lockState, "lockState");
        requireText(doorState, "doorState");
        Objects.requireNonNull(occurredAt); Objects.requireNonNull(receivedAt);
        if (receivedAt.isBefore(occurredAt)) throw new IllegalArgumentException("Receipt precedes observation time");
    }
    /** Provider event identity is stable across redelivery of the same sensor observation. */
    public static AccessPointStateObserved from(AccessPointObservation observation) {
        Objects.requireNonNull(observation);
        UUID id = UUID.nameUUIDFromBytes((TYPE + ":" + observation.tenantId() + ":"
            + observation.sourceDeviceId() + ":" + observation.providerEventRef())
            .getBytes(StandardCharsets.UTF_8));
        return new AccessPointStateObserved(id, observation.tenantId().value(),
            observation.accessPointId().value(), observation.sourceDeviceId().value(),
            observation.providerEventRef(), observation.lockState().name(), observation.doorState().name(),
            observation.observedAt(), observation.receivedAt());
    }
    @Override public String eventType() { return TYPE; }
    @Override public EventVersion eventVersion() { return EventVersion.V1; }
    private static void requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        if (value.isBlank() || value.length() > 256) throw new IllegalArgumentException(label + " is invalid");
    }
}
